package com.usaginoyami.music.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.usaginoyami.music.data.LibraryStore
import com.usaginoyami.music.data.LrcFinder
import com.usaginoyami.music.data.Lyrics
import com.usaginoyami.music.data.LyricsStore
import com.usaginoyami.music.data.MusicRepository
import com.usaginoyami.music.data.Playlist
import com.usaginoyami.music.data.SavedQueue
import com.usaginoyami.music.data.Song
import com.usaginoyami.music.player.EqualizerController
import com.usaginoyami.music.player.PlaybackService
import com.usaginoyami.music.player.PlaybackSettings
import com.usaginoyami.music.player.PlayerHolder
import com.usaginoyami.music.player.SpectrumTap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class SortOrder(val label: String) {
    TITLE("Título"),
    ARTIST("Artista"),
    ALBUM("Álbum"),
    NEWEST("Mais recentes"),
    DURATION("Duração")
}

/** Grupo de músicas (um álbum, um artista ou uma pasta). */
data class SongGroup(val key: String, val title: String, val subtitle: String, val songs: List<Song>)

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val store = LibraryStore(app)

    // ---- biblioteca ----
    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var query by mutableStateOf("")

    var favorites by mutableStateOf<Set<Long>>(emptySet())
        private set
    var playlists by mutableStateOf<List<Playlist>>(emptyList())
        private set
    var recents by mutableStateOf<List<Long>>(emptyList())
        private set

    var sortOrder by mutableStateOf(SortOrder.TITLE)
        private set

    private val byId = HashMap<Long, Song>()

    val albums by derivedStateOf {
        songs.groupBy { it.album.ifBlank { "Álbum desconhecido" } }
            .map { (name, list) ->
                val artists = list.map { it.artist }.distinct()
                SongGroup(
                    key = "album:$name",
                    title = name,
                    subtitle = if (artists.size == 1) artists[0] else "Vários artistas",
                    songs = list
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    val artists by derivedStateOf {
        songs.groupBy { it.artist }
            .map { (name, list) -> SongGroup("artist:$name", name, "", list) }
            .sortedBy { it.title.lowercase() }
    }

    val folders by derivedStateOf {
        songs.groupBy { it.path.substringBeforeLast('/', "") }
            .map { (dir, list) ->
                SongGroup(
                    key = "folder:$dir",
                    title = dir.substringAfterLast('/').ifBlank { "Sem pasta" },
                    subtitle = dir.removePrefix("/storage/emulated/0/"),
                    songs = list
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    val favoriteSongs by derivedStateOf {
        val all = songs
        all.filter { it.id in favorites }
    }

    val recentSongs by derivedStateOf {
        val all = songs
        if (all.isEmpty()) emptyList() else recents.mapNotNull { byId[it] }
    }

    fun songsOf(p: Playlist): List<Song> {
        val all = songs
        return if (all.isEmpty()) emptyList() else p.songIds.mapNotNull { byId[it] }
    }

    fun filtered(list: List<Song>): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return list
        return list.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }

    fun sorted(list: List<Song>): List<Song> = when (sortOrder) {
        SortOrder.TITLE -> list.sortedBy { it.title.lowercase() }
        SortOrder.ARTIST -> list.sortedWith(compareBy<Song>({ it.artist.lowercase() }, { it.title.lowercase() }))
        SortOrder.ALBUM -> list.sortedWith(compareBy<Song>({ it.album.lowercase() }, { it.title.lowercase() }))
        SortOrder.NEWEST -> list.sortedByDescending { it.addedAt }
        SortOrder.DURATION -> list.sortedBy { it.durationMs }
    }

    fun changeSortOrder(order: SortOrder) {
        sortOrder = order
        store.sortOrder = order.name
    }

    fun changeFade(seconds: Int) {
        PlaybackSettings.setFade(getApplication(), seconds)
    }

    // ---- estado do player ----
    var current by mutableStateOf<Song?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableStateOf(0L)
        private set
    var durationMs by mutableStateOf(0L)
        private set
    var shuffle by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        private set
    var speed by mutableStateOf(1f)
        private set
    var queue by mutableStateOf<List<Song>>(emptyList())
        private set
    var queueIndex by mutableStateOf(0)
        private set
    var lyrics by mutableStateOf<Lyrics?>(null)
        private set
    var lyricsFolderChosen by mutableStateOf(false)
        private set

    // ---- efeitos ----
    val equalizer = EqualizerController(app)
    val spectrum = SpectrumTap()

    private var controller: MediaController? = null

    private var sessionId = 0
    private var micGranted = false
    private var visualizerWanted = false

    private var restored = false
    private var lastPlaying = false

    private var lyricsJob: Job? = null
    private var reloadJob: Job? = null
    private var hasLoaded = false

    // Avisa quando entram/saem músicas no aparelho, para atualizar a biblioteca sozinha.
    private val libraryObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleReload()
        }
    }

    @Volatile
    private var lyricsIndex: Map<String, Uri> = emptyMap()

    init {
        favorites = store.loadFavorites()
        playlists = store.loadPlaylists()
        recents = store.loadRecents()
        store.lyricsTree?.let { scanLyricsFolder(Uri.parse(it)) }
        sortOrder = SortOrder.entries.firstOrNull { it.name == store.sortOrder } ?: SortOrder.TITLE
        PlaybackSettings.load(app)
        app.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, libraryObserver
        )

        connectController()

        viewModelScope.launch {
            PlayerHolder.audioSessionId.collect { id ->
                sessionId = id
                equalizer.attach(id)
                updateSpectrum()
            }
        }
        // atualiza a posição enquanto toca e salva a fila de tempos em tempos
        viewModelScope.launch {
            var ticks = 0
            while (true) {
                val c = controller
                if (c != null && c.isPlaying) {
                    positionMs = c.currentPosition
                    ticks++
                    if (ticks % 20 == 0) persistQueue()
                }
                delay(250)
            }
        }
    }

    // ---------------------------------------------------------------- biblioteca

    fun loadLibrary() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            val list = try {
                MusicRepository.load(getApplication())
            } catch (t: Throwable) {
                null
            }
            if (list == null) {
                // falha (ex.: sem permissão): mantém o que já estava na tela
                loading = false
                return@launch
            }
            byId.clear()
            list.forEach { byId[it.id] = it }
            songs = list
            hasLoaded = true
            loading = false
            controller?.let { sync(it, rebuildQueue = true) }
            tryRestore()
        }
    }

    private fun scheduleReload() {
        reloadJob?.cancel()
        reloadJob = viewModelScope.launch {
            delay(1500) // junta várias mudanças seguidas numa só atualização
            if (hasLoaded) loadLibrary()
        }
    }

    // ---------------------------------------------------------------- controller

    private fun connectController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            val c = try {
                future.get()
            } catch (t: Throwable) {
                return@addListener
            }
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    sync(c, rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED))
                }
            })
            sync(c, rebuildQueue = true)
            tryRestore()
        }, ContextCompat.getMainExecutor(app))
    }

    private fun sync(c: MediaController, rebuildQueue: Boolean) {
        isPlaying = c.isPlaying
        shuffle = c.shuffleModeEnabled
        repeatMode = c.repeatMode
        speed = c.playbackParameters.speed
        durationMs = if (c.duration == C.TIME_UNSET) 0L else c.duration
        positionMs = c.currentPosition
        queueIndex = c.currentMediaItemIndex

        if (rebuildQueue) {
            val q = ArrayList<Song>(c.mediaItemCount)
            for (i in 0 until c.mediaItemCount) {
                byId[c.getMediaItemAt(i).mediaId.toLongOrNull()]?.let { q.add(it) }
            }
            queue = q
        }

        val s = c.currentMediaItem?.mediaId?.toLongOrNull()?.let { byId[it] }
        val songChanged = s?.id != current?.id
        if (songChanged) {
            current = s
            if (s != null && c.playWhenReady) addRecent(s)
            loadLyricsFor(s)
        }

        if (rebuildQueue || songChanged || (lastPlaying && !isPlaying)) persistQueue()
        lastPlaying = isPlaying
    }

    private fun toItem(song: Song): MediaItem =
        MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(song.uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .build()
            )
            .build()

    // ---------------------------------------------------------------- fila salva

    private fun persistQueue() {
        val ids = queue.map { it.id }
        if (ids.isEmpty()) return
        store.saveQueue(SavedQueue(ids, queueIndex, positionMs))
    }

    /** Ao abrir o app, recoloca a última fila (pausada, na posição onde parou). */
    private fun tryRestore() {
        if (restored) return
        val c = controller ?: return
        if (songs.isEmpty()) return
        restored = true
        if (c.mediaItemCount > 0) return // o serviço já estava tocando
        val saved = store.loadQueue() ?: return
        val list = saved.ids.mapNotNull { byId[it] }
        if (list.isEmpty()) return
        val savedId = saved.ids.getOrNull(saved.index)
        val index = list.indexOfFirst { it.id == savedId }.let { if (it < 0) 0 else it }
        val position = if (list[index].id == savedId) saved.positionMs else 0L
        c.setMediaItems(list.map(::toItem), index, position)
        c.prepare()
    }

    // ---------------------------------------------------------------- ações do player

    fun playFrom(list: List<Song>, index: Int, shuffled: Boolean = false) {
        val c = controller ?: return
        if (list.isEmpty()) return
        c.setMediaItems(list.map(::toItem), index.coerceIn(0, list.lastIndex), 0L)
        c.shuffleModeEnabled = shuffled
        c.prepare()
        c.play()
    }

    fun shuffleList(list: List<Song>) {
        if (list.isEmpty()) return
        playFrom(list, list.indices.random(), shuffled = true)
    }

    fun togglePlay() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        val c = controller ?: return
        // como nos players tradicionais: se passou de 3s, volta ao início da faixa
        if (c.currentPosition > 3000) c.seekTo(0) else c.seekToPreviousMediaItem()
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms)
        positionMs = ms
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun changeSpeed(value: Float) {
        controller?.setPlaybackSpeed(value)
        speed = value
    }

    // ---------------------------------------------------------------- fila

    fun playNext(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playFrom(listOf(song), 0)
        } else {
            c.addMediaItem(c.currentMediaItemIndex + 1, toItem(song))
        }
    }

    fun addToQueue(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) playFrom(listOf(song), 0) else c.addMediaItem(toItem(song))
    }

    fun jumpTo(index: Int) {
        val c = controller ?: return
        c.seekTo(index, 0L)
        c.play()
    }

    fun removeFromQueue(index: Int) {
        controller?.removeMediaItem(index)
    }

    // ---------------------------------------------------------------- favoritas, recentes, playlists

    fun isFavorite(id: Long): Boolean = id in favorites

    fun toggleFavorite(song: Song) {
        favorites = if (song.id in favorites) favorites - song.id else favorites + song.id
        store.saveFavorites(favorites)
    }

    private fun addRecent(song: Song) {
        recents = (listOf(song.id) + recents.filter { it != song.id }).take(50)
        store.saveRecents(recents)
    }

    private fun updatePlaylists(list: List<Playlist>) {
        playlists = list
        store.savePlaylists(list)
    }

    fun createPlaylist(name: String, firstSong: Song? = null) {
        val p = Playlist(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            songIds = if (firstSong != null) listOf(firstSong.id) else emptyList()
        )
        updatePlaylists(playlists + p)
    }

    fun renamePlaylist(id: String, name: String) {
        updatePlaylists(playlists.map { if (it.id == id) it.copy(name = name.trim()) else it })
    }

    fun deletePlaylist(id: String) {
        updatePlaylists(playlists.filter { it.id != id })
    }

    fun addToPlaylist(playlistId: String, song: Song) {
        updatePlaylists(
            playlists.map {
                if (it.id == playlistId && song.id !in it.songIds) it.copy(songIds = it.songIds + song.id) else it
            }
        )
    }

    fun removeFromPlaylist(playlistId: String, songId: Long) {
        updatePlaylists(
            playlists.map {
                if (it.id == playlistId) it.copy(songIds = it.songIds.filter { id -> id != songId }) else it
            }
        )
    }

    // ---------------------------------------------------------------- letras

    private fun loadLyricsFor(song: Song?) {
        lyricsJob?.cancel()
        lyrics = null
        if (song == null) return
        lyricsJob = viewModelScope.launch {
            val found = withContext(Dispatchers.IO) {
                LyricsStore.load(getApplication(), song.id)
                    ?: LrcFinder.find(getApplication(), song, lyricsIndex)
            }
            lyrics = found
        }
    }

    fun importLyrics(uri: Uri) {
        val song = current ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                } catch (t: Throwable) {
                    null
                }
            }
            if (!text.isNullOrBlank()) {
                LyricsStore.save(getApplication(), song.id, text)
                if (current?.id == song.id) lyrics = LyricsStore.load(getApplication(), song.id)
            }
        }
    }

    fun removeLyrics() {
        val song = current ?: return
        LyricsStore.remove(getApplication(), song.id)
        loadLyricsFor(song)
    }

    /** Guarda a pasta (com as músicas/.lrc) escolhida e passa a procurar letras automaticamente nela. */
    fun setLyricsFolder(uri: Uri) {
        try {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Throwable) {
        }
        store.lyricsTree = uri.toString()
        scanLyricsFolder(uri)
    }

    private fun scanLyricsFolder(tree: Uri) {
        lyricsFolderChosen = true
        viewModelScope.launch {
            lyricsIndex = withContext(Dispatchers.IO) { LrcFinder.scan(getApplication(), tree) }
            if (lyrics == null) loadLyricsFor(current)
        }
    }

    // ---------------------------------------------------------------- visualizador

    fun onMicPermission(granted: Boolean) {
        micGranted = granted
        updateSpectrum()
    }

    fun setVisualizerWanted(on: Boolean) {
        visualizerWanted = on
        updateSpectrum()
    }

    private fun updateSpectrum() {
        if (visualizerWanted && micGranted && sessionId != 0) spectrum.attach(sessionId)
        else spectrum.release()
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(libraryObserver)
        controller?.let {
            positionMs = it.currentPosition
            persistQueue()
        }
        equalizer.release()
        spectrum.release()
        controller?.release()
        controller = null
        super.onCleared()
    }
}

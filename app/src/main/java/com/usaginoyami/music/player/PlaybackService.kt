package com.usaginoyami.music.player

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.usaginoyami.music.R
import com.usaginoyami.music.ui.CoverLoader
import com.usaginoyami.music.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Serviço de reprodução: toca em segundo plano com notificação e controles na tela de bloqueio. */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val artworkTried = HashSet<String>()

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        PlayerHolder.audioSessionId.value = player.audioSessionId
        PlayerHolder.player = player
        SleepTimer.player = player
        PlaybackSettings.load(this)
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlayerHolder.audioSessionId.value = audioSessionId
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                attachArtwork(player)
            }

            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_MEDIA_METADATA_CHANGED,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_MEDIA_ITEM_TRANSITION,
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_PLAY_WHEN_READY_CHANGED,
                        Player.EVENT_TIMELINE_CHANGED
                    )
                ) {
                    WidgetUpdater.update(this@PlaybackService)
                }
            }
        })
        startFadeLoop(player)

        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                // Reconstrói os itens com a URI vinda do controller.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>
                ): ListenableFuture<MutableList<MediaItem>> {
                    val resolved = mediaItems.map { item ->
                        val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
                        if (uri != null) item.buildUpon().setUri(uri).build() else item
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
            })
            .build()
        WidgetUpdater.update(this)
    }

    /**
     * Fade entre faixas: abaixa o volume no fim de cada música e sobe no começo da próxima
     * (não é um crossfade com sobreposição). Desligado = volume sempre em 100%.
     */
    private fun startFadeLoop(player: ExoPlayer) {
        scope.launch {
            var applied = false
            while (true) {
                val seconds = PlaybackSettings.fadeSeconds.value
                if (seconds > 0) {
                    val duration = player.duration
                    if (player.isPlaying && duration != C.TIME_UNSET && duration > 0) {
                        val fadeMs = seconds * 1000f
                        val position = player.currentPosition.toFloat()
                        val level = minOf(position / fadeMs, (duration - position) / fadeMs, 1f)
                        player.volume = level.coerceIn(0f, 1f)
                        applied = true
                    }
                } else if (applied) {
                    player.volume = 1f
                    applied = false
                }
                delay(100)
            }
        }
    }

    /**
     * Coloca a capa (ou o coelho, se a música não tiver) nos metadados da faixa atual,
     * para aparecer na notificação e na tela de bloqueio.
     * Trocar só os metadados não interrompe a reprodução.
     */
    private fun attachArtwork(player: Player) {
        val item = player.currentMediaItem ?: return
        if (item.mediaMetadata.artworkData != null) return
        val key = item.mediaId
        if (!artworkTried.add(key)) return
        val uri = item.localConfiguration?.uri ?: return
        val id = key.toLongOrNull() ?: return

        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                val cover: Bitmap? = CoverLoader.loadPx(this@PlaybackService, id, uri, 512)
                    ?: BitmapFactory.decodeResource(resources, R.drawable.bunny_cover)
                cover?.let {
                    ByteArrayOutputStream().also { out ->
                        it.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    }.toByteArray()
                }
            } ?: return@launch

            val index = (0 until player.mediaItemCount)
                .firstOrNull { player.getMediaItemAt(it).mediaId == key } ?: return@launch
            val old = player.getMediaItemAt(index)
            val meta = old.mediaMetadata.buildUpon()
                .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                .build()
            player.replaceMediaItem(index, old.buildUpon().setMediaMetadata(meta).build())
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        SleepTimer.cancel()
        SleepTimer.player = null
        PlayerHolder.player = null
        WidgetUpdater.update(this)
        session?.run {
            player.release()
            release()
        }
        session = null
        PlayerHolder.audioSessionId.value = 0
        super.onDestroy()
    }
}

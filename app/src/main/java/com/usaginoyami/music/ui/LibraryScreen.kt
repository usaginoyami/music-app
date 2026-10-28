@file:OptIn(ExperimentalMaterial3Api::class)

package com.usaginoyami.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usaginoyami.music.data.Playlist
import com.usaginoyami.music.data.Song

private val TABS = listOf("Músicas", "Favoritas", "Recentes", "Playlists", "Álbuns", "Artistas", "Pastas")

@Composable
fun LibraryScreen(
    vm: PlayerViewModel,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onOpenPlayer: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var openGroupKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    BackHandler(enabled = (tab == 3 && openPlaylistId != null) || (tab >= 4 && openGroupKey != null)) {
        if (tab == 3) openPlaylistId = null else openGroupKey = null
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(UsagiColors.Bg)
            .statusBarsPadding()
    ) {
        Text(
            "Usagi Music",
            color = UsagiColors.TextMain,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp)
        )

        TextField(
            value = vm.query,
            onValueChange = { vm.query = it },
            placeholder = { Text("Buscar música, artista ou álbum") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton(onClick = { vm.query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Limpar busca")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = UsagiColors.Surface2,
                unfocusedContainerColor = UsagiColors.Surface2,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = UsagiColors.Accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        )

        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TABS.forEachIndexed { i, label ->
                FilterChip(
                    selected = tab == i,
                    onClick = {
                        tab = i
                        openPlaylistId = null
                        openGroupKey = null
                    },
                    label = { Text(label) },
                    colors = usagiChipColors()
                )
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                !hasPermission -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Preciso de acesso às músicas do seu aparelho para montar a biblioteca.",
                        color = UsagiColors.TextSub,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.size(16.dp))
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = UsagiColors.Accent)
                    ) { Text("Permitir acesso") }
                }

                vm.loading && vm.songs.isEmpty() -> CircularProgressIndicator(
                    color = UsagiColors.Accent,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> when (tab) {
                    0 -> SongsTab(
                        vm, vm.songs, "Nenhuma música encontrada no aparelho.", onAddToPlaylist,
                        sortable = true
                    )
                    1 -> SongsTab(
                        vm, vm.favoriteSongs,
                        "Nenhuma favorita ainda. Use o menu ⋮ de uma música para favoritar.",
                        onAddToPlaylist,
                        sortable = true
                    )
                    2 -> SongsTab(
                        vm, vm.recentSongs,
                        "Nada tocado ainda. As últimas músicas que você ouvir aparecem aqui.",
                        onAddToPlaylist
                    )
                    3 -> {
                        val playlist = vm.playlists.firstOrNull { it.id == openPlaylistId }
                        if (playlist == null) {
                            PlaylistsTab(
                                vm = vm,
                                onOpen = { openPlaylistId = it },
                                onCreate = { showCreate = true }
                            )
                        } else {
                            PlaylistDetail(
                                vm = vm,
                                playlist = playlist,
                                onBack = { openPlaylistId = null },
                                onRename = { showRename = true },
                                onDelete = { showDelete = true },
                                onAddToPlaylist = onAddToPlaylist
                            )
                        }
                    }
                    else -> {
                        val groups = when (tab) {
                            4 -> vm.albums
                            5 -> vm.artists
                            else -> vm.folders
                        }
                        val group = groups.firstOrNull { it.key == openGroupKey }
                        if (group == null) {
                            GroupsTab(
                                vm = vm,
                                groups = groups,
                                emptyMessage = "Nenhuma música encontrada no aparelho.",
                                onOpen = { openGroupKey = it }
                            )
                        } else {
                            GroupDetail(
                                vm = vm,
                                group = group,
                                onBack = { openGroupKey = null },
                                onAddToPlaylist = onAddToPlaylist
                            )
                        }
                    }
                }
            }
        }

        MiniPlayer(vm, onOpenPlayer)
    }

    if (showCreate) {
        NameDialog(
            title = "Nova playlist",
            initial = "",
            confirmLabel = "Criar",
            onConfirm = {
                vm.createPlaylist(it)
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }

    val selected = vm.playlists.firstOrNull { it.id == openPlaylistId }
    if (showRename && selected != null) {
        NameDialog(
            title = "Renomear playlist",
            initial = selected.name,
            confirmLabel = "Salvar",
            onConfirm = {
                vm.renamePlaylist(selected.id, it)
                showRename = false
            },
            onDismiss = { showRename = false }
        )
    }
    if (showDelete && selected != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = UsagiColors.Surface,
            title = { Text("Excluir playlist?", color = UsagiColors.TextMain) },
            text = {
                Text(
                    "\"${selected.name}\" será apagada. As músicas continuam no aparelho.",
                    color = UsagiColors.TextSub
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deletePlaylist(selected.id)
                    openPlaylistId = null
                    showDelete = false
                }) { Text("Excluir", color = UsagiColors.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) {
                    Text("Cancelar", color = UsagiColors.TextSub)
                }
            }
        )
    }
}

@Composable
private fun SongsTab(
    vm: PlayerViewModel,
    list: List<Song>,
    emptyMessage: String,
    onAddToPlaylist: (Song) -> Unit,
    playlistId: String? = null,
    sortable: Boolean = false,
    modifier: Modifier = Modifier.fillMaxSize()
) {
    val shown = remember(list, vm.query, vm.sortOrder, sortable) {
        vm.filtered(if (sortable) vm.sorted(list) else list)
    }

    Column(modifier) {
        if (shown.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { vm.playFrom(shown, 0) },
                    colors = ButtonDefaults.buttonColors(containerColor = UsagiColors.Accent),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tocar tudo")
                }
                OutlinedButton(onClick = { vm.shuffleList(shown) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Aleatório")
                }
                if (sortable) SortMenu(vm)
            }
        }

        if (shown.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (vm.query.isNotBlank() && list.isNotEmpty()) "Nada encontrado para essa busca." else emptyMessage,
                    color = UsagiColors.TextSub,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                itemsIndexed(shown, key = { _, s -> s.id }) { index, song ->
                    SongRow(
                        song = song,
                        isCurrent = vm.current?.id == song.id,
                        isFavorite = vm.isFavorite(song.id),
                        onClick = { vm.playFrom(shown, index) },
                        onPlayNext = { vm.playNext(song) },
                        onAddToQueue = { vm.addToQueue(song) },
                        onToggleFavorite = { vm.toggleFavorite(song) },
                        onAddToPlaylist = { onAddToPlaylist(song) },
                        onRemoveFromPlaylist = if (playlistId != null) {
                            { vm.removeFromPlaylist(playlistId, song.id) }
                        } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistsTab(vm: PlayerViewModel, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onCreate)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(48.dp)
                        .background(UsagiColors.Surface2, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = UsagiColors.Accent)
                }
                Spacer(Modifier.width(14.dp))
                Text("Nova playlist", color = UsagiColors.Accent, fontSize = 16.sp)
            }
        }
        items(vm.playlists, key = { it.id }) { p ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(p.id) }
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(48.dp)
                        .background(UsagiColors.Surface2, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = UsagiColors.TextSub)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        p.name,
                        color = UsagiColors.TextMain,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (p.songIds.size == 1) "1 música" else "${p.songIds.size} músicas",
                        color = UsagiColors.TextSub,
                        fontSize = 13.sp
                    )
                }
            }
        }
        if (vm.playlists.isEmpty()) {
            item {
                Text(
                    "Crie uma playlist ou use ⋮ > Adicionar à playlist em qualquer música.",
                    color = UsagiColors.TextSub,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                )
            }
        }
    }
}

@Composable
private fun PlaylistDetail(
    vm: PlayerViewModel,
    playlist: Playlist,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar", tint = UsagiColors.TextMain)
            }
            Text(
                playlist.name,
                color = UsagiColors.TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRename) {
                Icon(Icons.Rounded.Edit, contentDescription = "Renomear", tint = UsagiColors.TextSub)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Excluir", tint = UsagiColors.TextSub)
            }
        }
        SongsTab(
            vm = vm,
            list = vm.songsOf(playlist),
            emptyMessage = "Playlist vazia. Use ⋮ > Adicionar à playlist em qualquer música.",
            onAddToPlaylist = onAddToPlaylist,
            playlistId = playlist.id,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun SortMenu(vm: PlayerViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Rounded.SortByAlpha,
                contentDescription = "Ordenar",
                tint = UsagiColors.TextSub
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(if (vm.sortOrder == order) "✓ ${order.label}" else order.label) },
                    onClick = {
                        open = false
                        vm.changeSortOrder(order)
                    }
                )
            }
        }
    }
}

@Composable
private fun GroupsTab(
    vm: PlayerViewModel,
    groups: List<SongGroup>,
    emptyMessage: String,
    onOpen: (String) -> Unit
) {
    val q = vm.query.trim()
    val shown = if (q.isEmpty()) groups else groups.filter {
        it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
    }

    if (shown.isEmpty()) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (groups.isEmpty()) emptyMessage else "Nada encontrado para essa busca.",
                color = UsagiColors.TextSub,
                textAlign = TextAlign.Center
            )
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            items(shown, key = { it.key }) { g ->
                val count = if (g.songs.size == 1) "1 música" else "${g.songs.size} músicas"
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(g.key) }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverArt(g.songs.firstOrNull(), Modifier.size(48.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            g.title,
                            color = UsagiColors.TextMain,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (g.subtitle.isBlank()) count else "$count · ${g.subtitle}",
                            color = UsagiColors.TextSub,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupDetail(
    vm: PlayerViewModel,
    group: SongGroup,
    onBack: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar", tint = UsagiColors.TextMain)
            }
            Text(
                group.title,
                color = UsagiColors.TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        SongsTab(
            vm = vm,
            list = group.songs,
            emptyMessage = "Nenhuma música aqui.",
            onAddToPlaylist = onAddToPlaylist,
            sortable = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun SongRow(
    song: Song,
    isCurrent: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)?
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CoverArt(song, Modifier.size(48.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                color = if (isCurrent) UsagiColors.Accent else UsagiColors.TextMain,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                song.artist,
                color = UsagiColors.TextSub,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isFavorite) {
            Icon(
                Icons.Rounded.Favorite,
                contentDescription = "Favorita",
                tint = UsagiColors.Accent,
                modifier = Modifier
                    .size(14.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(formatTime(song.durationMs), color = UsagiColors.TextSub, fontSize = 12.sp)
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Mais opções", tint = UsagiColors.TextSub)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Tocar a seguir") },
                    onClick = { menu = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Adicionar à fila") },
                    onClick = { menu = false; onAddToQueue() }
                )
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Remover das favoritas" else "Favoritar") },
                    onClick = { menu = false; onToggleFavorite() }
                )
                DropdownMenuItem(
                    text = { Text("Adicionar à playlist…") },
                    onClick = { menu = false; onAddToPlaylist() }
                )
                if (onRemoveFromPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text("Remover desta playlist") },
                        onClick = { menu = false; onRemoveFromPlaylist() }
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onOpen: () -> Unit) {
    val song = vm.current ?: return
    val progress = if (vm.durationMs > 0) (vm.positionMs.toFloat() / vm.durationMs).coerceIn(0f, 1f) else 0f
    Column(
        Modifier
            .fillMaxWidth()
            .background(UsagiColors.Surface)
            .navigationBarsPadding()
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = UsagiColors.Accent,
            trackColor = UsagiColors.Surface2
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song, Modifier.size(44.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = UsagiColors.TextMain,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    song.artist,
                    color = UsagiColors.TextSub,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { vm.togglePlay() }) {
                Icon(
                    if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (vm.isPlaying) "Pausar" else "Tocar",
                    tint = UsagiColors.TextMain
                )
            }
            IconButton(onClick = { vm.next() }) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Próxima", tint = UsagiColors.TextMain)
            }
        }
    }
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}

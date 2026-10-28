package com.usaginoyami.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import kotlin.math.max

@Composable
fun NowPlayingScreen(
    vm: PlayerViewModel,
    hasMic: Boolean,
    onRequestMic: () -> Unit,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onPickLyrics: () -> Unit,
    onPickLyricsFolder: () -> Unit,
    onOpenOptions: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    DisposableEffect(Unit) {
        vm.setVisualizerWanted(true)
        onDispose { vm.setVisualizerWanted(false) }
    }

    val song = vm.current
    var showLyrics by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(UsagiColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        // topo
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Fechar", tint = UsagiColors.TextMain)
            }
            Text(
                "Tocando agora",
                color = UsagiColors.TextSub,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenQueue) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = "Fila", tint = UsagiColors.TextMain)
            }
        }

        // capa + visualizador  OU  letra
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if (showLyrics) {
                LyricsPanel(vm, onPickLyrics, onPickLyricsFolder)
            } else {
                val side = minOf(maxWidth, maxHeight - 84.dp).coerceAtLeast(120.dp)
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CoverArt(song, Modifier.size(side), big = true)
                    Spacer(Modifier.height(16.dp))
                    SpectrumView(vm, hasMic, onRequestMic, Modifier.fillMaxWidth().height(56.dp))
                }
            }
        }

        // título
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    song?.title ?: "—",
                    color = UsagiColors.TextMain,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    song?.artist ?: "",
                    color = UsagiColors.TextSub,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (song != null) {
                val fav = vm.isFavorite(song.id)
                IconButton(onClick = { vm.toggleFavorite(song) }) {
                    Icon(
                        if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (fav) "Remover das favoritas" else "Favoritar",
                        tint = if (fav) UsagiColors.Accent else UsagiColors.TextSub
                    )
                }
                IconButton(onClick = onAddToPlaylist) {
                    Icon(
                        Icons.Rounded.PlaylistAdd,
                        contentDescription = "Adicionar à playlist",
                        tint = UsagiColors.TextSub
                    )
                }
            }
        }

        // barra de progresso
        var drag by remember { mutableStateOf<Float?>(null) }
        val dur = max(vm.durationMs, 1L)
        val shown = drag?.let { (it * dur).toLong() } ?: vm.positionMs
        Slider(
            value = drag ?: (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f),
            onValueChange = { drag = it },
            onValueChangeFinished = {
                drag?.let { vm.seekTo((it * dur).toLong()) }
                drag = null
            },
            colors = SliderDefaults.colors(
                thumbColor = UsagiColors.TextMain,
                activeTrackColor = UsagiColors.Accent,
                inactiveTrackColor = UsagiColors.Surface2
            )
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime(shown), color = UsagiColors.TextSub, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Text(formatTime(vm.durationMs), color = UsagiColors.TextSub, fontSize = 12.sp)
        }

        // controles
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.toggleShuffle() }) {
                Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Aleatório",
                    tint = if (vm.shuffle) UsagiColors.Accent else UsagiColors.TextSub
                )
            }
            IconButton(onClick = { vm.previous() }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Anterior",
                    tint = UsagiColors.TextMain,
                    modifier = Modifier.size(36.dp)
                )
            }
            Box(
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(UsagiColors.Accent)
                    .clickable { vm.togglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (vm.isPlaying) "Pausar" else "Tocar",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
            IconButton(onClick = { vm.next() }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Próxima",
                    tint = UsagiColors.TextMain,
                    modifier = Modifier.size(36.dp)
                )
            }
            IconButton(onClick = { vm.cycleRepeat() }) {
                Icon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repetir",
                    tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) UsagiColors.TextSub else UsagiColors.Accent
                )
            }
        }

        // ações extras
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TextButton(onClick = onOpenEqualizer) {
                Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = UsagiColors.TextSub)
                Spacer(Modifier.size(6.dp))
                Text("EQ", color = UsagiColors.TextSub)
            }
            TextButton(onClick = onOpenOptions) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = UsagiColors.TextSub)
                Spacer(Modifier.size(6.dp))
                Text("Timer", color = UsagiColors.TextSub)
            }
            TextButton(onClick = { showLyrics = !showLyrics }) {
                Icon(
                    Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = if (showLyrics) UsagiColors.Accent else UsagiColors.TextSub
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    if (showLyrics) "Ver capa" else "Letra",
                    color = if (showLyrics) UsagiColors.Accent else UsagiColors.TextSub
                )
            }
        }
    }
}

@Composable
private fun SpectrumView(
    vm: PlayerViewModel,
    hasMic: Boolean,
    onRequestMic: () -> Unit,
    modifier: Modifier
) {
    if (!hasMic) {
        Box(modifier.clickable(onClick = onRequestMic), contentAlignment = Alignment.Center) {
            Text(
                "Toque para ativar o visualizador (o app não grava áudio)",
                color = UsagiColors.TextSub,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    } else {
        val bars by vm.spectrum.bars.collectAsState()
        Canvas(modifier) {
            val n = bars.size
            val gap = 4.dp.toPx()
            val w = (size.width - gap * (n - 1)) / n
            for (i in 0 until n) {
                val h = max(4.dp.toPx(), bars[i] * size.height)
                drawRoundRect(
                    color = UsagiColors.Accent.copy(alpha = 0.55f + 0.45f * bars[i]),
                    topLeft = Offset(i * (w + gap), size.height - h),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w / 2, w / 2)
                )
            }
        }
    }
}

@Composable
private fun LyricsPanel(vm: PlayerViewModel, onPickLyrics: () -> Unit, onPickLyricsFolder: () -> Unit) {
    val ly = vm.lyrics
    if (ly == null) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Sem letra para esta música", color = UsagiColors.TextSub)
            TextButton(onClick = onPickLyrics) {
                Text("Importar letra (.lrc ou .txt)", color = UsagiColors.Accent)
            }
            TextButton(onClick = onPickLyricsFolder) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = UsagiColors.TextSub)
                Spacer(Modifier.size(6.dp))
                Text(
                    if (vm.lyricsFolderChosen) "Trocar pasta das letras (.lrc)" else "Escolher pasta com letras (.lrc)",
                    color = UsagiColors.TextSub
                )
            }
        }
        return
    }

    val active = if (ly.synced) ly.lines.indexOfLast { it.timeMs <= vm.positionMs + 200 } else -1
    val listState = rememberLazyListState()
    LaunchedEffect(active) {
        if (active >= 0) listState.animateScrollToItem((active - 2).coerceAtLeast(0))
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        itemsIndexed(ly.lines) { i, line ->
            val isActive = i == active || !ly.synced
            Text(
                line.text.ifBlank { "♪" },
                color = if (isActive) UsagiColors.TextMain else UsagiColors.TextSub.copy(alpha = 0.7f),
                fontSize = if (i == active) 22.sp else 18.sp,
                fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = ly.synced) { vm.seekTo(line.timeMs) }
                    .padding(vertical = 8.dp)
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onPickLyrics) { Text("Trocar letra", color = UsagiColors.TextSub) }
                TextButton(onClick = { vm.removeLyrics() }) { Text("Remover", color = UsagiColors.TextSub) }
            }
        }
    }
}

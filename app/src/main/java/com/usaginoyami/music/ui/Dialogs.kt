@file:OptIn(ExperimentalMaterial3Api::class)

package com.usaginoyami.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.usaginoyami.music.data.Song
import com.usaginoyami.music.player.PlaybackSettings
import com.usaginoyami.music.player.SleepTimer
import kotlin.math.abs

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = UsagiColors.Surface,
        title = { Text(title, color = UsagiColors.TextMain) },
        text = {
            TextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                placeholder = { Text("Nome da playlist") },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = UsagiColors.Surface2,
                    unfocusedContainerColor = UsagiColors.Surface2,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = UsagiColors.Accent
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onConfirm(name.trim()) }) {
                Text(confirmLabel, color = UsagiColors.Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = UsagiColors.TextSub) }
        }
    )
}

@Composable
fun AddToPlaylistDialog(vm: PlayerViewModel, song: Song, onDismiss: () -> Unit) {
    var creating by remember { mutableStateOf(false) }

    if (creating) {
        NameDialog(
            title = "Nova playlist",
            initial = "",
            confirmLabel = "Criar",
            onConfirm = { name ->
                vm.createPlaylist(name, song)
                onDismiss()
            },
            onDismiss = { creating = false }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = UsagiColors.Surface,
            title = { Text("Adicionar à playlist", color = UsagiColors.TextMain) },
            text = {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { creating = true }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = UsagiColors.Accent)
                            Spacer(Modifier.width(12.dp))
                            Text("Nova playlist", color = UsagiColors.Accent)
                        }
                    }
                    items(vm.playlists, key = { it.id }) { p ->
                        val has = song.id in p.songIds
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.addToPlaylist(p.id, song)
                                    onDismiss()
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                p.name,
                                color = UsagiColors.TextMain,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (has) {
                                Icon(Icons.Rounded.Check, contentDescription = "Já está", tint = UsagiColors.TextSub)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = onDismiss) { Text("Fechar", color = UsagiColors.TextSub) }
            }
        )
    }
}

@Composable
fun OptionsSheet(vm: PlayerViewModel, onDismiss: () -> Unit) {
    val remaining by SleepTimer.remainingMs.collectAsState()
    val atEnd by SleepTimer.atEndOfTrack.collectAsState()
    val fade by PlaybackSettings.fadeSeconds.collectAsState()
    val speeds = listOf(0.75f to "0,75x", 1f to "Normal", 1.25f to "1,25x", 1.5f to "1,5x", 2f to "2x")

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = UsagiColors.Surface) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                "Velocidade",
                color = UsagiColors.TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                items(speeds) { (value, label) ->
                    FilterChip(
                        selected = abs(vm.speed - value) < 0.01f,
                        onClick = { vm.changeSpeed(value) },
                        label = { Text(label) },
                        colors = usagiChipColors()
                    )
                }
            }

            Text(
                "Fade entre faixas",
                color = UsagiColors.TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                "Abaixa o volume no fim de cada música e sobe no começo da próxima.",
                color = UsagiColors.TextSub,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 12.dp)
            ) {
                items(listOf(0 to "Desligado", 2 to "2 s", 4 to "4 s", 6 to "6 s")) { (seconds, label) ->
                    FilterChip(
                        selected = fade == seconds,
                        onClick = { vm.changeFade(seconds) },
                        label = { Text(label) },
                        colors = usagiChipColors()
                    )
                }
            }

            Text(
                "Timer de sono",
                color = UsagiColors.TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp)
            )
            val left = remaining
            Text(
                when {
                    left != null -> "A música pausa em ${formatTime(left)}"
                    atEnd -> "A música pausa no fim da faixa atual"
                    else -> "Desligado"
                },
                color = UsagiColors.TextSub,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                items(listOf(15, 30, 45, 60)) { minutes ->
                    FilterChip(
                        selected = false,
                        onClick = { SleepTimer.startMinutes(minutes) },
                        label = { Text("$minutes min") },
                        colors = usagiChipColors()
                    )
                }
                item {
                    FilterChip(
                        selected = atEnd,
                        onClick = { SleepTimer.startEndOfTrack() },
                        label = { Text("Fim da faixa") },
                        colors = usagiChipColors()
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { SleepTimer.cancel() },
                        label = { Text("Desligar") },
                        colors = usagiChipColors()
                    )
                }
            }
        }
    }
}

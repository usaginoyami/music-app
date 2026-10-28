package com.usaginoyami.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(vm: PlayerViewModel, onDismiss: () -> Unit) {
    val st by vm.equalizer.state.collectAsState()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = UsagiColors.Surface) {
        Column(
            Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Equalizador",
                    color = UsagiColors.TextMain,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = st.enabled,
                    onCheckedChange = { vm.equalizer.setEnabled(it) },
                    enabled = st.available,
                    colors = SwitchDefaults.colors(checkedTrackColor = UsagiColors.Accent)
                )
            }

            if (!st.available) {
                Text(
                    "Toque uma música primeiro para liberar o equalizador.",
                    color = UsagiColors.TextSub,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                if (st.presets.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        itemsIndexed(st.presets) { i, name ->
                            FilterChip(
                                selected = st.preset == i,
                                onClick = { vm.equalizer.usePreset(i) },
                                label = { Text(name) }
                            )
                        }
                    }
                }

                st.levels.forEachIndexed { i, level ->
                    val hz = st.bandFreqsHz.getOrElse(i) { 0 }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (hz >= 1000) "%.1f kHz".format(hz / 1000f) else "$hz Hz",
                            color = UsagiColors.TextSub,
                            fontSize = 12.sp,
                            modifier = Modifier.width(60.dp)
                        )
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { vm.equalizer.setBand(i, it.toInt()) },
                            valueRange = st.minLevel.toFloat()..st.maxLevel.toFloat(),
                            enabled = st.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = UsagiColors.TextMain,
                                activeTrackColor = UsagiColors.Accent,
                                inactiveTrackColor = UsagiColors.Surface2
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "%+.1f dB".format(level / 100f),
                            color = UsagiColors.TextSub,
                            fontSize = 12.sp,
                            modifier = Modifier.width(62.dp)
                        )
                    }
                }

                TextButton(onClick = { vm.equalizer.reset() }) {
                    Text("Zerar bandas", color = UsagiColors.Accent)
                }

                if (st.bassSupported) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Bass Boost",
                            color = UsagiColors.TextSub,
                            fontSize = 12.sp,
                            modifier = Modifier.width(80.dp)
                        )
                        Slider(
                            value = st.bassStrength.toFloat(),
                            onValueChange = { vm.equalizer.setBass(it.toInt()) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(
                                thumbColor = UsagiColors.TextMain,
                                activeTrackColor = UsagiColors.Accent,
                                inactiveTrackColor = UsagiColors.Surface2
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${st.bassStrength / 10}%",
                            color = UsagiColors.TextSub,
                            fontSize = 12.sp,
                            modifier = Modifier.width(48.dp)
                        )
                    }
                }

                if (st.gainSupported) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Volume extra",
                            color = UsagiColors.TextSub,
                            fontSize = 12.sp,
                            modifier = Modifier.width(80.dp)
                        )
                        Slider(
                            value = st.gainMb.toFloat(),
                            onValueChange = { vm.equalizer.setGain(it.toInt()) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(
                                thumbColor = UsagiColors.TextMain,
                                activeTrackColor = UsagiColors.Accent,
                                inactiveTrackColor = UsagiColors.Surface2
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "+%.1f dB".format(st.gainMb / 100f),
                            color = UsagiColors.TextSub,
                            fontSize = 12.sp,
                            modifier = Modifier.width(58.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(vm: PlayerViewModel, onDismiss: () -> Unit) {
    val queue = vm.queue
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (vm.queueIndex - 1).coerceAtLeast(0)
    )

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = UsagiColors.Surface) {
        Column(
            Modifier
                .fillMaxHeight(0.75f)
                .navigationBarsPadding()
        ) {
            Text(
                "Fila (${queue.size})",
                color = UsagiColors.TextMain,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            if (queue.isEmpty()) {
                Text(
                    "A fila está vazia.",
                    color = UsagiColors.TextSub,
                    modifier = Modifier.padding(20.dp)
                )
            } else {
                LazyColumn(state = listState) {
                    itemsIndexed(queue) { i, song ->
                        val isCurrent = i == vm.queueIndex
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { vm.jumpTo(i) }
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArt(song, Modifier.size(40.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song.title,
                                    color = if (isCurrent) UsagiColors.Accent else UsagiColors.TextMain,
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
                            IconButton(onClick = { vm.removeFromQueue(i) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remover da fila",
                                    tint = UsagiColors.TextSub
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

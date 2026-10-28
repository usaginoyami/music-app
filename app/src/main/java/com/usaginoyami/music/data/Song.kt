package com.usaginoyami.music.data

import android.net.Uri

data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    /** Nome do arquivo com extensão (ex.: "musica.mp3"). */
    val fileName: String = "",
    /** Caminho no armazenamento (pode vir vazio ou não ser legível em Androids novos). */
    val path: String = "",
    /** Quando foi adicionada ao aparelho (segundos desde 1970). */
    val addedAt: Long = 0L
)

@file:OptIn(ExperimentalMaterial3Api::class)

package com.usaginoyami.music.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object UsagiColors {
    val Bg = Color(0xFF0B0B0D)
    val Surface = Color(0xFF141417)
    val Surface2 = Color(0xFF1E1E23)
    val TextMain = Color(0xFFF2F2F3)
    val TextSub = Color(0xFF8E8E96)
    val Accent = Color(0xFFFF4D4D)
}

@Composable
fun usagiChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = UsagiColors.Accent,
    selectedLabelColor = Color.White
)

@Composable
fun UsagiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = UsagiColors.Accent,
            onPrimary = Color.White,
            background = UsagiColors.Bg,
            onBackground = UsagiColors.TextMain,
            surface = UsagiColors.Surface,
            onSurface = UsagiColors.TextMain,
            surfaceVariant = UsagiColors.Surface2,
            onSurfaceVariant = UsagiColors.TextSub,
            secondaryContainer = UsagiColors.Surface2,
            onSecondaryContainer = UsagiColors.TextMain
        ),
        content = content
    )
}

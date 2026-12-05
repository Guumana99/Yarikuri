package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF2E6B4F),
    primaryContainer = Color(0xFFBFE5CF),
    onPrimaryContainer = Color(0xFF0B3524),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF95D5B2),
    onPrimary = Color(0xFF06371F),
    primaryContainer = Color(0xFF22543D),
    onPrimaryContainer = Color(0xFFCDEEDB),
)

@Composable
fun YarikuriTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}

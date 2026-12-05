package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.studioguu.nenkanyarikuri.domain.Tone

/** A cell's ground and the ink on it. */
data class ToneColors(val ground: Color, val ink: Color)

/** Red where a difference is unwelcome, green where it is welcome; null within the threshold. */
@Composable
fun toneColors(tone: Tone): ToneColors? {
    val dark = isSystemInDarkTheme()
    return when (tone) {
        Tone.NEUTRAL -> null
        Tone.BAD ->
            if (dark) ToneColors(Color(0xFF5C211D), Color(0xFFFFDAD6))
            else ToneColors(Color(0xFFFBDAD7), Color(0xFF8C1D18))
        Tone.GOOD ->
            if (dark) ToneColors(Color(0xFF1B4D2A), Color(0xFFC8F0CF))
            else ToneColors(Color(0xFFCBEBD0), Color(0xFF0B5222))
    }
}

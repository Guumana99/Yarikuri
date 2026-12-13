package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.studioguu.nenkanyarikuri.domain.Tone

/** A cell's ground and the ink on it. */
data class ToneColors(val ground: Color, val ink: Color)

/** How strongly the ink colour tints the cell it is on. */
private const val TINT = 0.08f

/** The good / bad colours of the guide: bad where a difference is unwelcome, good where it is welcome; null within the threshold. */
fun toneColors(tone: Tone, colors: AppColors): ToneColors? = when (tone) {
    Tone.NEUTRAL -> null
    Tone.BAD -> ToneColors(colors.bad.copy(alpha = TINT), colors.bad)
    Tone.GOOD -> ToneColors(colors.good.copy(alpha = TINT), colors.good)
}

@Composable
fun toneColors(tone: Tone): ToneColors? = toneColors(tone, AppTheme.colors)

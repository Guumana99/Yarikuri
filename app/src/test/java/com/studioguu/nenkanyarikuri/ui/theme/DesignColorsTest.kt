package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.studioguu.nenkanyarikuri.domain.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The roles of colour of docs/デザイン.md: the compare colours, the accents, and the contrast. */
class DesignColorsTest {
    private val dark = appColors(dark = true)
    private val light = appColors(dark = false)

    private fun ratio(a: Color, b: Color): Double {
        val high = maxOf(a.luminance(), b.luminance()).toDouble()
        val low = minOf(a.luminance(), b.luminance()).toDouble()
        return (high + 0.05) / (low + 0.05)
    }

    @Test
    fun theCompareColoursAreTheGoodAndBadOfTheGuide() {
        assertEquals(Color(0xFF8FC3A4), dark.good)
        assertEquals(Color(0xFFE08A78), dark.bad)
        // Light: the guide's #2F7A55 / #B4513F, a shade deeper so that they read on the tint of a compare cell.
        assertEquals(Color(0xFF2C724F), light.good)
        assertEquals(Color(0xFFA54A3A), light.bad)
        for (colors in listOf(dark, light)) {
            val good = toneColors(Tone.GOOD, colors)!!
            val bad = toneColors(Tone.BAD, colors)!!
            assertEquals(colors.good, good.ink)
            assertEquals(colors.bad, bad.ink)
            // The ground is the same colour, faintly.
            assertEquals(colors.good, good.ground.copy(alpha = 1f))
            assertEquals(colors.bad, bad.ground.copy(alpha = 1f))
        }
        assertNull(toneColors(Tone.NEUTRAL, dark))
    }

    @Test
    fun theAccentIsGoldAndTheDebugSwitchHasAnIndigo() {
        assertEquals(Color(0xFFCDB37E), dark.accent)
        assertEquals(Color(0xFF17140D), dark.onAccent)
        val indigoDark = appColors(true, Accent.INDIGO)
        val indigoLight = appColors(false, Accent.INDIGO)
        assertEquals(Color(0xFF8F9CF2), indigoDark.accent)
        assertEquals(Color(0xFF10132B), indigoDark.onAccent)
        assertEquals(Color(0xFF4F5BD5), indigoLight.accent)
        assertEquals(Color(0xFFFFFFFF), indigoLight.onAccent)
    }

    @Test
    fun theGroundsAreTheOnesOfTheGuide() {
        assertEquals(Color(0xFF0F1013), dark.ground)
        assertEquals(Color(0xFF17191E), dark.surface)
        assertEquals(Color(0xFFFAF8F3), light.ground)
        assertEquals(Color(0xFFFFFFFF), light.surface)
        // The Material scheme takes them: dialogs, menus, snackbars follow.
        val scheme = materialColors(dark)
        assertEquals(dark.accent, scheme.primary)
        assertEquals(dark.ground, scheme.background)
        assertEquals(dark.surface, scheme.surfaceContainerHigh)
        assertEquals(dark.line, scheme.outlineVariant)
    }

    @Test
    fun textKeepsItsContrastOnEveryGround() {
        for (colors in listOf(dark, light)) {
            val grounds = listOf(colors.ground, colors.surface, colors.currentColumn)
            for (ground in grounds) {
                for (text in listOf(colors.text, colors.textSub, colors.accent, colors.good, colors.bad)) {
                    assertTrue("$text on $ground", ratio(text, ground) >= 4.5)
                }
                // Decoration: column heads, tabs not chosen, the dash of an empty cell.
                assertTrue(ratio(colors.textFaint, ground) >= 3.0)
                assertTrue(ratio(colors.textNone, ground) >= 3.0)
            }
            assertTrue(ratio(colors.onAccent, colors.accent) >= 4.5)
            // The compare colours on their own faint tint.
            for (ink in listOf(colors.good, colors.bad)) {
                for (ground in grounds) {
                    val tinted = toneColors(if (ink == colors.good) Tone.GOOD else Tone.BAD, colors)!!.ground.compositeOver(ground)
                    assertTrue(ratio(ink, tinted) >= 4.5)
                }
            }
        }
        for (accent in listOf(appColors(true, Accent.INDIGO), appColors(false, Accent.INDIGO))) {
            assertTrue(ratio(accent.accent, accent.ground) >= 4.5)
            assertTrue(ratio(accent.onAccent, accent.accent) >= 4.5)
        }
    }
}

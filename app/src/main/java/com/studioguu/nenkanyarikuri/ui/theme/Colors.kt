package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The one accent colour. Gold is the app's; indigo is only for comparing store listings (debug builds). */
enum class Accent { GOLD, INDIGO }

/**
 * Every colour the screens use, by role (docs/デザイン.md). Screens never write a colour value:
 * they take one of these, through [AppTheme.colors] or the Material colour scheme made from them.
 */
@Immutable
class AppColors(
    /** The ground of every screen. */
    val ground: Color,
    /** Inputs, switches, the faces of lists. */
    val surface: Color,
    /** Thin lines between sections, the line over the ad. */
    val line: Color,
    /** The finer line between rows of a table. */
    val hairline: Color,
    val inputBorder: Color,
    val text: Color,
    val textSub: Color,
    /** Column headings, tabs not chosen. Decoration: 3:1 is enough. */
    val textFaint: Color,
    /** The "—" of an empty cell. Decoration: 3:1 is enough. */
    val textNone: Color,
    val accent: Color,
    val onAccent: Color,
    val good: Color,
    val bad: Color,
    /** The ground of this month's cells in the yearly table. */
    val currentColumn: Color,
    val dark: Boolean,
)

/**
 * The colours of docs/デザイン.md. Some of them differ from the first proposal, to reach the
 * contrast the guide asks for (4.5:1 for text, 3:1 for decoration): light accent #9A7B3F → #846A36,
 * light "—" #B9B4AA → #918A7A, dark "—" #5E5C57 → #686560, light bad #B4513F → #A54A3A and light
 * good #2F7A55 → #2C724F, so that they read on the faint tint of the compare cells (4.5:1).
 */
fun appColors(dark: Boolean, accent: Accent = Accent.GOLD): AppColors {
    val gold = accent == Accent.GOLD
    return if (dark) {
        AppColors(
            ground = Color(0xFF0F1013),
            surface = Color(0xFF17191E),
            line = Color(0xFF2A2D33),
            hairline = Color(0xFF1E2025),
            inputBorder = Color(0xFF3A3D44),
            text = Color(0xFFEDEAE3),
            textSub = Color(0xFFA3A098),
            textFaint = Color(0xFF8A877F),
            textNone = Color(0xFF686560),
            accent = if (gold) Color(0xFFCDB37E) else Color(0xFF8F9CF2),
            onAccent = if (gold) Color(0xFF17140D) else Color(0xFF10132B),
            good = Color(0xFF8FC3A4),
            bad = Color(0xFFE08A78),
            currentColumn = Color(0xFF15171B),
            dark = true,
        )
    } else {
        AppColors(
            ground = Color(0xFFFAF8F3),
            surface = Color(0xFFFFFFFF),
            line = Color(0xFFE4E0D7),
            hairline = Color(0xFFEEEAE2),
            inputBorder = Color(0xFFD6D1C6),
            text = Color(0xFF1A1B1E),
            textSub = Color(0xFF6B6860),
            textFaint = Color(0xFF8A867D),
            textNone = Color(0xFF918A7A),
            accent = if (gold) Color(0xFF846A36) else Color(0xFF4F5BD5),
            onAccent = Color(0xFFFFFFFF),
            good = Color(0xFF2C724F),
            bad = Color(0xFFA54A3A),
            currentColumn = Color(0xFFF3F0E8),
            dark = false,
        )
    }
}

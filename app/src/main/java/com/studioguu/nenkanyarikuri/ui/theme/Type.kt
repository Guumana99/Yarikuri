package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.studioguu.nenkanyarikuri.R

/** Noto Serif JP Medium, cut down to the screen headings; other characters fall back to the device's font. */
val SerifFamily = FontFamily(Font(R.font.noto_serif_jp_medium_subset, FontWeight.Medium))

/** Inter, with tabular figures (see [AppText]). */
val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private const val TABULAR = "tnum"

/** Screen heading: serif 26sp. */
private val Heading = TextStyle(
    fontFamily = SerifFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 26.sp,
    lineHeight = 36.sp,
    letterSpacing = 0.04.em,
)

/** Section heading: the device's gothic, Medium 16sp. */
private val Section = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 16.sp,
    lineHeight = 24.sp,
    letterSpacing = 0.04.em,
)

/** Body: 15sp, line height 1.75. */
private val Body = TextStyle(fontSize = 15.sp, lineHeight = 26.25.sp)

/** Note: 13sp, line height 1.6, in the secondary text colour. */
private fun note(color: Color) = TextStyle(fontSize = 13.sp, lineHeight = 20.8.sp, color = color)

/** Column headings of a table: 11sp, the faintest text. */
private fun columnHead(color: Color) = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, color = color)

/**
 * The four steps of text and one role per Material slot, so that no screen writes a size of its own
 * (docs/デザイン.md). Display / headline / titleLarge are the screen heading; titleMedium / titleSmall
 * the section heading; bodyLarge / bodyMedium the body; bodySmall the note; label* the buttons,
 * labels and column headings.
 */
fun appTypography(colors: AppColors) = Typography(
    displayLarge = Heading, displayMedium = Heading, displaySmall = Heading,
    headlineLarge = Heading, headlineMedium = Heading, headlineSmall = Heading,
    titleLarge = Heading,
    titleMedium = Section, titleSmall = Section,
    bodyLarge = Body, bodyMedium = Body,
    bodySmall = note(colors.textSub),
    labelLarge = Body.copy(fontWeight = FontWeight.Medium),
    labelMedium = note(colors.textSub),
    labelSmall = columnHead(colors.textFaint),
)

/**
 * The text styles that are not a Material slot: figures (Inter, tabular), and the small headings
 * in the accent colour. Read with [AppTheme.text].
 */
@Immutable
class AppText(colors: AppColors) {
    private fun figure(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
        fontFamily = InterFamily,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = (size * 1.5f).sp,
        fontFeatureSettings = TABULAR,
    )

    /** Amounts, years and dates in the body: 15sp. */
    val amount = figure(15)

    /** Amounts in the yearly table: 14sp. */
    val amountTable = figure(14)

    /** Subtotals, and the amounts in a table when a figure is long: 13sp. */
    val amountSmall = figure(13)

    /** A long figure (ten digits and a sign) in a table cell: 11sp, so that it still fits. */
    val amountLong = figure(11)

    /** The share under a difference in the comparison: 11sp. */
    val underNote = figure(11).copy(color = colors.textSub)

    /** The period under a month heading, the numbers of the steps: 12sp. */
    val figureNote = figure(12).copy(color = colors.textSub)

    /** Number of a step ("01"): Inter 12sp in the accent colour. */
    val stepNumber = figure(12, FontWeight.Medium).copy(color = colors.accent, letterSpacing = 0.08.em)

    /** Small heading: 13sp, in the accent colour, spaced out. */
    val smallHeading = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.08.em,
        color = colors.accent,
    )

    /** The smallest heading (the categories of the yearly table): 11sp, spaced out. */
    val categoryHeading = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.16.em,
        color = colors.accent,
    )

    /** The line over the title: "年間やりくり帳" at 11sp, spaced out. */
    val brand = categoryHeading.copy(letterSpacing = 0.24.em)

    /** Item names in the yearly table: 14sp. */
    val tableName = TextStyle(fontSize = 14.sp, lineHeight = 18.sp)

    /** The main button's text: bold, spaced out. */
    val primaryButton = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.07.em,
    )
}

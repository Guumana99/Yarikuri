package com.studioguu.nenkanyarikuri.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme

private val LocalAppColors = staticCompositionLocalOf { appColors(dark = true) }
private val LocalAppText = staticCompositionLocalOf { AppText(appColors(dark = true)) }

/** The roles of colour and the text styles beyond Material's slots. */
object AppTheme {
    val colors: AppColors
        @Composable @ReadOnlyComposable get() = LocalAppColors.current
    val text: AppText
        @Composable @ReadOnlyComposable get() = LocalAppText.current
}

/** Corner radii: inputs and the add button 10, switches and list faces 12, the main button 14. */
object AppShapes {
    val input = RoundedCornerShape(10.dp)
    val face = RoundedCornerShape(12.dp)
    val primary = RoundedCornerShape(14.dp)
}

/** The Material colour scheme made from the roles, so that dialogs, menus, snackbars ... follow them. */
fun materialColors(c: AppColors): ColorScheme {
    val base = if (c.dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.surface,
        onPrimaryContainer = c.text,
        secondary = c.accent,
        onSecondary = c.onAccent,
        secondaryContainer = c.surface,
        onSecondaryContainer = c.text,
        tertiary = c.good,
        onTertiary = c.ground,
        tertiaryContainer = c.surface,
        onTertiaryContainer = c.text,
        background = c.ground,
        onBackground = c.text,
        surface = c.surface,
        onSurface = c.text,
        surfaceVariant = c.surface,
        onSurfaceVariant = c.textSub,
        surfaceTint = Color.Transparent,
        inverseSurface = c.surface,
        inverseOnSurface = c.text,
        inversePrimary = c.accent,
        error = c.bad,
        onError = c.ground,
        errorContainer = c.surface,
        onErrorContainer = c.bad,
        // Input borders; the thin lines of the layout are outlineVariant (HorizontalDivider's colour).
        outline = c.inputBorder,
        outlineVariant = c.line,
        scrim = Color.Black,
        surfaceBright = c.surface,
        surfaceDim = c.ground,
        surfaceContainerLowest = c.ground,
        surfaceContainerLow = c.surface,
        surfaceContainer = c.surface,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.surface,
    )
}

@Composable
fun YarikuriTheme(
    dark: Boolean = isSystemInDarkTheme(),
    accent: Accent = AccentSwitch.current,
    content: @Composable () -> Unit,
) {
    val colors = remember(dark, accent) { appColors(dark, accent) }
    val text = remember(colors) { AppText(colors) }
    CompositionLocalProvider(LocalAppColors provides colors, LocalAppText provides text) {
        MaterialTheme(
            colorScheme = materialColors(colors),
            typography = remember(colors) { appTypography(colors) },
            shapes = Shapes(
                extraSmall = AppShapes.input,
                small = AppShapes.input,
                medium = AppShapes.face,
                large = AppShapes.face,
                extraLarge = AppShapes.primary,
            ),
            content = content,
        )
    }
}

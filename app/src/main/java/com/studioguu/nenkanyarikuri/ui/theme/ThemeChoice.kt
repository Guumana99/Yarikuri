package com.studioguu.nenkanyarikuri.ui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.studioguu.nenkanyarikuri.R

/** The look of the screens. Dark is the design's own, the one of the icon and the guide's pictures. */
enum class ThemeChoice(@param:StringRes val label: Int) {
    DARK(R.string.theme_dark),
    LIGHT(R.string.theme_light),
    SYSTEM(R.string.theme_system),
}

/**
 * The theme the user chose; dark until they choose. It is kept outside the database, because the
 * first screen needs it before the database is open, and it says nothing about the money.
 */
object ThemeSwitch {
    private const val FILE = "appearance"
    private const val KEY = "theme"

    var current by mutableStateOf(ThemeChoice.DARK)
        private set

    fun load(context: Context) {
        val saved = prefs(context).getString(KEY, null)
        current = ThemeChoice.entries.find { it.name == saved } ?: ThemeChoice.DARK
    }

    fun choose(context: Context, choice: ThemeChoice) {
        current = choice
        prefs(context).edit().putString(KEY, choice.name).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}

@Composable
fun ThemeChoice.isDark(): Boolean = when (this) {
    ThemeChoice.DARK -> true
    ThemeChoice.LIGHT -> false
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
}

package com.studioguu.nenkanyarikuri.ui.theme

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Debug builds only: the accent can be switched to indigo, to take the screenshots that are
 * compared with the gold ones in Play Console's store listing experiments. Start the app with
 * `adb shell am start -n <activity> --es accent indigo` (or `gold`); tests set [current].
 */
object AccentSwitch {
    var current by mutableStateOf(Accent.GOLD)

    fun readIntent(intent: Intent?) {
        when (intent?.getStringExtra("accent")) {
            "indigo" -> current = Accent.INDIGO
            "gold" -> current = Accent.GOLD
        }
    }
}

package com.studioguu.nenkanyarikuri.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.studioguu.nenkanyarikuri.ui.common.SettingRow

private const val DARK = ".IconDark"
private const val WHITE = ".IconWhite"

private fun Context.alias(name: String) = ComponentName(packageName, "com.studioguu.nenkanyarikuri$name")

/** True when the white-ground alias is the launcher entry (the manifest enables the dark one at install). */
private fun Context.whiteIsOn(): Boolean =
    packageManager.getComponentEnabledSetting(alias(WHITE)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

/**
 * Debug builds only: the row at the bottom of the settings that switches the launcher icon between the dark
 * one and the white-ground trial. One alias is enabled at a time (the new one first, so the app never has
 * no launcher entry). The launcher may take a moment to redraw, and some close the app.
 */
@Composable
fun DebugIconSwitch() {
    val context = LocalContext.current
    var white by remember { mutableStateOf(context.whiteIsOn()) }
    SettingRow(
        title = "アイコン（デバッグ）",
        summary = if (white) "白（タップで黒に）" else "黒（タップで白に）",
        onClick = {
            val (on, off) = if (white) DARK to WHITE else WHITE to DARK
            val pm = context.packageManager
            pm.setComponentEnabledSetting(context.alias(on), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(context.alias(off), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            white = !white
        },
    )
}

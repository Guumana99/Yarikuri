package com.studioguu.nenkanyarikuri.ui.theme

import android.content.Intent

/** The release build has no switch: the accent is gold. (The debug build has the real one.) */
object AccentSwitch {
    val current: Accent get() = Accent.GOLD

    @Suppress("UNUSED_PARAMETER")
    fun readIntent(intent: Intent?) = Unit
}

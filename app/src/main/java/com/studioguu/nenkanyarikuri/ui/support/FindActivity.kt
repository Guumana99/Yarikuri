package com.studioguu.nenkanyarikuri.ui.support

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** The activity a composable's context belongs to, if any. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

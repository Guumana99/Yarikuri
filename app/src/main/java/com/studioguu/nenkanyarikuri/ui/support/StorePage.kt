package com.studioguu.nenkanyarikuri.ui.support

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.studioguu.nenkanyarikuri.R

/**
 * Opens this app's page in the Play Store app; with no store app, the same page in the browser.
 * A device with neither is told so.
 */
fun openStorePage(context: Context) {
    val id = context.packageName
    for (uri in listOf("market://details?id=$id", "https://play.google.com/store/apps/details?id=$id")) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try the next way in.
        }
    }
    Toast.makeText(context, R.string.store_unavailable, Toast.LENGTH_SHORT).show()
}

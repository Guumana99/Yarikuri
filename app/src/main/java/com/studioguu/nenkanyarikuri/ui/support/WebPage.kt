package com.studioguu.nenkanyarikuri.ui.support

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.studioguu.nenkanyarikuri.R

/** Where the terms of use and the privacy policy are (the developer's site, a page of this app). */
const val TERMS_URL = "https://guumana99.github.io/yarikuri/terms.html"
const val PRIVACY_URL = "https://guumana99.github.io/yarikuri/privacy.html"

/** Opens [url] in the browser; a device without one is told so. */
fun openWebPage(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.web_unavailable, Toast.LENGTH_SHORT).show()
    }
}

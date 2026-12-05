package com.studioguu.nenkanyarikuri.ui.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** What the files written are. */
const val CSV_TYPE = "text/csv"

/** What the picker offers for reading: CSV goes by several types, and plain text will do too. */
val CSV_MIME_TYPES = arrayOf(
    CSV_TYPE,
    "text/comma-separated-values",
    "application/csv",
    "application/vnd.ms-excel",
    "text/plain",
)

/** Asks which app to send [file] to; false when there is none. */
fun shareCsv(context: Context, file: File): Boolean {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(CSV_TYPE)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, file.name)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Lets the chooser read the file for its preview.
    send.clipData = ClipData.newRawUri(file.name, uri)
    return try {
        context.startActivity(Intent.createChooser(send, null))
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

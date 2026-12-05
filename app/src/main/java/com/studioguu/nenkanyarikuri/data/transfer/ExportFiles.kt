package com.studioguu.nenkanyarikuri.data.transfer

import java.io.File
import java.io.IOException

/**
 * The temporary files that are shared with other apps, in their own folder of the cache. They are
 * dropped at the next export and when the app is next opened, not before: the app shared to may
 * still be reading.
 */
class ExportFiles(cacheDir: File) {
    private val directory = File(cacheDir, DIRECTORY)

    fun clear() {
        directory.deleteRecursively()
    }

    fun write(name: String, bytes: ByteArray): File {
        clear()
        if (!directory.mkdirs()) throw IOException("cannot make $directory")
        return File(directory, name).apply { writeBytes(bytes) }
    }

    companion object {
        /** Under cacheDir; named in res/xml/file_paths.xml too. */
        const val DIRECTORY = "export"
    }
}

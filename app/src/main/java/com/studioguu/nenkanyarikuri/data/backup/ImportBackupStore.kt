package com.studioguu.nenkanyarikuri.data.backup

import com.studioguu.nenkanyarikuri.domain.csv.CsvReader
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** The one copy of the data taken just before a CSV import, which "undo the import" goes back to. */
data class ImportBackup(val importedAt: LocalDateTime)

/**
 * Keeps that copy as a file in [directory], in the CSV form with everything: its first line says
 * when it was taken. The directory is left out of Android's backup (res/xml), so that a new device
 * is not offered a stale copy.
 */
class ImportBackupStore(private val directory: File) {
    private val file = File(directory, FILE_NAME)
    private val previous = File(directory, "$FILE_NAME.previous")
    private val revision = MutableStateFlow(0)

    /** Null while there is nothing to go back to. */
    val backup: Flow<ImportBackup?> = revision.map { current() }.flowOn(Dispatchers.IO)

    fun read(): ByteArray? = if (file.isFile) file.readBytes() else null

    fun current(): ImportBackup? {
        val bytes = read() ?: return null
        val taken = CsvReader.writtenAt(bytes)
            ?: LocalDateTime.ofInstant(Instant.ofEpochMilli(file.lastModified()), ZoneId.systemDefault())
        return ImportBackup(taken)
    }

    /** A copy put in place, to be kept once the import has gone through, or taken back if not. */
    inner class Replacement internal constructor() {
        fun keep() {
            previous.delete()
            changed()
        }

        fun takeBack() {
            file.delete()
            if (previous.isFile) previous.renameTo(file)
            changed()
        }
    }

    /** Puts [bytes] in the place of the copy there is. */
    fun replace(bytes: ByteArray): Replacement {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("cannot make $directory")
        val fresh = File(directory, "$FILE_NAME.new")
        fresh.writeBytes(bytes)
        previous.delete()
        if (file.exists() && !file.renameTo(previous)) throw IOException("cannot move $file")
        if (!fresh.renameTo(file)) {
            previous.renameTo(file)
            throw IOException("cannot write $file")
        }
        return Replacement()
    }

    fun clear() {
        file.delete()
        previous.delete()
        changed()
    }

    private fun changed() = revision.update { it + 1 }

    companion object {
        /** Under filesDir; named in res/xml/backup_rules.xml and data_extraction_rules.xml too. */
        const val DIRECTORY = "import_backup"
        private const val FILE_NAME = "before_import.csv"
    }
}

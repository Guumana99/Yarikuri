package com.studioguu.nenkanyarikuri.data.backup

import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The one copy of the data taken just before a CSV import, which "undo the import" goes back to. */
data class ImportBackup(val importedAt: LocalDateTime)

interface ImportBackupStore {
    /** Null while there is nothing to go back to. */
    val backup: Flow<ImportBackup?>
}

/** Until the CSV import is built, nothing ever takes a copy. */
class NoImportBackupStore @Inject constructor() : ImportBackupStore {
    override val backup: Flow<ImportBackup?> = flowOf(null)
}

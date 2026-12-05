package com.studioguu.nenkanyarikuri.ui

import android.content.Context
import com.studioguu.nenkanyarikuri.data.backup.ImportBackupStore
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.transfer.DataTransferRepository
import com.studioguu.nenkanyarikuri.data.transfer.ExportFiles
import com.studioguu.nenkanyarikuri.ui.data.DataViewModel
import java.io.File

/** The CSV side of the app, for the screens under test. */
class TestData(context: Context, db: AppDatabase) {
    val backups = ImportBackupStore(File(context.filesDir, ImportBackupStore.DIRECTORY))
    val transfer = DataTransferRepository(db, backups)
    val viewModel = DataViewModel(context, transfer, ExportFiles(context.cacheDir))
}

package com.studioguu.nenkanyarikuri.di

import android.content.Context
import androidx.room.Room
import com.studioguu.nenkanyarikuri.data.backup.ImportBackupStore
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.data.local.ALL_MIGRATIONS
import com.studioguu.nenkanyarikuri.data.transfer.ExportFiles
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addCallback(InitialData(context))
            .addMigrations(*ALL_MIGRATIONS)
            .build()

    @Provides
    @Singleton
    fun importBackupStore(@ApplicationContext context: Context): ImportBackupStore =
        ImportBackupStore(File(context.filesDir, ImportBackupStore.DIRECTORY))

    @Provides
    fun exportFiles(@ApplicationContext context: Context): ExportFiles = ExportFiles(context.cacheDir)
}

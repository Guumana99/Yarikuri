package com.studioguu.nenkanyarikuri.di

import android.content.Context
import androidx.room.Room
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addCallback(InitialData(context))
            .build()

    @Provides
    fun settingsDao(db: AppDatabase) = db.settingsDao()

    @Provides
    fun accountDao(db: AppDatabase) = db.accountDao()

    @Provides
    fun categoryDao(db: AppDatabase) = db.categoryDao()

    @Provides
    fun itemDao(db: AppDatabase) = db.itemDao()

    @Provides
    fun entryDao(db: AppDatabase) = db.entryDao()
}

package com.studioguu.nenkanyarikuri.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SettingsEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        ItemEntity::class,
        EntryEntity::class,
        SkippedCopyYearEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun settingsDao(): SettingsDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao
    abstract fun entryDao(): EntryDao
    abstract fun skippedCopyYearDao(): SkippedCopyYearDao

    companion object {
        const val NAME = "yarikuri.db"
    }
}

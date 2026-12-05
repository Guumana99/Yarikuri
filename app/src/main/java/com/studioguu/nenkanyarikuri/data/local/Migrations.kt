package com.studioguu.nenkanyarikuri.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** New settings columns, and names that cannot be registered twice. Version 1 had no way to add names. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN holidayShift TEXT NOT NULL DEFAULT 'NONE'")
        db.execSQL("ALTER TABLE settings ADD COLUMN compareThreshold INTEGER NOT NULL DEFAULT 10")
        db.execSQL("ALTER TABLE settings ADD COLUMN useDays INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN lastUseDay INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN reviewAskedAt INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_account_name` ON `account` (`name`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_category_name` ON `category` (`name`)")
        db.execSQL("DROP INDEX IF EXISTS `index_item_categoryId`")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_item_categoryId_name` ON `item` (`categoryId`, `name`)",
        )
    }
}

/** The years whose plan the user chose not to copy from the year before. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `skipped_copy_year` (`year` INTEGER NOT NULL, PRIMARY KEY(`year`))",
        )
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

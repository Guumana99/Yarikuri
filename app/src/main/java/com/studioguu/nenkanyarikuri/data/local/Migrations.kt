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

/**
 * "Money going out" becomes expense, saving or investment: by the category's name where it says
 * saving or investment (CategoryType.ofOutflowName), expense otherwise.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE category SET direction = CASE " +
                "WHEN name IN ('貯蓄', '貯金') THEN 'SAVING' " +
                "WHEN name = '投資' THEN 'INVESTMENT' " +
                "ELSE 'EXPENSE' END WHERE direction = 'OUTFLOW'",
        )
    }
}

/** The payday notice switch (1.1.0), off for everyone who had the app before. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE settings ADD COLUMN paydayNoticeEnabled INTEGER NOT NULL DEFAULT 0")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)

package com.studioguu.nenkanyarikuri.data.local

import com.studioguu.nenkanyarikuri.domain.CategoryType
import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.studioguu.nenkanyarikuri.R

/** Writes the settings row and the four first categories when the database is created. */
class InitialData(private val context: Context) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        val settings = SettingsEntity()
        db.execSQL(
            "INSERT INTO settings (id, monthStartDay, monthNaming, cardEnabled, onboardingDone, compareThreshold) " +
                "VALUES (?, ?, ?, ?, ?, ?)",
            arrayOf<Any>(
                settings.id,
                settings.monthStartDay,
                settings.monthNaming.name,
                if (settings.cardEnabled) 1 else 0,
                if (settings.onboardingDone) 1 else 0,
                settings.compareThreshold,
            ),
        )
        listOf(
            R.string.category_income to CategoryType.INCOME,
            R.string.category_expense to CategoryType.EXPENSE,
            R.string.category_investment to CategoryType.INVESTMENT,
            R.string.category_saving to CategoryType.SAVING,
        ).forEachIndexed { index, (name, type) ->
            db.execSQL(
                "INSERT INTO category (name, direction, sortOrder) VALUES (?, ?, ?)",
                arrayOf<Any>(context.getString(name), type.name, index),
            )
        }
    }
}

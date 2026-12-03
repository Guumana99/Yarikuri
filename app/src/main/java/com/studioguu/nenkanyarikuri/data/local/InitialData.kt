package com.studioguu.nenkanyarikuri.data.local

import android.content.Context
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.studioguu.nenkanyarikuri.R

/** Writes the settings row and the four first categories when the database is created. */
class InitialData(private val context: Context) : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        val settings = SettingsEntity()
        db.execSQL(
            "INSERT INTO settings (id, monthStartDay, monthNaming, cardEnabled, onboardingDone) " +
                "VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any>(
                settings.id,
                settings.monthStartDay,
                settings.monthNaming.name,
                if (settings.cardEnabled) 1 else 0,
                if (settings.onboardingDone) 1 else 0,
            ),
        )
        listOf(
            R.string.category_income to CategoryDirection.INCOME,
            R.string.category_expense to CategoryDirection.OUTFLOW,
            R.string.category_investment to CategoryDirection.OUTFLOW,
            R.string.category_saving to CategoryDirection.OUTFLOW,
        ).forEachIndexed { index, (name, direction) ->
            db.execSQL(
                "INSERT INTO category (name, direction, sortOrder) VALUES (?, ?, ?)",
                arrayOf<Any>(context.getString(name), direction.name, index),
            )
        }
    }
}

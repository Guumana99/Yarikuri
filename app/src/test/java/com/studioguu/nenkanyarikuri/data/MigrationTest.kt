package com.studioguu.nenkanyarikuri.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.data.local.ALL_MIGRATIONS
import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test.db"

    /** A database as an earlier version made it, built from the exported schema. */
    private fun createVersion(version: Int, fill: SQLiteDatabase.() -> Unit) {
        val schema = JSONObject(
            File("schemas/com.studioguu.nenkanyarikuri.data.local.AppDatabase/$version.json").readText(),
        ).getJSONObject("database")
        val file = context.getDatabasePath(name).also { it.parentFile?.mkdirs() }
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        val entities = schema.getJSONArray("entities")
        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            val indices = entity.optJSONArray("indices") ?: continue
            for (j in 0 until indices.length()) {
                db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        val setup = schema.getJSONArray("setupQueries")
        for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
        db.fill()
        db.version = version
        db.close()
    }

    private fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name)
        .addCallback(InitialData(context))
        .addMigrations(*ALL_MIGRATIONS)
        .allowMainThreadQueries()
        .build()

    @Test
    fun version1DataSurvivesAndNewColumnsGetTheirFirstValues() = runBlocking {
        createVersion(1) {
            execSQL("INSERT INTO settings VALUES (1, 25, 'END_MONTH', 1, 1)")
            execSQL("INSERT INTO account (id, name, sortOrder) VALUES (1, '銀行', 0)")
            execSQL("INSERT INTO category (id, name, direction, sortOrder) VALUES (1, '収入', 'INCOME', 0)")
            execSQL("INSERT INTO item VALUES (1, '給料', 1, 1, 0, 0, 1)")
            execSQL("INSERT INTO entry VALUES (1, 1, 202612, 'PLAN', 300000)")
        }
        // Opening validates the migrated tables and indices against the current version.
        val db = open()
        val settings = db.settingsDao().get()!!
        assertEquals(25, settings.monthStartDay)
        assertEquals(MonthNaming.END_MONTH, settings.monthNaming)
        assertEquals(true, settings.cardEnabled)
        assertEquals(true, settings.onboardingDone)
        assertEquals(HolidayShift.NONE, settings.holidayShift)
        assertEquals(10, settings.compareThreshold)
        assertEquals(0, settings.useDays)
        assertEquals(false, settings.paydayNoticeEnabled)
        assertEquals(listOf("銀行"), db.accountDao().all().map { it.name })
        assertEquals(listOf("給料"), db.itemDao().all().map { it.name })
        assertEquals(300000L, db.entryDao().observeBetween(202601, 202612).first().single().amount)
        // The new unique index is in force.
        assertThrows(Exception::class.java) {
            db.openHelper.writableDatabase.execSQL("INSERT INTO account (name, sortOrder) VALUES ('銀行', 1)")
        }
        db.close()
    }

    @Test
    fun version2GainsTheTableOfDeclinedYears() = runBlocking {
        createVersion(2) {
            execSQL("INSERT INTO settings VALUES (1, 31, 'END_MONTH', 1, 1, 'NEXT_BUSINESS_DAY', 25, 3, 20000, 0)")
            execSQL("INSERT INTO category (id, name, direction, sortOrder) VALUES (1, '支出', 'OUTFLOW', 0)")
            execSQL("INSERT INTO item VALUES (1, '家賃', 1, NULL, 0, 0, 1)")
            execSQL("INSERT INTO entry VALUES (1, 1, 202612, 'ACTUAL', 80000)")
        }
        val db = open()
        assertEquals(25, db.settingsDao().get()!!.compareThreshold)
        assertEquals(80000L, db.entryDao().observeAll().first().single().amount)
        assertEquals(emptyList<Int>(), db.skippedCopyYearDao().observeAll().first())
        db.skippedCopyYearDao().add(2027)
        assertEquals(listOf(2027), db.skippedCopyYearDao().observeAll().first())
        db.close()
    }

    @Test
    fun version3OutflowBecomesExpenseOrByItsNameSavingOrInvestment() = runBlocking {
        createVersion(3) {
            execSQL("INSERT INTO settings VALUES (1, 25, 'END_MONTH', 0, 1, 'NONE', 10, 0, 0, 0)")
            listOf("収入" to "INCOME", "支出" to "OUTFLOW", "投資" to "OUTFLOW", "貯蓄" to "OUTFLOW",
                "貯金" to "OUTFLOW", "固定費" to "OUTFLOW", "投資信託" to "OUTFLOW")
                .forEachIndexed { index, (category, direction) ->
                    execSQL(
                        "INSERT INTO category (id, name, direction, sortOrder) VALUES " +
                            "(${index + 1}, '$category', '$direction', $index)",
                    )
                }
            execSQL("INSERT INTO item VALUES (1, '積立', 4, NULL, 0, 0, 1)")
            execSQL("INSERT INTO entry VALUES (1, 1, 202612, 'PLAN', 20000)")
        }
        val db = open()
        assertEquals(
            listOf(
                CategoryType.INCOME, CategoryType.EXPENSE, CategoryType.INVESTMENT, CategoryType.SAVING,
                CategoryType.SAVING, CategoryType.EXPENSE, CategoryType.EXPENSE,
            ),
            db.categoryDao().all().map { it.type },
        )
        assertEquals(4L, db.itemDao().all().single().categoryId)
        assertEquals(20000L, db.entryDao().observeAll().first().single().amount)
        db.close()
    }

    @Test
    fun version4KeepsEverythingAndThePaydayNoticeStartsOff() = runBlocking {
        createVersion(4) {
            execSQL("INSERT INTO settings VALUES (1, 25, 'END_MONTH', 1, 1, 'PREVIOUS_BUSINESS_DAY', 20, 5, 20000, 0)")
            execSQL("INSERT INTO account (id, name, sortOrder) VALUES (1, '銀行', 0)")
            execSQL("INSERT INTO category (id, name, direction, sortOrder) VALUES (1, '支出', 'EXPENSE', 0)")
            execSQL("INSERT INTO item VALUES (1, '家賃', 1, 1, 0, 0, 1)")
            execSQL("INSERT INTO entry VALUES (1, 1, 202612, 'PLAN', 80000)")
            execSQL("INSERT INTO skipped_copy_year VALUES (2027)")
        }
        val db = open()
        val settings = db.settingsDao().get()!!
        assertEquals(25, settings.monthStartDay)
        assertEquals(MonthNaming.END_MONTH, settings.monthNaming)
        assertEquals(HolidayShift.PREVIOUS_BUSINESS_DAY, settings.holidayShift)
        assertEquals(true, settings.cardEnabled)
        assertEquals(20, settings.compareThreshold)
        assertEquals(5, settings.useDays)
        assertEquals(false, settings.paydayNoticeEnabled)
        assertEquals(listOf("銀行"), db.accountDao().all().map { it.name })
        assertEquals(CategoryType.EXPENSE, db.categoryDao().all().single().type)
        assertEquals(80000L, db.entryDao().observeAll().first().single().amount)
        assertEquals(listOf(2027), db.skippedCopyYearDao().observeAll().first())
        db.settingsDao().upsert(settings.copy(paydayNoticeEnabled = true))
        assertEquals(true, db.settingsDao().get()!!.paydayNoticeEnabled)
        db.close()
    }

    @Test
    fun aNewDatabaseStartsWithTheSettingsRowAndFourCategories() = runBlocking {
        val db = open()
        val settings = db.settingsDao().get()!!
        assertEquals(1, settings.monthStartDay)
        assertEquals(HolidayShift.NONE, settings.holidayShift)
        assertEquals(1, settings.compareThreshold)
        assertEquals(listOf("収入", "支出", "投資", "貯蓄"), db.categoryDao().all().map { it.name })
        assertEquals(
            listOf(CategoryType.INCOME, CategoryType.EXPENSE, CategoryType.INVESTMENT, CategoryType.SAVING),
            db.categoryDao().all().map { it.type },
        )
        db.close()
    }
}

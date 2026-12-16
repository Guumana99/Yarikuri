package com.studioguu.nenkanyarikuri.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.domain.Rules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a new database starts with. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class InitialDataTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun aNewDatabaseStartsWithTheDefaultThreshold() {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(InitialData(context))
            .allowMainThreadQueries()
            .build()
        // ±1% (docs/決定事項.md, 2026/12/14); the column's own default of 10 is only for databases made before.
        val threshold = runBlocking { db.settingsDao().get()!!.compareThreshold }
        assertEquals(Rules.DEFAULT_THRESHOLD, threshold)
        assertEquals(1, threshold)
        db.close()
    }
}

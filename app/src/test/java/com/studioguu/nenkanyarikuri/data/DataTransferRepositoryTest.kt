package com.studioguu.nenkanyarikuri.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.backup.ImportBackupStore
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.data.transfer.DataTransferRepository
import com.studioguu.nenkanyarikuri.data.transfer.ExportFiles
import com.studioguu.nenkanyarikuri.data.transfer.ImportRefused
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.PlanInput
import com.studioguu.nenkanyarikuri.domain.csv.AllData
import com.studioguu.nenkanyarikuri.domain.csv.CsvRead
import com.studioguu.nenkanyarikuri.domain.csv.CsvReader
import com.studioguu.nenkanyarikuri.domain.csv.CsvWriter
import com.studioguu.nenkanyarikuri.domain.csv.DataAccount
import com.studioguu.nenkanyarikuri.domain.csv.DataAmount
import com.studioguu.nenkanyarikuri.domain.csv.DataCategory
import com.studioguu.nenkanyarikuri.domain.csv.DataItem
import com.studioguu.nenkanyarikuri.domain.csv.DataSettings
import com.studioguu.nenkanyarikuri.domain.csv.FileInfo
import com.studioguu.nenkanyarikuri.domain.csv.TableFile
import com.studioguu.nenkanyarikuri.domain.csv.TableLine
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Importing, the copy taken before it, and going back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DataTransferRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val registry = RegistryRepository(db)
    private val settings = SettingsRepository(db)
    private val backups by lazy { ImportBackupStore(File(folder.root, "import_backup")) }
    private val transfer by lazy { DataTransferRepository(db, backups) }

    private fun info(minute: Int = 0) = FileInfo("1.0.0", LocalDateTime.of(2026, 12, 6, 12, minute))

    @Before
    fun register(): Unit = runBlocking {
        settings.prepare(LocalDate.of(2026, 12, 6))
        settings.setOnboardingDone()
        registry.addAccount("みどり銀行")
        val bank = db.accountDao().all().single().id
        val expense = db.categoryDao().all().first { it.name == "支出" }.id
        registry.addItem(ItemDraft("家賃", expense, bank), PlanInput.EveryMonth(80_000, 2026))
        db.skippedCopyYearDao().add(2025)
    }

    @After
    fun close() = db.close()

    private val other = AllData(
        DataSettings(25, HolidayShift.NEXT_BUSINESS_DAY, MonthNaming.END_MONTH, true, 20),
        listOf(DataAccount("あお銀行", 0)),
        listOf(DataCategory("給与", CategoryType.INCOME, 0), DataCategory("固定費", CategoryType.EXPENSE, 1)),
        listOf(
            DataItem("給料", "給与", "あお銀行", isCard = false, isActive = true, order = 0),
            DataItem("カード", "固定費", "あお銀行", isCard = true, isActive = false, order = 0),
        ),
        listOf(
            DataAmount("給与", "給料", BudgetMonth(2027, 1), false, 300_000),
            DataAmount("固定費", "カード", BudgetMonth(2027, 1), true, 0),
        ),
        listOf(2030),
    )

    /** Two accounts of one name: the checks would refuse it, the database does halfway through. */
    private val broken = other.copy(accounts = listOf(DataAccount("あお銀行", 0), DataAccount("あお銀行", 1)))

    @Test
    fun theSnapshotWrittenAndReadIsTheSame(): Unit = runBlocking {
        val before = transfer.snapshot()
        val read = CsvReader.read(CsvWriter.all(before, info())) as CsvRead.Everything
        assertEquals(before, read.data)
    }

    @Test
    fun aReorderedItemListReadsTheSameInTheLedgerAndInTheFile(): Unit = runBlocking {
        val expense = db.categoryDao().all().first { it.name == "支出" }.id
        registry.addItem(ItemDraft("食費", expense))
        registry.addItem(ItemDraft("光熱費", expense))
        val ids = db.itemDao().all().filter { it.categoryId == expense }.map { it.id }
        registry.reorderItems(listOf(ids[2], ids[0], ids[1]))
        val expected = listOf("光熱費", "家賃", "食費")

        val data = com.studioguu.nenkanyarikuri.ui.ledger.LedgerData(
            settings.settings.first(),
            db.accountDao().all(),
            db.categoryDao().all(),
            db.itemDao().all(),
            db.entryDao().all(),
            emptySet(),
        )
        val ledger = data.ledger(LocalDate.of(2026, 12, 6))
        assertEquals(expected, ledger.shownItemsOf(expense).map { it.name })
        assertEquals(expected, transfer.snapshot().items.filter { it.category == "支出" }.map { it.name })
        val read = CsvReader.read(CsvWriter.all(transfer.snapshot(), info())) as CsvRead.Everything
        assertEquals(expected, read.data.items.filter { it.category == "支出" }.map { it.name })
    }

    @Test
    fun everythingIsReplacedButTheAppsOwnNotes(): Unit = runBlocking {
        transfer.replaceAll(other, info())
        assertEquals(other, transfer.snapshot())
        val after = settings.settings.first()
        assertTrue(after.onboardingDone)
        assertEquals(1, after.useDays)
    }

    @Test
    fun importingTakesACopyAndRestoringGoesBackAndDropsIt(): Unit = runBlocking {
        assertNull(backups.current())
        val before = transfer.snapshot()
        transfer.replaceAll(other, info(minute = 5))
        assertEquals(LocalDateTime.of(2026, 12, 6, 12, 5), backups.backup.first()!!.importedAt)

        transfer.restore()
        assertEquals(before, transfer.snapshot())
        assertNull(backups.backup.first())
    }

    @Test
    fun aCopyTakenByTheEarlierVersionIsStillRestored(): Unit = runBlocking {
        val before = transfer.snapshot()
        // The same data as the earlier version wrote it.
        var old = String(CsvWriter.all(before, info()), Charsets.UTF_8)
            .replace("版=2", "版=1")
            .replace("種別,名前,区分,並び順", "種別,名前,収入か出ていくお金か,並び順")
        for (category in before.categories.filterNot { it.isIncome }) {
            old = old.replace(Regex("種類,${category.name},[^,]+,"), "種類,${category.name},出ていくお金,")
        }
        backups.replace(old.toByteArray()).keep()
        transfer.replaceAll(other, info())
        backups.replace(old.toByteArray()).keep()

        transfer.restore()
        // The four first categories carry their types in their names.
        assertEquals(before, transfer.snapshot())
    }

    @Test
    fun theNextImportReplacesTheCopy(): Unit = runBlocking {
        transfer.replaceAll(other, info(minute = 1))
        transfer.replaceAll(other.copy(skippedYears = emptyList()), info(minute = 2))
        assertEquals(2, backups.current()!!.importedAt.minute)
        transfer.restore()
        // Back to before the second import, not the first.
        assertEquals(other, transfer.snapshot())
    }

    @Test
    fun anImportThatFailsHalfwayChangesNothing(): Unit = runBlocking {
        val before = transfer.snapshot()
        try {
            transfer.replaceAll(broken, info())
            fail("went through")
        } catch (e: SQLiteConstraintException) {
            // expected
        }
        assertEquals(before, transfer.snapshot())
        assertNull(backups.current())
    }

    @Test
    fun aFailedImportLeavesTheEarlierCopyToGoBackTo(): Unit = runBlocking {
        val first = transfer.snapshot()
        transfer.replaceAll(other, info(minute = 1))
        assertTrue(runCatching { transfer.replaceAll(broken, info(minute = 2)) }.isFailure)
        assertEquals(other, transfer.snapshot())
        assertEquals(1, backups.current()!!.importedAt.minute)
        transfer.restore()
        assertEquals(first, transfer.snapshot())
    }

    @Test
    fun aCopyThatCannotBeReadChangesNothing(): Unit = runBlocking {
        transfer.replaceAll(other, info())
        File(folder.root, "import_backup/before_import.csv").writeText("こわれた")
        try {
            transfer.restore()
            fail("went through")
        } catch (e: ImportRefused) {
            // expected
        }
        assertEquals(other, transfer.snapshot())
        assertNotNull(backups.current())
    }

    @Test
    fun aTableAddsOverwritesAndConfirmsAndLeavesTheRest(): Unit = runBlocking {
        val before = transfer.snapshot()
        val file = TableFile(
            null,
            listOf(
                TableLine(2, "支出", "家賃", "別の銀行", isActual = false, amounts = mapOf(2 to 85_000L)),
                TableLine(3, "支出", "家賃", "別の銀行", isActual = true, amounts = mapOf(1 to 0L)),
                TableLine(4, "副業", "原稿料", "あお銀行", isActual = false, amounts = mapOf(3 to 10_000L)),
                TableLine(5, "固定費", "通信費", null, isActual = false, amounts = emptyMap()),
            ),
        )
        transfer.addTable(file, 2026, types = mapOf("副業" to CategoryType.INCOME), info = info())

        val after = transfer.snapshot()
        fun amount(item: String, month: Int, actual: Boolean) = after.amounts
            .singleOrNull { it.item == item && it.month == BudgetMonth(2026, month) && it.isActual == actual }
            ?.amount
        assertEquals(80_000L, amount("家賃", 1, false))
        assertEquals(85_000L, amount("家賃", 2, false))
        // Zero entered confirms the month.
        assertEquals(0L, amount("家賃", 1, true))
        assertNull(amount("家賃", 2, true))
        assertEquals(10_000L, amount("原稿料", 3, false))
        assertEquals("みどり銀行", after.items.first { it.name == "家賃" }.account)
        assertEquals(listOf("みどり銀行", "あお銀行"), after.accounts.map { it.name })
        val categories = db.categoryDao().all().associate { it.name to it.type }
        assertEquals(CategoryType.INCOME, categories.getValue("副業"))
        assertEquals(CategoryType.EXPENSE, categories.getValue("固定費"))
        val made = after.items.first { it.name == "原稿料" }
        assertEquals("あお銀行", made.account)
        assertFalse(made.isCard)
        assertTrue(made.isActive)
        assertNull(after.items.first { it.name == "通信費" }.account)
        assertEquals(before.skippedYears, after.skippedYears)

        transfer.restore()
        assertEquals(before, transfer.snapshot())
    }

    @Test
    fun aTableThatNoLongerFitsIsRefusedWhole(): Unit = runBlocking {
        val before = transfer.snapshot()
        val lines = (1..10).map { TableLine(it + 1, "支出", "項目$it", "銀行$it", false, mapOf(1 to 1L)) }
        try {
            transfer.addTable(TableFile(null, lines), 2026, emptyMap(), info())
            fail("went through")
        } catch (e: ImportRefused) {
            // expected
        }
        assertEquals(before, transfer.snapshot())
        assertNull(backups.current())
    }

    @Test
    fun sharedFilesGoAtTheNextExport() {
        val files = ExportFiles(folder.root)
        val first = files.write("a.csv", byteArrayOf(1))
        val second = files.write("b.csv", byteArrayOf(2))
        assertFalse(first.exists())
        assertTrue(second.exists())
        files.clear()
        assertFalse(second.exists())
    }
}

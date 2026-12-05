package com.studioguu.nenkanyarikuri.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.EntryKind.ACTUAL
import com.studioguu.nenkanyarikuri.data.local.EntryKind.PLAN
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.domain.SaveError
import com.studioguu.nenkanyarikuri.domain.StoreReviewRule
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Editing amounts, as the yearly table does it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AmountRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val amounts = AmountRepository(db)
    private val registry = RegistryRepository(db)
    private var rent = 0L
    private var old = 0L

    @Before
    fun items() = runBlocking {
        val expense = db.categoryDao().all().first { it.name == "支出" }.id
        registry.addItem(ItemDraft("家賃", expense))
        registry.addItem(ItemDraft("やめた保険", expense))
        val (a, b) = db.itemDao().all()
        rent = a.id
        old = b.id
    }

    @After
    fun close() = db.close()

    private suspend fun stored(kind: com.studioguu.nenkanyarikuri.data.local.EntryKind, item: Long = rent) =
        amounts.entries.first().filter { it.itemId == item && it.kind == kind }
            .sortedBy { it.yearMonth }.associate { it.yearMonth to it.amount }

    private val october = BudgetMonth(2026, 10)

    @Test
    fun aPlanReachesAsFarAsChosen() = runBlocking {
        assertNull(amounts.setPlan(rent, october, PlanScope.THIS_MONTH, 1))
        assertEquals(mapOf(202610 to 1L), stored(PLAN))
        assertNull(amounts.setPlan(rent, october, PlanScope.TO_DECEMBER, 2))
        assertEquals(mapOf(202610 to 2L, 202611 to 2L, 202612 to 2L), stored(PLAN))
        assertNull(amounts.setPlan(rent, october, PlanScope.WHOLE_YEAR, 3))
        assertEquals((202601..202612).associateWith { 3L }, stored(PLAN))
    }

    @Test
    fun anEmptyPlanTakesAwayTheChosenRangeAndLeavesActuals() = runBlocking {
        amounts.setPlan(rent, october, PlanScope.WHOLE_YEAR, 3)
        amounts.confirm(rent, october, 4)
        amounts.setPlan(rent, october, PlanScope.THIS_MONTH, null)
        assertEquals(11, stored(PLAN).size)
        amounts.setPlan(rent, october, PlanScope.TO_DECEMBER, null)
        assertEquals((202601..202609).toList(), stored(PLAN).keys.toList())
        amounts.setPlan(rent, october, PlanScope.WHOLE_YEAR, null)
        assertEquals(0, stored(PLAN).size)
        assertEquals(mapOf(202610 to 4L), stored(ACTUAL))
    }

    @Test
    fun confirmingIncludingZeroAndTakingItBack() = runBlocking {
        amounts.setPlan(rent, october, PlanScope.THIS_MONTH, 80_000)
        assertNull(amounts.confirm(rent, october, 0))
        assertEquals(mapOf(202610 to 0L), stored(ACTUAL))
        assertNull(amounts.confirm(rent, october, 81_000))
        assertEquals(mapOf(202610 to 81_000L), stored(ACTUAL))
        amounts.unconfirm(rent, october)
        assertEquals(0, stored(ACTUAL).size)
        assertEquals(mapOf(202610 to 80_000L), stored(PLAN))
    }

    @Test
    fun amountsOutOfRangeAreRefused() = runBlocking {
        assertEquals(SaveError.AMOUNT_OUT_OF_RANGE, amounts.confirm(rent, october, -1))
        assertEquals(
            SaveError.AMOUNT_OUT_OF_RANGE,
            amounts.setPlan(rent, october, PlanScope.WHOLE_YEAR, 10_000_000_000),
        )
        assertEquals(SaveError.NOT_FOUND, amounts.confirm(999, october, 1))
        assertEquals(0, amounts.entries.first().size)
    }

    @Test
    fun copyingAYearTakesThePlansOfItemsInUseOnly() = runBlocking {
        amounts.setPlan(rent, BudgetMonth(2026, 3), PlanScope.THIS_MONTH, 10)
        amounts.setPlan(rent, BudgetMonth(2026, 12), PlanScope.THIS_MONTH, 20)
        amounts.confirm(rent, BudgetMonth(2026, 4), 99)
        amounts.setPlan(old, BudgetMonth(2026, 3), PlanScope.THIS_MONTH, 30)
        val item = db.itemDao().all().first { it.id == old }
        registry.updateItem(old, ItemDraft(item.name, item.categoryId, isActive = false))

        amounts.copyPlanInto(2027)
        assertEquals(mapOf(202603 to 10L, 202612 to 20L, 202703 to 10L, 202712 to 20L), stored(PLAN))
        assertEquals(mapOf(202604 to 99L), stored(ACTUAL))
        assertEquals(mapOf(202603 to 30L), stored(PLAN, old))
        // A year that has a plan is left as it is.
        amounts.setPlan(rent, BudgetMonth(2027, 3), PlanScope.THIS_MONTH, 11)
        amounts.copyPlanInto(2027)
        assertEquals(11L, stored(PLAN)[202703])
    }

    @Test
    fun confirmingTheRestLeavesWhatIsConfirmed() = runBlocking {
        amounts.confirm(rent, october, 5)
        assertEquals(1, amounts.confirmAll(october, mapOf(rent to 80_000L, old to 0L)))
        assertEquals(mapOf(202610 to 5L), stored(ACTUAL))
        assertEquals(mapOf(202610 to 0L), stored(ACTUAL, old))
        assertEquals(0, amounts.confirmAll(october, mapOf(rent to 80_000L, old to 0L)))
    }

    @Test
    fun aReviewIsAskedForOnceAfterEnoughDaysOfUse() = runBlocking {
        val settings = SettingsRepository(db)
        settings.setOnboardingDone()
        val now = 100L * StoreReviewRule.PAUSE_MILLIS
        (1..4).forEach { settings.prepare(LocalDate.of(2026, 12, it)) }
        assertFalse(settings.claimReviewRequest(now))
        settings.prepare(LocalDate.of(2026, 12, 5))
        assertTrue(settings.claimReviewRequest(now))
        assertFalse(settings.claimReviewRequest(now + 1))
        assertTrue(settings.claimReviewRequest(now + StoreReviewRule.PAUSE_MILLIS))
    }

    @Test
    fun aDeclinedYearIsRemembered() = runBlocking {
        amounts.skipCopyInto(2027)
        amounts.skipCopyInto(2027)
        assertEquals(setOf(2027), amounts.skippedYears.first())
    }
}

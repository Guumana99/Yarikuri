package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.ui.home.HOME_FREE_TAG
import com.studioguu.nenkanyarikuri.ui.home.HOME_TAG
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import com.studioguu.nenkanyarikuri.ui.year.TableMode
import com.studioguu.nenkanyarikuri.ui.year.cellTag
import com.studioguu.nenkanyarikuri.ui.year.modeTag
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The home screen and the yearly table. The date is the machine's, so amounts are set around it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class LedgerScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val settings = SettingsRepository(db)
    private val testData by lazy { TestData(context, db) }
    private val registry = RegistryRepository(db)
    private val amounts = AmountRepository(db)

    // The calendar month: the settings start with the 1st, not shifted.
    private val now = LocalDate.now().let { BudgetMonth(it.year, it.monthValue) }

    private var salary = 0L
    private var rent = 0L

    private fun register() = runBlocking {
        registry.addAccount("みどり銀行")
        val bank = db.accountDao().all().single().id
        val categories = db.categoryDao().all().associate { it.name to it.id }
        registry.addItem(ItemDraft("給料", categories.getValue("収入")))
        registry.addItem(ItemDraft("家賃", categories.getValue("支出"), bank))
        val items = db.itemDao().all().associate { it.name to it.id }
        salary = items.getValue("給料")
        rent = items.getValue("家賃")
    }

    private fun start() {
        runBlocking { settings.setOnboardingDone() }
        val app = AppViewModel(settings)
        val settingsViewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, amounts)
        compose.setContent { YarikuriTheme { AppRoot(app, settingsViewModel, ledger, testData.viewModel) } }
        waitFor("自由枠の残り")
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun text(text: String) = waitFor(text).let { compose.onAllNodesWithText(text).onFirst() }

    private fun free(expected: String) = compose.waitUntil(10_000) {
        runCatching { compose.onNodeWithTag(HOME_FREE_TAG).assertTextContains(expected) }.isSuccess
    }

    private fun openYear() {
        text("年間表").performClick()
        waitFor("小計")
    }

    private fun cell(row: String, month: Int) = compose.onNodeWithTag(cellTag(row, month), useUnmergedTree = true)

    @Test
    fun homeShowsTheFreeAllowanceInRedWhenShortAndGuidesWhenEmpty() {
        start()
        waitFor("口座と項目を登録すると")
        free("0円")
        register()
        runBlocking {
            amounts.setPlan(salary, now, PlanScope.THIS_MONTH, 1_000)
            amounts.setPlan(rent, now, PlanScope.THIS_MONTH, 13_345)
        }
        free("−12,345円")
        waitFor("未確定 1件")
        waitFor("未確定の項目 2件")
    }

    @Test
    fun homeMovesBetweenMonthsByArrowAndSwipe() {
        register()
        start()
        val title = "${now.month}月分"
        waitFor(title)
        compose.onNodeWithContentDescription("次の月").performClick()
        waitFor("${now.plusMonths(1).month}月分")
        text("今月に戻る").performClick()
        waitFor(title)
        compose.onNodeWithTag(HOME_TAG).performTouchInput { swipeLeft() }
        waitFor("今月に戻る")
        waitFor("${now.plusMonths(1).month}月分")
    }

    @Test
    fun anEmptyYearAsksOnceAndCopiesWhenTold() {
        register()
        runBlocking { amounts.setPlan(rent, BudgetMonth(now.year - 1, 3), PlanScope.THIS_MONTH, 70_000) }
        start()
        openYear()
        waitFor("前の年の計画をコピーしますか？")
        text("コピーする").performClick()
        compose.waitUntil(10_000) {
            runBlocking { amounts.entries.first().any { it.yearMonth == now.year * 100 + 3 } }
        }
    }

    @Test
    fun aDeclinedYearIsNotAskedAboutAgain() {
        register()
        runBlocking { amounts.setPlan(rent, BudgetMonth(now.year - 1, 3), PlanScope.THIS_MONTH, 70_000) }
        start()
        openYear()
        waitFor("前の年の計画をコピーしますか？")
        text("コピーしない").performClick()
        compose.waitUntil(10_000) { runBlocking { now.year in amounts.skippedYears.first() } }
        compose.onNodeWithContentDescription("前の年").performClick()
        compose.onNodeWithContentDescription("次の年").performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("前の年の計画をコピーしますか？").fetchSemanticsNodes().size)
        runBlocking { assertEquals(1, amounts.entries.first().size) }
    }

    @Test
    fun theTableSwitchesBetweenPlanActualAndComparison() {
        register()
        runBlocking {
            amounts.setPlan(rent, now, PlanScope.THIS_MONTH, 80_000)
            amounts.confirm(rent, now, 100_000)
        }
        start()
        openYear()
        val row = "item:$rent"
        cell(row, now.month).assertExists()
        waitFor("80,000")
        compose.onNodeWithTag(modeTag(TableMode.ACTUAL)).performClick()
        waitFor("100,000")
        // Through the semantics: under Robolectric a second tap on the buttons is not picked up (the
        // taps are tried on the emulator).
        compose.onNodeWithTag(modeTag(TableMode.COMPARE)).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("+20,000")
        waitFor("125%")
    }

    @Test
    fun aHundredItemsStillOpen() {
        register()
        runBlocking {
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            (1..100).forEach { registry.addItem(ItemDraft("項目$it", expense), null) }
        }
        start()
        openYear()
        compose.onNodeWithTag("year_table").performScrollToIndex(100)
        waitFor("項目97")
    }
}

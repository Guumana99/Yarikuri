package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.ui.year.YEAR_COPY_TAG
import androidx.compose.ui.test.onAllNodesWithTag
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import com.studioguu.nenkanyarikuri.ui.year.nameTag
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
import com.studioguu.nenkanyarikuri.ui.home.HOME_TAG
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_AMOUNT_TAG
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_NAME_TAG
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_SAVE_TAG
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import com.studioguu.nenkanyarikuri.ui.year.TableMode
import com.studioguu.nenkanyarikuri.ui.year.YEAR_ADD_ITEM_TAG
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
        waitFor("カテゴリごと")
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun text(text: String) = waitFor(text).let { compose.onAllNodesWithText(text).onFirst() }

    private fun openYear() {
        text("年間表").performClick()
        waitFor("小計")
    }

    private fun cell(row: String, month: Int) = compose.onNodeWithTag(cellTag(row, month), useUnmergedTree = true)

    @Test
    fun homeLeadsWithTheAccountsAndGuidesWhenEmpty() {
        start()
        waitFor("口座と項目を登録すると")
        register()
        runBlocking {
            amounts.setPlan(salary, now, PlanScope.THIS_MONTH, 1_000)
            amounts.setPlan(rent, now, PlanScope.THIS_MONTH, 13_345)
        }
        waitFor("口座ごとの振り分け額")
        // The columns are the plan and what was entered; the line about the expected sum is gone.
        waitFor("実績")
        assertEquals(0, compose.onAllNodesWithText("見込み", substring = true).fetchSemanticsNodes().size)
        waitFor("未確定 1件")
        // The count of what is left is a small badge in the button, not a line of its own.
        assertEquals(0, compose.onAllNodesWithText("未確定の項目", substring = true).fetchSemanticsNodes().size)
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("実績を入力") and hasText("2")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun homeShowsOnlyWhatWasEnteredAsTheActualSum() {
        register()
        runBlocking {
            amounts.setPlan(rent, now, PlanScope.THIS_MONTH, 13_345)
            amounts.setPlan(salary, now, PlanScope.THIS_MONTH, 20_000)
        }
        start()
        waitFor("口座ごとの振り分け額")
        // Planned and not entered: 13,345 stands in the plan column of the account and of the category only.
        waitFor("13,345")
        val plannedOnly = compose.onAllNodesWithText("13,345", substring = true).fetchSemanticsNodes().size
        runBlocking { amounts.confirm(rent, now, 14_000) }
        waitFor("14,000")
        // Entered: 14,000 in the actual column of the account and of the category; the plan stays.
        assertEquals(plannedOnly, compose.onAllNodesWithText("13,345", substring = true).fetchSemanticsNodes().size)
        assertEquals(plannedOnly, compose.onAllNodesWithText("14,000", substring = true).fetchSemanticsNodes().size)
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
    fun anEmptyYearOffersTheCopyAndCopiesWhenTold() {
        register()
        runBlocking { amounts.setPlan(rent, BudgetMonth(now.year - 1, 3), PlanScope.THIS_MONTH, 70_000) }
        start()
        openYear()
        waitFor("前の年の計画をコピー")
        // Nothing is asked until the button is pressed, and backing out changes nothing for good.
        assertEquals(0, compose.onAllNodesWithText("前の年の計画をコピーしますか？").fetchSemanticsNodes().size)
        compose.onNodeWithTag(YEAR_COPY_TAG).performClick()
        waitFor("前の年の計画をコピーしますか？")
        text("キャンセル").performClick()
        compose.waitForIdle()
        runBlocking { assertEquals(1, amounts.entries.first().size) }
        compose.onNodeWithTag(YEAR_COPY_TAG).performClick()
        waitFor("前の年の計画をコピーしますか？")
        text("コピーする").performClick()
        compose.waitUntil(10_000) {
            runBlocking { amounts.entries.first().any { it.yearMonth == now.year * 100 + 3 } }
        }
        // With a plan in the year there is nothing more to offer.
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(YEAR_COPY_TAG).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun theCopyIsOfferedInThePlanningModeOnly() {
        register()
        runBlocking { amounts.setPlan(rent, BudgetMonth(now.year - 1, 3), PlanScope.THIS_MONTH, 70_000) }
        start()
        openYear()
        waitFor("前の年の計画をコピー")
        compose.onNodeWithTag(modeTag(TableMode.ACTUAL)).performClick()
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithTag(YEAR_COPY_TAG).fetchSemanticsNodes().size)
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
    fun anItemIsAddedFromThePlanningModeAndItsRowIsInSight() {
        register()
        runBlocking {
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            (1..30).forEach { registry.addItem(ItemDraft("項目$it", expense), null) }
        }
        start()
        openYear()
        compose.onNodeWithTag(modeTag(TableMode.ACTUAL)).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(YEAR_ADD_ITEM_TAG).assertDoesNotExist()
        compose.onNodeWithTag(modeTag(TableMode.PLAN)).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag(YEAR_ADD_ITEM_TAG).performClick()
        waitFor("項目の名前")
        // The first category (income) is chosen; moved to spending, far down the table.
        text("収入").performClick()
        text("支出").performClick()
        compose.onNodeWithTag(ITEM_NAME_TAG).performTextInput("電気代")
        compose.onNodeWithTag(ITEM_SAVE_TAG).performScrollTo().performClick()
        waitFor("小計")
        waitFor("電気代")
        assertEquals(0, compose.onAllNodesWithText("月ごとの金額は年間表で入れられます").fetchSemanticsNodes().size)
    }

    @Test
    fun anItemAddedWhileAnotherYearIsInViewIsPlannedForThatYear() {
        register()
        start()
        openYear()
        compose.onNodeWithContentDescription("次の年").performClick()
        waitFor("${now.year + 1}年")
        compose.onNodeWithTag(YEAR_ADD_ITEM_TAG).performClick()
        waitFor("${now.year + 1}年の計画の金額")
        compose.onNodeWithTag(ITEM_NAME_TAG).performTextInput("賞与")
        compose.onNodeWithTag(ITEM_AMOUNT_TAG).performScrollTo().performTextInput("1000")
        compose.onNodeWithTag(ITEM_SAVE_TAG).performScrollTo().performClick()
        waitFor("小計")
        // Still the year that was in view.
        waitFor("${now.year + 1}年")
        runBlocking {
            assertEquals(
                (1..12).map { (now.year + 1) * 100 + it },
                amounts.entries.first().map { it.yearMonth }.sorted(),
            )
        }
    }

    @Test
    fun noHintFollowsAnItemAddedInSettings() {
        register()
        start()
        compose.onNodeWithContentDescription("設定").performClick()
        text("項目").performScrollTo().performClick()
        text("項目を追加").performClick()
        compose.onNodeWithTag(ITEM_NAME_TAG).performTextInput("賞与")
        compose.onNodeWithTag(ITEM_SAVE_TAG).performScrollTo().performClick()
        waitFor("賞与")
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("月ごとの金額は年間表で入れられます").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("計画を入れる").fetchSemanticsNodes().size)
    }

    @Test
    fun tappingAnItemNameInTheTableOpensItsEditorInEveryMode() {
        register()
        start()
        openYear()
        TableMode.entries.forEach { mode ->
            compose.onNodeWithTag(modeTag(mode)).performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithTag(nameTag("item:$rent")).performTouchInput { click() }
            waitFor("項目の変更")
            compose.onNodeWithContentDescription("戻る").performClick()
            waitFor("小計")
        }
        // A subtotal or a total opens nothing.
        compose.onAllNodesWithText("小計").onFirst().performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("項目の変更").fetchSemanticsNodes().size)
    }

    @Test
    fun savingTheEditorBringsTheTableBackWithTheChange() {
        register()
        start()
        openYear()
        compose.onNodeWithTag(nameTag("item:$rent")).performTouchInput { click() }
        waitFor("項目の変更")
        compose.onNodeWithTag(ITEM_NAME_TAG).performTextReplacement("住居費")
        compose.onNodeWithTag(ITEM_SAVE_TAG).performScrollTo().performClick()
        waitFor("小計")
        waitFor("住居費")
        assertEquals(0, compose.onAllNodesWithText("家賃").fetchSemanticsNodes().size)
    }

    @Test
    fun holdingAnItemNameAndDraggingMovesItInsideItsCategoryAndSavesTheOrder() {
        register()
        runBlocking {
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            registry.addItem(ItemDraft("食費", expense))
            registry.addItem(ItemDraft("光熱費", expense))
        }
        start()
        openYear()
        waitFor("光熱費")
        val spendOrder = { runBlocking { db.itemDao().all().sortedBy { it.sortOrder }.filter { it.name != "給料" }.map { it.name } } }
        assertEquals(listOf("家賃", "食費", "光熱費"), spendOrder())
        // 家賃 is dragged far down: it passes both, but cannot leave its category.
        compose.onNodeWithTag(nameTag("item:$rent")).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(30) { moveBy(Offset(0f, 8f)) }
            up()
        }
        compose.waitForIdle()
        compose.waitUntil(10_000) { spendOrder() == listOf("食費", "光熱費", "家賃") }
        // The income item is where it was.
        runBlocking { assertEquals(0, db.itemDao().all().first { it.name == "給料" }.sortOrder) }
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

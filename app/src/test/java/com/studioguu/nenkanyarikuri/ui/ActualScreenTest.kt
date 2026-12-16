package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.hasText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.EntryKind
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.ui.actual.ACTUAL_LIST_TAG
import com.studioguu.nenkanyarikuri.ui.actual.CONFIRM_ALL_TAG
import com.studioguu.nenkanyarikuri.ui.compare.compareTag
import com.studioguu.nenkanyarikuri.ui.compare.spanTag
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_NAME_TAG
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The actual-amounts and comparison screens. Amounts are set around the machine's date. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class ActualScreenTest {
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
    private val now = LocalDate.now().let { BudgetMonth(it.year, it.monthValue) }

    private var rent = 0L
    private var extra = 0L

    private fun register() = runBlocking {
        val expense = db.categoryDao().all().first { it.name == "支出" }.id
        registry.addItem(ItemDraft("家賃", expense))
        registry.addItem(ItemDraft("臨時", expense))
        val items = db.itemDao().all().associate { it.name to it.id }
        rent = items.getValue("家賃")
        extra = items.getValue("臨時")
        amounts.setPlan(rent, now, PlanScope.THIS_MONTH, 80_000)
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

    private fun actuals(month: BudgetMonth = now) = runBlocking {
        amounts.entries.first()
            .filter { it.kind == EntryKind.ACTUAL && it.yearMonth == month.key }
            .associate { it.itemId to it.amount }
    }

    private fun openActual() {
        text("実績の入力").performClick()
        waitFor("残りをまとめて確定")
    }

    private fun check(name: String) = compose.onNodeWithContentDescription("確定：$name")

    @Test
    fun theCheckConfirmsAtThePlanAndTakesItBack() {
        register()
        start()
        openActual()
        waitFor("未確定 2件")
        check("家賃").assertIsOff().performClick()
        waitFor("未確定 1件")
        check("家賃").assertIsOn()
        assertEquals(mapOf(rent to 80_000L), actuals())
        // With no plan, confirmed at zero.
        check("臨時").performClick()
        waitFor("未確定 0件")
        assertEquals(mapOf(rent to 80_000L, extra to 0L), actuals())
        check("家賃").performClick()
        waitFor("未確定 1件")
        assertEquals(mapOf(extra to 0L), actuals())
    }

    @Test
    fun takingBackAnAmountThatDiffersFromThePlanIsAskedAbout() {
        register()
        runBlocking { amounts.confirm(rent, now, 81_000) }
        start()
        openActual()
        waitFor("未確定 1件")
        check("家賃").performClick()
        waitFor("入力した実績 81,000円 は消えます")
        assertEquals(mapOf(rent to 81_000L), actuals())
        compose.onAllNodesWithText("確定を取り消す")[1].performClick()
        waitFor("未確定 2件")
        assertEquals(emptyMap<Long, Long>(), actuals())
    }

    @Test
    fun theRestAreConfirmedTogetherAfterAsking() {
        register()
        start()
        openActual()
        compose.onNodeWithTag(CONFIRM_ALL_TAG).performClick()
        waitFor("未確定の2件を計画の値で確定します")
        text("確定する").performClick()
        waitFor("未確定の項目はありません")
        compose.onNodeWithTag(CONFIRM_ALL_TAG).assertIsNotEnabled()
        assertEquals(mapOf(rent to 80_000L, extra to 0L), actuals())
    }

    @Test
    fun anUnplannedItemIsAddedFromTheScreen() {
        register()
        start()
        openActual()
        compose.onNodeWithTag(ACTUAL_LIST_TAG).performScrollToNode(hasText("計画にない支出を追加"))
        text("計画にない支出を追加").performClick()
        waitFor("項目の追加")
        compose.onNodeWithTag(ITEM_NAME_TAG).assertExists()
        // It starts in the first category of money going out. (Saving opens the amount dialog,
        // whose text field never goes idle under Robolectric: the rest is tried on the emulator.)
        waitFor("支出")
    }

    @Test
    fun homeOpensTheMonthItShows() {
        register()
        start()
        compose.onNodeWithContentDescription("前の月").performClick()
        waitFor("今月に戻る")
        compose.onNodeWithTag("home").performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 4000f) }
        text("実績を入力").performClick()
        waitFor("残りをまとめて確定")
        waitFor("${now.plusMonths(-1).month}月分")
        waitFor("今月に戻る")
    }

    @Test
    fun theComparisonSwitchesBetweenMonthAndYear() {
        register()
        runBlocking { amounts.confirm(rent, now, 100_000) }
        start()
        text("比較").performClick()
        waitFor("確定した月の計画と実績を比べます")
        waitFor("差額＝実績−計画、割合＝実績÷計画")
        waitFor("緑は計画より良い、赤は計画より悪い")
        waitFor("+20,000")
        waitFor("125%")
        compose.onNodeWithTag(compareTag("item:$rent")).assertExists()
        compose.onNodeWithTag(spanTag(true)).performSemanticsAction(SemanticsActions.OnClick)
        waitFor("${now.year}年")
        waitFor("+20,000")
    }

    @Test
    fun confirmingManyAtOnceAsksForAReviewOnlyOnce() {
        register()
        runBlocking {
            settings.setOnboardingDone()
            (1..5).forEach { settings.prepare(LocalDate.of(2026, 1, it)) }
        }
        val viewModel = LedgerViewModel(settings, registry, amounts)
        var asked = 0
        val listening = CoroutineScope(Dispatchers.Unconfined)
        listening.launch { viewModel.reviewRequests.collect { asked++ } }
        fun settle() = repeat(50) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        viewModel.confirmAll(now, mapOf(rent to 1L, extra to 2L))
        settle()
        viewModel.confirm(rent, now, 3)
        settle()
        listening.cancel()
        assertEquals(1, asked)
        assertTrue(actuals()[rent] == 3L)
    }
}

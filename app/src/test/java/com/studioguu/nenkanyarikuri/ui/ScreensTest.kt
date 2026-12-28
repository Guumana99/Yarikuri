package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.ui.settings.shiftTag
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_AMOUNT_TAG
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_NAME_TAG
import com.studioguu.nenkanyarikuri.ui.settings.ITEM_SAVE_TAG
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.settings.accountFieldLabel
import com.studioguu.nenkanyarikuri.ui.year.YEAR_ADD_ITEM_TAG
import com.studioguu.nenkanyarikuri.ui.support.contactMailIntent
import com.studioguu.nenkanyarikuri.ui.support.openStorePage
import com.studioguu.nenkanyarikuri.ui.theme.ThemeChoice
import com.studioguu.nenkanyarikuri.ui.theme.ThemeSwitch
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** The first-run setup and the settings, driven on the JVM against a real (in-memory) database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class ScreensTest {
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

    private fun start() {
        val app = AppViewModel(settings)
        val viewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, AmountRepository(db))
        compose.setContent { YarikuriTheme { AppRoot(app, viewModel, ledger, testData.viewModel) } }
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilTrue(check: suspend () -> Boolean) =
        compose.waitUntil(10_000) { runBlocking { check() } }

    private fun text(text: String): SemanticsNodeInteraction {
        waitFor(text)
        return compose.onAllNodesWithText(text).onFirst()
    }

    /** Presses a button even where it lies below the fold. */
    private fun SemanticsNodeInteraction.tap() = performSemanticsAction(SemanticsActions.OnClick)

    private fun openSettings() {
        runBlocking { settings.setOnboardingDone() }
        start()
        waitFor("カテゴリごと")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
    }

    @Test
    fun firstRunSetupRegistersAnAccountAndAnIncome() {
        start()
        waitFor("初回の設定")
        waitFor("お金をどの口座にいくら振り分けるか、1年の計画と実績を管理します")
        assertEquals(0, compose.onAllNodesWithText("給料をどの口座", substring = true).fetchSemanticsNodes().size)
        waitFor("お金をどの口座にいくら振り分けるかを出すために使います")
        // The brackets of the example are half-width.
        waitFor("月分(")
        assertEquals(0, compose.onAllNodesWithText("月分（", substring = true).fetchSemanticsNodes().size)
        // Saved directly: a dialog holding a text field never goes idle under Robolectric (a bare
        // AlertDialog with one does the same), so the name dialog has to be tried on a device.
        waitFor("口座を追加")
        runBlocking { registry.addAccount("みどり銀行") }
        waitFor("この口座を使う項目 0件")
        waitFor("例：メイン口座、生活費口座、貯金口座")
        waitFor("1か月の始まりの日（○月分の開始日）を選びます")

        text("収入を追加").performScrollTo().performClick()
        compose.onNodeWithTag(ITEM_NAME_TAG).performTextInput("給料")
        compose.onNodeWithTag(ITEM_AMOUNT_TAG).performScrollTo().performTextInput("250000")
        compose.onNodeWithTag(ITEM_SAVE_TAG).performScrollTo().performClick()
        waitFor("収入の登録")
        waitFor("給料")
        // Nothing says where the monthly amounts go, with a button, after an item is added.
        compose.waitForIdle()
        assertEquals(0, compose.onAllNodesWithText("月ごとの金額は年間表で入れられます").fetchSemanticsNodes().size)

        text("ホームへ進む").performClick()
        waitFor("実績の入力")
        runBlocking {
            assertTrue(settings.settings.first().onboardingDone)
            assertEquals(12, db.entryDao().observeBetween(200001, 210012).first().size)
        }
    }

    @Test
    fun laterAlsoEndsTheSetup() {
        start()
        text("あとで").performClick()
        waitFor("実績の入力")
        runBlocking { assertTrue(settings.settings.first().onboardingDone) }
    }

    @Test
    fun theMenuShowsItsGroupsAndTheUndoRowIsOff() {
        openSettings()
        listOf("基本", "登録", "データ", "サポート", "このアプリについて", "1日始まり・休みの日はそのまま", "±1%", "1.0.1")
            .forEach { waitFor(it) }
        waitFor("戻せる取り込みはありません")
        compose.onNode(hasText("取り込む前に戻す")).assertIsNotEnabled()
        compose.onNode(hasText("お問い合わせ")).assertIsEnabled()
    }

    @Test
    fun changingTheMonthRuleChangesTheSummaryAndShowsTheNaming() {
        openSettings()
        text("月の区切り").performClick()
        waitFor("今月は")
        assertEquals(0, compose.onAllNodesWithText("終わりの月で呼ぶ").fetchSemanticsNodes().size)
        text("前の営業日").performScrollTo().performClick()
        text("終わりの月で呼ぶ").performScrollTo().performClick()
        waitUntilTrue { settings.settings.first().monthNaming.name == "END_MONTH" }
    }

    @Test
    fun theHolidayShiftIsChosenWithTheSwitchAndSaved() {
        openSettings()
        text("月の区切り").performClick()
        waitFor("今月は")
        // Three choices side by side; only the chosen one is explained, with what a day off is.
        waitFor("開始日が土日祝でも、その日から始めます。休みの日は、土日・祝日・12/31〜1/3 です")
        assertEquals(0, compose.onAllNodesWithText("前の営業日に早めて始めます", substring = true).fetchSemanticsNodes().size)
        compose.onNodeWithTag(shiftTag(HolidayShift.PREVIOUS_BUSINESS_DAY)).performScrollTo().performClick()
        waitUntilTrue { settings.settings.first().holidayShift == HolidayShift.PREVIOUS_BUSINESS_DAY }
        waitFor("開始日が土日祝なら、前の営業日に早めて始めます。休みの日は、土日・祝日・12/31〜1/3 です")
        compose.onNodeWithTag(shiftTag(HolidayShift.NEXT_BUSINESS_DAY)).performScrollTo().performClick()
        waitUntilTrue { settings.settings.first().holidayShift == HolidayShift.NEXT_BUSINESS_DAY }
        compose.onNodeWithTag(shiftTag(HolidayShift.NONE)).performScrollTo().performClick()
        waitUntilTrue { settings.settings.first().holidayShift == HolidayShift.NONE }
        // In the settings the note about amounts already entered is there.
        waitFor("入力済みの金額は同じ")
    }

    /** The start-day choice has no "開始日" label above it, but a screen reader still names it so. */
    private fun assertStartDayHasNoLabelButIsNamed() {
        waitFor("今月は")
        assertEquals(0, compose.onAllNodesWithText("開始日", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertEquals(1, compose.onAllNodesWithContentDescription("開始日", useUnmergedTree = true).fetchSemanticsNodes().size)
        // The choice itself is still there, with the example on its right.
        waitFor("1日")
    }

    @Test
    fun theFirstSetupHasNoStartDayLabelButItIsReadAloud() {
        start()
        waitFor("初回の設定")
        assertStartDayHasNoLabelButIsNamed()
    }

    @Test
    fun theSettingsPeriodHasNoStartDayLabelButItIsReadAloud() {
        openSettings()
        text("月の区切り").performClick()
        assertStartDayHasNoLabelButIsNamed()
    }

    @Test
    fun theFirstSetupHasNoNoteAboutAmountsAlreadyEntered() {
        start()
        waitFor("初回の設定")
        waitFor("休みの日の扱い")
        assertEquals(0, compose.onAllNodesWithText("入力済みの金額は同じ", substring = true).fetchSemanticsNodes().size)
        // The chosen shift is saved from here too.
        compose.onNodeWithTag(shiftTag(HolidayShift.NEXT_BUSINESS_DAY)).performScrollTo().performClick()
        waitUntilTrue { settings.settings.first().holidayShift == HolidayShift.NEXT_BUSINESS_DAY }
    }

    @Test
    fun theThemeIsDarkUntilAnotherIsChosenAndTheChoiceIsKept() {
        ThemeSwitch.load(context)
        assertEquals(ThemeChoice.DARK, ThemeSwitch.current)
        openSettings()
        text("テーマ").performScrollTo().performClick()
        text("ライト").performClick()
        compose.waitForIdle()
        assertEquals(ThemeChoice.LIGHT, ThemeSwitch.current)
        text("閉じる").performClick()
        // Read again, as after a restart.
        ThemeSwitch.load(context)
        assertEquals(ThemeChoice.LIGHT, ThemeSwitch.current)
        ThemeSwitch.choose(context, ThemeChoice.DARK)
    }

    @Test
    fun theCardFieldFollowsTheCardSwitch() {
        runBlocking { registry.addAccount("銀行") }
        openSettings()
        text("項目").performScrollTo().performClick()
        text("項目を追加").performClick()
        // Income, the first category, has no account to choose and is never a card.
        waitFor("収入")
        assertEquals(0, compose.onAllNodesWithText("引き落とし口座").fetchSemanticsNodes().size)
        text("収入").performClick()
        text("支出").performClick()
        waitFor("引き落とし口座")
        assertEquals(0, compose.onAllNodesWithText("カード").fetchSemanticsNodes().size)

        runBlocking { settings.setCardEnabled(true) }
        waitFor("オンにすると、上の口座が引き落とし口座になります")
        compose.onNodeWithContentDescription("カード").performScrollTo().performClick()
        waitFor("カードは引き落としの口座を選んでください")
        compose.onNodeWithTag(ITEM_NAME_TAG).performScrollTo().performTextInput("買い物")
        compose.onNodeWithTag(ITEM_SAVE_TAG).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun theAccountFieldIsNamedAfterTheCategory() {
        openSettings()
        text("項目").performScrollTo().performClick()
        text("項目を追加").performClick()
        waitFor("項目の名前")
        var chosen = "収入"
        listOf("支出" to "引き落とし口座", "貯蓄" to "入金先の口座", "投資" to "入金先の口座", "支出" to "引き落とし口座")
            .forEach { (category, label) ->
                text(chosen).performClick()
                // The menu's entry, not the field behind it.
                compose.onAllNodesWithText(category).onLast().performClick()
                chosen = category
                waitFor(label)
            }
        assertEquals(0, compose.onAllNodesWithText("入金先の口座").fetchSemanticsNodes().size)
    }

    @Test
    fun theAccountOfACardIsTheOneDrawnFromWhateverTheType() {
        assertEquals(R.string.item_account_debit, accountFieldLabel(CategoryType.SAVING, isCard = true))
        assertEquals(R.string.item_account_debit, accountFieldLabel(CategoryType.EXPENSE, isCard = false))
        assertEquals(R.string.item_account_deposit, accountFieldLabel(CategoryType.SAVING, isCard = false))
        assertEquals(R.string.item_account_deposit, accountFieldLabel(CategoryType.INVESTMENT, isCard = false))
    }

    @Test
    fun theSetupEndsAtThePlanningModeOfTheYearlyTable() {
        start()
        text("計画を入れる").performClick()
        waitFor("小計")
        compose.onNodeWithTag(YEAR_ADD_ITEM_TAG).assertExists()
    }

    @Test
    fun accountsStopAtTen() {
        runBlocking { (1..10).forEach { registry.addAccount("口座$it") } }
        openSettings()
        text("口座").performScrollTo().performClick()
        waitFor("口座は10件まで")
        compose.onNode(hasText("口座を追加")).assertIsNotEnabled()
    }

    @Test
    fun holdingAndDraggingReordersAccounts() {
        runBlocking { listOf("一", "二", "三").forEach { registry.addAccount(it) } }
        openSettings()
        text("口座").performScrollTo().performClick()
        waitFor("長押しして動かすと")
        text("一").performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            repeat(20) { moveBy(Offset(0f, 20f)) }
            up()
        }
        waitUntilTrue { db.accountDao().all().first().name != "一" }
        runBlocking { assertEquals("二", db.accountDao().all().first().name) }
    }

    @Test
    fun anAccountWithACardSaysWhyItStays() {
        runBlocking {
            settings.setCardEnabled(true)
            registry.addAccount("銀行")
            val bank = db.accountDao().all().single().id
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            registry.addItem(ItemDraft("カードA", expense, bank, isCard = true))
        }
        openSettings()
        text("口座").performScrollTo().performClick()
        waitFor("この口座を使う項目 1件")
        compose.onNodeWithContentDescription("削除：銀行").performClick()
        waitFor("カードの引き落とし口座を先に変えてください")
        text("OK").performClick()
        runBlocking { assertEquals(1, db.accountDao().all().size) }
    }

    @Test
    fun withCardsOffTheRefusalSaysToTurnThemOn() {
        runBlocking {
            registry.addAccount("銀行")
            val bank = db.accountDao().all().single().id
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            registry.addItem(ItemDraft("カードA", expense, bank, isCard = true))
        }
        openSettings()
        text("口座").performScrollTo().performClick()
        waitFor("この口座を使う項目 1件")
        compose.onNodeWithContentDescription("削除：銀行").performClick()
        waitFor("設定でカードの機能をオンにして")
    }

    @Test
    fun withNoStoreAndNoBrowserTheUserIsTold() {
        shadowOf(context as Application).checkActivities(true)
        openStorePage(context)
        assertEquals("Google Play を開けませんでした", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun holdingARowAtTheBottomScrollsTheList() {
        runBlocking {
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            (1..30).forEach { registry.addItem(ItemDraft("項目$it", expense)) }
        }
        openSettings()
        text("項目").performScrollTo().performClick()
        waitFor("項目30")
        val row = text("項目1")
        val screen = compose.onRoot().fetchSemanticsNode().size.height
        val from = row.fetchSemanticsNode().positionInRoot.y
        compose.mainClock.autoAdvance = false
        row.performTouchInput {
            down(center)
        }
        compose.mainClock.advanceTimeBy(1_000)
        row.performTouchInput { moveBy(Offset(0f, 20f)) }
        compose.mainClock.advanceTimeByFrame()
        row.performTouchInput { moveBy(Offset(0f, screen - from)) }
        // Held still at the bottom edge: only the scrolling moves the list now. In slices, reading the
        // tree between them, which is what makes Robolectric lay the screen out.
        repeat(60) {
            compose.mainClock.advanceTimeBy(100)
            compose.onRoot().fetchSemanticsNode()
        }
        row.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        // Lets the new order be saved.
        compose.waitForIdle()
        waitUntilTrue {
            db.itemDao().all().sortedBy { it.sortOrder }.indexOfFirst { it.name == "項目1" } == 29
        }
    }

    @Test
    fun theLastIncomeCategoryCannotBeDeleted() {
        openSettings()
        text("カテゴリ").performScrollTo().performClick()
        waitFor("収入のカテゴリは最低1つ必要です")
        compose.onNodeWithContentDescription("削除：収入").assertIsNotEnabled()
        compose.onNodeWithContentDescription("削除：支出").assertIsEnabled()
    }

    @Test
    fun theContactMailIsFilledIn() {
        val intent = contactMailIntent(context, "1.0.0")
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto:", intent.dataString)
        assertEquals("golphable.deve7@gmail.com", intent.getStringArrayExtra(Intent.EXTRA_EMAIL)!!.single())
        assertEquals("年間やりくり帳へのお問い合わせ", intent.getStringExtra(Intent.EXTRA_SUBJECT))
        assertTrue(intent.getStringExtra(Intent.EXTRA_TEXT)!!.contains("アプリの版：1.0.0"))
    }
}

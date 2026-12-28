package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.ledger.LocalToday
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.Accent
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import com.studioguu.nenkanyarikuri.ui.year.TableMode
import com.studioguu.nenkanyarikuri.ui.year.YEAR_ADD_ITEM_TAG
import com.studioguu.nenkanyarikuri.ui.year.modeTag
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Takes the screenshots of docs/デザイン.md, from a fixed sample (accounts, items, amounts) on a fixed
 * date, December 2026. The pictures are written only when asked for:
 *
 *     ./gradlew recordRoborazziDebug --tests "*DesignShotsTest" --console=plain
 *
 * In an ordinary test run the screens are built and the pictures are left alone (Roborazzi does
 * nothing then), so this never fails on a changed picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xhdpi")
class DesignShotsTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val settings = SettingsRepository(db)
    private val registry = RegistryRepository(db)
    private val amounts = AmountRepository(db)
    private val testData by lazy { TestData(context, db) }

    private val today = LocalDate.of(2026, 12, 10)

    /** A name too long for the item column of the yearly table. */
    private val LONG_ACCOUNT = "三菱UFJ銀行 給与受取口座"

    /** Where the pictures go; unit tests run in app/. */
    private val outDir = File("../docs/images/design")

    private fun shot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage(File(outDir, "$name.png").path)
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tab(name: String) {
        compose.onAllNodesWithText(name).onFirst().performClick()
    }

    private fun show(dark: Boolean, accent: Accent = Accent.GOLD, fontScale: Float = 1f) {
        val app = AppViewModel(settings)
        val settingsViewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, amounts)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalToday provides today,
                LocalDensity provides Density(density.density, fontScale),
            ) {
                YarikuriTheme(dark = dark, accent = accent) {
                    AppRoot(app, settingsViewModel, ledger, testData.viewModel)
                }
            }
        }
    }

    /** The fixed sample: four accounts (one with a long name), nine items, the year 2026 planned and entered up to November. */
    private fun sample() = runBlocking {
        listOf("メイン口座", "生活費口座", "貯金口座", LONG_ACCOUNT).forEach { registry.addAccount(it) }
        val account = db.accountDao().all().associate { it.name to it.id }
        val category = db.categoryDao().all().associate { it.name to it.id }
        suspend fun item(name: String, categoryName: String, accountName: String?) =
            registry.addItem(ItemDraft(name, category.getValue(categoryName), accountName?.let(account::getValue)))
        item("給料", "収入", null)
        item("ボーナス", "収入", null)
        item("家賃", "支出", "生活費口座")
        item("光熱費", "支出", "生活費口座")
        item("食費", "支出", "生活費口座")
        item("通信費", "支出", LONG_ACCOUNT)
        item("積立預金", "貯蓄", "貯金口座")
        item("つみたて投資", "投資", "貯金口座")
        val id = db.itemDao().all().associate { it.name to it.id }
        val plans = mapOf("給料" to 320_000L, "家賃" to 85_000L, "光熱費" to 14_500L, "食費" to 45_000L,
            "通信費" to 8_800L, "積立預金" to 30_000L, "つみたて投資" to 20_000L)
        plans.forEach { (name, amount) -> amounts.setPlan(id.getValue(name), BudgetMonth(2026, 1), PlanScope.WHOLE_YEAR, amount) }
        listOf(6, 12).forEach { amounts.setPlan(id.getValue("ボーナス"), BudgetMonth(2026, it), PlanScope.THIS_MONTH, 240_000L) }
        // Entered for January to November: most as planned, a few not.
        val differ = mapOf("食費" to 54_300L, "光熱費" to 12_100L, "通信費" to 8_800L)
        for (month in 1..11) {
            plans.forEach { (name, plan) ->
                val actual = if ((month % 3 == 0 || month >= 9) && name in differ) differ.getValue(name) else plan
                amounts.confirm(id.getValue(name), BudgetMonth(2026, month), actual)
            }
            if (month == 6) amounts.confirm(id.getValue("ボーナス"), BudgetMonth(2026, 6), 240_000L)
        }
        // December: the rent is in; the rest is still to confirm.
        amounts.confirm(id.getValue("家賃"), BudgetMonth(2026, 12), 85_000L)
        settings.setOnboardingDone()
    }

    /** What the first setup shows once something has been entered. */
    private fun firstSetup() = runBlocking {
        registry.addAccount("メイン口座")
        registry.addAccount("貯金口座")
        registry.addItem(ItemDraft("給料", db.categoryDao().all().first { it.name == "収入" }.id))
    }

    private fun home(dark: Boolean, name: String, accent: Accent = Accent.GOLD) {
        sample()
        show(dark, accent)
        waitFor("口座ごとの振り分け額")
        waitFor("実績を入力")
        shot(name)
    }

    @Test
    @Config(qualifiers = "w411dp-h1500dp-xhdpi")
    fun onboardingDark() {
        firstSetup()
        show(dark = true)
        waitFor("口座の登録")
        shot("onboarding-dark")
    }

    @Test
    @Config(qualifiers = "w411dp-h1500dp-xhdpi")
    fun onboardingLight() {
        firstSetup()
        show(dark = false)
        waitFor("口座の登録")
        shot("onboarding-light")
    }

    /** Large type, to look for cut-off and overlapping text. */
    @Test
    @Config(qualifiers = "w411dp-h2300dp-xhdpi")
    fun onboardingLargeType() {
        firstSetup()
        show(dark = true, fontScale = 1.3f)
        waitFor("口座の登録")
        shot("onboarding-dark-1.3x")
    }

    @Test
    fun homeNoAccounts() {
        runBlocking {
            registry.addItem(ItemDraft("給料", db.categoryDao().all().first { it.name == "収入" }.id))
            settings.setOnboardingDone()
        }
        show(dark = false)
        waitFor("口座を登録すると")
        shot("home-no-accounts")
    }

    @Test
    fun homeNothing() {
        runBlocking { settings.setOnboardingDone() }
        show(dark = true)
        waitFor("項目を登録すると")
        shot("home-nothing")
    }

    @Test
    fun homeDark() = home(dark = true, name = "home-dark")

    @Test
    fun homeLight() = home(dark = false, name = "home-light")

    @Test
    fun homeIndigo() = home(dark = true, name = "home-indigo", accent = Accent.INDIGO)

    @Test
    fun yearPlanDark() {
        sample()
        show(dark = true)
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        shot("year-plan-dark")
    }

    @Test
    fun yearActualLight() = yearActual(dark = false, name = "year-actual-light")

    @Test
    fun yearActualDark() = yearActual(dark = true, name = "year-actual-dark")

    private fun yearActual(dark: Boolean, name: String) {
        sample()
        runBlocking { amounts.copyPlanInto(2027) }
        show(dark = dark)
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        compose.onNodeWithTag(modeTag(TableMode.ACTUAL)).performClick()
        waitFor("未入力")
        shot(name)
        compose.onNodeWithContentDescription("次の年").performClick()
        waitFor("2027年")
        shot("$name-next")
    }

    @Test
    fun yearCompareDark() {
        sample()
        show(dark = true)
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        compose.onNodeWithTag(modeTag(TableMode.COMPARE)).performClick()
        compose.waitForIdle()
        // Down to the accounts, where the long name is.
        compose.onNodeWithTag("year_table").performScrollToNode(hasText("振り分け："))
        shot("year-compare-dark")
    }

    @Test
    fun actualDark() {
        sample()
        show(dark = true)
        waitFor("口座ごとの振り分け額")
        tab("実績の入力")
        waitFor("家賃")
        shot("actual-dark")
    }

    @Test
    fun compareDark() {
        sample()
        show(dark = true)
        waitFor("口座ごとの振り分け額")
        tab("比較")
        waitFor("差額")
        shot("compare-dark")
    }

    @Test
    fun settingsDark() {
        sample()
        show(dark = true)
        waitFor("口座ごとの振り分け額")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
        shot("settings-dark")
    }

    @Test
    fun itemAddDark() {
        sample()
        show(dark = true)
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        compose.onNodeWithTag(YEAR_ADD_ITEM_TAG).performClick()
        waitFor("項目の名前")
        shot("item-add-dark")
    }

    @Test
    fun theSampleIsTheDecemberOf2026() {
        sample()
        show(dark = true)
        waitFor("12月分")
        waitFor("2026 · 12/1〜12/31")
        assertTrue(true)
    }
}

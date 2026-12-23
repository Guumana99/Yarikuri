package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import android.net.Uri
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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.ui.data.IMPORT_BUTTON_TAG
import com.studioguu.nenkanyarikuri.ui.data.IMPORT_LIST_TAG
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The data rows of the settings and the preview of an import. The file picker is skipped. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class DataScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val settings = SettingsRepository(db)
    private val registry = RegistryRepository(db)
    private val testData by lazy { TestData(context, db) }

    private val header = "種類,項目,口座,区分,1月分,2月分,3月分,4月分,5月分,6月分,7月分,8月分,9月分,10月分,11月分,12月分"

    private fun openSettings() {
        runBlocking { settings.setOnboardingDone() }
        val app = AppViewModel(settings)
        val viewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, AmountRepository(db))
        compose.setContent { YarikuriTheme { AppRoot(app, viewModel, ledger, testData.viewModel) } }
        waitFor("カテゴリごと")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun text(text: String) = waitFor(text).let { compose.onAllNodesWithText(text).onFirst() }

    private fun pick(vararg lines: String) {
        val file = File(context.cacheDir, "picked.csv")
        file.writeText(lines.joinToString("\r\n"))
        compose.runOnUiThread { testData.viewModel.open(Uri.fromFile(file)) }
    }

    @Test
    fun aFileWithAnErrorShowsItAndCannotBeTakenIn() {
        openSettings()
        pick(header, "支出,食費,,計画,-1,,,,,,,,,,,")
        waitFor("エラー 1件")
        waitFor("2行目：金額はマイナスにできません")
        compose.onNodeWithTag(IMPORT_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun onlyTheFirstTwentyErrorsAreListed() {
        openSettings()
        pick(header, *Array(25) { "支出,食費$it,,予定,,,,,,,,,,,," })
        waitFor("エラー 25件")
        compose.onNodeWithTag(IMPORT_LIST_TAG).performScrollToNode(hasText("ほかに 5件"))
    }

    @Test
    fun takingATableInTurnsOnTheUndoRowAndUndoingTurnsItOff() {
        runBlocking {
            val expense = db.categoryDao().all().first { it.name == "支出" }.id
            registry.addItem(ItemDraft("家賃", expense))
        }
        openSettings()
        waitFor("戻せる取り込みはありません")
        pick(header, "支出,家賃,,計画,80000,,,,,,,,,,,", "固定費,通信費,,計画,5000,,,,,,,,,,,")
        waitFor("件数")
        compose.onNodeWithTag(IMPORT_LIST_TAG).performScrollToNode(hasText("カテゴリ：固定費"))
        compose.onNodeWithTag(IMPORT_BUTTON_TAG).assertIsEnabled().performClick()
        waitFor("取り込む直前の状態は控えます")
        compose.onAllNodesWithText("取り込む").onLast().performClick()

        waitFor("の取り込みの前に戻せます")
        compose.waitUntil(10_000) { runBlocking { db.itemDao().all().size == 2 } }
        text("取り込む前に戻す").performScrollTo().performClick()
        waitFor("取り込みのあとに入力・変更した内容も消えます")
        text("戻す").performClick()
        waitFor("戻せる取り込みはありません")
        compose.waitUntil(10_000) { runBlocking { db.itemDao().all().size == 1 } }
        compose.onNode(hasText("取り込む前に戻す")).assertIsNotEnabled()
    }

    @Test
    fun aTableThatSaysItsYearGoesThereAndOneThatDoesNotIsAsked() {
        openSettings()
        pick("#年間やりくり帳,形式=表,版=2,アプリ=1.0.0,書き出し=2026-12-10 20:00,年=2024", header, "支出,家賃,,計画,80000,,,,,,,,,,,")
        waitFor("2024年")
        assertEquals(0, compose.onAllNodesWithContentDescription("前の年").fetchSemanticsNodes().size)
        compose.runOnUiThread { testData.viewModel.chooseYear(2023) }
        assertEquals(2024, testData.viewModel.session.value?.year)

        val thisYear = LocalDate.now().year
        pick(header, "支出,家賃,,計画,80000,,,,,,,,,,,")
        waitFor("${thisYear}年")
        compose.onNodeWithContentDescription("前の年").performClick()
        waitFor("${thisYear - 1}年")
    }

    @Test
    fun exportingAsksForTheFormThenForTheWayOut() {
        openSettings()
        text("CSV で書き出す").performScrollTo().performClick()
        // Without any amounts there is no year to make a table of.
        waitFor("金額の入った年がありません")
        text("次へ").performClick()
        waitFor("ファイルに保存")
        waitFor("共有")
    }
}

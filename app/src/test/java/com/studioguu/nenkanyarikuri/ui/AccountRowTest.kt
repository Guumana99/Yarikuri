package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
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
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import com.studioguu.nenkanyarikuri.ui.year.TableMode
import com.studioguu.nenkanyarikuri.ui.year.modeTag
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The account rows of the yearly table, and the sentence above the comparison. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class AccountRowTest {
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
    private val longName = "三菱UFJ銀行 給与受取口座"

    private fun start() {
        runBlocking {
            registry.addAccount(longName)
            val bank = db.accountDao().all().single().id
            val categories = db.categoryDao().all().associate { it.name to it.id }
            registry.addItem(ItemDraft("家賃", categories.getValue("支出"), bank))
            val rent = db.itemDao().all().single().id
            val today = LocalDate.now()
            amounts.setPlan(rent, BudgetMonth(today.year, today.monthValue), PlanScope.THIS_MONTH, 80_000)
            settings.setOnboardingDone()
        }
        val app = AppViewModel(settings)
        val settingsViewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, amounts)
        compose.setContent { YarikuriTheme { AppRoot(app, settingsViewModel, ledger, testData.viewModel) } }
        waitFor("カテゴリごと")
    }

    private fun waitFor(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val node = compose.onAllNodesWithText(text, useUnmergedTree = true).onFirst().fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.single()
    }

    @Test
    fun aLongAccountNameIsOnItsOwnLineAndCutWithAnEllipsis() {
        start()
        compose.onAllNodesWithText("年間表").onFirst().performClick()
        waitFor("小計")
        for (mode in TableMode.entries) {
            compose.onNodeWithTag(modeTag(mode)).performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("year_table").performScrollToNode(hasText("振り分け："))
            val label = layoutOf("振り分け：")
            assertEquals(1, label.lineCount)
            assertEquals("振り分け：", label.layoutInput.text.text)
            val name = layoutOf(longName)
            assertEquals(1, name.lineCount)
            assertTrue(name.isLineEllipsized(0))
            // The name is under the label.
            val labelTop = compose.onAllNodesWithText("振り分け：", useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot.top
            val nameTop = compose.onAllNodesWithText(longName, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot.top
            assertTrue(nameTop > labelTop)
        }
        // A screen reader reads the whole of it.
        compose.onAllNodes(hasContentDescription("振り分け：$longName")).onFirst().fetchSemanticsNode()
    }

    @Test
    fun theComparisonSaysWhatTheDifferenceAndTheShareAre() {
        start()
        compose.onAllNodesWithText("比較").onFirst().performClick()
        waitFor("差額＝実績−計画、割合＝実績÷計画")
        waitFor("緑は計画より良い、赤は計画より悪い")
        assertEquals(0, compose.onAllNodesWithText("差額＝実績−計画。", substring = true).fetchSemanticsNodes().size)
    }
}

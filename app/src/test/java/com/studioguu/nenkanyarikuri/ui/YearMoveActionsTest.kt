package com.studioguu.nenkanyarikuri.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.theme.YarikuriTheme
import com.studioguu.nenkanyarikuri.ui.year.nameTag
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Move up / down" on an item's name in the yearly table, for screen readers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp")
class YearMoveActionsTest {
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

    private val ids = mutableMapOf<String, Long>()

    private fun register() = runBlocking {
        registry.addAccount("みどり銀行")
        val categories = db.categoryDao().all().associate { it.name to it.id }
        listOf("給料" to "収入", "家賃" to "支出", "食費" to "支出", "光熱費" to "支出").forEach { (name, category) ->
            registry.addItem(ItemDraft(name, categories.getValue(category)))
        }
        db.itemDao().all().forEach { ids[it.name] = it.id }
    }

    private fun start() {
        runBlocking { settings.setOnboardingDone() }
        val app = AppViewModel(settings)
        val settingsViewModel = SettingsViewModel(settings, registry, testData.backups)
        val ledger = LedgerViewModel(settings, registry, AmountRepository(db))
        compose.setContent { YarikuriTheme { AppRoot(app, settingsViewModel, ledger, testData.viewModel) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithText("カテゴリごと").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("年間表").onFirst().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("小計").fetchSemanticsNodes().isNotEmpty() }
    }

    /** The labels of the custom actions on an item's name. */
    private fun labels(name: String): List<String> = compose.onNodeWithTag(nameTag("item:${ids.getValue(name)}"))
        .fetchSemanticsNode().config.let { config ->
            if (SemanticsActions.CustomActions in config) config[SemanticsActions.CustomActions].map { it.label } else emptyList()
        }

    private fun run(name: String, label: String) {
        val node = compose.onNodeWithTag(nameTag("item:${ids.getValue(name)}")).fetchSemanticsNode()
        val action = node.config[SemanticsActions.CustomActions].first { it.label == label }
        compose.runOnIdle { action.action() }
    }

    private fun expenseOrder(): List<String> = runBlocking {
        val category = db.categoryDao().all().first { it.name == "支出" }.id
        db.itemDao().all().filter { it.categoryId == category }.sortedBy { it.sortOrder }.map { it.name }
    }

    @Test
    fun theActionsAreOfferedInsideACategoryAndNotAtItsEnds() {
        register()
        start()
        // 家賃, 食費, 光熱費 in the order they were added.
        assertEquals(listOf("下へ移動"), labels("家賃"))
        assertEquals(listOf("上へ移動", "下へ移動"), labels("食費"))
        assertEquals(listOf("上へ移動"), labels("光熱費"))
        // Alone in 収入: nowhere to go, and the neighbours' categories are not reachable.
        assertTrue(labels("給料").isEmpty())
    }

    @Test
    fun movingByTheActionSavesTheOrder() {
        register()
        start()
        assertEquals(listOf("家賃", "食費", "光熱費"), expenseOrder())
        run("食費", "上へ移動")
        compose.waitUntil(10_000) { expenseOrder() == listOf("食費", "家賃", "光熱費") }
        // The table follows: 家賃 is no longer the first, so it now has both ways.
        compose.waitUntil(10_000) { labels("家賃") == listOf("上へ移動", "下へ移動") }
        assertFalse(labels("食費").contains("上へ移動"))
        run("食費", "下へ移動")
        compose.waitUntil(10_000) { expenseOrder() == listOf("家賃", "食費", "光熱費") }
    }
}

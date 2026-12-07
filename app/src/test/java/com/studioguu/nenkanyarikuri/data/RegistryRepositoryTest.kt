package com.studioguu.nenkanyarikuri.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.domain.CategoryType.EXPENSE
import com.studioguu.nenkanyarikuri.domain.CategoryType.INCOME
import com.studioguu.nenkanyarikuri.domain.CategoryType.INVESTMENT
import com.studioguu.nenkanyarikuri.domain.CategoryType.SAVING
import com.studioguu.nenkanyarikuri.data.local.EntryKind
import com.studioguu.nenkanyarikuri.data.local.InitialData
import com.studioguu.nenkanyarikuri.domain.PlanInput
import com.studioguu.nenkanyarikuri.domain.SaveError
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The rules as the saving side holds them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RegistryRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .addCallback(InitialData(context))
        .allowMainThreadQueries()
        .build()
    private val registry = RegistryRepository(db)

    @After
    fun close() = db.close()

    private suspend fun accounts() = db.accountDao().all()
    private suspend fun items() = db.itemDao().all()
    private suspend fun category(name: String) = db.categoryDao().all().first { it.name == name }
    private suspend fun entries() = db.entryDao().observeBetween(200001, 210012).first()

    @Test
    fun accountsHaveTrimmedUniqueNamesAndStopAtTen() = runBlocking {
        assertNull(registry.addAccount("  銀行  "))
        assertEquals("銀行", accounts().single().name)
        assertEquals(SaveError.NAME_DUPLICATE, registry.addAccount("銀行 "))
        assertEquals(SaveError.NAME_EMPTY, registry.addAccount("　"))
        assertEquals(SaveError.NAME_TOO_LONG, registry.addAccount("a".repeat(21)))
        (2..10).forEach { assertNull(registry.addAccount("口座$it")) }
        assertEquals(SaveError.ACCOUNT_LIMIT, registry.addAccount("口座11"))
        assertEquals(10, accounts().size)
        // Renaming to its own name is no clash; to another's is.
        val first = accounts().first()
        assertNull(registry.renameAccount(first.id, "銀行"))
        assertEquals(SaveError.NAME_DUPLICATE, registry.renameAccount(first.id, "口座2"))
    }

    @Test
    fun categoriesKeepTheirRules() = runBlocking {
        val income = category("収入")
        val expense = category("支出")
        assertEquals(SaveError.NAME_DUPLICATE, registry.addCategory("支出", EXPENSE))
        assertEquals(SaveError.NAME_DUPLICATE, registry.updateCategory(expense.id, "投資", EXPENSE))
        assertEquals(SaveError.LAST_INCOME_CATEGORY, registry.deleteCategory(income.id))
        assertEquals(SaveError.LAST_INCOME_CATEGORY, registry.updateCategory(income.id, "収入", EXPENSE))
        // With a second income category the first may go.
        assertNull(registry.addCategory("副収入", INCOME))
        assertNull(registry.deleteCategory(income.id))
        assertNull(registry.addItem(ItemDraft("家賃", expense.id)))
        assertEquals(SaveError.CATEGORY_HAS_ITEMS, registry.deleteCategory(expense.id))
        assertEquals(SaveError.CATEGORY_TYPE_LOCKED, registry.updateCategory(expense.id, "支出", INCOME))
        assertNull(registry.updateCategory(expense.id, "固定費", SAVING))
        assertNull(registry.updateCategory(expense.id, "固定費", INVESTMENT))
        assertNull(registry.updateCategory(expense.id, "固定費", EXPENSE))
    }

    @Test
    fun itemNamesAreUniqueWithinACategoryOnly() = runBlocking {
        val expense = category("支出")
        val saving = category("貯蓄")
        assertNull(registry.addItem(ItemDraft("積立", expense.id)))
        assertEquals(SaveError.NAME_DUPLICATE, registry.addItem(ItemDraft(" 積立", expense.id)))
        assertNull(registry.addItem(ItemDraft("積立", saving.id)))
        val moved = items().first { it.categoryId == saving.id }
        assertEquals(SaveError.NAME_DUPLICATE, registry.updateItem(moved.id, ItemDraft("積立", expense.id)))
    }

    @Test
    fun plansAreWrittenForTheChosenMonths() = runBlocking {
        val expense = category("支出")
        assertNull(registry.addItem(ItemDraft("家賃", expense.id), PlanInput.EveryMonth(80000, 2026)))
        assertNull(registry.addItem(ItemDraft("車検", expense.id), PlanInput.SelectedMonths(100000, 2026, setOf(6))))
        assertNull(registry.addItem(ItemDraft("予備", expense.id)))
        val byName = items().associate { item -> item.name to entries().filter { it.itemId == item.id } }
        assertEquals((202601..202612).toList(), byName.getValue("家賃").map { it.yearMonth })
        assertEquals(setOf(EntryKind.PLAN), byName.getValue("家賃").map { it.kind }.toSet())
        assertEquals(listOf(202606), byName.getValue("車検").map { it.yearMonth })
        assertEquals(0, byName.getValue("予備").size)
    }

    @Test
    fun aRefusedItemLeavesNoPlanBehind() = runBlocking {
        val expense = category("支出")
        assertEquals(
            SaveError.AMOUNT_OUT_OF_RANGE,
            registry.addItem(ItemDraft("大きい", expense.id), PlanInput.EveryMonth(10_000_000_000, 2026)),
        )
        assertEquals(0, items().size)
        assertEquals(0, entries().size)
    }

    @Test
    fun anItemWithAmountsStays() = runBlocking {
        val expense = category("支出")
        registry.addItem(ItemDraft("家賃", expense.id), PlanInput.SelectedMonths(0, 2026, setOf(1)))
        registry.addItem(ItemDraft("予備", expense.id))
        val (rent, spare) = items()
        // Zero yen is an amount too.
        assertEquals(SaveError.ITEM_HAS_AMOUNTS, registry.deleteItem(rent.id))
        assertNull(registry.deleteItem(spare.id))
        assertEquals(listOf("家賃"), items().map { it.name })
    }

    @Test
    fun cardsNeedAnAccount() = runBlocking {
        val expense = category("支出")
        val income = category("収入")
        assertEquals(SaveError.CARD_NEEDS_ACCOUNT, registry.addItem(ItemDraft("カードA", expense.id, isCard = true)))
        registry.addAccount("銀行")
        val bank = accounts().single().id
        assertEquals(SaveError.CARD_ON_INCOME, registry.addItem(ItemDraft("給料", income.id, bank, isCard = true)))
        assertEquals(0, items().size)
    }

    @Test
    fun anAccountCardsArePaidFromCannotBeDeleted() = runBlocking {
        val expense = category("支出")
        registry.addAccount("銀行")
        registry.addAccount("別の銀行")
        val (bank, other) = accounts().map { it.id }
        registry.addItem(ItemDraft("カードA", expense.id, bank, isCard = true), PlanInput.EveryMonth(1, 2026))
        registry.addItem(ItemDraft("家賃", expense.id, bank))
        // Even a card no longer in use keeps it, and nothing is unlinked.
        val card = items().first { it.isCard }
        registry.updateItem(card.id, ItemDraft("カードA", expense.id, bank, isCard = true, isActive = false))
        assertEquals(SaveError.ACCOUNT_HAS_CARDS, registry.deleteAccount(bank))
        assertEquals(2, accounts().size)
        assertEquals(listOf(bank, bank), items().map { it.accountId })
        // With the card moved, the account goes and the other items are only unlinked.
        assertNull(registry.updateItem(card.id, ItemDraft("カードA", expense.id, other, isCard = true)))
        assertNull(registry.deleteAccount(bank))
        assertEquals(listOf(other, null), items().map { it.accountId })
        assertEquals(12, entries().size)
    }

    @Test
    fun reorderingKeepsRowsThatWereNotShown() = runBlocking {
        val expense = category("支出")
        listOf("a", "b", "c").forEach { registry.addItem(ItemDraft(it, expense.id)) }
        val (a, _, c) = items()
        // "b" is hidden (say, not in use); "c" is dragged above "a".
        registry.reorderItems(listOf(c.id, a.id))
        assertEquals(listOf("c", "b", "a"), items().map { it.name })
        registry.reorderCategories(db.categoryDao().all().map { it.id }.reversed())
        assertEquals("貯蓄", db.categoryDao().all().first().name)
    }

    @Test
    fun settingsAreKeptAndDaysOfUseCounted() = runBlocking {
        val settings = SettingsRepository(db)
        settings.prepare(LocalDate.of(2026, 12, 5))
        settings.prepare(LocalDate.of(2026, 12, 5))
        settings.prepare(LocalDate.of(2026, 12, 6))
        settings.setCompareThreshold(25)
        settings.setCompareThreshold(101)
        val now = settings.settings.first()
        assertEquals(2, now.useDays)
        assertEquals(25, now.compareThreshold)
    }
}

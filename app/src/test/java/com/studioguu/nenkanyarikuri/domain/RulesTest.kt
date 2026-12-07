package com.studioguu.nenkanyarikuri.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test
    fun namesAreTrimmedAndOneToTwentyCharacters() {
        assertEquals("銀行", Rules.normalizeName("　 銀行 　"))
        assertEquals(SaveError.NAME_EMPTY, Rules.nameError(" 　 ", emptyList()))
        assertNull(Rules.nameError("あ", emptyList()))
        assertNull(Rules.nameError(" " + "あ".repeat(20) + " ", emptyList()))
        assertEquals(SaveError.NAME_TOO_LONG, Rules.nameError("あ".repeat(21), emptyList()))
        // An emoji is one character, though Kotlin counts it as two.
        assertNull(Rules.nameError("💰".repeat(20), emptyList()))
    }

    @Test
    fun aTakenNameIsRefusedAfterTrimming() {
        assertEquals(SaveError.NAME_DUPLICATE, Rules.nameError(" 銀行 ", listOf("銀行")))
        assertNull(Rules.nameError("銀行2", listOf("銀行")))
    }

    @Test
    fun accountsStopAtTen() {
        assertTrue(Rules.canAddAccount(9))
        assertFalse(Rules.canAddAccount(10))
    }

    @Test
    fun anAccountWithCardsStays() {
        assertNull(Rules.accountDeleteError(0))
        assertEquals(SaveError.ACCOUNT_HAS_CARDS, Rules.accountDeleteError(1))
    }

    @Test
    fun categoryRules() {
        assertNull(Rules.categoryDeleteError(0, isIncome = false, incomeCategories = 1))
        assertEquals(SaveError.CATEGORY_HAS_ITEMS, Rules.categoryDeleteError(1, false, 1))
        assertEquals(SaveError.LAST_INCOME_CATEGORY, Rules.categoryDeleteError(0, true, 1))
        assertNull(Rules.categoryDeleteError(0, true, 2))
        val outflows = listOf(CategoryType.EXPENSE, CategoryType.SAVING, CategoryType.INVESTMENT)
        for (from in outflows) {
            // Among themselves they change even with items in them.
            for (to in outflows) assertNull(Rules.typeChangeError(3, from, to, 1))
            assertEquals(SaveError.CATEGORY_TYPE_LOCKED, Rules.typeChangeError(1, from, CategoryType.INCOME, 1))
            assertEquals(SaveError.CATEGORY_TYPE_LOCKED, Rules.typeChangeError(1, CategoryType.INCOME, from, 2))
            assertNull(Rules.typeChangeError(0, from, CategoryType.INCOME, 1))
        }
        assertEquals(
            SaveError.LAST_INCOME_CATEGORY,
            Rules.typeChangeError(0, CategoryType.INCOME, CategoryType.EXPENSE, 1),
        )
        assertNull(Rules.typeChangeError(3, CategoryType.INCOME, CategoryType.INCOME, 1))
    }

    @Test
    fun itemRules() {
        assertNull(Rules.itemDeleteError(false))
        assertEquals(SaveError.ITEM_HAS_AMOUNTS, Rules.itemDeleteError(true))
        assertEquals(SaveError.CARD_NEEDS_ACCOUNT, Rules.cardError(true, null, false))
        assertEquals(SaveError.CARD_ON_INCOME, Rules.cardError(true, 1, true))
        assertNull(Rules.cardError(true, 1, false))
        assertNull(Rules.cardError(false, null, true))
    }

    @Test
    fun amountsAndThreshold() {
        assertEquals(0L, Rules.parseAmount("0"))
        assertEquals(9_999_999_999L, Rules.parseAmount("9999999999"))
        assertNull(Rules.parseAmount("10000000000"))
        assertNull(Rules.parseAmount(""))
        assertNull(Rules.parseThreshold("0"))
        assertEquals(1, Rules.parseThreshold("1"))
        assertEquals(100, Rules.parseThreshold("100"))
        assertNull(Rules.parseThreshold("101"))
    }

    @Test
    fun planInputsNameTheirMonths() {
        assertEquals(12, PlanInput.EveryMonth(1, 2026).targetMonths().size)
        assertEquals(
            listOf(BudgetMonth(2026, 6), BudgetMonth(2026, 12)),
            PlanInput.SelectedMonths(1, 2026, setOf(12, 6)).targetMonths(),
        )
    }

    @Test
    fun movingInAList() {
        assertEquals(listOf(2, 3, 1), Rules.move(listOf(1, 2, 3), 0, 2))
        assertEquals(listOf(3, 1, 2), Rules.move(listOf(1, 2, 3), 2, 0))
    }

    @Test
    fun reviewIsAskedForOnlyAfterSomeDaysAndNotTooOften() {
        val now = 100L * StoreReviewRule.PAUSE_MILLIS
        assertFalse(StoreReviewRule.canAsk(true, 4, 0, now))
        assertFalse(StoreReviewRule.canAsk(false, 5, 0, now))
        assertTrue(StoreReviewRule.canAsk(true, 5, 0, now))
        assertFalse(StoreReviewRule.canAsk(true, 5, now - 1, now))
        assertTrue(StoreReviewRule.canAsk(true, 5, now - StoreReviewRule.PAUSE_MILLIS, now))
    }
}

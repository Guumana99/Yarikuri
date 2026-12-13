package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.LedgerCategory
import com.studioguu.nenkanyarikuri.domain.LedgerItem
import com.studioguu.nenkanyarikuri.ui.year.TableRow
import com.studioguu.nenkanyarikuri.ui.year.movedOneStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The order a screen reader's "move up / down" of an item's name leaves, inside its category. */
class YearMoveStepTest {
    private val food = LedgerCategory(1, "支出", CategoryType.EXPENSE, 0)
    private val save = LedgerCategory(2, "貯蓄", CategoryType.SAVING, 1)

    private fun item(id: Long, category: LedgerCategory) =
        TableRow.Item(LedgerItem(id, "項目$id", category.id, null, false, true, id.toInt()))

    // Items 10, 11, 12 in 支出; item 20 alone in 貯蓄.
    private val rows: List<TableRow> = listOf(
        TableRow.CategoryTitle(food), item(10, food), item(11, food), item(12, food), TableRow.Subtotal(food),
        TableRow.CategoryTitle(save), item(20, save), TableRow.Subtotal(save),
    )

    @Test
    fun anItemMovesOnePlaceInsideItsCategory() {
        assertEquals(listOf(11L, 10L, 12L), movedOneStep(rows, food.id, 11, -1))
        assertEquals(listOf(10L, 12L, 11L), movedOneStep(rows, food.id, 11, 1))
    }

    @Test
    fun noMoveIsOfferedPastTheEndsOfACategory() {
        assertNull(movedOneStep(rows, food.id, 10, -1))
        assertNull(movedOneStep(rows, food.id, 12, 1))
        // Alone in its category, it can go neither way (and never into the one above).
        assertNull(movedOneStep(rows, save.id, 20, -1))
        assertNull(movedOneStep(rows, save.id, 20, 1))
        assertNull(movedOneStep(rows, food.id, 999, 1))
    }
}

package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.LedgerCategory
import com.studioguu.nenkanyarikuri.domain.LedgerItem
import com.studioguu.nenkanyarikuri.ui.year.RowReorder
import com.studioguu.nenkanyarikuri.ui.year.TableRow
import com.studioguu.nenkanyarikuri.ui.year.categoryItemIds
import com.studioguu.nenkanyarikuri.ui.year.settleRowDrag
import com.studioguu.nenkanyarikuri.ui.year.withItemOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Moving a row of the yearly table by hand: only inside its category. */
class RowReorderTest {
    private val spend = LedgerCategory(1, "支出", CategoryType.EXPENSE, 0)
    private val save = LedgerCategory(2, "貯蓄", CategoryType.SAVING, 1)
    private fun item(id: Long, category: Long) = TableRow.Item(LedgerItem(id, "項目$id", category))

    private val rows: List<TableRow> = listOf(
        TableRow.CategoryTitle(spend), item(1, 1), item(2, 1), item(3, 1), TableRow.Subtotal(spend),
        TableRow.CategoryTitle(save), item(4, 2), item(5, 2), TableRow.Subtotal(save),
    )

    private fun ids(list: List<TableRow>) = list.filterIsInstance<TableRow.Item>().map { it.item.id }

    @Test
    fun aRowChangesPlacesPastTheMiddleOfItsNeighbour() {
        assertEquals(listOf(1L, 2L, 3L), settleRowDrag(listOf(1, 2, 3), 1, 20f, 48f).ids)
        val down = settleRowDrag(listOf(1, 2, 3), 1, 30f, 48f)
        assertEquals(listOf(2L, 1L, 3L), down.ids)
        assertEquals(-18f, down.offset, 0.001f)
        // Two rows in one go, and the other way.
        assertEquals(listOf(2L, 3L, 1L), settleRowDrag(listOf(1, 2, 3), 1, 100f, 48f).ids)
        assertEquals(listOf(3L, 1L, 2L), settleRowDrag(listOf(1, 2, 3), 3, -100f, 48f).ids)
    }

    @Test
    fun aRowStopsAtTheEndsOfItsList() {
        assertEquals(listOf(1L, 2L, 3L), settleRowDrag(listOf(1, 2, 3), 3, 500f, 48f).ids)
        assertEquals(listOf(1L, 2L, 3L), settleRowDrag(listOf(1, 2, 3), 1, -500f, 48f).ids)
    }

    @Test
    fun theOrderIsAppliedToOneCategoryOnly() {
        val moved = withItemOrder(rows, 1, listOf(3, 1, 2))
        assertEquals(listOf(3L, 1L, 2L, 4L, 5L), ids(moved))
        assertEquals(rows.map { it::class }, moved.map { it::class })
        // Items from outside the category cannot be mixed in.
        assertEquals(rows, withItemOrder(rows, 1, listOf(3, 1, 4)))
        assertEquals(listOf(1L, 2L, 3L), categoryItemIds(rows, 1))
        assertEquals(listOf(4L, 5L), categoryItemIds(rows, 2))
    }

    @Test
    fun draggingMovesAndLettingGoGivesTheNewOrderOfTheCategory() {
        val reorder = RowReorder()
        reorder.start(rows, 1, 1, 10f)
        reorder.drag(100f, 48f)
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L), ids(reorder.apply(rows)))
        assertEquals(listOf(2L, 3L, 1L), reorder.end())
        // Kept as shown until the stored order comes back.
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L), ids(reorder.apply(rows)))
    }

    @Test
    fun aRowDraggedBackToWhereItWasChangesNothing() {
        val reorder = RowReorder()
        reorder.start(rows, 2, 4, 0f)
        reorder.drag(60f, 48f)
        reorder.drag(-60f, 48f)
        assertNull(reorder.end())
    }

    @Test
    fun aCancelledDragPutsTheRowBack() {
        val reorder = RowReorder()
        reorder.start(rows, 1, 1, 0f)
        reorder.drag(100f, 48f)
        reorder.cancel()
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), ids(reorder.apply(rows)))
    }
}

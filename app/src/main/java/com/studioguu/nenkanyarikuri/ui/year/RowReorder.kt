package com.studioguu.nenkanyarikuri.ui.year

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.studioguu.nenkanyarikuri.domain.Rules

/** Where a dragged row stands after [settleRowDrag]: the ids in their order, and what is left of its offset. */
data class RowDragStep(val ids: List<Long>, val offset: Float)

/**
 * The row [id] of [ids] has been dragged [offset] pixels from where it lies. Past the middle of a
 * neighbour (all rows are [rowHeight] high) the two change places, and the offset is counted from
 * the new place, so that the row stays under the finger.
 */
fun settleRowDrag(ids: List<Long>, id: Long, offset: Float, rowHeight: Float): RowDragStep {
    var order = ids
    var left = offset
    var at = order.indexOf(id)
    if (at < 0 || rowHeight <= 0f) return RowDragStep(ids, offset)
    while (at < order.lastIndex && left > rowHeight / 2f) {
        order = Rules.move(order, at, at + 1)
        left -= rowHeight
        at++
    }
    while (at > 0 && left < -rowHeight / 2f) {
        order = Rules.move(order, at, at - 1)
        left += rowHeight
        at--
    }
    return RowDragStep(order, left)
}

/** The ids of the item rows of a category, in table order. */
fun categoryItemIds(rows: List<TableRow>, categoryId: Long): List<Long> =
    rows.filterIsInstance<TableRow.Item>().filter { it.item.categoryId == categoryId }.map { it.item.id }

/**
 * The ids of [categoryId]'s items once [id] has moved one place by [by] (-1 up, 1 down), inside its
 * category only; null where it cannot move (it is at that end). This is what "move up / down" of
 * screen readers does: the same order the drag leaves.
 */
fun movedOneStep(rows: List<TableRow>, categoryId: Long, id: Long, by: Int): List<Long>? {
    val ids = categoryItemIds(rows, categoryId)
    val at = ids.indexOf(id)
    val to = at + by
    if (at < 0 || to !in ids.indices) return null
    return Rules.move(ids, at, to)
}

/** [rows] with the item rows of [categoryId] put in the order of [ids]; every other row stays. */
fun withItemOrder(rows: List<TableRow>, categoryId: Long, ids: List<Long>): List<TableRow> {
    val items = rows.filterIsInstance<TableRow.Item>().filter { it.item.categoryId == categoryId }
        .associateBy { it.item.id }
    if (items.keys != ids.toSet()) return rows
    val queue = ArrayDeque(ids)
    return rows.map { if (it is TableRow.Item && it.item.categoryId == categoryId) items.getValue(queue.removeFirst()) else it }
}

/**
 * A row of the table being moved up and down by hand, inside its category only. The order shown
 * lives here until the stored one comes back (the state is made anew with each new ledger).
 */
@Stable
class RowReorder {
    var categoryId by mutableLongStateOf(NO_ID)
        private set
    var draggedId by mutableLongStateOf(NO_ID)
        private set

    /** How far the dragged row is from its place, in pixels. */
    var offset by mutableFloatStateOf(0f)
        private set

    /** Where the finger is, in the list's own pixels (0 at its top). */
    var finger by mutableFloatStateOf(0f)
        private set
    private var order by mutableStateOf<List<Long>>(emptyList())
    private var before: List<Long> = emptyList()

    val dragging: Boolean get() = draggedId != NO_ID

    fun apply(rows: List<TableRow>): List<TableRow> =
        if (categoryId == NO_ID) rows else withItemOrder(rows, categoryId, order)

    fun start(rows: List<TableRow>, categoryId: Long, id: Long, fingerY: Float) {
        // The order shown, so that a second move starts from the first.
        val shown = categoryItemIds(apply(rows), categoryId)
        this.categoryId = categoryId
        order = shown
        before = shown
        draggedId = id
        offset = 0f
        finger = fingerY
    }

    fun drag(dy: Float, rowHeight: Float) {
        if (!dragging) return
        finger += dy
        offset += dy
        settle(rowHeight)
    }

    /** The page moved under the finger by [by]: the row follows it. */
    fun scrolled(by: Float, rowHeight: Float) {
        if (!dragging) return
        offset += by
        settle(rowHeight)
    }

    private fun settle(rowHeight: Float) {
        val step = settleRowDrag(order, draggedId, offset, rowHeight)
        order = step.ids
        offset = step.offset
    }

    /** Lets go of the row; the new order of the category if it changed, else null. */
    fun end(): List<Long>? {
        draggedId = NO_ID
        offset = 0f
        return order.takeIf { it != before }
    }

    fun cancel() {
        draggedId = NO_ID
        offset = 0f
        order = before
    }

    private companion object {
        const val NO_ID = 0L
    }
}

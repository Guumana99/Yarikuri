package com.studioguu.nenkanyarikuri.ui.year

import com.studioguu.nenkanyarikuri.domain.formatAmount
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.SegmentedChoice
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.studioguu.nenkanyarikuri.ui.common.Note
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import com.studioguu.nenkanyarikuri.ui.common.autoScrollStep
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.ui.common.MOVABLE_YEARS
import com.studioguu.nenkanyarikuri.ui.common.DISABLED_ALPHA
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerData
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.theme.toneColors
import java.time.LocalDate
import kotlinx.coroutines.flow.first

// The least widths: the columns are widened to fill the screen (see tableColumns).
private val NAME_WIDTH = 132.dp
private val CELL_WIDTH = 92.dp
private val ROW_HEIGHT = 48.dp
private val TITLE_HEIGHT = 32.dp
private val DRAG_SHADOW = 6.dp
const val YEAR_EMPTY_HINT_TAG = "year_empty_hint"
const val YEAR_ADD_ITEM_TAG = "year_add_item"

private val SCROLL_EDGE = 72.dp
private val SCROLL_PER_FRAME = 10.dp

/** The test tag of the name of a row: tapping an item's name opens it for editing. */
fun nameTag(rowKey: String) = "name:$rowKey"

/** An item just added, told by what is unique about it: its category and name. */
data class NewItem(val categoryId: Long, val name: String)

/** The widths of the table's columns, in pixels. */
data class TableColumns(val name: Int, val cell: Int)

/**
 * As many whole columns as fit at [minCell] beside the name column, sharing the width that is there.
 * With a whole number of them in view, a table stopped on a column's edge cuts no figure in half at
 * either side, at its ends too.
 */
fun tableColumns(width: Int, minName: Int, minCell: Int): TableColumns {
    val space = (width - minName).coerceAtLeast(1)
    val count = (space / minCell).coerceAtLeast(1)
    val cell = space / count
    return TableColumns(name = width - cell * count, cell = cell)
}

private const val NONE = 0L
private const val NO_YEAR = 0

private class ColumnWidths(val name: Dp, val cell: Dp)

/** The test tag of a cell: the row's key and the month (0 for the total column). */
fun cellTag(rowKey: String, month: Int) = "cell:$rowKey:$month"

/** The test tag of a mode's button ("比較" is also the name of a tab). */
fun modeTag(mode: TableMode) = "mode:$mode"

/** The year as a table: items down, the twelve months and the total across. */
@Composable
fun YearScreen(
    data: LedgerData,
    today: LocalDate,
    viewModel: LedgerViewModel,
    /** Given where the title bar is left out (the device turned), so that settings stay in reach. */
    onOpenSettings: (() -> Unit)? = null,
    /** Given the year in view, which the new item's plan is to go into. */
    onAddItem: (Int) -> Unit = {},
    /** Given the item whose name was tapped. */
    onEditItem: (Long) -> Unit = {},
    /** Set to have this year's plan shown. */
    planRequested: Boolean = false,
    onPlanRequestTaken: () -> Unit = {},
    /** Brought into view once it is in the table. */
    reveal: NewItem? = null,
    onRevealed: () -> Unit = {},
) {
    val ledger = remember(data, today) { data.ledger(today) }
    var mode by rememberSaveable { mutableStateOf(TableMode.PLAN) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val year = ledger.currentMonth.year + offset
    val baseRows = remember(ledger) { tableRows(ledger) }
    // The order of a category while (and just after) a row of it is moved by hand.
    val reorder = remember(ledger) { RowReorder() }
    val rows = reorder.apply(baseRows)
    val across = rememberScrollState()
    var editingItem by rememberSaveable { mutableLongStateOf(NONE) }
    var editingMonth by rememberSaveable { mutableIntStateOf(1) }
    // A question closed without an answer stays closed until the year is opened again.
    var putOff by remember(year) { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(planRequested) {
        if (planRequested) {
            mode = TableMode.PLAN
            offset = 0
            onPlanRequestTaken()
        }
    }
    LaunchedEffect(reveal, rows) {
        if (reveal == null) return@LaunchedEffect
        val index = rows.indexOfFirst {
            it is TableRow.Item && it.item.categoryId == reveal.categoryId && it.item.name == reveal.name
        }
        if (index >= 0) {
            // With the row above it, to show where it went.
            listState.scrollToItem((index - 1).coerceAtLeast(0))
            onRevealed()
        }
    }
    // With no plan in the year yet, the planning mode says how to put one in.
    val noPlan = mode == TableMode.PLAN && rows.any { it is TableRow.Item } &&
        rows.none { row ->
            row is TableRow.Item && (1..12).any { ledger.cell(row.item.id, BudgetMonth(year, it)).plan != null }
        }

    val density = LocalDensity.current
    val rowHeight = with(density) { ROW_HEIGHT.toPx() }
    val latestBase by rememberUpdatedState(baseRows)
    val latestRows by rememberUpdatedState(rows)
    val haptic = LocalHapticFeedback.current
    // Held at an edge of the list, the dragged row makes the list scroll under it.
    val edge = with(density) { SCROLL_EDGE.toPx() }
    val speed = with(density) { SCROLL_PER_FRAME.toPx() }
    fun scrollStep(): Float =
        if (!reorder.dragging) 0f
        else autoScrollStep(reorder.finger, 0f, listState.layoutInfo.viewportSize.height.toFloat(), edge, speed)
    val atEdge by remember(reorder) { derivedStateOf { scrollStep() != 0f } }
    LaunchedEffect(reorder, atEdge) {
        while (atEdge && reorder.dragging) {
            withFrameNanos { }
            // The row stays under the finger: what the list moved is added to its offset.
            val moved = listState.scrollBy(scrollStep())
            if (moved != 0f) reorder.scrolled(moved, rowHeight)
        }
    }
    val rowDrag = remember(reorder) {
        RowDragActions(
            onStart = { row, y ->
                val top = listState.layoutInfo.visibleItemsInfo.find { it.key == row.key }?.offset ?: 0
                reorder.start(latestBase, row.item.categoryId, row.item.id, top + y)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onMove = { dy -> reorder.drag(dy, rowHeight) },
            onEnd = { reorder.end()?.let(viewModel::reorderItems) },
            onCancel = reorder::cancel,
            // "Move up / down" of screen readers: one place inside the category, saved like a drag.
            onStep = { row, by ->
                movedOneStep(latestRows, row.item.categoryId, row.item.id, by)?.let(viewModel::reorderItems)
            },
        )
    }

    Column(Modifier.fillMaxSize()) {
        Controls(
            mode,
            year,
            onMode = { mode = it },
            onPrevious = { if (year - 1 in MOVABLE_YEARS) offset-- },
            onNext = { if (year + 1 in MOVABLE_YEARS) offset++ },
            canPrevious = year - 1 in MOVABLE_YEARS,
            canNext = year + 1 in MOVABLE_YEARS,
            { onAddItem(year) },
            onOpenSettings,
        )
        if (noPlan) {
            Note(
                stringResource(R.string.year_empty_plan_hint),
                Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 4.dp).testTag(YEAR_EMPTY_HINT_TAG),
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val density = LocalDensity.current
            val columns = with(density) {
                tableColumns(constraints.maxWidth, NAME_WIDTH.roundToPx(), CELL_WIDTH.roundToPx())
            }
            val widths = with(density) { ColumnWidths(columns.name.toDp(), columns.cell.toDp()) }

            // This year opens with the current month in sight, one month before it.
            LaunchedEffect(year, columns) {
                val max = snapshotFlow { across.maxValue }.first { it != Int.MAX_VALUE }
                val target = if (year == ledger.currentMonth.year) (ledger.currentMonth.month - 2) * columns.cell else 0
                across.scrollTo(target.coerceIn(0, max))
            }

            Column(Modifier.fillMaxSize().tableDrag(across, listState, columns.cell, paused = { reorder.dragging })) {
                HeaderRow(ledger, year, across, widths)
                HorizontalDivider(color = AppTheme.colors.line)
                LazyColumn(Modifier.weight(1f).testTag("year_table"), state = listState) {
                    items(rows, key = { it.key }) { row ->
                        val order = (row as? TableRow.Item)?.let { categoryItemIds(rows, it.item.categoryId) }
                        val at = order?.indexOf((row as TableRow.Item).item.id) ?: -1
                        BodyRow(
                            ledger, row, mode, year, across, widths, reorder, rowDrag, onEditItem,
                            canMoveUp = at > 0,
                            canMoveDown = order != null && at in 0 until order.lastIndex,
                        ) { itemId, month ->
                            editingItem = itemId
                            editingMonth = month
                        }
                        // The dragged row has its own frame.
                        HorizontalDivider(color = AppTheme.colors.hairline)
                    }
                }
            }
        }
    }

    val item = ledger.items.find { it.id == editingItem }
    if (item != null && mode != TableMode.COMPARE) {
        val month = BudgetMonth(year, editingMonth)
        val title = stringResource(R.string.year_edit_title, item.name, year, month.month)
        val cell = ledger.cell(item.id, month)
        val close = { editingItem = NONE }
        if (mode == TableMode.PLAN) {
            PlanDialog(title, cell, { scope, amount -> viewModel.setPlan(item.id, month, scope, amount) }, close)
        } else {
            ActualDialog(
                title,
                cell,
                onSave = { viewModel.confirm(item.id, month, it) },
                onUnconfirm = { viewModel.unconfirm(item.id, month) },
                onDismiss = close,
            )
        }
    }

    if (!putOff && ledger.offersCopyInto(year, data.skippedYears, data.allItems)) {
        AlertDialog(
            onDismissRequest = { putOff = true },
            title = { Text(stringResource(R.string.copy_title)) },
            text = { Text(stringResource(R.string.copy_message, year - 1, year)) },
            confirmButton = {
                TextButton(onClick = {
                    putOff = true
                    viewModel.copyPlanInto(year)
                }) { Text(stringResource(R.string.copy_yes)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    putOff = true
                    viewModel.skipCopyInto(year)
                }) { Text(stringResource(R.string.copy_no)) }
            },
        )
    }
}

/** Side by side where there is room (the device turned), one under the other where not. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(
    mode: TableMode,
    year: Int,
    onMode: (TableMode) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    canPrevious: Boolean,
    canNext: Boolean,
    onAddItem: () -> Unit,
    onOpenSettings: (() -> Unit)?,
) {
    val colors = AppTheme.colors
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        SegmentedChoice(
            choices = TableMode.entries,
            selected = mode,
            label = {
                stringResource(
                    when (it) {
                        TableMode.PLAN -> R.string.year_mode_plan
                        TableMode.ACTUAL -> R.string.year_mode_actual
                        TableMode.COMPARE -> R.string.year_mode_compare
                    },
                )
            },
            onSelect = onMode,
            modifier = Modifier.widthIn(min = 280.dp).fillMaxWidth().align(Alignment.CenterVertically),
            tag = ::modeTag,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevious, enabled = canPrevious) {
                Icon(
                    ImageVector.vectorResource(R.drawable.ic_chevron_left),
                    stringResource(R.string.year_previous),
                    tint = if (canPrevious) colors.textSub else colors.textNone,
                )
            }
            Text(stringResource(R.string.year_value, year), style = AppTheme.text.amount.copy(fontWeight = FontWeight.Medium), color = colors.text)
            IconButton(onClick = onNext, enabled = canNext) {
                Icon(
                    ImageVector.vectorResource(R.drawable.ic_chevron_right),
                    stringResource(R.string.year_next),
                    tint = if (canNext) colors.textSub else colors.textNone,
                )
            }
            Spacer(Modifier.weight(1f))
            // In the planning mode only. Its place is held in the others, so that nothing else moves.
            val adding = mode == TableMode.PLAN
            TextButton(
                onClick = onAddItem,
                enabled = adding,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                modifier = if (adding) Modifier.testTag(YEAR_ADD_ITEM_TAG) else Modifier.alpha(0f).clearAndSetSemantics {},
            ) {
                Icon(ImageVector.vectorResource(R.drawable.ic_plus), contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.item_add), style = MaterialTheme.typography.labelLarge)
            }
            if (onOpenSettings != null) {
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, stringResource(R.string.settings_title), tint = colors.textSub)
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(ledger: Ledger, year: Int, across: ScrollState, widths: ColumnWidths) {
    Row(Modifier.height(TITLE_HEIGHT + 4.dp)) {
        NameCell(stringResource(R.string.year_item), widths.name, head = true)
        Row(Modifier.horizontalScroll(across)) {
            for (month in 1..12) {
                val current = BudgetMonth(year, month) == ledger.currentMonth
                HeadCell(stringResource(R.string.home_month, month), current, widths.cell)
            }
            HeadCell(stringResource(R.string.year_total), false, widths.cell)
        }
    }
}

/** A column's heading: faint; this month's has the accent colour as a line under it. */
@Composable
private fun HeadCell(text: String, current: Boolean, width: Dp) {
    val colors = AppTheme.colors
    Box(
        Modifier
            .width(width)
            .fillMaxHeight()
            .drawBehind {
                if (current) {
                    val line = 2.dp.toPx()
                    drawLine(colors.accent, Offset(0f, size.height - line / 2), Offset(size.width, size.height - line / 2), line)
                }
            }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (current) colors.text else colors.textFaint,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NameCell(
    text: String,
    width: Dp,
    bold: Boolean = false,
    head: Boolean = false,
    highlight: Boolean = false,
    color: Color = AppTheme.colors.text,
    modifier: Modifier = Modifier,
    /** A second line (an account's name), kept to one line and cut with an ellipsis. */
    second: String? = null,
    /** What a screen reader says for the two lines together. */
    description: String? = null,
) {
    val edge = AppTheme.colors.hairline
    Box(
        modifier
            .width(width)
            .fillMaxHeight()
            // A line where the months go under the names.
            .drawBehind {
                val line = 1.dp.toPx()
                drawLine(edge, Offset(size.width - line / 2, 0f), Offset(size.width - line / 2, size.height), line)
            }
            .padding(start = PAGE_PADDING, end = 8.dp),
        contentAlignment = if (head) Alignment.BottomStart else Alignment.CenterStart,
    ) {
        if (second != null) {
            Column(Modifier.semantics(mergeDescendants = true) { description?.let { contentDescription = it } }) {
                for (line in listOf(text, second)) {
                    Text(
                        line,
                        style = AppTheme.text.tableName,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (bold) FontWeight.SemiBold else null,
                        // The column says both lines at once; the lines themselves are not read again.
                        modifier = Modifier.semantics { invisibleToUser() },
                    )
                }
            }
            return@Box
        }
        Text(
            text,
            style = if (head) MaterialTheme.typography.labelSmall else AppTheme.text.tableName,
            color = if (head) AppTheme.colors.textFaint else color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (bold) FontWeight.SemiBold else null,
            modifier = if (head) Modifier.padding(bottom = 6.dp) else Modifier,
        )
    }
}

@Composable
private fun BodyRow(
    ledger: Ledger,
    row: TableRow,
    mode: TableMode,
    year: Int,
    across: ScrollState,
    widths: ColumnWidths,
    reorder: RowReorder,
    rowDrag: RowDragActions,
    onEditItem: (Long) -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: (Long, Int) -> Unit,
) {
    if (row is TableRow.CategoryTitle || row == TableRow.SummaryTitle) {
        // Not a band: a small heading in the accent colour, inside the table.
        val title = if (row is TableRow.CategoryTitle) row.category.name else stringResource(R.string.year_summary)
        Box(
            Modifier.fillMaxWidth().height(TITLE_HEIGHT + 8.dp).padding(start = PAGE_PADDING, end = 8.dp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Text(title, style = AppTheme.text.categoryHeading, maxLines = 1, modifier = Modifier.padding(bottom = 6.dp))
        }
        return
    }
    val name = when (row) {
        is TableRow.Item -> row.item.name
        is TableRow.Subtotal -> stringResource(R.string.year_subtotal)
        TableRow.Income -> stringResource(R.string.year_income)
        TableRow.Outflow -> stringResource(R.string.year_outflow)
        TableRow.Free -> ""
        is TableRow.Account -> stringResource(R.string.year_account_label)
        else -> ""
    }
    val accountName = (row as? TableRow.Account)?.account?.name
    val accountDescription = accountName?.let { stringResource(R.string.year_account, it) }
    val strong = row !is TableRow.Item
    val dragged = row is TableRow.Item && reorder.draggedId == row.item.id
    val shadow = with(LocalDensity.current) { DRAG_SHADOW.toPx() }
    val colors = AppTheme.colors
    val rowModifier = if (dragged) {
        // Lifted a little, over the rows around it: a lighter face with a thin accent edge.
        Modifier
            .zIndex(1f)
            .graphicsLayer {
                translationY = reorder.offset
                shadowElevation = shadow
            }
            .background(colors.surface)
            .border(1.dp, colors.accent)
    } else {
        Modifier
    }
    // An item's name opens the item; held, the row can be moved up and down (inside its category).
    val nameModifier = if (row is TableRow.Item) {
        Modifier.testTag(nameTag(row.key)).itemName(row, rowDrag, canMoveUp, canMoveDown) { onEditItem(row.item.id) }
    } else {
        Modifier
    }
    Row(rowModifier.height(ROW_HEIGHT)) {
        NameCell(
            name,
            widths.name,
            bold = strong && row !is TableRow.Subtotal,
            highlight = dragged,
            color = if (row is TableRow.Subtotal) colors.textSub else colors.text,
            modifier = nameModifier,
            second = accountName,
            description = accountDescription,
        )
        Row(Modifier.horizontalScroll(across)) {
            // Months 1..12, then 0 for the total.
            for (number in (1..12) + 0) {
                val month = if (number == 0) null else BudgetMonth(year, number)
                val view = cellView(ledger, row, mode, year, month)
                val edit = if (row is TableRow.Item && month != null && mode != TableMode.COMPARE) {
                    { onEdit(row.item.id, number) }
                } else {
                    null
                }
                ValueCell(view, current = month == ledger.currentMonth, row, widths.cell, cellTag(row.key, number), edit)
            }
        }
    }
}

@Composable
private fun ValueCell(
    view: CellView,
    current: Boolean,
    row: TableRow,
    width: Dp,
    tag: String,
    onClick: (() -> Unit)?,
) {
    val colors = AppTheme.colors
    val tone = toneColors(view.tone)
    val subtotal = row is TableRow.Subtotal
    val background = when {
        tone != null -> tone.ground
        current -> colors.currentColumn
        else -> Color.Transparent
    }
    val ink = when {
        tone != null -> tone.ink
        view.negative -> colors.bad
        view.faded -> colors.textFaint
        subtotal -> colors.textSub
        else -> colors.text
    }
    val text = when {
        view.notEntered -> stringResource(R.string.not_entered)
        // An empty cell says so with a dash, not with nothing.
        view.text.isEmpty() -> stringResource(R.string.none_mark)
        else -> view.text
    }
    val empty = view.text.isEmpty() && !view.notEntered
    val figures = AppTheme.text
    Column(
        Modifier
            .width(width)
            .fillMaxHeight()
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(tag)
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center,
    ) {
        // Ten digits, their commas and a sign still fit, in smaller type.
        val base = when {
            subtotal -> figures.amountSmall
            text.length > 11 -> figures.amountLong
            else -> figures.amountTable
        }
        Text(
            text,
            color = if (empty) colors.textNone else ink,
            style = if (view.notEntered) MaterialTheme.typography.bodySmall.copy(color = colors.textFaint) else base,
            fontWeight = if (row !is TableRow.Item && !subtotal) FontWeight.SemiBold else null,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
        )
        val under = view.percent?.let { stringResource(R.string.year_percent, formatAmount(it)) }
            ?: if (view.unplanned) stringResource(R.string.year_unplanned) else null
        if (under != null) {
            Text(under, style = figures.underNote, color = tone?.ink ?: colors.textSub, maxLines = 1)
        }
    }
}

/** What a hand moving a row does, in the pixels of the list. */
class RowDragActions(
    val onStart: (TableRow.Item, Float) -> Unit,
    val onMove: (Float) -> Unit,
    val onEnd: () -> Unit,
    val onCancel: () -> Unit,
    /** A screen reader's "move up" (-1) or "move down" (1) of an item's name: one place, saved at once. */
    val onStep: (TableRow.Item, Int) -> Unit = { _, _ -> },
)

/**
 * The name of an item row: a tap opens it, and holding then moving takes the row along. Tapping is
 * done here and not with a click modifier, which would take the long press for its own; the click
 * action is kept in the semantics for screen readers.
 */
private fun Modifier.itemName(
    row: TableRow.Item,
    drag: RowDragActions,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onTap: () -> Unit,
): Modifier = composed {
    val up = stringResource(R.string.year_move_up)
    val down = stringResource(R.string.year_move_down)
    this
    .semantics {
        onClick { onTap(); true }
        // Only inside the category, and not past its ends: the same as the long-press drag.
        customActions = buildList {
            if (canMoveUp) add(CustomAccessibilityAction(up) { drag.onStep(row, -1); true })
            if (canMoveDown) add(CustomAccessibilityAction(down) { drag.onStep(row, 1); true })
        }
    }
    .pointerInput(row.item.id) { detectTapGestures(onTap = { onTap() }) }
    .pointerInput(row.item.id, drag) {
        detectDragGesturesAfterLongPress(
            onDragStart = { start -> drag.onStart(row, start.y) },
            onDrag = { change, amount ->
                change.consume()
                drag.onMove(amount.y)
            },
            onDragEnd = { drag.onEnd() },
            onDragCancel = { drag.onCancel() },
        )
    }
}

package com.studioguu.nenkanyarikuri.ui.year

import com.studioguu.nenkanyarikuri.domain.formatDifference
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

private val NAME_WIDTH = 112.dp
private val CELL_WIDTH = 92.dp
private val ROW_HEIGHT = 48.dp
private val TITLE_HEIGHT = 32.dp
const val YEAR_EMPTY_HINT_TAG = "year_empty_hint"

private const val NONE = 0L
private const val NO_YEAR = 0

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
) {
    val ledger = remember(data, today) { data.ledger(today) }
    var mode by rememberSaveable { mutableStateOf(TableMode.PLAN) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val year = ledger.currentMonth.year + offset
    val rows = remember(ledger) { tableRows(ledger) }
    val across = rememberScrollState()
    var editingItem by rememberSaveable { mutableLongStateOf(NONE) }
    var editingMonth by rememberSaveable { mutableIntStateOf(1) }
    // A question closed without an answer stays closed until the year is opened again.
    var putOff by remember(year) { mutableStateOf(false) }

    // This year opens with the current month in sight, one month before it.
    val cellPixels = with(LocalDensity.current) { CELL_WIDTH.roundToPx() }
    LaunchedEffect(year) {
        val max = snapshotFlow { across.maxValue }.first { it != Int.MAX_VALUE }
        val target = if (year == ledger.currentMonth.year) (ledger.currentMonth.month - 2) * cellPixels else 0
        across.scrollTo(target.coerceIn(0, max))
    }

    val listState = rememberLazyListState()
    // With no plan in the year yet, the planning mode says how to put one in.
    val noPlan = mode == TableMode.PLAN && rows.any { it is TableRow.Item } &&
        rows.none { row ->
            row is TableRow.Item && (1..12).any { ledger.cell(row.item.id, BudgetMonth(year, it)).plan != null }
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
            onOpenSettings,
        )
        if (noPlan) {
            Note(
                stringResource(R.string.year_empty_plan_hint),
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).testTag(YEAR_EMPTY_HINT_TAG),
            )
        }
        Column(Modifier.weight(1f).tableDrag(across, listState)) {
            HeaderRow(ledger, year, across)
            HorizontalDivider()
            LazyColumn(Modifier.weight(1f).testTag("year_table"), state = listState) {
                items(rows, key = { it.key }) { row ->
                    BodyRow(ledger, row, mode, year, across) { itemId, month ->
                        editingItem = itemId
                        editingMonth = month
                    }
                    HorizontalDivider()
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
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun Controls(
    mode: TableMode,
    year: Int,
    onMode: (TableMode) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    canPrevious: Boolean,
    canNext: Boolean,
    onOpenSettings: (() -> Unit)?,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.width(280.dp).align(Alignment.CenterVertically)) {
            TableMode.entries.forEach { choice ->
                val label = when (choice) {
                    TableMode.PLAN -> R.string.year_mode_plan
                    TableMode.ACTUAL -> R.string.year_mode_actual
                    TableMode.COMPARE -> R.string.year_mode_compare
                }
                SegmentedButton(
                    selected = mode == choice,
                    onClick = { onMode(choice) },
                    shape = SegmentedButtonDefaults.itemShape(choice.ordinal, TableMode.entries.size),
                    modifier = Modifier.testTag(modeTag(choice)),
                ) { Text(stringResource(label)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious, enabled = canPrevious) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.year_previous))
            }
            Text(stringResource(R.string.year_value, year), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onNext, enabled = canNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.year_next))
            }
        }
        if (onOpenSettings != null) {
            IconButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.CenterVertically)) {
                Icon(Icons.Filled.Settings, stringResource(R.string.settings_title))
            }
        }
    }
}

@Composable
private fun HeaderRow(ledger: Ledger, year: Int, across: ScrollState) {
    Row(Modifier.height(TITLE_HEIGHT)) {
        NameCell(stringResource(R.string.year_item), bold = true)
        Row(Modifier.horizontalScroll(across)) {
            for (month in 1..12) {
                val current = BudgetMonth(year, month) == ledger.currentMonth
                HeadCell(stringResource(R.string.home_month, month), current)
            }
            HeadCell(stringResource(R.string.year_total), false)
        }
    }
}

@Composable
private fun HeadCell(text: String, current: Boolean) {
    Box(
        Modifier
            .width(CELL_WIDTH)
            .fillMaxHeight()
            .background(if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NameCell(text: String, bold: Boolean = false) {
    Box(
        Modifier.width(NAME_WIDTH).fillMaxHeight().padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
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
    onEdit: (Long, Int) -> Unit,
) {
    if (row is TableRow.CategoryTitle || row == TableRow.SummaryTitle) {
        val title = if (row is TableRow.CategoryTitle) row.category.name else stringResource(R.string.year_summary)
        Box(
            Modifier
                .fillMaxWidth()
                .height(TITLE_HEIGHT)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
        }
        return
    }
    val name = when (row) {
        is TableRow.Item -> row.item.name
        is TableRow.Subtotal -> stringResource(R.string.year_subtotal)
        TableRow.Income -> stringResource(R.string.year_income)
        TableRow.Outflow -> stringResource(R.string.year_outflow)
        TableRow.Free -> ""
        is TableRow.Account -> stringResource(R.string.year_account, row.account.name)
        else -> ""
    }
    val strong = row !is TableRow.Item
    Row(Modifier.height(ROW_HEIGHT)) {
        NameCell(name, bold = strong)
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
                ValueCell(view, current = month == ledger.currentMonth, strong, cellTag(row.key, number), edit)
            }
        }
    }
}

@Composable
private fun ValueCell(view: CellView, current: Boolean, strong: Boolean, tag: String, onClick: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val tone = toneColors(view.tone)
    val background = when {
        tone != null -> tone.ground
        current -> colors.primary.copy(alpha = 0.12f)
        else -> colors.surface
    }
    val ink = when {
        tone != null -> tone.ink
        view.negative -> colors.error
        view.faded -> colors.onSurface.copy(alpha = DISABLED_ALPHA)
        else -> colors.onSurface
    }
    val text = when {
        view.notEntered -> stringResource(R.string.not_entered)
        else -> view.text
    }
    Column(
        Modifier
            .width(CELL_WIDTH)
            .fillMaxHeight()
            .background(background)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .testTag(tag)
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.Center,
    ) {
        if (text.isNotEmpty()) {
            Text(
                text,
                color = ink,
                // Ten digits, their commas and a sign still fit, in smaller type.
                fontSize = if (text.length > 11) 11.sp else 13.sp,
                fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
            )
        }
        val under = view.percent?.let { stringResource(R.string.year_percent, formatDifference(it)) }
            ?: if (view.unplanned) stringResource(R.string.year_unplanned) else null
        if (under != null) {
            Text(under, fontSize = 11.sp, lineHeight = 13.sp, color = tone?.ink ?: colors.onSurfaceVariant, maxLines = 1)
        }
    }
}

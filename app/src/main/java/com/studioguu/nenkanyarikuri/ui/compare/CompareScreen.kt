package com.studioguu.nenkanyarikuri.ui.compare

import com.studioguu.nenkanyarikuri.domain.formatDifference
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.ui.common.DISABLED_ALPHA
import com.studioguu.nenkanyarikuri.ui.common.MOVABLE_YEARS
import com.studioguu.nenkanyarikuri.ui.common.MonthStepper
import com.studioguu.nenkanyarikuri.ui.common.canMove
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.Stepper
import com.studioguu.nenkanyarikuri.ui.common.swipeToMove
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerData
import com.studioguu.nenkanyarikuri.ui.theme.toneColors
import com.studioguu.nenkanyarikuri.ui.year.TableRow
import com.studioguu.nenkanyarikuri.ui.year.tableRows
import java.time.LocalDate

const val COMPARE_LIST_TAG = "compare_list"

/** The test tag of a line, by the row's key. */
fun compareTag(rowKey: String) = "compare:$rowKey"

/** The test tags of the month / year buttons. */
fun spanTag(byYear: Boolean) = if (byYear) "span:year" else "span:month"

private val PERCENT_WIDTH = 60.dp

/**
 * Plan against actual, for a month or a year, upright: each item's name over its four figures, in
 * the order of the yearly table.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CompareScreen(data: LedgerData, today: LocalDate) {
    val ledger = remember(data, today) { data.ledger(today) }
    var byYear by rememberSaveable { mutableStateOf(false) }
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    var yearOffset by rememberSaveable { mutableIntStateOf(0) }
    val month = ledger.currentMonth.plusMonths(monthOffset.toLong())
    val year = ledger.currentMonth.year + yearOffset
    val months = if (byYear) Ledger.monthsOf(year) else listOf(month)
    val rows = remember(ledger) { tableRows(ledger) }
    fun canMove(by: Int) = if (byYear) year + by in MOVABLE_YEARS else month.canMove(by)
    fun move(by: Int) {
        if (!canMove(by)) return
        if (byYear) yearOffset += by else monthOffset += by
    }
    val previous: () -> Unit = { move(-1) }
    val next: () -> Unit = { move(1) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .swipeToMove(onPrevious = previous, onNext = next)
            .testTag(COMPARE_LIST_TAG),
    ) {
        item(key = "controls") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SingleChoiceSegmentedButtonRow(Modifier.width(220.dp)) {
                    listOf(false, true).forEachIndexed { index, choice ->
                        SegmentedButton(
                            selected = byYear == choice,
                            onClick = { byYear = choice },
                            shape = SegmentedButtonDefaults.itemShape(index, 2),
                            modifier = Modifier.testTag(spanTag(choice)),
                        ) { Text(stringResource(if (choice) R.string.compare_by_year else R.string.compare_by_month)) }
                    }
                }
                if (byYear) {
                    Stepper(
                        title = stringResource(R.string.year_value, year),
                        note = null,
                        previousLabel = stringResource(R.string.year_previous),
                        nextLabel = stringResource(R.string.year_next),
                        onPrevious = previous,
                        onNext = next,
                        canPrevious = canMove(-1),
                        canNext = canMove(1),
                    )
                } else {
                    MonthStepper(ledger.period, month, onPrevious = previous, onNext = next)
                }
                if (if (byYear) yearOffset != 0 else monthOffset != 0) {
                    TextButton(onClick = { if (byYear) yearOffset = 0 else monthOffset = 0 }) {
                        Text(stringResource(if (byYear) R.string.compare_back_to_year else R.string.home_back_to_current))
                    }
                }
                Note(stringResource(R.string.compare_note), Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                Note(stringResource(R.string.compare_sign_note), Modifier.padding(horizontal = 16.dp))
            }
        }
        stickyHeader(key = "columns") {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                    ColumnName(R.string.compare_plan)
                    ColumnName(R.string.compare_actual)
                    ColumnName(R.string.compare_difference)
                    Note(stringResource(R.string.compare_percent), Modifier.width(PERCENT_WIDTH).padding(start = 12.dp))
                }
                HorizontalDivider()
            }
        }
        items(rows, key = { it.key }) { row ->
            when (row) {
                is TableRow.CategoryTitle -> Title(row.category.name)
                TableRow.SummaryTitle -> Title(stringResource(R.string.year_summary))
                else -> {
                    Line(rowName(row), compareLine(ledger, row, months), strong = row !is TableRow.Item, compareTag(row.key))
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun rowName(row: TableRow): String = when (row) {
    is TableRow.Item -> row.item.name
    is TableRow.Subtotal -> stringResource(R.string.year_subtotal)
    TableRow.Income -> stringResource(R.string.year_income)
    TableRow.Outflow -> stringResource(R.string.year_outflow)
    TableRow.Free -> ""
    is TableRow.Account -> stringResource(R.string.year_account, row.account.name)
    is TableRow.CategoryTitle, TableRow.SummaryTitle -> ""
}

@Composable
private fun RowScope.ColumnName(text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f),
    )
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

@Composable
private fun Line(name: String, line: CompareLine, strong: Boolean, tag: String) {
    val colors = MaterialTheme.colorScheme
    val tone = toneColors(line.tone)
    val ink = tone?.ink ?: colors.onSurface
    val faint = ink.copy(alpha = DISABLED_ALPHA)
    val none = stringResource(R.string.none_mark)
    val weight = if (strong) FontWeight.Bold else FontWeight.Normal
    Column(
        Modifier
            .fillMaxWidth()
            .background(tone?.ground ?: colors.surface)
            .testTag(tag)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(name, color = ink, fontWeight = weight, fontSize = 14.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Figure(line.plan ?: none, if (line.plan == null) faint else ink, weight)
            val actual = line.actual ?: when {
                line.notEntered -> stringResource(R.string.not_entered)
                else -> none
            }
            Figure(actual, if (line.actual == null) faint else ink, weight)
            Figure(line.difference ?: none, if (line.difference == null) faint else ink, weight)
            val percent = line.percent?.let { stringResource(R.string.year_percent, formatDifference(it)) }
                ?: if (line.unplanned) stringResource(R.string.year_unplanned) else none
            Text(
                percent,
                color = if (line.percent == null && !line.unplanned) faint else ink,
                fontSize = 12.sp,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(PERCENT_WIDTH),
            )
        }
    }
}

@Composable
private fun RowScope.Figure(text: String, color: Color, weight: FontWeight) {
    Text(
        text,
        color = color,
        // Ten digits, their commas and a sign still fit, in smaller type.
        fontSize = if (text.length > 11) 11.sp else 13.sp,
        fontWeight = weight,
        textAlign = TextAlign.End,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.weight(1f),
    )
}

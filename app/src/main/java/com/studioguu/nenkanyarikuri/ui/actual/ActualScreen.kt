package com.studioguu.nenkanyarikuri.ui.actual

import com.studioguu.nenkanyarikuri.domain.CategoryType
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import com.studioguu.nenkanyarikuri.ui.common.AddButton
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.PrimaryButton
import com.studioguu.nenkanyarikuri.ui.common.QuietButton
import com.studioguu.nenkanyarikuri.ui.common.ScreenTitle
import com.studioguu.nenkanyarikuri.ui.common.SmallHeading
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Cell
import com.studioguu.nenkanyarikuri.domain.LedgerItem
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.formatYen
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.DISABLED_ALPHA
import com.studioguu.nenkanyarikuri.ui.common.MonthStepper
import com.studioguu.nenkanyarikuri.ui.common.canMove
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.common.swipeToMove
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerData
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerViewModel
import com.studioguu.nenkanyarikuri.ui.settings.ItemEditor
import com.studioguu.nenkanyarikuri.ui.settings.SettingsUiState
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import com.studioguu.nenkanyarikuri.ui.year.ActualDialog
import java.time.LocalDate

const val ACTUAL_LIST_TAG = "actual_list"
const val CONFIRM_ALL_TAG = "confirm_all"

/** The test tag of an item's row (name and amount; the check box has its own description). */
fun actualRowTag(itemId: Long) = "actual:$itemId"

private const val NONE = 0L

/**
 * Entering what a month actually came to: every item with its plan, confirmed one by one or all
 * that are left at their plans.
 *
 * @param requestedMonth a month (yyyyMM) to show, asked for from another screen.
 */
@Composable
fun ActualScreen(
    data: LedgerData,
    today: LocalDate,
    viewModel: LedgerViewModel,
    settingsState: SettingsUiState?,
    settingsViewModel: SettingsViewModel,
    requestedMonth: Int?,
    onRequestTaken: () -> Unit,
) {
    val ledger = remember(data, today) { data.ledger(today) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = ledger.currentMonth.plusMonths(offset.toLong())
    var editing by rememberSaveable { mutableLongStateOf(NONE) }
    var unchecking by rememberSaveable { mutableLongStateOf(NONE) }
    var askingAll by rememberSaveable { mutableStateOf(false) }
    var adding by rememberSaveable { mutableStateOf(false) }
    // The item just added, found by its category and name once the lists have it.
    var addedCategory by rememberSaveable { mutableLongStateOf(NONE) }
    var addedName by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(requestedMonth) {
        if (requestedMonth != null) {
            offset = ledger.currentMonth.monthsUntil(BudgetMonth.fromKey(requestedMonth))
            adding = false
            onRequestTaken()
        }
    }
    LaunchedEffect(data.items, addedName) {
        val added = data.items.find { it.categoryId == addedCategory && it.name == addedName } ?: return@LaunchedEffect
        addedName = ""
        editing = added.id
    }

    if (adding && settingsState != null) {
        val close = { adding = false }
        BackHandler(onBack = close)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
                ScreenTitle(stringResource(R.string.actual_add_title))
            }
            ItemEditor(
                state = settingsState,
                viewModel = settingsViewModel,
                itemId = null,
                onDone = close,
                // The first category for expenses, or failing that one that is not for income.
                startCategory = settingsState.categories.run {
                    firstOrNull { c -> c.type == CategoryType.EXPENSE }
                        ?: firstOrNull { c -> !c.type.isIncome }
                }?.id,
                onAdded = {
                    addedCategory = it.categoryId
                    addedName = Rules.normalizeName(it.name)
                },
            )
        }
        return
    }

    val remaining = ledger.planToConfirm(month)
    LazyColumn(
        Modifier
            .fillMaxSize()
            .swipeToMove(onPrevious = { if (month.canMove(-1)) offset-- }, onNext = { if (month.canMove(1)) offset++ })
            .testTag(ACTUAL_LIST_TAG),
    ) {
        item(key = "head") {
            Column {
                MonthStepper(ledger.period, month, onPrevious = { if (month.canMove(-1)) offset-- }, onNext = { if (month.canMove(1)) offset++ })
                if (offset != 0) {
                    QuietButton(
                        stringResource(R.string.home_back_to_current),
                        onClick = { offset = 0 },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                }
                Column(Modifier.padding(horizontal = PAGE_PADDING, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.actual_remaining, remaining.size), style = MaterialTheme.typography.titleMedium)
                    PrimaryButton(
                        stringResource(R.string.actual_confirm_all),
                        onClick = { askingAll = true },
                        enabled = remaining.isNotEmpty(),
                        modifier = Modifier.testTag(CONFIRM_ALL_TAG),
                    )
                    if (remaining.isEmpty()) Note(stringResource(R.string.actual_nothing_left))
                }
            }
        }
        ledger.categories.forEach { category ->
            val shown = ledger.shownItemsOf(category.id)
            item(key = "category:${category.id}") {
                Column {
                    SmallHeading(category.name, Modifier.padding(top = 16.dp))
                    HorizontalDivider(Modifier.padding(horizontal = PAGE_PADDING), color = AppTheme.colors.line)
                    if (shown.isEmpty()) Note(stringResource(R.string.item_none), Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp))
                }
            }
            items(shown, key = { "item:${it.id}" }) { item ->
                val cell = ledger.cell(item.id, month)
                ActualRow(
                    item,
                    cell,
                    onOpen = { editing = item.id },
                    onCheck = { checked ->
                        when {
                            checked -> viewModel.confirm(item.id, month, cell.plan ?: 0L)
                            // Taking back what only repeats the plan loses nothing; anything else is asked about.
                            cell.actual == (cell.plan ?: 0L) -> viewModel.unconfirm(item.id, month)
                            else -> unchecking = item.id
                        }
                    },
                )
                HorizontalDivider(Modifier.padding(horizontal = PAGE_PADDING), color = AppTheme.colors.hairline)
            }
        }
        item(key = "add") {
            AddButton(
                stringResource(R.string.actual_add_unplanned),
                onClick = { adding = true },
                modifier = Modifier.padding(horizontal = PAGE_PADDING, vertical = 24.dp),
            )
        }
    }

    ledger.items.find { it.id == editing }?.let { item ->
        ActualDialog(
            title = stringResource(R.string.year_edit_title, item.name, month.year, month.month),
            cell = ledger.cell(item.id, month),
            onSave = { viewModel.confirm(item.id, month, it) },
            onUnconfirm = { viewModel.unconfirm(item.id, month) },
            onDismiss = { editing = NONE },
        )
    }
    ledger.items.find { it.id == unchecking }?.let { item ->
        ConfirmDialog(
            title = stringResource(R.string.actual_unconfirm),
            message = stringResource(R.string.actual_unconfirm_message, formatYen(ledger.cell(item.id, month).actual ?: 0L)),
            confirm = stringResource(R.string.actual_unconfirm),
            onConfirm = { viewModel.unconfirm(item.id, month) },
            onDismiss = { unchecking = NONE },
        )
    }
    if (askingAll) {
        ConfirmDialog(
            title = stringResource(R.string.actual_confirm_all),
            message = stringResource(R.string.actual_confirm_all_message, remaining.size),
            confirm = stringResource(R.string.actual_confirm_all_action),
            onConfirm = { viewModel.confirmAll(month, remaining) },
            onDismiss = { askingAll = false },
        )
    }
}

@Composable
private fun ActualRow(item: LedgerItem, cell: Cell, onOpen: () -> Unit, onCheck: (Boolean) -> Unit) {
    val check = stringResource(R.string.actual_check, item.name)
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = cell.isConfirmed,
            onCheckedChange = onCheck,
            colors = CheckboxDefaults.colors(
                checkedColor = AppTheme.colors.accent,
                checkmarkColor = AppTheme.colors.onAccent,
                uncheckedColor = AppTheme.colors.inputBorder,
            ),
            modifier = Modifier.semantics { contentDescription = check },
        )
        Row(
            Modifier
                .weight(1f)
                .clickable(onClick = onOpen)
                .testTag(actualRowTag(item.id))
                .padding(top = 10.dp, bottom = 10.dp, end = PAGE_PADDING, start = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.text)
                Note(
                    cell.plan?.let { stringResource(R.string.actual_plan, formatYen(it)) }
                        ?: stringResource(R.string.actual_no_plan),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                // Not confirmed yet: the plan, faint, in the place of the amount to come.
                Text(
                    (cell.actual ?: cell.plan)?.let(::formatYen) ?: stringResource(R.string.none_mark),
                    style = AppTheme.text.amount.copy(fontWeight = FontWeight.Medium),
                    color = AppTheme.colors.text,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = if (cell.isConfirmed) Modifier else Modifier.alpha(DISABLED_ALPHA),
                )
                Note(stringResource(if (cell.isConfirmed) R.string.actual_confirmed else R.string.actual_unconfirmed))
            }
        }
    }
}

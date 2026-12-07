package com.studioguu.nenkanyarikuri.ui.data

import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.ui.settings.typeText
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.csv.AllData
import com.studioguu.nenkanyarikuri.domain.csv.CSV_YEARS
import com.studioguu.nenkanyarikuri.domain.csv.CsvError
import com.studioguu.nenkanyarikuri.domain.csv.CsvProblem
import com.studioguu.nenkanyarikuri.domain.csv.CsvRead
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.common.Stepper
import java.time.format.DateTimeFormatter

const val IMPORT_BUTTON_TAG = "import_button"
const val IMPORT_LIST_TAG = "import_list"

/** How many errors are listed; the rest are counted. */
const val SHOWN_ERRORS = 20

/** How many names of each kind are listed. */
private const val SHOWN_NAMES = 50

/** What taking in the file read would do, and the button that does it. */
@Composable
fun ImportScreen(viewModel: DataViewModel, onGone: () -> Unit) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val current = session
    if (current == null) {
        // The process was ended and started again: the file has to be picked anew.
        LaunchedEffect(Unit) { onGone() }
        return
    }
    ImportPreview(
        current,
        busy = busy,
        onYear = viewModel::chooseYear,
        onType = viewModel::chooseType,
        onImport = viewModel::import,
    )
}

@Composable
fun ImportPreview(
    session: ImportSession,
    busy: Boolean,
    onYear: (Int) -> Unit,
    onType: (String, CategoryType) -> Unit,
    onImport: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    val read = session.read
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag(IMPORT_LIST_TAG)) {
            when (read) {
                is CsvRead.Table -> {
                    line { Heading(stringResource(R.string.import_form, stringResource(R.string.export_form_table))) }
                    errorList(session.errors)
                    table(session, onYear, onType)
                }
                is CsvRead.Everything -> {
                    line { Heading(stringResource(R.string.import_form, stringResource(R.string.export_form_all))) }
                    read.writtenAt?.let {
                        val time = it.format(DateTimeFormatter.ofPattern("yyyy年M月d日 H:mm"))
                        line { Body(stringResource(R.string.import_written_at, time)) }
                    }
                    line { Warning() }
                    errorList(session.errors)
                    everything(read.data, session.current)
                }
                is CsvRead.Unreadable -> errorList(session.errors)
            }
        }
        HorizontalDivider()
        if (session.errors.isEmpty() && session.tablePlan?.isEmpty == true) {
            Note(stringResource(R.string.import_nothing), Modifier.padding(start = 16.dp, top = 8.dp))
        }
        Button(
            onClick = { confirming = true },
            enabled = session.canImport && !busy,
            modifier = Modifier.fillMaxWidth().padding(16.dp).testTag(IMPORT_BUTTON_TAG),
        ) { Text(stringResource(R.string.import_action)) }
    }
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.import_title),
            message = if (read is CsvRead.Table) {
                stringResource(R.string.import_confirm_table, session.year)
            } else {
                stringResource(R.string.import_confirm_all)
            },
            confirm = stringResource(R.string.import_action),
            onConfirm = onImport,
            onDismiss = { confirming = false },
        )
    }
}

private fun LazyListScope.line(content: @Composable () -> Unit) = item { content() }

private fun LazyListScope.errorList(errors: List<CsvError>) {
    if (errors.isEmpty()) return
    line {
        Text(
            stringResource(R.string.import_errors, errors.size),
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
    }
    items(errors.take(SHOWN_ERRORS)) { Body(errorText(it), error = true) }
    if (errors.size > SHOWN_ERRORS) {
        line { Body(stringResource(R.string.import_error_more, errors.size - SHOWN_ERRORS), error = true) }
    }
}

@Composable
private fun errorText(error: CsvError): String {
    val message = stringResource(error.problem.message(), error.detail)
    val line = error.line ?: return message
    return stringResource(R.string.import_error_line, line, message)
}

@OptIn(ExperimentalMaterial3Api::class)
private fun LazyListScope.table(
    session: ImportSession,
    onYear: (Int) -> Unit,
    onType: (String, CategoryType) -> Unit,
) {
    val plan = session.tablePlan ?: return
    val file = (session.read as CsvRead.Table).file
    line { SectionHeader(stringResource(R.string.import_year)) }
    line {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Stepper(
                title = stringResource(R.string.year_value, session.year),
                note = null,
                previousLabel = stringResource(R.string.year_previous),
                nextLabel = stringResource(R.string.year_next),
                onPrevious = { if (session.year > CSV_YEARS.first) onYear(session.year - 1) },
                onNext = { if (session.year < CSV_YEARS.last) onYear(session.year + 1) },
                canPrevious = session.year > CSV_YEARS.first,
                canNext = session.year < CSV_YEARS.last,
            )
        }
    }
    line { SectionHeader(stringResource(R.string.import_counts)) }
    line { Body(stringResource(R.string.import_compare_items) + "：" + stringResource(R.string.count_items, file.lines.map { it.category to it.item }.distinct().size)) }
    line { Body(stringResource(R.string.import_amounts, plan.writes.size, plan.planned, plan.entered)) }
    line { Body(stringResource(R.string.import_added, plan.added)) }
    line { Body(stringResource(R.string.import_overwritten, plan.overwritten, plan.changed)) }
    line { Note(stringResource(R.string.import_confirms_note), Modifier.padding(horizontal = 16.dp)) }

    line { SectionHeader(stringResource(R.string.import_new)) }
    if (plan.newAccounts.isEmpty() && plan.newCategories.isEmpty() && plan.newItems.isEmpty()) {
        line { Body(stringResource(R.string.import_new_none)) }
    }
    names(plan.newAccounts) { Body(stringResource(R.string.import_new_account, it)) }
    // Every new category is listed: each has its type to be chosen.
    items(plan.newCategories) { name ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.import_new_category, name))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                CategoryType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = session.typeOf(name) == type,
                        onClick = { onType(name, type) },
                        shape = SegmentedButtonDefaults.itemShape(index, CategoryType.entries.size),
                        // No tick: the four words need the width.
                        icon = {},
                    ) { Text(typeText(type), maxLines = 1, softWrap = false) }
                }
            }
        }
    }
    names(plan.newItems) { item ->
        val account = item.account?.let { stringResource(R.string.import_item_account, it) }
            ?: stringResource(R.string.import_item_no_account)
        Body(stringResource(R.string.import_new_item, item.category, item.name, account))
    }

    if (plan.keptAccounts.isNotEmpty()) {
        line { SectionHeader(stringResource(R.string.import_kept_title)) }
        names(plan.keptAccounts) {
            val current = it.current ?: stringResource(R.string.item_no_account)
            Body(stringResource(R.string.import_kept, it.category, it.item, current, it.inFile))
        }
    }
}

private fun LazyListScope.everything(data: AllData, current: AllData) {
    line { SectionHeader(stringResource(R.string.import_contents)) }
    count(R.string.import_compare_accounts, current.accounts.size, data.accounts.size)
    count(R.string.import_compare_categories, current.categories.size, data.categories.size)
    count(R.string.import_compare_items, current.items.size, data.items.size)
    count(R.string.import_compare_plans, current.amounts.count { !it.isActual }, data.amounts.count { !it.isActual })
    count(R.string.import_compare_actuals, current.amounts.count { it.isActual }, data.amounts.count { it.isActual })
    count(R.string.import_compare_skipped, current.skippedYears.size, data.skippedYears.size)

    val before = current.amounts.map { listOf(it.category, it.item, it.month, it.isActual) }.toSet()
    val after = data.amounts.map { listOf(it.category, it.item, it.month, it.isActual) }.toSet()
    line { Body(stringResource(R.string.import_replaced, after.count { it in before })) }
    line { Body(stringResource(R.string.import_lost, before.count { it !in after })) }

    val accounts = data.accounts.map { it.name } - current.accounts.map { it.name }.toSet()
    val categories = data.categories.map { it.name } - current.categories.map { it.name }.toSet()
    val known = current.items.map { it.category to it.name }.toSet()
    val newItems = data.items.filter { (it.category to it.name) !in known }
    line { SectionHeader(stringResource(R.string.import_new)) }
    if (accounts.isEmpty() && categories.isEmpty() && newItems.isEmpty()) {
        line { Body(stringResource(R.string.import_new_none)) }
    }
    names(accounts) { Body(stringResource(R.string.import_new_account, it)) }
    names(categories) { Body(stringResource(R.string.import_new_category, it)) }
    names(newItems) { item ->
        val account = item.account?.let { stringResource(R.string.import_item_account, it) }
            ?: stringResource(R.string.import_item_no_account)
        Body(stringResource(R.string.import_new_item, item.category, item.name, account))
    }
}

private fun LazyListScope.count(@StringRes label: Int, now: Int, then: Int) =
    line { Body(stringResource(R.string.import_compare, stringResource(label), now, then)) }

private fun <T> LazyListScope.names(list: List<T>, content: @Composable (T) -> Unit) {
    items(list.take(SHOWN_NAMES)) { content(it) }
    if (list.size > SHOWN_NAMES) line { Body(stringResource(R.string.import_more, list.size - SHOWN_NAMES)) }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
    )
}

@Composable
private fun Body(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}

@Composable
private fun Warning() {
    Card(
        Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.import_replaces),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(R.string.import_replaces_note), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@StringRes
private fun CsvProblem.message(): Int = when (this) {
    CsvProblem.TOO_LARGE -> R.string.csv_too_large
    CsvProblem.UNKNOWN_ENCODING -> R.string.csv_unknown_encoding
    CsvProblem.UNCLOSED_QUOTE -> R.string.csv_unclosed_quote
    CsvProblem.UNREADABLE -> R.string.csv_unreadable
    CsvProblem.NEWER_VERSION -> R.string.csv_newer_version
    CsvProblem.BAD_VERSION -> R.string.csv_bad_version
    CsvProblem.UNKNOWN_FORM -> R.string.csv_unknown_form
    CsvProblem.BAD_HEADER -> R.string.csv_bad_header
    CsvProblem.NO_HEADER -> R.string.csv_no_header
    CsvProblem.TOO_MANY_COLUMNS -> R.string.csv_too_many_columns
    CsvProblem.UNKNOWN_ROW_TYPE -> R.string.csv_unknown_row_type
    CsvProblem.UNKNOWN_KIND -> R.string.csv_unknown_kind
    CsvProblem.BAD_CHOICE -> R.string.csv_bad_choice
    CsvProblem.BAD_ORDER -> R.string.csv_bad_order
    CsvProblem.MISSING_SETTINGS -> R.string.csv_missing_settings
    CsvProblem.DUPLICATE_SETTINGS -> R.string.csv_duplicate_settings
    CsvProblem.AMOUNT_NOT_NUMBER -> R.string.csv_amount_not_number
    CsvProblem.AMOUNT_NEGATIVE -> R.string.csv_amount_negative
    CsvProblem.AMOUNT_TOO_LARGE -> R.string.csv_amount_too_large
    CsvProblem.NAME_EMPTY -> R.string.csv_name_empty
    CsvProblem.NAME_TOO_LONG -> R.string.csv_name_too_long
    CsvProblem.NAME_DUPLICATE -> R.string.csv_name_duplicate
    CsvProblem.ACCOUNT_LIMIT -> R.string.csv_account_limit
    CsvProblem.BAD_MONTH -> R.string.csv_bad_month
    CsvProblem.BAD_YEAR -> R.string.csv_bad_year
    CsvProblem.NO_INCOME_CATEGORY -> R.string.csv_no_income_category
    CsvProblem.UNKNOWN_CATEGORY -> R.string.csv_unknown_category
    CsvProblem.UNKNOWN_ACCOUNT -> R.string.csv_unknown_account
    CsvProblem.UNKNOWN_ITEM -> R.string.csv_unknown_item
    CsvProblem.CARD_NEEDS_ACCOUNT -> R.string.csv_card_needs_account
    CsvProblem.CARD_ON_INCOME -> R.string.csv_card_on_income
    CsvProblem.DUPLICATE_AMOUNT -> R.string.csv_duplicate_amount
    CsvProblem.ACCOUNT_CONFLICT -> R.string.csv_account_conflict
}

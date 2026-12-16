package com.studioguu.nenkanyarikuri.ui.data

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.csv.CsvForm
import com.studioguu.nenkanyarikuri.ui.common.ChoiceField
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.RadioRow
import com.studioguu.nenkanyarikuri.ui.common.SettingRow

/** The first question of an export: which form, and for the table which year. */
@Composable
fun ExportFormDialog(years: ExportYears, onChosen: (ExportRequest) -> Unit, onDismiss: () -> Unit) {
    // Only years with amounts can be written as a table; without any there is only the other form.
    val initial = years.initial
    var form by rememberSaveable { mutableStateOf(if (initial == null) CsvForm.ALL else CsvForm.TABLE) }
    var year by rememberSaveable { mutableIntStateOf(initial ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_export)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                RadioRow(
                    stringResource(R.string.export_form_table),
                    selected = form == CsvForm.TABLE,
                    enabled = initial != null,
                    onSelect = { form = CsvForm.TABLE },
                )
                Note(
                    stringResource(
                        if (initial == null) R.string.export_form_table_none else R.string.export_form_table_note,
                    ),
                )
                if (form == CsvForm.TABLE) {
                    ChoiceField(
                        label = stringResource(R.string.export_year),
                        selected = year,
                        choices = years.years,
                        text = { stringResource(R.string.year_value, it) },
                        onChoose = { year = it },
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                }
                RadioRow(
                    stringResource(R.string.export_form_all),
                    selected = form == CsvForm.ALL,
                    onSelect = { form = CsvForm.ALL },
                )
                Note(stringResource(R.string.export_form_all_note))
            }
        },
        confirmButton = {
            TextButton(onClick = { onChosen(ExportRequest(form, year)) }) {
                Text(stringResource(R.string.export_next))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** The second question: where the file goes. */
@Composable
fun ExportTargetDialog(onSave: () -> Unit, onShare: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_target_title)) },
        text = {
            Column {
                SettingRow(
                    stringResource(R.string.export_to_file),
                    summary = stringResource(R.string.export_to_file_note),
                    onClick = onSave,
                )
                SettingRow(
                    stringResource(R.string.export_share),
                    summary = stringResource(R.string.export_share_note),
                    onClick = onShare,
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

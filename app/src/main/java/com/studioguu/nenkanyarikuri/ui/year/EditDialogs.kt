package com.studioguu.nenkanyarikuri.ui.year

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.Cell
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.formatYen
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.NumberField
import com.studioguu.nenkanyarikuri.ui.common.RadioRow

private const val AMOUNT_DIGITS = 10

/** Typing a plan and how far it reaches. Saved empty, it takes the plan of that range away. */
@Composable
fun PlanDialog(title: String, cell: Cell, onSave: (PlanScope, Long?) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(cell.plan?.toString().orEmpty()) }
    var scope by rememberSaveable { mutableStateOf(PlanScope.THIS_MONTH) }
    val amount = Rules.parseAmount(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NumberField(text, { text = it }, stringResource(R.string.plan_amount), AMOUNT_DIGITS)
                PlanScope.entries.forEach { choice ->
                    val label = when (choice) {
                        PlanScope.THIS_MONTH -> R.string.plan_scope_month
                        PlanScope.TO_DECEMBER -> R.string.plan_scope_to_december
                        PlanScope.WHOLE_YEAR -> R.string.plan_scope_year
                    }
                    RadioRow(stringResource(label), selected = scope == choice) { scope = choice }
                }
                Note(stringResource(R.string.plan_blank_note))
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isEmpty() || amount != null,
                onClick = {
                    onSave(scope, amount)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Typing an actual amount, which confirms; or taking a confirmation back. */
@Composable
fun ActualDialog(
    title: String,
    cell: Cell,
    onSave: (Long) -> Unit,
    onUnconfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // Still to be confirmed, the plan is offered: only what differs needs typing.
    var text by rememberSaveable { mutableStateOf((cell.actual ?: cell.plan)?.toString().orEmpty()) }
    val amount = Rules.parseAmount(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(text, { text = it }, stringResource(R.string.actual_amount), AMOUNT_DIGITS)
                Note(
                    cell.plan?.let { stringResource(R.string.actual_plan_note, formatYen(it)) }
                        ?: stringResource(R.string.actual_no_plan_note),
                )
                Note(stringResource(R.string.actual_confirm_note))
                if (cell.isConfirmed) {
                    OutlinedButton(
                        onClick = {
                            onUnconfirm()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.actual_unconfirm)) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount != null,
                onClick = {
                    amount?.let(onSave)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

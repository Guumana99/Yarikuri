package com.studioguu.nenkanyarikuri.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.DeleteButton
import com.studioguu.nenkanyarikuri.ui.common.AddButton
import com.studioguu.nenkanyarikuri.ui.common.FaceRow
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.NameDialog
import com.studioguu.nenkanyarikuri.ui.common.NoticeDialog
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.ReorderableColumn
import com.studioguu.nenkanyarikuri.ui.common.message

private const val NONE = -1L
private const val NEW = 0L

/** The accounts: add, rename, reorder, delete; also the second step of the first-run setup. */
@Composable
fun AccountsSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(NONE) }
    var deleting by rememberSaveable { mutableStateOf(NONE) }

    Column(Modifier.fillMaxWidth()) {
        Note(stringResource(R.string.account_note), Modifier.padding(horizontal = PAGE_PADDING, vertical = 4.dp))
        Note(stringResource(R.string.account_note_example), Modifier.padding(horizontal = PAGE_PADDING))
        if (state.accounts.isEmpty()) {
            Note(stringResource(R.string.account_empty), Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        ReorderableColumn(
            state.accounts,
            id = { it.id },
            onReorder = viewModel::reorderAccounts,
            onTap = { editing = it.id },
        ) { account ->
            FaceRow(
                title = account.name,
                name = account.name,
                summary = stringResource(R.string.account_linked, state.items.count { it.accountId == account.id }),
                onEdit = { editing = account.id },
                rowClickable = false,
                trailing = { DeleteButton(account.name) { deleting = account.id } },
            )
        }
        if (state.accounts.size > 1) {
            Note(stringResource(R.string.reorder_hint), Modifier.padding(horizontal = PAGE_PADDING))
        }
        val canAdd = Rules.canAddAccount(state.accounts.size)
        AddButton(
            stringResource(R.string.account_add),
            onClick = { editing = NEW },
            enabled = canAdd,
            modifier = Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp),
        )
        if (!canAdd) Note(stringResource(R.string.account_limit), Modifier.padding(horizontal = PAGE_PADDING))
    }

    val edited = state.accounts.find { it.id == editing }
    if (editing == NEW || edited != null) {
        NameDialog(
            title = stringResource(if (edited == null) R.string.account_add else R.string.account_rename),
            label = stringResource(R.string.account_name),
            initial = edited?.name.orEmpty(),
            taken = state.accounts.filter { it.id != editing }.map { it.name },
            onConfirm = { name, onResult ->
                if (edited == null) viewModel.addAccount(name, onResult)
                else viewModel.renameAccount(edited.id, name, onResult)
            },
            onDismiss = { editing = NONE },
        )
    }

    state.accounts.find { it.id == deleting }?.let { account ->
        val linked = state.items.filter { it.accountId == account.id }
        // Cards count even while the card feature hides them: their account must not vanish.
        val refusal = Rules.accountDeleteError(linked.count { it.isCard })
        if (refusal != null) {
            // With the feature off the cards are out of sight, so the way to them is spelled out.
            val reason = if (state.settings.cardEnabled) refusal.message() else R.string.error_account_has_cards_off
            NoticeDialog(stringResource(reason), onDismiss = { deleting = NONE })
        } else {
            ConfirmDialog(
                title = stringResource(R.string.account_delete_title, account.name),
                message = stringResource(R.string.account_delete_message, linked.size),
                confirm = stringResource(R.string.action_delete),
                onConfirm = {
                    viewModel.deleteAccount(account.id) { error ->
                        if (error != null) Toast.makeText(context, error.message(), Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { deleting = NONE },
            )
        }
    }
}

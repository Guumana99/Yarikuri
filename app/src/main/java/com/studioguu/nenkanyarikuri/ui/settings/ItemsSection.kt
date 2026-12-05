package com.studioguu.nenkanyarikuri.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.data.local.ItemEntity
import com.studioguu.nenkanyarikuri.ui.common.EditButton
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.ReorderableColumn
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.common.SettingRow

private const val INACTIVE_ALPHA = 0.6f

/** The items by category. Cards are left out while the card feature is off. */
@Composable
fun ItemsSection(state: SettingsUiState, viewModel: SettingsViewModel, onAdd: () -> Unit, onEdit: (Long) -> Unit) {
    var showInactive by rememberSaveable { mutableStateOf(false) }
    val cardEnabled = state.settings.cardEnabled

    Column(Modifier.fillMaxWidth()) {
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.item_add))
        }
        val inactiveLabel = stringResource(R.string.item_show_inactive)
        SettingRow(
            title = inactiveLabel,
            trailing = {
                Switch(
                    checked = showInactive,
                    onCheckedChange = { showInactive = it },
                    modifier = Modifier.semantics { contentDescription = inactiveLabel },
                )
            },
        )
        val hiddenCards = if (cardEnabled) 0 else state.items.count { it.isCard }
        if (hiddenCards > 0) {
            Note(stringResource(R.string.item_cards_hidden, hiddenCards), Modifier.padding(horizontal = 16.dp))
        }
        state.categories.forEach { category ->
            SectionHeader(category.name)
            val shown = state.itemsIn(category.id)
                .filter { (showInactive || it.isActive) && (cardEnabled || !it.isCard) }
            if (shown.isEmpty()) Note(stringResource(R.string.item_none), Modifier.padding(horizontal = 16.dp))
            ReorderableColumn(shown, id = { it.id }, onReorder = viewModel::reorderItems) { item ->
                ItemRow(state, item, onEdit)
            }
        }
        Note(stringResource(R.string.reorder_hint), Modifier.padding(16.dp))
    }
}

@Composable
fun ItemRow(state: SettingsUiState, item: ItemEntity, onEdit: (Long) -> Unit) {
    val parts = listOfNotNull(
        state.accounts.find { it.id == item.accountId }?.name,
        stringResource(R.string.item_card).takeIf { item.isCard && state.settings.cardEnabled },
        stringResource(R.string.item_inactive).takeUnless { item.isActive },
    )
    SettingRow(
        title = item.name,
        summary = parts.joinToString("・").ifEmpty { null },
        // Faint, but still open to editing: that is how it is put back into use.
        modifier = if (item.isActive) Modifier else Modifier.alpha(INACTIVE_ALPHA),
        trailing = { EditButton(item.name) { onEdit(item.id) } },
    )
}

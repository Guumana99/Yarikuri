package com.studioguu.nenkanyarikuri.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.studioguu.nenkanyarikuri.data.isIncome
import com.studioguu.nenkanyarikuri.data.local.CategoryDirection
import com.studioguu.nenkanyarikuri.data.local.CategoryEntity
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.DeleteButton
import com.studioguu.nenkanyarikuri.ui.common.EditButton
import com.studioguu.nenkanyarikuri.ui.common.NameDialog
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.RadioRow
import com.studioguu.nenkanyarikuri.ui.common.ReorderableColumn
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.common.message

private const val NONE = -1L
private const val NEW = 0L

@Composable
fun directionText(direction: CategoryDirection): String = stringResource(
    when (direction) {
        CategoryDirection.INCOME -> R.string.direction_income
        CategoryDirection.OUTFLOW -> R.string.direction_outflow
    },
)

@Composable
fun CategoriesSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(NONE) }
    var deleting by rememberSaveable { mutableStateOf(NONE) }

    Column(Modifier.fillMaxWidth()) {
        ReorderableColumn(state.categories, id = { it.id }, onReorder = viewModel::reorderCategories) { category ->
            val count = state.itemsIn(category.id).size
            val deleteError = Rules.categoryDeleteError(count, category.isIncome, state.incomeCategories.size)
            SettingRow(
                title = category.name,
                summary = stringResource(R.string.category_detail, directionText(category.direction), count),
                note = deleteError?.let { stringResource(it.message()) },
                trailing = {
                    EditButton(category.name) { editing = category.id }
                    DeleteButton(category.name, enabled = deleteError == null) { deleting = category.id }
                },
            )
        }
        Note(stringResource(R.string.reorder_hint), Modifier.padding(horizontal = 16.dp))
        OutlinedButton(
            onClick = { editing = NEW },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text(stringResource(R.string.category_add))
        }
    }

    val edited = state.categories.find { it.id == editing }
    if (editing == NEW || edited != null) {
        CategoryDialog(state, viewModel, edited, onDismiss = { editing = NONE })
    }

    state.categories.find { it.id == deleting }?.let { category ->
        ConfirmDialog(
            title = stringResource(R.string.category_delete_title, category.name),
            message = null,
            confirm = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deleteCategory(category.id) { error ->
                    if (error != null) Toast.makeText(context, error.message(), Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { deleting = NONE },
        )
    }
}

@Composable
private fun CategoryDialog(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    edited: CategoryEntity?,
    onDismiss: () -> Unit,
) {
    var direction by rememberSaveable { mutableStateOf(edited?.direction ?: CategoryDirection.OUTFLOW) }
    val locked = edited?.let {
        Rules.directionChangeError(state.itemsIn(it.id).size, it.isIncome, state.incomeCategories.size)
    }
    NameDialog(
        title = stringResource(if (edited == null) R.string.category_add else R.string.category_edit),
        label = stringResource(R.string.category_name),
        initial = edited?.name.orEmpty(),
        taken = state.categories.filter { it.id != edited?.id }.map { it.name },
        onConfirm = { name, onResult ->
            if (edited == null) viewModel.addCategory(name, direction, onResult)
            else viewModel.updateCategory(edited.id, name, direction, onResult)
        },
        onDismiss = onDismiss,
        extra = {
            CategoryDirection.entries.forEach { choice ->
                RadioRow(directionText(choice), selected = direction == choice, enabled = locked == null) {
                    direction = choice
                }
            }
            if (locked != null) Note(stringResource(locked.message()))
        },
    )
}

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
import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.data.local.CategoryEntity
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.DeleteButton
import com.studioguu.nenkanyarikuri.ui.common.AddButton
import com.studioguu.nenkanyarikuri.ui.common.FaceRow
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.NameDialog
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.RadioRow
import com.studioguu.nenkanyarikuri.ui.common.ReorderableColumn
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.common.message

private const val NONE = -1L
private const val NEW = 0L

@Composable
fun typeText(type: CategoryType): String = stringResource(
    when (type) {
        CategoryType.INCOME -> R.string.type_income
        CategoryType.EXPENSE -> R.string.type_expense
        CategoryType.SAVING -> R.string.type_saving
        CategoryType.INVESTMENT -> R.string.type_investment
    },
)

@Composable
fun CategoriesSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    var editing by rememberSaveable { mutableStateOf(NONE) }
    var deleting by rememberSaveable { mutableStateOf(NONE) }

    Column(Modifier.fillMaxWidth()) {
        ReorderableColumn(
            state.categories,
            id = { it.id },
            onReorder = viewModel::reorderCategories,
            onTap = { editing = it.id },
        ) { category ->
            val count = state.itemsIn(category.id).size
            val deleteError = Rules.categoryDeleteError(count, category.isIncome, state.incomeCategories.size)
            FaceRow(
                title = category.name,
                name = category.name,
                summary = stringResource(R.string.category_detail, typeText(category.type), count),
                note = deleteError?.let { stringResource(it.message()) },
                onEdit = { editing = category.id },
                rowClickable = false,
                trailing = { DeleteButton(category.name, enabled = deleteError == null) { deleting = category.id } },
            )
        }
        Note(stringResource(R.string.reorder_hint), Modifier.padding(horizontal = PAGE_PADDING))
        AddButton(
            stringResource(R.string.category_add),
            onClick = { editing = NEW },
            modifier = Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp),
        )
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
    var type by rememberSaveable { mutableStateOf(edited?.type ?: CategoryType.EXPENSE) }
    // Why each type cannot be chosen, where it cannot.
    val locked = CategoryType.entries.associateWith { choice ->
        edited?.let {
            Rules.typeChangeError(state.itemsIn(it.id).size, it.type, choice, state.incomeCategories.size)
        }
    }
    NameDialog(
        title = stringResource(if (edited == null) R.string.category_add else R.string.category_edit),
        label = stringResource(R.string.category_name),
        initial = edited?.name.orEmpty(),
        taken = state.categories.filter { it.id != edited?.id }.map { it.name },
        onConfirm = { name, onResult ->
            if (edited == null) viewModel.addCategory(name, type, onResult)
            else viewModel.updateCategory(edited.id, name, type, onResult)
        },
        onDismiss = onDismiss,
        extra = {
            Note(stringResource(R.string.category_type))
            CategoryType.entries.forEach { choice ->
                RadioRow(typeText(choice), selected = type == choice, enabled = locked[choice] == null) {
                    type = choice
                }
            }
            locked.values.firstOrNull { it != null }?.let { Note(stringResource(it.message())) }
        },
    )
}

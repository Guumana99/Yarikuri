package com.studioguu.nenkanyarikuri.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.SaveError

private val MENU_MAX_HEIGHT = 336.dp

/** How faint something that cannot be chosen is drawn. */
const val DISABLED_ALPHA = 0.38f

@StringRes
fun SaveError.message(): Int = when (this) {
    SaveError.NAME_EMPTY -> R.string.error_name_empty
    SaveError.NAME_TOO_LONG -> R.string.error_name_too_long
    SaveError.NAME_DUPLICATE -> R.string.error_name_duplicate
    SaveError.ACCOUNT_LIMIT -> R.string.account_limit
    SaveError.ACCOUNT_HAS_CARDS -> R.string.error_account_has_cards
    SaveError.CATEGORY_HAS_ITEMS -> R.string.error_category_has_items
    SaveError.CATEGORY_DIRECTION_LOCKED -> R.string.error_direction_locked
    SaveError.LAST_INCOME_CATEGORY -> R.string.error_last_income
    SaveError.ITEM_HAS_AMOUNTS -> R.string.error_item_has_amounts
    SaveError.CARD_NEEDS_ACCOUNT -> R.string.error_card_needs_account
    SaveError.CARD_ON_INCOME -> R.string.error_card_on_income
    SaveError.AMOUNT_OUT_OF_RANGE -> R.string.error_amount
    SaveError.NOT_FOUND -> R.string.error_not_found
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

/** A small line under something, such as why it cannot be chosen. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

/**
 * A row of a list. Disabled, it is drawn faint and does nothing; [note] stays readable, as it
 * says why.
 */
@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    note: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val click = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(click)
            .semantics(mergeDescendants = onClick != null) { if (!enabled) disabled() }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Column(if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (summary != null) Note(summary)
            }
            if (note != null) Note(note)
        }
        trailing?.invoke()
    }
}

@Composable
fun RadioRow(
    text: String,
    selected: Boolean,
    enabled: Boolean = true,
    description: String? = null,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(end = 12.dp))
        Column(if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA)) {
            Text(text)
            if (description != null) Note(description)
        }
    }
}

/** A button showing the chosen value, with the choices in a menu under it. */
@Composable
fun <T> ChoiceField(
    label: String,
    selected: T,
    choices: List<T>,
    text: @Composable (T) -> String,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Note(label)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(text(selected), modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = label)
            }
            // Held low: a long menu (the start days) otherwise runs under the bottom of the screen,
            // out of reach of its last entries.
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                modifier = Modifier.heightIn(max = MENU_MAX_HEIGHT),
            ) {
                choices.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(text(choice)) },
                        onClick = {
                            open = false
                            onChoose(choice)
                        },
                    )
                }
            }
        }
    }
}

/** Digits only; the caller reads it with [Rules.parseAmount]. */
@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxDigits: Int,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onValueChange(typed.filter { it in '0'..'9' }.take(maxDigits)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Asks for a name (and whatever [extra] adds). OK is off while the name cannot be saved, with the
 * reason under the field; [onConfirm] still may be refused by the saving side.
 *
 * @param taken the names already used, not counting [initial].
 */
@Composable
fun NameDialog(
    title: String,
    label: String,
    initial: String,
    taken: Collection<String>,
    onConfirm: (name: String, onResult: (SaveError?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    extra: @Composable () -> Unit = {},
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    var refused by remember { mutableStateOf<SaveError?>(null) }
    var saving by remember { mutableStateOf(false) }
    val error = Rules.nameError(name, taken)
    // An empty field that has not been touched needs no complaint.
    val shown = refused ?: error.takeUnless { it == SaveError.NAME_EMPTY && name == initial }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        refused = null
                    },
                    label = { Text(label) },
                    singleLine = true,
                    isError = shown != null,
                    supportingText = shown?.let { { Text(stringResource(it.message())) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                extra()
            }
        },
        confirmButton = {
            TextButton(
                enabled = error == null && !saving,
                onClick = {
                    saving = true
                    onConfirm(name) { result ->
                        saving = false
                        if (result == null) onDismiss() else refused = result
                    }
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Says why something was not done. */
@Composable
fun NoticeDialog(message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) } },
    )
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = message?.let { { Text(it) } },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** The pencil at the end of a row; [name] says which row, for screen readers and tests. */
@Composable
fun EditButton(name: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Filled.Edit, stringResource(R.string.label_with_name, stringResource(R.string.action_edit), name))
    }
}

@Composable
fun DeleteButton(name: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(Icons.Filled.Delete, stringResource(R.string.label_with_name, stringResource(R.string.action_delete), name))
    }
}

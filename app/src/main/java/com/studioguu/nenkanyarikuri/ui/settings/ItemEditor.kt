package com.studioguu.nenkanyarikuri.ui.settings

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.isIncome
import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.MonthPeriod
import com.studioguu.nenkanyarikuri.domain.PlanInput
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.SaveError
import com.studioguu.nenkanyarikuri.ui.common.ChoiceField
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.PrimaryButton
import com.studioguu.nenkanyarikuri.ui.common.appFieldColors
import com.studioguu.nenkanyarikuri.ui.theme.AppShapes
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import com.studioguu.nenkanyarikuri.ui.common.NumberField
import com.studioguu.nenkanyarikuri.ui.common.RadioRow
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.common.message
import java.time.LocalDate

private const val NO_ACCOUNT = 0L
private const val AMOUNT_DIGITS = 10

/** Test tags of the editor's fields. */
const val ITEM_NAME_TAG = "item_name"
const val ITEM_AMOUNT_TAG = "item_amount"
const val ITEM_SAVE_TAG = "item_save"

/** What the account of an item is for: money drawn from it, or (saving, investing) put into it. */
@StringRes
fun accountFieldLabel(type: CategoryType, isCard: Boolean): Int =
    if (isCard || type == CategoryType.EXPENSE) R.string.item_account_debit else R.string.item_account_deposit

/**
 * Adding an item (with its planned amounts) or changing one.
 *
 * @param itemId null to add.
 * @param incomeOnly offers only the income categories (the first-run setup).
 * @param startCategory the category a new item starts in.
 * @param onAdded told what was added, just before [onDone].
 * @param planYear the year a new item's planned amounts go into; null for the current one.
 */
@Composable
fun ItemEditor(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    itemId: Long?,
    onDone: () -> Unit,
    incomeOnly: Boolean = false,
    startCategory: Long? = null,
    onAdded: (ItemDraft) -> Unit = {},
    planYear: Int? = null,
    today: LocalDate = LocalDate.now(),
) {
    val item = itemId?.let { id -> state.items.find { it.id == id } }
    // Gone (just deleted): the screen is about to close.
    if (itemId != null && item == null) return
    val categories = if (incomeOnly) state.incomeCategories else state.categories
    val context = LocalContext.current

    var name by rememberSaveable { mutableStateOf(item?.name.orEmpty()) }
    var chosenCategory by rememberSaveable { mutableLongStateOf(item?.categoryId ?: startCategory ?: 0L) }
    var chosenAccount by rememberSaveable { mutableLongStateOf(item?.accountId ?: NO_ACCOUNT) }
    var card by rememberSaveable { mutableStateOf(item?.isCard ?: false) }
    var active by rememberSaveable { mutableStateOf(item?.isActive ?: true) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var everyMonth by rememberSaveable { mutableStateOf(true) }
    // The chosen months as bits 1..12.
    var monthBits by rememberSaveable { mutableIntStateOf(0) }
    var refused by remember { mutableStateOf<SaveError?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val category = categories.find { it.id == chosenCategory } ?: categories.firstOrNull() ?: return
    val accountId = chosenAccount.takeIf { id -> state.accounts.any { it.id == id } }
    // Income is never a card.
    val isCard = card && !category.isIncome
    val year = planYear ?: remember(state.settings.monthRule, today) {
        MonthPeriod(state.settings.monthRule).budgetMonthOf(today).year
    }
    val months = (1..12).filter { monthBits and (1 shl it) != 0 }.toSet()
    val amount = Rules.parseAmount(amountText)

    val nameError = Rules.nameError(name, state.itemsIn(category.id).filter { it.id != itemId }.map { it.name })
    val cardError = Rules.cardError(isCard, accountId, category.isIncome)
    val amountError = SaveError.AMOUNT_OUT_OF_RANGE.takeIf { item == null && amountText.isNotEmpty() && amount == null }
    val needsMonths = item == null && amount != null && !everyMonth && months.isEmpty()
    val blocker = nameError ?: cardError ?: amountError

    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // A name not typed yet is reason enough for the button being off, without a complaint.
        val shownNameError = nameError.takeUnless { it == SaveError.NAME_EMPTY && item == null && name.isEmpty() }
        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                refused = null
            },
            label = { Text(stringResource(R.string.item_name)) },
            singleLine = true,
            shape = AppShapes.input,
            colors = appFieldColors(),
            textStyle = MaterialTheme.typography.bodyLarge,
            isError = shownNameError != null,
            supportingText = shownNameError?.let { { Text(stringResource(it.message())) } },
            modifier = Modifier.fillMaxWidth().testTag(ITEM_NAME_TAG),
        )
        ChoiceField(
            label = stringResource(R.string.item_category),
            selected = category,
            choices = categories,
            text = { it.name },
            onChoose = {
                chosenCategory = it.id
                refused = null
            },
        )
        // Income is not sent to an account (it is not part of the sums), so none is asked for.
        if (!category.isIncome) {
            val none = stringResource(R.string.item_no_account)
            ChoiceField(
                label = stringResource(accountFieldLabel(category.type, isCard)),
                selected = accountId ?: NO_ACCOUNT,
                choices = listOf(NO_ACCOUNT) + state.accounts.map { it.id },
                text = { id -> state.accounts.find { it.id == id }?.name ?: none },
                onChoose = {
                    chosenAccount = it
                    refused = null
                },
            )
            if (cardError == SaveError.CARD_NEEDS_ACCOUNT) Note(stringResource(cardError.message()))
        }

        if (state.settings.cardEnabled && !category.isIncome) {
            val label = stringResource(R.string.item_card)
            // With no account to pay from, a card cannot be made (but can still be unmade).
            val canSwitch = state.accounts.isNotEmpty() || isCard
            SettingRow(
                title = label,
                note = stringResource(
                    if (canSwitch) R.string.item_card_account_note else R.string.item_card_no_accounts,
                ),
                enabled = canSwitch,
                inset = 0.dp,
                trailing = {
                    Switch(
                        checked = isCard,
                        enabled = canSwitch,
                        onCheckedChange = { card = it },
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                },
            )
        }

        if (item != null) {
            val label = stringResource(R.string.item_active)
            SettingRow(
                title = label,
                inset = 0.dp,
                trailing = {
                    Switch(
                        checked = active,
                        onCheckedChange = { active = it },
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                },
            )
        } else {
            Text(stringResource(R.string.plan_title, year), style = MaterialTheme.typography.titleMedium)
            NumberField(
                amountText,
                { amountText = it },
                stringResource(R.string.plan_amount),
                AMOUNT_DIGITS,
                Modifier.testTag(ITEM_AMOUNT_TAG),
            )
            RadioRow(stringResource(R.string.plan_every_month), selected = everyMonth) { everyMonth = true }
            RadioRow(stringResource(R.string.plan_selected_months), selected = !everyMonth) { everyMonth = false }
            if (!everyMonth) {
                MonthButtons(months, onToggle = { monthBits = monthBits xor (1 shl it) })
            }
        }

        val reason = refused ?: amountError
        if (reason != null) Note(stringResource(reason.message()))
        if (needsMonths) Note(stringResource(R.string.plan_choose_months))
        PrimaryButton(
            text = stringResource(R.string.action_save),
            enabled = blocker == null && !needsMonths && !saving,
            onClick = {
                saving = true
                // An income item keeps the account it had (hidden, not unlinked).
                val savedAccount = if (category.isIncome) item?.accountId else accountId
                val draft = ItemDraft(name, category.id, savedAccount, isCard, active)
                val result: SaveResult = { error ->
                    saving = false
                    if (error == null) {
                        if (item == null) onAdded(draft)
                        onDone()
                    } else {
                        refused = error
                    }
                }
                if (item == null) {
                    val plan = amount?.let {
                        if (everyMonth) PlanInput.EveryMonth(it, year) else PlanInput.SelectedMonths(it, year, months)
                    }
                    viewModel.addItem(draft, plan, result)
                } else {
                    viewModel.updateItem(item.id, draft, result)
                }
            },
            modifier = Modifier.testTag(ITEM_SAVE_TAG),
        )

        if (item != null) {
            val deleteError = Rules.itemDeleteError(item.id in state.itemsWithAmounts)
            TextButton(
                onClick = { confirmDelete = true },
                enabled = deleteError == null,
                colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.bad),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.action_delete), style = MaterialTheme.typography.labelLarge) }
            if (deleteError != null) Note(stringResource(deleteError.message()))
        }
    }

    if (confirmDelete && item != null) {
        ConfirmDialog(
            title = stringResource(R.string.item_delete_title, item.name),
            message = null,
            confirm = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deleteItem(item.id) { error ->
                    if (error == null) onDone()
                    else Toast.makeText(context, error.message(), Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

private const val MONTHS_PER_ROW = 3

/** The twelve months as buttons of one width; the chosen ones are filled (no tick), names centred. */
@Composable
private fun MonthButtons(chosen: Set<Int>, onToggle: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        (1..12).chunked(MONTHS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { month ->
                    val selected = month in chosen
                    FilterChip(
                        selected = selected,
                        onClick = { onToggle(month) },
                        label = {
                            Text(
                                stringResource(R.string.plan_month, month),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        shape = AppShapes.input,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = colors.surface,
                            labelColor = colors.onSurfaceVariant,
                            selectedContainerColor = colors.primary.copy(alpha = 0.16f),
                            selectedLabelColor = colors.primary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = colors.outline,
                            selectedBorderColor = colors.primary,
                            selectedBorderWidth = 1.dp,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

package com.studioguu.nenkanyarikuri.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.studioguu.nenkanyarikuri.ui.theme.AppShapes
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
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
import androidx.compose.ui.unit.Dp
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
    SaveError.CATEGORY_TYPE_LOCKED -> R.string.error_type_locked
    SaveError.LAST_INCOME_CATEGORY -> R.string.error_last_income
    SaveError.ITEM_HAS_AMOUNTS -> R.string.error_item_has_amounts
    SaveError.CARD_NEEDS_ACCOUNT -> R.string.error_card_needs_account
    SaveError.CARD_ON_INCOME -> R.string.error_card_on_income
    SaveError.AMOUNT_OUT_OF_RANGE -> R.string.error_amount
    SaveError.NOT_FOUND -> R.string.error_not_found
}

/** The left and right margin of a screen. */
val PAGE_PADDING = 28.dp

/** The height of the main button and of the add button. */
private val PRIMARY_HEIGHT = 54.dp
private val ADD_HEIGHT = 48.dp

/** A screen's heading: serif, at the top of the screen. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineMedium, color = AppTheme.colors.text, modifier = modifier)
}

/**
 * A section's heading, with its number ("01") when it is a step. The section before it ends with
 * [SectionBreak]; this one has room below it only.
 */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier, number: String? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = PAGE_PADDING, end = PAGE_PADDING, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        if (number != null) {
            Text(number, style = AppTheme.text.stepNumber, modifier = Modifier.padding(end = 12.dp, bottom = 3.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, color = AppTheme.colors.text)
    }
}

/** A small heading in the accent colour (the accounts of the home screen, the categories of a list). */
@Composable
fun SmallHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = AppTheme.text.smallHeading,
        modifier = modifier.padding(horizontal = PAGE_PADDING, vertical = 6.dp),
    )
}

/** The thin line and the room around it between two sections. */
@Composable
fun SectionBreak(modifier: Modifier = Modifier) {
    Spacer(Modifier.height(32.dp))
    HorizontalDivider(modifier, color = AppTheme.colors.line)
    Spacer(Modifier.height(28.dp))
}

/** A small line under something, such as why it cannot be chosen. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.textSub,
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
    /** The room at each side: the page's margin, or none where a parent has put it already. */
    inset: Dp = PAGE_PADDING,
    trailing: @Composable (() -> Unit)? = null,
) {
    val click = if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(click)
                .semantics(mergeDescendants = onClick != null) { if (!enabled) disabled() }
                .heightIn(min = 56.dp)
                .padding(horizontal = inset, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Column(if (enabled) Modifier else Modifier.alpha(DISABLED_ALPHA)) {
                    Text(title, style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.text)
                    if (summary != null) Note(summary)
                }
                if (note != null) Note(note)
            }
            trailing?.invoke()
        }
        HorizontalDivider(Modifier.padding(horizontal = inset), color = AppTheme.colors.hairline)
    }
}

/** The thin right chevron that says a row opens something. */
@Composable
fun Chevron(modifier: Modifier = Modifier, description: String? = null) {
    Icon(
        ImageVector.vectorResource(R.drawable.ic_chevron_right),
        contentDescription = description,
        tint = AppTheme.colors.textFaint,
        modifier = modifier,
    )
}

/**
 * A registered thing on a face: its name, a note under it, [trailing] buttons and the chevron that
 * opens it for editing (named for screen readers by [name]). A tap anywhere on the row edits it,
 * unless the row is in a [ReorderableColumn], which takes the taps itself (a tap and a long press
 * cannot both belong to the row's own click).
 */
@Composable
fun FaceRow(
    title: String,
    name: String,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    note: String? = null,
    trailing: @Composable (() -> Unit)? = null,
    rowClickable: Boolean = true,
) {
    val edit = stringResource(R.string.label_with_name, stringResource(R.string.action_edit), name)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_PADDING, vertical = 3.dp)
            .clip(AppShapes.face)
            .background(AppTheme.colors.surface)
            .then(if (rowClickable) Modifier.clickable(onClick = onEdit) else Modifier)
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = AppTheme.colors.text)
            if (summary != null) Note(summary)
            if (note != null) Note(note)
        }
        trailing?.invoke()
        IconButton(onClick = onEdit) { Chevron(description = edit) }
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
            Text(text, style = MaterialTheme.typography.bodyLarge)
            if (description != null) Note(description)
        }
    }
}

/**
 * Two or three choices side by side on one face; the one chosen is lit in the accent colour.
 * [tag] gives each choice a test tag.
 */
@Composable
fun <T> SegmentedChoice(
    choices: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tag: (T) -> String? = { null },
) {
    val colors = AppTheme.colors
    Row(
        modifier
            .clip(AppShapes.face)
            .background(colors.surface)
            .padding(3.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        choices.forEach { choice ->
            val on = choice == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) colors.accent.copy(alpha = 0.16f) else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(choice) })
                    .then(tag(choice)?.let { Modifier.testTag(it) } ?: Modifier)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(choice),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) colors.accent else colors.textSub,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The main button of a screen: the accent colour, bold. [badge], when given, is a small count in it. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    badge: Int? = null,
) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = AppShapes.primary,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            disabledContainerColor = colors.accent.copy(alpha = 0.3f),
            disabledContentColor = colors.onAccent.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(horizontal = 20.dp),
        modifier = modifier.fillMaxWidth().height(PRIMARY_HEIGHT),
    ) {
        Text(text, style = AppTheme.text.primaryButton)
        if (badge != null) {
            // In a box of its own: a text at its least height keeps its letters at the top.
            Box(
                Modifier
                    .padding(start = 10.dp)
                    .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                    .clip(CircleShape)
                    .background(colors.onAccent)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    badge.toString(),
                    style = AppTheme.text.figureNote.copy(fontWeight = FontWeight.SemiBold, color = colors.accent),
                )
            }
        }
    }
}

/** A lesser action: text only, no frame. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = AppTheme.colors.textSub),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

/** "＋ Add ...": a dotted frame, the accent colour. */
@Composable
fun AddButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = AppTheme.colors
    val dash = with(LocalDensity.current) { floatArrayOf(5.dp.toPx(), 4.dp.toPx()) }
    val stroke = with(LocalDensity.current) { 1.dp.toPx() }
    val radius = with(LocalDensity.current) { 10.dp.toPx() }
    Box(
        modifier
            .fillMaxWidth()
            .height(ADD_HEIGHT)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(AppShapes.input)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = colors.accent.copy(alpha = 0.7f),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(dash)),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(ImageVector.vectorResource(R.drawable.ic_plus), contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = colors.accent)
        }
    }
}

/** The colours of an input: a face, a thin frame, the accent colour while it is being typed in. */
@Composable
fun appFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = AppTheme.colors.surface,
    unfocusedContainerColor = AppTheme.colors.surface,
    focusedBorderColor = AppTheme.colors.accent,
    unfocusedBorderColor = AppTheme.colors.inputBorder,
    focusedLabelColor = AppTheme.colors.accent,
    cursorColor = AppTheme.colors.accent,
)

/**
 * A button showing the chosen value, with the choices in a menu under it. [label] is shown above it,
 * unless [showLabel] is false; either way it is the name a screen reader gives the button.
 */
@Composable
fun <T> ChoiceField(
    label: String,
    selected: T,
    choices: List<T>,
    text: @Composable (T) -> String,
    onChoose: (T) -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        if (showLabel) Note(label)
        Box {
            OutlinedButton(
                onClick = { open = true },
                shape = AppShapes.input,
                border = BorderStroke(1.dp, AppTheme.colors.inputBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AppTheme.colors.surface,
                    contentColor = AppTheme.colors.text,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(text(selected), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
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
    suffix: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { typed -> onValueChange(typed.filter { it in '0'..'9' }.take(maxDigits)) },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        shape = AppShapes.input,
        colors = appFieldColors(),
        textStyle = AppTheme.text.amount.copy(color = AppTheme.colors.text),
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
                    shape = AppShapes.input,
                    colors = appFieldColors(),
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

@Composable
fun DeleteButton(name: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            Icons.Outlined.Delete,
            stringResource(R.string.label_with_name, stringResource(R.string.action_delete), name),
            tint = AppTheme.colors.textSub,
        )
    }
}

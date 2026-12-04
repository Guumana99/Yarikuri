package com.studioguu.nenkanyarikuri.ui.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.studioguu.nenkanyarikuri.BuildConfig
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.data.review.StoreReviewManager
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.NumberField
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.support.openContactMail
import com.studioguu.nenkanyarikuri.ui.support.openStorePage
import java.time.format.DateTimeFormatter

enum class SettingsEntry {
    PERIOD, CARD, THRESHOLD,
    ACCOUNTS, CATEGORIES, ITEMS,
    EXPORT, IMPORT, RESTORE,
    CONTACT, RATE,
    TERMS, PRIVACY, LICENSES, VERSION,
}

data class SettingsGroup(@param:StringRes val title: Int, val entries: List<SettingsEntry>)

/** The menu, provisionally arranged: groups, their names and the order of rows are changed here. */
val SettingsMenu = listOf(
    SettingsGroup(R.string.group_basic, listOf(SettingsEntry.PERIOD, SettingsEntry.CARD, SettingsEntry.THRESHOLD)),
    SettingsGroup(
        R.string.group_registry,
        listOf(SettingsEntry.ACCOUNTS, SettingsEntry.CATEGORIES, SettingsEntry.ITEMS),
    ),
    SettingsGroup(R.string.group_data, listOf(SettingsEntry.EXPORT, SettingsEntry.IMPORT, SettingsEntry.RESTORE)),
    SettingsGroup(R.string.group_support, listOf(SettingsEntry.CONTACT, SettingsEntry.RATE)),
    SettingsGroup(
        R.string.group_about,
        listOf(SettingsEntry.TERMS, SettingsEntry.PRIVACY, SettingsEntry.LICENSES, SettingsEntry.VERSION),
    ),
)

/** @param onOpen asked for the entries that have a screen of their own. */
@Composable
fun SettingsMenuScreen(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpen: (SettingsEntry) -> Unit,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    var editThreshold by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    fun comingSoon() = Toast.makeText(context, R.string.coming_soon, Toast.LENGTH_SHORT).show()
    val backupTime = state.backup?.importedAt?.format(DateTimeFormatter.ofPattern("M月d日 H:mm"))

    @Composable
    fun Row(
        title: Int,
        summary: String? = null,
        opensScreen: SettingsEntry? = null,
        onClick: (() -> Unit)? = opensScreen?.let { { onOpen(it) } },
    ) = SettingRow(
        title = stringResource(title),
        summary = summary,
        onClick = onClick,
        trailing = opensScreen?.let {
            { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
        },
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SettingsMenu.forEach { group ->
            SectionHeader(stringResource(group.title))
            group.entries.forEach { entry ->
                when (entry) {
                    SettingsEntry.PERIOD ->
                        Row(R.string.menu_period, periodSummary(state.settings.monthRule), entry)
                    SettingsEntry.CARD -> {
                        val label = stringResource(R.string.menu_card)
                        SettingRow(
                            title = label,
                            summary = stringResource(R.string.menu_card_summary),
                            trailing = {
                                Switch(
                                    checked = state.settings.cardEnabled,
                                    onCheckedChange = viewModel::setCardEnabled,
                                    modifier = Modifier.semantics { contentDescription = label },
                                )
                            },
                        )
                    }
                    SettingsEntry.THRESHOLD -> Row(
                        R.string.menu_threshold,
                        stringResource(R.string.threshold_value, state.settings.compareThreshold),
                        onClick = { editThreshold = true },
                    )
                    SettingsEntry.ACCOUNTS -> Row(
                        R.string.menu_accounts,
                        stringResource(R.string.count_items, state.accounts.size),
                        entry,
                    )
                    SettingsEntry.CATEGORIES -> Row(R.string.menu_categories, opensScreen = entry)
                    SettingsEntry.ITEMS -> Row(R.string.menu_items, opensScreen = entry)
                    SettingsEntry.EXPORT -> Row(
                        R.string.menu_export,
                        stringResource(R.string.menu_export_summary),
                        onClick = ::comingSoon,
                    )
                    SettingsEntry.IMPORT -> Row(R.string.menu_import, onClick = ::comingSoon)
                    SettingsEntry.RESTORE -> SettingRow(
                        title = stringResource(R.string.menu_restore),
                        note = if (backupTime != null) {
                            stringResource(R.string.restore_available, backupTime)
                        } else {
                            stringResource(R.string.restore_unavailable)
                        },
                        enabled = backupTime != null,
                        onClick = { confirmRestore = true },
                    )
                    SettingsEntry.CONTACT -> Row(
                        R.string.menu_contact,
                        onClick = { openContactMail(context, BuildConfig.VERSION_NAME) },
                    )
                    SettingsEntry.RATE -> Row(
                        R.string.menu_rate,
                        onClick = {
                            if (activity != null) StoreReviewManager.ask(activity) { openStorePage(activity) }
                        },
                    )
                    SettingsEntry.TERMS -> Row(R.string.menu_terms, onClick = ::comingSoon)
                    SettingsEntry.PRIVACY -> Row(R.string.menu_privacy, onClick = ::comingSoon)
                    SettingsEntry.LICENSES -> Row(R.string.menu_licenses, opensScreen = entry)
                    SettingsEntry.VERSION -> Row(R.string.menu_version, BuildConfig.VERSION_NAME)
                }
            }
            HorizontalDivider()
        }
    }

    if (editThreshold) {
        ThresholdDialog(
            current = state.settings.compareThreshold,
            onSave = viewModel::setCompareThreshold,
            onDismiss = { editThreshold = false },
        )
    }
    if (confirmRestore && backupTime != null) {
        ConfirmDialog(
            title = stringResource(R.string.menu_restore),
            message = stringResource(R.string.restore_confirm, backupTime),
            confirm = stringResource(R.string.restore_action),
            // Restoring is built together with the CSV import, which is what makes the copy.
            onConfirm = ::comingSoon,
            onDismiss = { confirmRestore = false },
        )
    }
}

@Composable
private fun ThresholdDialog(current: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(current.toString()) }
    val value = Rules.parseThreshold(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_threshold)) },
        text = {
            Column {
                NumberField(text, { text = it }, stringResource(R.string.threshold_field), maxDigits = 3)
                if (value == null) Text(stringResource(R.string.threshold_range))
            }
        },
        confirmButton = {
            TextButton(
                enabled = value != null,
                onClick = {
                    value?.let(onSave)
                    onDismiss()
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

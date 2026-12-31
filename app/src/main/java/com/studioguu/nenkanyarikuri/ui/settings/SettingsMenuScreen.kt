package com.studioguu.nenkanyarikuri.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.studioguu.nenkanyarikuri.BuildConfig
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.data.ads.AdConsent
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.csv.CsvForm
import com.studioguu.nenkanyarikuri.ui.common.ConfirmDialog
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.NumberField
import com.studioguu.nenkanyarikuri.ui.common.RadioRow
import com.studioguu.nenkanyarikuri.ui.common.SectionBreak
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.common.Chevron
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.data.CSV_MIME_TYPES
import com.studioguu.nenkanyarikuri.ui.data.CSV_TYPE
import com.studioguu.nenkanyarikuri.ui.data.DataViewModel
import com.studioguu.nenkanyarikuri.ui.data.ExportFormDialog
import com.studioguu.nenkanyarikuri.ui.data.ExportRequest
import com.studioguu.nenkanyarikuri.ui.data.ExportTargetDialog
import com.studioguu.nenkanyarikuri.ui.support.PRIVACY_URL
import com.studioguu.nenkanyarikuri.ui.support.TERMS_URL
import com.studioguu.nenkanyarikuri.ui.support.findActivity
import com.studioguu.nenkanyarikuri.ui.support.openContactMail
import com.studioguu.nenkanyarikuri.ui.support.openStorePage
import com.studioguu.nenkanyarikuri.ui.support.openWebPage
import com.studioguu.nenkanyarikuri.ui.theme.ThemeChoice
import com.studioguu.nenkanyarikuri.ui.theme.ThemeSwitch
import java.time.format.DateTimeFormatter

enum class SettingsEntry {
    PERIOD, CARD, NOTICE, THRESHOLD, THEME,
    ACCOUNTS, CATEGORIES, ITEMS,
    EXPORT, IMPORT, RESTORE,
    GUIDE, CONTACT, RATE,
    TERMS, PRIVACY, AD_PRIVACY, LICENSES, VERSION,
}

data class SettingsGroup(@param:StringRes val title: Int, val entries: List<SettingsEntry>)

/** The menu, provisionally arranged: groups, their names and the order of rows are changed here. */
val SettingsMenu = listOf(
    SettingsGroup(R.string.group_basic, listOf(SettingsEntry.PERIOD, SettingsEntry.CARD, SettingsEntry.NOTICE, SettingsEntry.THRESHOLD, SettingsEntry.THEME)),
    SettingsGroup(
        R.string.group_registry,
        listOf(SettingsEntry.ACCOUNTS, SettingsEntry.CATEGORIES, SettingsEntry.ITEMS),
    ),
    SettingsGroup(R.string.group_data, listOf(SettingsEntry.EXPORT, SettingsEntry.IMPORT, SettingsEntry.RESTORE)),
    SettingsGroup(R.string.group_support, listOf(SettingsEntry.GUIDE, SettingsEntry.CONTACT, SettingsEntry.RATE)),
    SettingsGroup(
        R.string.group_about,
        listOf(SettingsEntry.TERMS, SettingsEntry.PRIVACY, SettingsEntry.AD_PRIVACY, SettingsEntry.LICENSES, SettingsEntry.VERSION),
    ),
)

private enum class ExportStep { NONE, FORM, TARGET }

/** @param onOpen asked for the entries that have a screen of their own. */
@Composable
fun SettingsMenuScreen(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    data: DataViewModel,
    onOpen: (SettingsEntry) -> Unit,
) {
    val context = LocalContext.current
    var editThreshold by rememberSaveable { mutableStateOf(false) }
    var chooseTheme by rememberSaveable { mutableStateOf(false) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val adPrivacyRequired by AdConsent.privacyOptionsRequired.collectAsStateWithLifecycle()
    val backupTime = state.backup?.importedAt?.format(DateTimeFormatter.ofPattern("M月d日 H:mm"))

    var exportStep by rememberSaveable { mutableStateOf(ExportStep.NONE) }
    // Kept across the trip to the system's file picker, which may outlast the process.
    var exportForm by rememberSaveable { mutableStateOf(CsvForm.TABLE) }
    var exportYear by rememberSaveable { mutableIntStateOf(0) }
    val exportYears by data.exportYears.collectAsStateWithLifecycle()
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(CSV_TYPE)) { uri ->
        if (uri != null) data.save(ExportRequest(exportForm, exportYear), uri)
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) data.open(uri)
    }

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
            { Chevron() }
        },
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp)) {
        SettingsMenu.forEachIndexed { groupIndex, group ->
            if (groupIndex > 0) SectionBreak()
            SectionHeader(stringResource(group.title))
            group.entries.forEach { entry ->
                // Only where the consent form applies is there an answer to change.
                if (entry == SettingsEntry.AD_PRIVACY && !adPrivacyRequired) return@forEach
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
                        Note(
                            stringResource(R.string.menu_card_note),
                            Modifier.padding(start = PAGE_PADDING, end = PAGE_PADDING, bottom = 8.dp, top = 4.dp),
                        )
                    }
                    SettingsEntry.NOTICE -> PaydayNoticeRow(
                        enabled = state.settings.paydayNoticeEnabled,
                        onEnabledChange = viewModel::setPaydayNoticeEnabled,
                    )
                    SettingsEntry.THRESHOLD -> Row(
                        R.string.menu_threshold,
                        stringResource(R.string.threshold_value, state.settings.compareThreshold),
                        onClick = { editThreshold = true },
                    )
                    SettingsEntry.THEME -> Row(
                        R.string.menu_theme,
                        stringResource(ThemeSwitch.current.label),
                        onClick = { chooseTheme = true },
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
                        onClick = {
                            data.prepareExport()
                            exportStep = ExportStep.FORM
                        },
                    )
                    SettingsEntry.IMPORT -> Row(
                        R.string.menu_import,
                        onClick = { openFile.launch(CSV_MIME_TYPES) },
                    )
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
                    SettingsEntry.GUIDE -> Row(R.string.guide_title, opensScreen = entry)
                    SettingsEntry.CONTACT -> Row(
                        R.string.menu_contact,
                        onClick = { openContactMail(context, BuildConfig.VERSION_NAME) },
                    )
                    // Straight to the store page, as in PocketGarden: Google asks that the in-app
                    // review sheet not be tied to a button (Play may show nothing).
                    SettingsEntry.RATE -> Row(R.string.menu_rate, onClick = { openStorePage(context) })
                    SettingsEntry.TERMS -> Row(R.string.menu_terms, onClick = { openWebPage(context, TERMS_URL) })
                    SettingsEntry.PRIVACY -> Row(R.string.menu_privacy, onClick = { openWebPage(context, PRIVACY_URL) })
                    SettingsEntry.AD_PRIVACY -> Row(
                        R.string.menu_ad_privacy,
                        onClick = { context.findActivity()?.let(AdConsent::showPrivacyOptions) },
                    )
                    SettingsEntry.LICENSES -> Row(R.string.menu_licenses, opensScreen = entry)
                    SettingsEntry.VERSION -> Row(R.string.menu_version, BuildConfig.VERSION_NAME)
                }
            }
        }
    }

    val years = exportYears
    if (exportStep == ExportStep.FORM && years != null) {
        ExportFormDialog(
            years,
            onChosen = { request ->
                exportForm = request.form
                exportYear = request.year
                exportStep = ExportStep.TARGET
            },
            onDismiss = { exportStep = ExportStep.NONE },
        )
    }
    if (exportStep == ExportStep.TARGET) {
        val request = ExportRequest(exportForm, exportYear)
        ExportTargetDialog(
            onSave = {
                exportStep = ExportStep.NONE
                saveFile.launch(data.fileName(request))
            },
            onShare = {
                exportStep = ExportStep.NONE
                data.share(request)
            },
            onDismiss = { exportStep = ExportStep.NONE },
        )
    }
    if (editThreshold) {
        ThresholdDialog(
            current = state.settings.compareThreshold,
            onSave = viewModel::setCompareThreshold,
            onDismiss = { editThreshold = false },
        )
    }
    if (chooseTheme) {
        ThemeDialog(
            current = ThemeSwitch.current,
            onChoose = { ThemeSwitch.choose(context, it) },
            onDismiss = { chooseTheme = false },
        )
    }
    if (confirmRestore && backupTime != null) {
        ConfirmDialog(
            title = stringResource(R.string.menu_restore),
            message = stringResource(R.string.restore_confirm, backupTime),
            confirm = stringResource(R.string.restore_action),
            onConfirm = data::restore,
            onDismiss = { confirmRestore = false },
        )
    }
}

/** A choice shows at once behind the dialog, which stays open to compare. */
@Composable
private fun ThemeDialog(current: ThemeChoice, onChoose: (ThemeChoice) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_theme)) },
        text = {
            Column {
                ThemeChoice.entries.forEach { choice ->
                    RadioRow(stringResource(choice.label), selected = choice == current) { onChoose(choice) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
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
                NumberField(text, { text = it }, stringResource(R.string.threshold_field), maxDigits = 3, suffix = "%")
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

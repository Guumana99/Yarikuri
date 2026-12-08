package com.studioguu.nenkanyarikuri.ui.screens

import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalConfiguration
import com.studioguu.nenkanyarikuri.ui.guide.GuideScreen
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.ScrollingPage
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.common.showPlanHint
import com.studioguu.nenkanyarikuri.ui.settings.AccountsSection
import com.studioguu.nenkanyarikuri.ui.settings.ItemEditor
import com.studioguu.nenkanyarikuri.ui.settings.ItemRow
import com.studioguu.nenkanyarikuri.ui.settings.PeriodSection
import com.studioguu.nenkanyarikuri.ui.settings.SettingsUiState
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch

private const val NOT_EDITING = -1L
private const val NEW = 0L

/** From this type size on, the two lesser buttons are stacked. */
private const val LARGE_TYPE = 1.3f

private const val LOW_SCREEN_DP = 480

/**
 * The first-run setup: how months are cut, the accounts, the income, made of the parts the
 * settings use. Everything is saved as it is entered; "done" and "later" both end the setup.
 */
@Composable
fun OnboardingScreen(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onFinish: () -> Unit,
    onFinishToYearly: () -> Unit = onFinish,
) {
    var editing by rememberSaveable { mutableLongStateOf(NOT_EDITING) }
    var guide by rememberSaveable { mutableStateOf(false) }
    // Kept while the income editor or the guide covers the page, so that it comes back where it was.
    val scroll = rememberScrollState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Held sideways there is little height: the buttons then scroll with the page.
    val low = LocalConfiguration.current.screenHeightDp < LOW_SCREEN_DP
    val buttons: @Composable () -> Unit = {
        FinishButtons(onFinish, onFinishToYearly, onGuide = { guide = true })
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (guide) {
            GuideScreen(onClose = { guide = false })
        } else if (editing != NOT_EDITING) {
            val close = { editing = NOT_EDITING }
            BackHandler(onBack = close)
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                }
                Text(
                    stringResource(if (editing == NEW) R.string.onboarding_add_income else R.string.item_edit_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                ItemEditor(
                    state = state,
                    viewModel = viewModel,
                    itemId = editing.takeIf { it != NEW },
                    onDone = close,
                    incomeOnly = true,
                    onAdded = { scope.launch { snackbar.showPlanHint(context, onFinishToYearly) } },
                )
            }
        } else {
            ScrollingPage(Modifier.weight(1f), scroll) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text(stringResource(R.string.onboarding_title), style = MaterialTheme.typography.headlineMedium)
                    Text(stringResource(R.string.onboarding_lead), Modifier.padding(top = 4.dp))
                    Note(stringResource(R.string.onboarding_note), Modifier.padding(top = 4.dp))
                }
                SectionHeader(stringResource(R.string.onboarding_step_month))
                PeriodSection(state.settings.monthRule, viewModel::setMonthRule)
                HorizontalDivider()
                SectionHeader(stringResource(R.string.onboarding_step_account))
                AccountsSection(state, viewModel)
                HorizontalDivider()
                SectionHeader(stringResource(R.string.onboarding_step_income))
                Note(stringResource(R.string.onboarding_income_note), Modifier.padding(horizontal = 16.dp))
                val incomeIds = state.incomeCategories.map { it.id }.toSet()
                val income = state.items.filter { it.categoryId in incomeIds }
                if (income.isEmpty()) {
                    Note(stringResource(R.string.onboarding_no_income), Modifier.padding(horizontal = 16.dp))
                }
                income.forEach { item -> ItemRow(state, item) { editing = it } }
                OutlinedButton(
                    onClick = { editing = NEW },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(stringResource(R.string.onboarding_add_income))
                }
                if (low) buttons()
            }
            SnackbarHost(snackbar)
            if (!low) buttons()
        }
    }
}

@Composable
private fun FinishButtons(onFinish: () -> Unit, onFinishToYearly: () -> Unit, onGuide: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onFinishToYearly, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.onboarding_to_yearly))
        }
        // Side by side while the names fit; one under the other in large type.
        val later: @Composable (Modifier) -> Unit = { m ->
            OutlinedButton(onClick = onFinish, modifier = m) { Text(stringResource(R.string.onboarding_later)) }
        }
        val home: @Composable (Modifier) -> Unit = { m ->
            OutlinedButton(onClick = onFinish, modifier = m) { Text(stringResource(R.string.onboarding_done)) }
        }
        if (LocalDensity.current.fontScale <= LARGE_TYPE) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                later(Modifier.weight(1f))
                home(Modifier.weight(1f))
            }
        } else {
            home(Modifier.fillMaxWidth())
            later(Modifier.fillMaxWidth())
        }
        TextButton(onClick = onGuide, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.guide_open))
        }
    }
}

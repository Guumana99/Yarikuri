package com.studioguu.nenkanyarikuri.ui.screens

import androidx.compose.ui.platform.LocalConfiguration
import com.studioguu.nenkanyarikuri.ui.guide.GuideScreen
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.studioguu.nenkanyarikuri.ui.common.AddButton
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.PrimaryButton
import com.studioguu.nenkanyarikuri.ui.common.QuietButton
import com.studioguu.nenkanyarikuri.ui.common.ScreenTitle
import com.studioguu.nenkanyarikuri.ui.common.SectionBreak
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.ScrollingPage
import com.studioguu.nenkanyarikuri.ui.settings.AccountsSection
import com.studioguu.nenkanyarikuri.ui.settings.ItemEditor
import com.studioguu.nenkanyarikuri.ui.settings.ItemRow
import com.studioguu.nenkanyarikuri.ui.settings.PeriodSection
import com.studioguu.nenkanyarikuri.ui.settings.SettingsUiState
import com.studioguu.nenkanyarikuri.ui.settings.SettingsViewModel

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
    // Held sideways there is little height: the buttons then scroll with the page.
    val low = LocalConfiguration.current.screenHeightDp < LOW_SCREEN_DP
    val buttons: @Composable () -> Unit = {
        FinishButtons(onFinish, onFinishToYearly)
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (guide) {
            GuideScreen(onClose = { guide = false })
        } else if (editing != NOT_EDITING) {
            val close = { editing = NOT_EDITING }
            BackHandler(onBack = close)
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = close) {
                    Icon(ImageVector.vectorResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                }
                ScreenTitle(stringResource(if (editing == NEW) R.string.onboarding_add_income else R.string.item_edit_title))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                ItemEditor(
                    state = state,
                    viewModel = viewModel,
                    itemId = editing.takeIf { it != NEW },
                    onDone = close,
                    incomeOnly = true,
                )
            }
        } else {
            ScrollingPage(Modifier.weight(1f), scroll) {
                Row(
                    Modifier.fillMaxWidth().padding(start = PAGE_PADDING, end = 12.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.app_name), style = AppTheme.text.brand, modifier = Modifier.weight(1f))
                    QuietButton(stringResource(R.string.guide_title), onClick = { guide = true })
                }
                Column(Modifier.padding(horizontal = PAGE_PADDING).padding(top = 8.dp)) {
                    ScreenTitle(stringResource(R.string.onboarding_title))
                    Text(
                        stringResource(R.string.onboarding_lead),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Note(stringResource(R.string.onboarding_note), Modifier.padding(top = 4.dp))
                }
                SectionBreak()
                SectionHeader(stringResource(R.string.onboarding_step_month), number = "01")
                PeriodSection(state.settings.monthRule, viewModel::setMonthRule, showChangeNote = false)
                SectionBreak()
                SectionHeader(stringResource(R.string.onboarding_step_account), number = "02")
                AccountsSection(state, viewModel)
                SectionBreak()
                SectionHeader(stringResource(R.string.onboarding_step_income), number = "03")
                Note(stringResource(R.string.onboarding_income_note), Modifier.padding(horizontal = PAGE_PADDING).padding(bottom = 8.dp))
                val incomeIds = state.incomeCategories.map { it.id }.toSet()
                val income = state.items.filter { it.categoryId in incomeIds }
                if (income.isEmpty()) {
                    Note(stringResource(R.string.onboarding_no_income), Modifier.padding(horizontal = PAGE_PADDING))
                }
                income.forEach { item -> ItemRow(state, item, onEdit = { editing = it }) }
                AddButton(
                    stringResource(R.string.onboarding_add_income),
                    onClick = { editing = NEW },
                    modifier = Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp),
                )
                Spacer(Modifier.height(16.dp))
                if (low) buttons()
            }
            if (!low) buttons()
        }
    }
}

@Composable
private fun FinishButtons(onFinish: () -> Unit, onFinishToYearly: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PrimaryButton(stringResource(R.string.onboarding_to_yearly), onClick = onFinishToYearly)
        // Side by side while the names fit; one under the other in large type.
        val later: @Composable (Modifier) -> Unit = { m ->
            QuietButton(stringResource(R.string.onboarding_later), onClick = onFinish, modifier = m)
        }
        val home: @Composable (Modifier) -> Unit = { m ->
            QuietButton(stringResource(R.string.onboarding_done), onClick = onFinish, modifier = m)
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
    }
}

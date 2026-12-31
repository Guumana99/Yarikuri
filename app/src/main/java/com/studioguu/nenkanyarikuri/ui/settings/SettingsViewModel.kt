package com.studioguu.nenkanyarikuri.ui.settings

import com.studioguu.nenkanyarikuri.domain.CategoryType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.backup.ImportBackup
import com.studioguu.nenkanyarikuri.data.backup.ImportBackupStore
import com.studioguu.nenkanyarikuri.data.isIncome
import com.studioguu.nenkanyarikuri.data.local.AccountEntity
import com.studioguu.nenkanyarikuri.data.local.CategoryEntity
import com.studioguu.nenkanyarikuri.data.local.ItemEntity
import com.studioguu.nenkanyarikuri.data.local.SettingsEntity
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.PlanInput
import com.studioguu.nenkanyarikuri.domain.SaveError
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything the settings screens and the first-run setup show. */
data class SettingsUiState(
    val settings: SettingsEntity,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val items: List<ItemEntity>,
    val itemsWithAmounts: Set<Long>,
    val backup: ImportBackup?,
) {
    fun itemsIn(categoryId: Long) = items.filter { it.categoryId == categoryId }

    val incomeCategories get() = categories.filter { it.isIncome }
}

typealias SaveResult = (SaveError?) -> Unit

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val registry: RegistryRepository,
    backupStore: ImportBackupStore,
) : ViewModel() {
    private class Lists(
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val items: List<ItemEntity>,
        val withAmounts: Set<Long>,
    )

    private val lists = combine(
        registry.accounts,
        registry.categories,
        registry.items,
        registry.itemsWithAmounts,
    ) { accounts, categories, items, withAmounts -> Lists(accounts, categories, items, withAmounts) }

    /** Null until read. */
    val state: StateFlow<SettingsUiState?> =
        combine(settingsRepository.settings, lists, backupStore.backup) { settings, l, backup ->
            SettingsUiState(settings, l.accounts, l.categories, l.items, l.withAmounts, backup)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMonthRule(rule: MonthRule) {
        viewModelScope.launch {
            settingsRepository.setMonthRule(rule.startDay, rule.holidayShift, rule.naming)
        }
    }

    fun setCardEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setCardEnabled(enabled) }
    }

    /** Only after the permission step allowed it (notice.NoticePermission); the alarm follows the setting. */
    fun setPaydayNoticeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPaydayNoticeEnabled(enabled) }
    }

    fun setCompareThreshold(percent: Int) {
        viewModelScope.launch { settingsRepository.setCompareThreshold(percent) }
    }

    fun addAccount(name: String, onResult: SaveResult) = save(onResult) { registry.addAccount(name) }

    fun renameAccount(id: Long, name: String, onResult: SaveResult) =
        save(onResult) { registry.renameAccount(id, name) }

    fun deleteAccount(id: Long, onResult: SaveResult) = save(onResult) { registry.deleteAccount(id) }

    fun reorderAccounts(ids: List<Long>) {
        viewModelScope.launch { registry.reorderAccounts(ids) }
    }

    fun addCategory(name: String, type: CategoryType, onResult: SaveResult) =
        save(onResult) { registry.addCategory(name, type) }

    fun updateCategory(id: Long, name: String, type: CategoryType, onResult: SaveResult) =
        save(onResult) { registry.updateCategory(id, name, type) }

    fun deleteCategory(id: Long, onResult: SaveResult) = save(onResult) { registry.deleteCategory(id) }

    fun reorderCategories(ids: List<Long>) {
        viewModelScope.launch { registry.reorderCategories(ids) }
    }

    fun addItem(draft: ItemDraft, plan: PlanInput?, onResult: SaveResult) =
        save(onResult) { registry.addItem(draft, plan) }

    fun updateItem(id: Long, draft: ItemDraft, onResult: SaveResult) =
        save(onResult) { registry.updateItem(id, draft) }

    fun deleteItem(id: Long, onResult: SaveResult) = save(onResult) { registry.deleteItem(id) }

    fun reorderItems(ids: List<Long>) {
        viewModelScope.launch { registry.reorderItems(ids) }
    }

    private fun save(onResult: SaveResult, action: suspend () -> SaveError?) {
        viewModelScope.launch { onResult(action()) }
    }
}

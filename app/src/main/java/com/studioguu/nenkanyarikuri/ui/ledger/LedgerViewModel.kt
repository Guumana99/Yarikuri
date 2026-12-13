package com.studioguu.nenkanyarikuri.ui.ledger

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AccountEntity
import com.studioguu.nenkanyarikuri.data.local.CategoryEntity
import com.studioguu.nenkanyarikuri.data.local.EntryEntity
import com.studioguu.nenkanyarikuri.data.local.EntryKind
import com.studioguu.nenkanyarikuri.data.local.ItemEntity
import com.studioguu.nenkanyarikuri.data.local.SettingsEntity
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.domain.LedgerAccount
import com.studioguu.nenkanyarikuri.domain.LedgerCategory
import com.studioguu.nenkanyarikuri.domain.LedgerEntry
import com.studioguu.nenkanyarikuri.domain.LedgerItem
import com.studioguu.nenkanyarikuri.domain.PlanScope
import com.studioguu.nenkanyarikuri.domain.SaveError
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Everything stored that the home screen and the yearly table are worked out from. */
data class LedgerData(
    val settings: SettingsEntity,
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val items: List<ItemEntity>,
    val entries: List<EntryEntity>,
    val skippedYears: Set<Int>,
) {
    /** All items, cards included whether or not the card feature is on. */
    val allItems: List<LedgerItem> = items.map {
        LedgerItem(it.id, it.name, it.categoryId, it.accountId, it.isCard, it.isActive, it.sortOrder)
    }

    fun ledger(today: LocalDate) = Ledger(
        categories = categories.map { LedgerCategory(it.id, it.name, it.type, it.sortOrder) },
        accounts = accounts.map { LedgerAccount(it.id, it.name, it.sortOrder) },
        items = allItems,
        entries = entries.map {
            LedgerEntry(it.itemId, BudgetMonth.fromKey(it.yearMonth), it.kind == EntryKind.ACTUAL, it.amount)
        },
        rule = settings.monthRule,
        today = today,
        cardEnabled = settings.cardEnabled,
        threshold = settings.compareThreshold,
    )
}

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val registry: RegistryRepository,
    private val amounts: AmountRepository,
) : ViewModel() {
    private class Registered(
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val items: List<ItemEntity>,
    )

    private val registered =
        combine(registry.accounts, registry.categories, registry.items) { a, c, i -> Registered(a, c, i) }

    /** Null until read. */
    val data: StateFlow<LedgerData?> =
        combine(settings.settings, registered, amounts.entries, amounts.skippedYears) { s, r, entries, skipped ->
            LedgerData(s, r.accounts, r.categories, r.items, entries, skipped)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setPlan(itemId: Long, month: BudgetMonth, scope: PlanScope, amount: Long?, onResult: (SaveError?) -> Unit = {}) {
        viewModelScope.launch { onResult(amounts.setPlan(itemId, month, scope, amount)) }
    }

    private val reviews = Channel<Unit>(Channel.CONFLATED)

    /** Sends when the store's review sheet is to be asked for. */
    val reviewRequests: Flow<Unit> = reviews.receiveAsFlow()

    fun confirm(itemId: Long, month: BudgetMonth, amount: Long, onResult: (SaveError?) -> Unit = {}) {
        viewModelScope.launch {
            val error = amounts.confirm(itemId, month, amount)
            if (error == null) afterConfirming()
            onResult(error)
        }
    }

    /** Confirms everything listed at once; one moment to ask after, however many there were. */
    fun confirmAll(month: BudgetMonth, planned: Map<Long, Long>) {
        viewModelScope.launch {
            if (amounts.confirmAll(month, planned) > 0) afterConfirming()
        }
    }

    private suspend fun afterConfirming() {
        if (settings.claimReviewRequest()) reviews.send(Unit)
    }

    fun unconfirm(itemId: Long, month: BudgetMonth) {
        viewModelScope.launch { amounts.unconfirm(itemId, month) }
    }

    /** [ids] are the items of one category in their new order. */
    fun reorderItems(ids: List<Long>) {
        viewModelScope.launch { registry.reorderItems(ids) }
    }

    fun copyPlanInto(year: Int) {
        viewModelScope.launch { amounts.copyPlanInto(year) }
    }

    fun skipCopyInto(year: Int) {
        viewModelScope.launch { amounts.skipCopyInto(year) }
    }
}

/** A date to stand for today, given by the screenshot tests so that their pictures do not change with the day. */
val LocalToday = staticCompositionLocalOf<LocalDate?> { null }

/** Today's date, read again each time the screen comes back to the front. */
@Composable
fun rememberToday(): LocalDate {
    LocalToday.current?.let { return it }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }
    return today
}

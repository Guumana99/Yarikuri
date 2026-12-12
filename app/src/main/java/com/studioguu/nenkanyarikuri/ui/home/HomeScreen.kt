package com.studioguu.nenkanyarikuri.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import com.studioguu.nenkanyarikuri.domain.formatAmount
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.PrimaryButton
import com.studioguu.nenkanyarikuri.ui.common.QuietButton
import com.studioguu.nenkanyarikuri.ui.common.SmallHeading
import com.studioguu.nenkanyarikuri.ui.theme.AppTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.ui.common.MonthStepper
import com.studioguu.nenkanyarikuri.ui.common.canMove
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.swipeToMove
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerData
import java.time.LocalDate

const val HOME_TAG = "home"

private val AMOUNT_WIDTH = 92.dp

/** This month at a glance, and the months around it. */
@Composable
fun HomeScreen(
    data: LedgerData,
    today: LocalDate,
    onOpenSettings: () -> Unit,
    onEnterActuals: (BudgetMonth) -> Unit,
) {
    val ledger = remember(data, today) { data.ledger(today) }
    // Counted from the current month, so that "this month" stays this month as the days pass.
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val month = ledger.currentMonth.plusMonths(offset.toLong())

    Column(
        Modifier
            .fillMaxSize()
            .testTag(HOME_TAG)
            .swipeToMove(onPrevious = { if (month.canMove(-1)) offset-- }, onNext = { if (month.canMove(1)) offset++ })
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        MonthStepper(ledger.period, month, onPrevious = { if (month.canMove(-1)) offset-- }, onNext = { if (month.canMove(1)) offset++ })
        if (offset != 0) {
            QuietButton(
                stringResource(R.string.home_back_to_current),
                onClick = { offset = 0 },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        if (data.accounts.isEmpty() || data.items.isEmpty()) SetupNotice(onOpenSettings)

        // What to move into each account this month comes first.
        if (ledger.accounts.isNotEmpty()) {
            TableHeader(stringResource(R.string.home_by_account), Modifier.padding(top = 20.dp))
            ledger.accounts.forEach { account ->
                val paid = ledger.paidFrom(account.id)
                val amounts = ledger.amounts(paid, month)
                AmountRow(
                    account.name,
                    stringResource(R.string.home_unconfirmed, ledger.unconfirmedCount(paid, month)),
                    amounts.plan,
                    ledger.actualSum(paid, month),
                )
            }
        }

        TableHeader(stringResource(R.string.home_by_category), Modifier.padding(top = 28.dp))
        ledger.categories.forEach { category ->
            val amounts = ledger.amounts(ledger.itemsOf(category.id), month)
            AmountRow(category.name, null, amounts.plan, ledger.actualSum(ledger.itemsOf(category.id), month))
        }

        if (ledger.cardEnabled) Cards(ledger, month)

        // The count of what is left to confirm sits in the button; with none left there is no count.
        val left = ledger.unconfirmedCount(ledger.items, month)
        PrimaryButton(
            stringResource(R.string.home_enter_actuals),
            onClick = { onEnterActuals(month) },
            badge = left.takeIf { it > 0 },
            modifier = Modifier.padding(horizontal = PAGE_PADDING).padding(top = 32.dp),
        )
    }
}

@Composable
private fun SetupNotice(onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.home_setup_needed), style = MaterialTheme.typography.bodyLarge)
        QuietButton(stringResource(R.string.home_open_settings), onClick = onOpenSettings)
    }
}

@Composable
private fun Cards(ledger: Ledger, month: BudgetMonth) {
    TableHeader(stringResource(R.string.home_cards), Modifier.padding(top = 28.dp), columns = false)
    // A card no longer in use is listed only while it still has something to be drawn.
    val cards = ledger.cards().filter { it.isActive || ledger.cell(it.id, month).expected != 0L }
    if (cards.isEmpty()) Note(stringResource(R.string.home_no_cards), Modifier.padding(horizontal = PAGE_PADDING, vertical = 8.dp))
    cards.forEach { card ->
        val account = ledger.accounts.find { it.id == card.accountId }?.name
            ?: stringResource(R.string.item_no_account)
        val amount = ledger.cell(card.id, month).expected
        Row(Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.name, style = MaterialTheme.typography.bodyLarge)
                Note(stringResource(R.string.home_card_account, account))
            }
            Amount(amount)
        }
        HorizontalDivider(Modifier.padding(horizontal = PAGE_PADDING), color = AppTheme.colors.hairline)
    }
}

/** A small heading with the names of the two columns at its right, and a line under them. */
@Composable
private fun TableHeader(title: String, modifier: Modifier = Modifier, columns: Boolean = true) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(end = PAGE_PADDING), verticalAlignment = Alignment.Bottom) {
            SmallHeading(title, Modifier.weight(1f))
            if (columns) {
                listOf(R.string.home_plan, R.string.home_actual).forEach {
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(AMOUNT_WIDTH).padding(bottom = 6.dp),
                    )
                }
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = PAGE_PADDING), color = AppTheme.colors.line)
    }
}

@Composable
private fun AmountRow(name: String, note: String?, plan: Long, actual: Long) {
    Row(Modifier.fillMaxWidth().padding(horizontal = PAGE_PADDING, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (note != null) Note(note)
        }
        Amount(plan)
        Amount(actual)
    }
    HorizontalDivider(Modifier.padding(horizontal = PAGE_PADDING), color = AppTheme.colors.hairline)
}

/** A figure with no unit, to the right; a zero is quiet and a minus is in the bad colour. */
@Composable
private fun Amount(amount: Long) {
    // Ten digits and their commas have to fit: the text shrinks rather than wraps.
    val text = formatAmount(amount)
    val style = when {
        text.length > 12 -> AppTheme.text.amountLong
        text.length > 9 -> AppTheme.text.amountSmall
        else -> AppTheme.text.amount
    }
    Text(
        text,
        color = amountColor(amount),
        style = style,
        textAlign = TextAlign.End,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.width(AMOUNT_WIDTH),
    )
}

@Composable
private fun amountColor(amount: Long) = when {
    amount < 0 -> AppTheme.colors.bad
    amount == 0L -> AppTheme.colors.textSub
    else -> AppTheme.colors.text
}

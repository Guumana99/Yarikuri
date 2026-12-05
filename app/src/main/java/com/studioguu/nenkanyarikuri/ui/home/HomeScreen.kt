package com.studioguu.nenkanyarikuri.ui.home

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.domain.formatYen
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.SectionHeader
import com.studioguu.nenkanyarikuri.ui.ledger.LedgerData
import java.time.LocalDate
import java.time.format.DateTimeFormatter

const val HOME_TAG = "home"
const val HOME_FREE_TAG = "home_free"

private val SWIPE_DISTANCE = 64.dp
private val AMOUNT_WIDTH = 112.dp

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
            .pointerInput(Unit) {
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dragged = 0f },
                    onDragEnd = {
                        // Pulled to the left, the next month comes in.
                        if (dragged < -SWIPE_DISTANCE.toPx()) offset++
                        else if (dragged > SWIPE_DISTANCE.toPx()) offset--
                    },
                ) { change, amount ->
                    change.consume()
                    dragged += amount
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
    ) {
        MonthHeader(ledger, month, onPrevious = { offset-- }, onNext = { offset++ })
        if (offset != 0) {
            TextButton(onClick = { offset = 0 }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.home_back_to_current))
            }
        }
        FreeCard(ledger, month)
        if (data.accounts.isEmpty() || data.items.isEmpty()) SetupCard(onOpenSettings)

        TableHeader(stringResource(R.string.home_by_category))
        ledger.categories.forEach { category ->
            val amounts = ledger.amounts(ledger.itemsOf(category.id), month)
            AmountRow(category.name, null, amounts.plan, amounts.expected)
        }

        if (ledger.accounts.isNotEmpty()) {
            TableHeader(stringResource(R.string.home_by_account))
            ledger.accounts.forEach { account ->
                val paid = ledger.paidFrom(account.id)
                val amounts = ledger.amounts(paid, month)
                AmountRow(
                    account.name,
                    stringResource(R.string.home_unconfirmed, ledger.unconfirmedCount(paid, month)),
                    amounts.plan,
                    amounts.expected,
                )
            }
        }

        if (ledger.cardEnabled) Cards(ledger, month)

        HorizontalDivider(Modifier.padding(top = 16.dp))
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.home_unconfirmed_all, ledger.unconfirmedCount(ledger.items, month)))
            Button(onClick = { onEnterActuals(month) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_enter_actuals))
            }
        }
    }
}

@Composable
private fun MonthHeader(ledger: Ledger, month: BudgetMonth, onPrevious: () -> Unit, onNext: () -> Unit) {
    val period = remember(ledger, month) { ledger.period.periodOf(month) }
    val format = DateTimeFormatter.ofPattern("M/d")
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.home_previous))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.home_month, month.month), style = MaterialTheme.typography.headlineSmall)
            Note(
                stringResource(
                    R.string.home_period,
                    month.year,
                    period.start.format(format),
                    period.endInclusive.format(format),
                ),
            )
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.home_next))
        }
    }
}

@Composable
private fun FreeCard(ledger: Ledger, month: BudgetMonth) {
    val free = ledger.free(month)
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.home_free), style = MaterialTheme.typography.titleSmall)
            Text(
                formatYen(free.expected),
                style = MaterialTheme.typography.displaySmall,
                color = amountColor(free.expected),
                maxLines = 1,
                modifier = Modifier.testTag(HOME_FREE_TAG),
            )
            Note(stringResource(R.string.home_free_plan, formatYen(free.plan)))
        }
    }
}

@Composable
private fun SetupCard(onOpenSettings: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.home_setup_needed))
            Button(onClick = onOpenSettings) { Text(stringResource(R.string.home_open_settings)) }
        }
    }
}

@Composable
private fun Cards(ledger: Ledger, month: BudgetMonth) {
    SectionHeader(stringResource(R.string.home_cards))
    // A card no longer in use is listed only while it still has something to be drawn.
    val cards = ledger.cards().filter { it.isActive || ledger.cell(it.id, month).expected != 0L }
    if (cards.isEmpty()) Note(stringResource(R.string.home_no_cards), Modifier.padding(horizontal = 16.dp))
    cards.forEach { card ->
        val account = ledger.accounts.find { it.id == card.accountId }?.name
            ?: stringResource(R.string.item_no_account)
        val amount = ledger.cell(card.id, month).expected
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.name)
                Note(stringResource(R.string.home_card_account, account))
            }
            Amount(amount)
        }
    }
}

@Composable
private fun TableHeader(title: String) {
    Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.Bottom) {
        SectionHeader(title, Modifier.weight(1f))
        listOf(R.string.home_plan, R.string.home_expected).forEach {
            Text(
                stringResource(it),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(AMOUNT_WIDTH).padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun AmountRow(name: String, note: String?, plan: Long, expected: Long) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (note != null) Note(note)
        }
        Amount(plan)
        Amount(expected)
    }
}

@Composable
private fun Amount(amount: Long) {
    // Ten digits and their commas have to fit: the text shrinks rather than wraps.
    val long = formatYen(amount).length > 11
    Text(
        formatYen(amount),
        color = amountColor(amount),
        style = if (long) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.End,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.width(AMOUNT_WIDTH),
    )
}

@Composable
private fun amountColor(amount: Long) =
    if (amount < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

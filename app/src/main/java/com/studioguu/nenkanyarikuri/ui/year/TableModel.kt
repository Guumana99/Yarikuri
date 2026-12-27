package com.studioguu.nenkanyarikuri.ui.year

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Comparison
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.domain.LedgerAccount
import com.studioguu.nenkanyarikuri.domain.LedgerCategory
import com.studioguu.nenkanyarikuri.domain.LedgerItem
import com.studioguu.nenkanyarikuri.domain.Tone
import com.studioguu.nenkanyarikuri.domain.formatAmount
import com.studioguu.nenkanyarikuri.domain.formatDifference

enum class TableMode { PLAN, ACTUAL, COMPARE }

sealed class TableRow(val key: String) {
    data class CategoryTitle(val category: LedgerCategory) : TableRow("category:${category.id}")

    data class Item(val item: LedgerItem) : TableRow("item:${item.id}")

    data class Subtotal(val category: LedgerCategory) : TableRow("subtotal:${category.id}")

    data object SummaryTitle : TableRow("summary")

    data object Income : TableRow("income")

    data object Outflow : TableRow("outflow")

    data object Free : TableRow("free")

    data class Account(val account: LedgerAccount) : TableRow("account:${account.id}")
}

/** The categories with their items in use and subtotals, then the sums of everything. */
fun tableRows(ledger: Ledger): List<TableRow> = buildList {
    ledger.categories.forEach { category ->
        add(TableRow.CategoryTitle(category))
        ledger.shownItemsOf(category.id).forEach { add(TableRow.Item(it)) }
        add(TableRow.Subtotal(category))
    }
    add(TableRow.SummaryTitle)
    add(TableRow.Income)
    add(TableRow.Outflow)
    // The free allowance is worked out (Ledger) but not shown for now.
    ledger.accounts.forEach { add(TableRow.Account(it)) }
}

/** What one cell of the table says. */
data class CellView(
    val text: String = "",
    /** Under the difference in the comparison: the share of the plan. */
    val percent: Long? = null,
    /** Said in place of the share where nothing was planned. */
    val unplanned: Boolean = false,
    /** Said in place of an amount: drawn fainter. */
    val faded: Boolean = false,
    val negative: Boolean = false,
    /** In the comparison, whether the difference is welcome, if it is far enough to colour. */
    val tone: Tone = Tone.NEUTRAL,
    /** Planned, with no actual amount entered (in the comparison, only once the month is over). */
    val notEntered: Boolean = false,
    /** In the comparison, a free allowance held back while something is unconfirmed. */
    val incomplete: Boolean = false,
)

/** The items a row sums up. */
fun itemsOf(ledger: Ledger, row: TableRow): List<LedgerItem> = when (row) {
    is TableRow.Item -> listOf(row.item)
    is TableRow.Subtotal -> ledger.itemsOf(row.category.id)
    TableRow.Income -> ledger.income()
    TableRow.Outflow -> ledger.outflow()
    is TableRow.Account -> ledger.paidFrom(row.account.id)
    TableRow.Free, is TableRow.CategoryTitle, TableRow.SummaryTitle -> emptyList()
}

/**
 * A row's planned against actual over [months]. The income and outflow totals give their amounts
 * alone, whatever types are under them: no difference, share or colour.
 */
fun rowComparison(ledger: Ledger, row: TableRow, months: List<BudgetMonth>): Comparison? = when (row) {
    TableRow.Free -> ledger.compareFree(months)
    is TableRow.CategoryTitle, TableRow.SummaryTitle -> null
    TableRow.Income, TableRow.Outflow ->
        ledger.compare(itemsOf(ledger, row), months)?.copy(higherIsBetter = null)
    else -> ledger.compare(itemsOf(ledger, row), months)
}

/** The cell of [row] in [month], or in the year's total column when [month] is null. */
fun cellView(ledger: Ledger, row: TableRow, mode: TableMode, year: Int, month: BudgetMonth?): CellView {
    val months = month?.let(::listOf) ?: Ledger.monthsOf(year)
    if (row is TableRow.CategoryTitle || row == TableRow.SummaryTitle) return CellView()
    if (mode == TableMode.COMPARE) {
        val result = rowComparison(ledger, row, months)
        if (result != null) return comparisonView(result, isItem = row is TableRow.Item)
        val missed = row is TableRow.Item && month != null && ledger.isNotEntered(row.item.id, month)
        val incomplete = row == TableRow.Free && month != null && ledger.isFreeIncomplete(month)
        return CellView(notEntered = missed, incomplete = incomplete, faded = missed || incomplete)
    }
    val items = itemsOf(ledger, row)
    if (row is TableRow.Item) return itemView(ledger, row.item, mode, months, isTotal = month == null)
    if (mode == TableMode.ACTUAL) return actualSumView(ledger, row, items, months)
    return amountView(months.sumOf { if (row == TableRow.Free) ledger.free(it).plan else ledger.amounts(items, it).plan })
}

/** What has been entered, added up: a plan never stands in for it. Blank where nothing has been. */
private fun actualSumView(ledger: Ledger, row: TableRow, items: List<LedgerItem>, months: List<BudgetMonth>): CellView {
    val less = if (row == TableRow.Free) ledger.outflow() else emptyList()
    val more = if (row == TableRow.Free) ledger.income() else items
    if (months.none { month -> (more + less).any { ledger.cell(it.id, month).isConfirmed } }) return CellView()
    return amountView(months.sumOf { ledger.actualSum(more, it) - ledger.actualSum(less, it) })
}

private fun itemView(
    ledger: Ledger,
    item: LedgerItem,
    mode: TableMode,
    months: List<BudgetMonth>,
    isTotal: Boolean,
): CellView {
    val cells = months.map { ledger.cell(item.id, it) }
    if (mode == TableMode.PLAN) {
        val plans = cells.mapNotNull { it.plan }
        return if (plans.isEmpty()) CellView() else amountView(plans.sum())
    }
    val actuals = cells.mapNotNull { it.actual }
    if (actuals.isNotEmpty()) return amountView(actuals.sum())
    val missing = !isTotal && cells.single().plan != null
    return CellView(notEntered = missing, faded = missing)
}

private fun amountView(amount: Long) = CellView(formatAmount(amount), negative = amount < 0)

/** A sum of different types has no difference: its cell gives the actual amount alone. */
private fun comparisonView(result: Comparison, isItem: Boolean): CellView {
    val difference = result.difference ?: return amountView(result.actual)
    return CellView(
        text = formatDifference(difference),
        percent = result.percent,
        unplanned = isItem && result.isUnplanned,
        tone = result.tone,
    )
}

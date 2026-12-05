package com.studioguu.nenkanyarikuri.ui.year

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Comparison
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.domain.LedgerAccount
import com.studioguu.nenkanyarikuri.domain.LedgerCategory
import com.studioguu.nenkanyarikuri.domain.LedgerItem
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
    add(TableRow.Free)
    ledger.accounts.forEach { add(TableRow.Account(it)) }
}

/** What one cell of the table says. */
data class CellView(
    val text: String = "",
    /** Under the difference in the comparison: the share of the plan. */
    val percent: Long? = null,
    /** Said in place of the share where nothing was planned. */
    val unplanned: Boolean = false,
    /** A plan shown where the actual amount is still to come. */
    val faded: Boolean = false,
    val negative: Boolean = false,
    /** Further from the plan than the threshold. */
    val exceeds: Boolean = false,
)

/** The cell of [row] in [month], or in the year's total column when [month] is null. */
fun cellView(ledger: Ledger, row: TableRow, mode: TableMode, year: Int, month: BudgetMonth?): CellView {
    val months = month?.let(::listOf) ?: Ledger.monthsOf(year)
    val items = when (row) {
        is TableRow.Item -> listOf(row.item)
        is TableRow.Subtotal -> ledger.itemsOf(row.category.id)
        TableRow.Income -> ledger.income()
        TableRow.Outflow -> ledger.outflow()
        is TableRow.Account -> ledger.paidFrom(row.account.id)
        TableRow.Free -> emptyList()
        is TableRow.CategoryTitle, TableRow.SummaryTitle -> return CellView()
    }
    if (mode == TableMode.COMPARE) {
        val result = if (row == TableRow.Free) ledger.compareFree(months) else ledger.compare(items, months)
        return comparisonView(result, isItem = row is TableRow.Item)
    }
    if (row is TableRow.Item) return itemView(ledger, row.item, mode, months, isTotal = month == null)
    val sum = months.sumOf {
        val amounts = if (row == TableRow.Free) ledger.free(it) else ledger.amounts(items, it)
        if (mode == TableMode.PLAN) amounts.plan else amounts.expected
    }
    return amountView(sum)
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
    if (isTotal) {
        // The year's actual total is what the year is expected to come to.
        if (cells.all { it.actual == null && (it.isPast || it.plan == null) }) return CellView()
        return amountView(cells.sumOf { it.expected })
    }
    val cell = cells.single()
    cell.actual?.let { return amountView(it) }
    val coming = cell.plan.takeUnless { cell.isPast } ?: return CellView()
    return amountView(coming).copy(faded = true)
}

private fun amountView(amount: Long) = CellView(formatAmount(amount), negative = amount < 0)

private fun comparisonView(result: Comparison?, isItem: Boolean): CellView {
    if (result == null) return CellView()
    return CellView(
        text = formatDifference(result.difference),
        percent = result.percent,
        unplanned = isItem && result.isUnplanned,
        negative = result.difference < 0,
        exceeds = result.exceeds,
    )
}

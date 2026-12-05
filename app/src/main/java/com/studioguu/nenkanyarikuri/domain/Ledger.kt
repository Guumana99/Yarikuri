package com.studioguu.nenkanyarikuri.domain

import java.time.LocalDate
import kotlin.math.abs

data class LedgerCategory(val id: Long, val name: String, val isIncome: Boolean, val sortOrder: Int)

data class LedgerAccount(val id: Long, val name: String, val sortOrder: Int)

data class LedgerItem(
    val id: Long,
    val name: String,
    val categoryId: Long,
    val accountId: Long? = null,
    val isCard: Boolean = false,
    val isActive: Boolean = true,
    val sortOrder: Int = 0,
)

/** A stored amount: planned, or the actual one that confirms its item and month. */
data class LedgerEntry(val itemId: Long, val month: BudgetMonth, val isActual: Boolean, val amount: Long)

/** One item in one month. */
data class Cell(val plan: Long?, val actual: Long?, val isPast: Boolean) {
    val isConfirmed: Boolean get() = actual != null

    /** What the month is expected to come to: the actual if confirmed, else the plan, or nothing once over. */
    val expected: Long get() = actual ?: if (isPast) 0L else plan ?: 0L
}

/** A sum of planned and of expected amounts. */
data class Amounts(val plan: Long = 0, val expected: Long = 0) {
    operator fun plus(other: Amounts) = Amounts(plan + other.plan, expected + other.expected)

    operator fun minus(other: Amounts) = Amounts(plan - other.plan, expected - other.expected)
}

/** Actual against plan. Only confirmed cells and cells of months that are over are compared. */
data class Comparison(val plan: Long, val actual: Long, private val threshold: Int) {
    val difference: Long get() = actual - plan

    /** Actual as a share of plan, in whole percent; null when there is no positive plan to divide by. */
    val percent: Long? get() = if (plan > 0) Math.floorDiv(actual * 100 + plan / 2, plan) else null

    /** Further from the plan than the threshold allows (exactly at it is still within). */
    val exceeds: Boolean get() = plan > 0 && abs(difference) * 100 > plan * threshold

    /** Money moved where none was planned. */
    val isUnplanned: Boolean get() = plan == 0L && actual != 0L
}

/**
 * Every sum the screens show, worked out from the stored amounts and never stored itself.
 *
 * With the card feature off, cards are left out of everything. Items no longer in use are counted
 * like any other; screens only leave out their rows.
 */
class Ledger(
    categories: List<LedgerCategory>,
    accounts: List<LedgerAccount>,
    items: List<LedgerItem>,
    entries: List<LedgerEntry>,
    rule: MonthRule,
    today: LocalDate,
    val cardEnabled: Boolean,
    private val threshold: Int,
    calendar: BusinessCalendar = BusinessCalendar.JAPAN,
) {
    val period = MonthPeriod(rule, calendar)

    /** The budget month today lies in; the months before it are over. */
    val currentMonth: BudgetMonth = period.budgetMonthOf(today)

    val categories = categories.sortedWith(compareBy({ it.sortOrder }, { it.id }))
    val accounts = accounts.sortedWith(compareBy({ it.sortOrder }, { it.id }))

    /** The items that count, in the order of the lists. */
    val items = items.filter { cardEnabled || !it.isCard }.sortedWith(compareBy({ it.sortOrder }, { it.id }))

    private val byId = this.items.associateBy { it.id }
    private val byCategory = this.items.groupBy { it.categoryId }
    private val incomeCategoryIds = categories.filter { it.isIncome }.map { it.id }.toSet()
    private val incomeItems = this.items.filter { it.categoryId in incomeCategoryIds }
    private val outflowItems = this.items.filter { it.categoryId !in incomeCategoryIds }
    private val plans = entries.filterNot { it.isActual }.associate { (it.itemId to it.month) to it.amount }
    private val actuals = entries.filter { it.isActual }.associate { (it.itemId to it.month) to it.amount }
    private val plannedItems = entries.filterNot { it.isActual }.groupBy({ it.month.year }, { it.itemId })

    fun isPast(month: BudgetMonth): Boolean = month < currentMonth

    fun isIncome(item: LedgerItem): Boolean = item.categoryId in incomeCategoryIds

    fun cell(itemId: Long, month: BudgetMonth): Cell =
        Cell(plans[itemId to month], actuals[itemId to month], isPast(month))

    // Which items a row stands for.

    fun itemsOf(categoryId: Long): List<LedgerItem> = byCategory[categoryId].orEmpty()

    /** The rows of a category: its items still in use. */
    fun shownItemsOf(categoryId: Long): List<LedgerItem> = itemsOf(categoryId).filter { it.isActive }

    fun income(): List<LedgerItem> = incomeItems

    fun outflow(): List<LedgerItem> = outflowItems

    /**
     * What has to be moved into an account: everything going out that is tied to it, card bills
     * included. Income tied to an account is money arriving there, so it is not part of this.
     */
    fun paidFrom(accountId: Long): List<LedgerItem> = outflowItems.filter { it.accountId == accountId }

    fun cards(): List<LedgerItem> = items.filter { it.isCard }

    // Sums.

    fun amounts(of: List<LedgerItem>, month: BudgetMonth): Amounts {
        var plan = 0L
        var expected = 0L
        for (item in of) {
            val cell = cell(item.id, month)
            plan += cell.plan ?: 0L
            expected += cell.expected
        }
        return Amounts(plan, expected)
    }

    /** Income less everything going out. */
    fun free(month: BudgetMonth): Amounts = amounts(incomeItems, month) - amounts(outflowItems, month)

    /** The twelve months of [year] added up. */
    fun yearAmounts(year: Int, of: (BudgetMonth) -> Amounts): Amounts =
        monthsOf(year).fold(Amounts()) { sum, month -> sum + of(month) }

    /** The items among [of] still waiting for an actual amount in [month]. */
    fun unconfirmedCount(of: List<LedgerItem>, month: BudgetMonth): Int =
        of.count { it.isActive && !cell(it.id, month).isConfirmed }

    // Comparison.

    /** Null where there is nothing to compare: not confirmed and not over, or neither amount. */
    fun compare(itemId: Long, month: BudgetMonth): Comparison? {
        val cell = target(itemId, month) ?: return null
        return Comparison(cell.plan ?: 0L, cell.actual ?: 0L, threshold)
    }

    /** Several items over several months, adding up only the cells that are compared. */
    fun compare(of: List<LedgerItem>, months: List<BudgetMonth>): Comparison? {
        val totals = totals(of, months) ?: return null
        return Comparison(totals.first, totals.second, threshold)
    }

    /** The free allowance as planned against as it turned out, over the compared cells. */
    fun compareFree(months: List<BudgetMonth>): Comparison? {
        val income = totals(incomeItems, months)
        val outflow = totals(outflowItems, months)
        if (income == null && outflow == null) return null
        return Comparison(
            (income?.first ?: 0L) - (outflow?.first ?: 0L),
            (income?.second ?: 0L) - (outflow?.second ?: 0L),
            threshold,
        )
    }

    private fun target(itemId: Long, month: BudgetMonth): Cell? {
        if (itemId !in byId) return null
        val cell = cell(itemId, month)
        val compared = cell.isConfirmed || cell.isPast
        return cell.takeIf { compared && (it.plan != null || it.actual != null) }
    }

    /** Planned and actual sums of the compared cells; null when there are none. */
    private fun totals(of: List<LedgerItem>, months: List<BudgetMonth>): Pair<Long, Long>? {
        var plan = 0L
        var actual = 0L
        var any = false
        for (item in of) {
            for (month in months) {
                val cell = target(item.id, month) ?: continue
                any = true
                plan += cell.plan ?: 0L
                actual += cell.actual ?: 0L
            }
        }
        return if (any) plan to actual else null
    }

    // A new year's plan.

    /**
     * Whether to offer copying last year's plan into [year]: it has no plan at all, the year before
     * has one for an item still in use, and the user has not said no for [year].
     */
    fun offersCopyInto(year: Int, skippedYears: Set<Int>, allItems: List<LedgerItem>): Boolean {
        if (year in skippedYears || year in plannedItems) return false
        val inUse = allItems.filter { it.isActive }.map { it.id }.toSet()
        return plannedItems[year - 1].orEmpty().any { it in inUse }
    }

    companion object {
        fun monthsOf(year: Int): List<BudgetMonth> = (1..12).map { BudgetMonth(year, it) }
    }
}

/** How far a typed plan reaches. */
enum class PlanScope {
    THIS_MONTH, TO_DECEMBER, WHOLE_YEAR;

    fun months(from: BudgetMonth): List<BudgetMonth> = when (this) {
        THIS_MONTH -> listOf(from)
        TO_DECEMBER -> Ledger.monthsOf(from.year).filter { it >= from }
        WHOLE_YEAR -> Ledger.monthsOf(from.year)
    }
}

package com.studioguu.nenkanyarikuri.domain

import java.time.LocalDate
import kotlin.math.abs

data class LedgerCategory(val id: Long, val name: String, val type: CategoryType, val sortOrder: Int) {
    val isIncome: Boolean get() = type.isIncome
}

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

/** Whether a difference is welcome. */
enum class Tone { NEUTRAL, GOOD, BAD }

/**
 * Actual against plan. Only confirmed cells are compared. The difference is always actual less
 * plan; whether that is welcome depends on the type, and shows in the [tone] only.
 *
 * @param higherIsBetter true for income, saving, investment and the free allowance, false for
 *   expenses; null for a sum of different types, which has amounts only.
 */
data class Comparison(val plan: Long, val actual: Long, private val threshold: Int, val higherIsBetter: Boolean?) {
    /** Actual less plan; null for a sum of different types. */
    val difference: Long?
        get() = higherIsBetter?.let { actual - plan }

    /**
     * Actual over plan in whole percent, never signed; null for a sum of different types and where
     * there is no positive plan to divide by (unless both are nil, which is the same amount: 100).
     */
    val percent: Long?
        get() {
            if (difference == null) return null
            if (actual == plan) return 100
            if (plan <= 0) return null
            return (actual * 100 + plan / 2).floorDiv(plan)
        }

    /** Further from the plan than the threshold allows (exactly at it is still within). */
    val exceeds: Boolean get() = plan > 0 && abs(actual - plan) * 100 > plan * threshold

    /** Money moved where none was planned. */
    val isUnplanned: Boolean get() = plan == 0L && actual > 0L

    /** What colour the difference deserves: none within the threshold. */
    val tone: Tone
        get() {
            val by = difference ?: return Tone.NEUTRAL
            return when {
                !exceeds && !isUnplanned -> Tone.NEUTRAL
                (by > 0) == higherIsBetter -> Tone.GOOD
                else -> Tone.BAD
            }
        }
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
    private val typeOfCategory = categories.associate { it.id to it.type }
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

    /** What has been entered as actual for [of] in [month]. An item not entered yet counts as 0: the plan does not stand in. */
    fun actualSum(of: List<LedgerItem>, month: BudgetMonth): Long = of.sumOf { cell(it.id, month).actual ?: 0L }

    /** Income less everything going out. */
    fun free(month: BudgetMonth): Amounts = amounts(incomeItems, month) - amounts(outflowItems, month)

    /** The twelve months of [year] added up. */
    fun yearAmounts(year: Int, of: (BudgetMonth) -> Amounts): Amounts =
        monthsOf(year).fold(Amounts()) { sum, month -> sum + of(month) }

    /** The items among [of] still waiting for an actual amount in [month]. */
    fun unconfirmedCount(of: List<LedgerItem>, month: BudgetMonth): Int =
        of.count { it.isActive && !cell(it.id, month).isConfirmed }

    // Comparison. Only confirmed cells take part: a month that went by without being entered counts
    // as nothing in what is expected, but is not held against the plan.

    /** Null where the item has not been confirmed for the month. */
    fun compare(itemId: Long, month: BudgetMonth): Comparison? {
        val item = byId[itemId] ?: return null
        return compare(listOf(item), listOf(month))
    }

    /**
     * Several items over several months, adding up the confirmed cells only, their plans and their
     * actuals alike; null when nothing is confirmed.
     */
    fun compare(of: List<LedgerItem>, months: List<BudgetMonth>): Comparison? {
        val totals = totals(of, months) ?: return null
        return Comparison(totals.first, totals.second, threshold, higherIsBetter(of, months))
    }

    /**
     * The direction of a sum: that of its type if it has only one, else null. An item no longer in
     * use takes part only where it has something confirmed in [months].
     */
    private fun higherIsBetter(of: List<LedgerItem>, months: List<BudgetMonth>): Boolean? =
        of.filter { item -> item.isActive || months.any { cell(item.id, it).isConfirmed } }
            .mapNotNull { typeOfCategory[it.categoryId] }
            .distinct()
            .singleOrNull()
            ?.higherIsBetter

    /**
     * The free allowance as planned against as it turned out. Only the months with everything
     * confirmed take part: a month entered in part would show an allowance nobody has. Null when
     * there is no such month.
     */
    fun compareFree(months: List<BudgetMonth>): Comparison? {
        val complete = months.filter(::isFreeComplete)
        val income = totals(incomeItems, complete)
        val outflow = totals(outflowItems, complete)
        if (income == null && outflow == null) return null
        return Comparison(
            (income?.first ?: 0L) - (outflow?.first ?: 0L),
            (income?.second ?: 0L) - (outflow?.second ?: 0L),
            threshold,
            higherIsBetter = true,
        )
    }

    /**
     * Whether every item with a figure in [month], planned or actual, is confirmed. Only the items
     * in use are asked: one no longer in use is not on the screen and cannot be confirmed (its
     * amounts still count in the sums); items with neither figure do not take part.
     */
    fun isFreeComplete(month: BudgetMonth): Boolean {
        val cells = figures(month)
        return cells.isNotEmpty() && unconfirmed(month).isEmpty()
    }

    /**
     * Whether the comparison of the free allowance of [month] is held back, and said to be: some
     * item is still unconfirmed, in a month that is over or has been entered in part. A month from
     * now on with nothing entered yet is simply not compared.
     */
    fun isFreeIncomplete(month: BudgetMonth): Boolean {
        val cells = figures(month)
        return unconfirmed(month).isNotEmpty() && (isPast(month) || cells.any { it.isConfirmed })
    }

    private fun figures(month: BudgetMonth): List<Cell> =
        items.map { cell(it.id, month) }.filter { it.plan != null || it.actual != null }

    /** The cells of the items in use with a figure and no confirmation. */
    private fun unconfirmed(month: BudgetMonth): List<Cell> =
        items.filter { it.isActive }.map { cell(it.id, month) }
            .filter { (it.plan != null || it.actual != null) && !it.isConfirmed }

    /** A planned amount whose month went by without an actual being entered. */
    fun isNotEntered(itemId: Long, month: BudgetMonth): Boolean {
        if (itemId !in byId) return false
        val cell = cell(itemId, month)
        return cell.isPast && !cell.isConfirmed && cell.plan != null
    }

    /** Planned and actual sums of the confirmed cells; null when there are none. */
    private fun totals(of: List<LedgerItem>, months: List<BudgetMonth>): Pair<Long, Long>? {
        var plan = 0L
        var actual = 0L
        var any = false
        for (item in of) {
            if (item.id !in byId) continue
            for (month in months) {
                val cell = cell(item.id, month)
                val entered = cell.actual ?: continue
                any = true
                plan += cell.plan ?: 0L
                actual += entered
            }
        }
        return if (any) plan to actual else null
    }

    // Confirming.

    /** The rows of the actual-amounts screen still to be confirmed, with the amount their plan gives. */
    fun planToConfirm(month: BudgetMonth): Map<Long, Long> =
        categories.flatMap { shownItemsOf(it.id) }
            .filter { !cell(it.id, month).isConfirmed }
            .associate { it.id to (cell(it.id, month).plan ?: 0L) }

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

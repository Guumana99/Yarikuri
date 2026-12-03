package com.studioguu.nenkanyarikuri.domain

import java.time.LocalDate
import java.time.YearMonth

/** Which calendar month a period is named after when it does not start on the 1st. */
enum class MonthNaming { START_MONTH, END_MONTH }

/** The days of one budget month, both ends included. */
data class DatePeriod(val start: LocalDate, val endInclusive: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = date >= start && date <= endInclusive
}

object MonthPeriod {
    const val MIN_START_DAY = 1
    const val MAX_START_DAY = 28

    /** The days of [month]. */
    fun periodOf(month: BudgetMonth, startDay: Int, naming: MonthNaming): DatePeriod {
        val start = YearMonth.of(month.year, month.month)
            .minusMonths(nameOffset(startDay, naming))
            .atDay(startDay)
        return DatePeriod(start, start.plusMonths(1).minusDays(1))
    }

    /** The budget month [date] belongs to. */
    fun budgetMonthOf(date: LocalDate, startDay: Int, naming: MonthNaming): BudgetMonth {
        val offset = nameOffset(startDay, naming)
        val startMonth = YearMonth.from(date)
            .minusMonths(if (date.dayOfMonth >= startDay) 0L else 1L)
        val name = startMonth.plusMonths(offset)
        return BudgetMonth(name.year, name.monthValue)
    }

    /** How many months the name is ahead of the month the period starts in. */
    private fun nameOffset(startDay: Int, naming: MonthNaming): Long {
        require(startDay in MIN_START_DAY..MAX_START_DAY) { "start day must be 1..28: $startDay" }
        // A period starting on the 1st lies within one calendar month, whatever the naming.
        return if (startDay > MIN_START_DAY && naming == MonthNaming.END_MONTH) 1L else 0L
    }
}

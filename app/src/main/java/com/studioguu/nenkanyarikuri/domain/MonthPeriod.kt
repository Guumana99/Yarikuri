package com.studioguu.nenkanyarikuri.domain

import java.time.LocalDate
import java.time.YearMonth

/** Which calendar month a period is named after. */
enum class MonthNaming { START_MONTH, END_MONTH }

/** What happens when the start day falls on a day off. */
enum class HolidayShift { NONE, PREVIOUS_BUSINESS_DAY, NEXT_BUSINESS_DAY }

/**
 * How the user cuts the year into months.
 *
 * [startDay] is 1..30, or [MONTH_END]. "Month end" is stored as 31: a start day a month does not
 * have becomes that month's last day, so 31 is always the last day.
 */
data class MonthRule(
    val startDay: Int = MIN_START_DAY,
    val holidayShift: HolidayShift = HolidayShift.NONE,
    val naming: MonthNaming = MonthNaming.START_MONTH,
) {
    init {
        require(startDay in MIN_START_DAY..MONTH_END) { "start day must be 1..31: $startDay" }
    }

    /** Starting on the 1st without shifting: budget months are calendar months, [naming] is unused. */
    val isCalendarMonth: Boolean get() = startDay == MIN_START_DAY && holidayShift == HolidayShift.NONE

    companion object {
        const val MIN_START_DAY = 1
        const val MAX_NUMBERED_START_DAY = 30
        const val MONTH_END = 31
    }
}

/** The days of one budget month, both ends included. */
data class DatePeriod(val start: LocalDate, val endInclusive: LocalDate) {
    operator fun contains(date: LocalDate): Boolean = date >= start && date <= endInclusive
}

class MonthPeriod(
    private val rule: MonthRule,
    private val calendar: BusinessCalendar = BusinessCalendar.JAPAN,
) {
    /** The first day of [month]: the start day of its base month, moved off a day off if asked to. */
    fun startOf(month: BudgetMonth): LocalDate {
        val base = YearMonth.of(month.year, month.month).minusMonths(nameOffset)
        var day = base.atDay(minOf(rule.startDay, base.lengthOfMonth()))
        val step = when (rule.holidayShift) {
            HolidayShift.NONE -> return day
            HolidayShift.PREVIOUS_BUSINESS_DAY -> -1L
            HolidayShift.NEXT_BUSINESS_DAY -> 1L
        }
        while (calendar.isDayOff(day)) day = day.plusDays(step)
        return day
    }

    /** The days of [month]: from its start to the day before the next month starts. */
    fun periodOf(month: BudgetMonth): DatePeriod =
        DatePeriod(startOf(month), startOf(month.plusMonths(1)).minusDays(1))

    /** The budget month [date] belongs to. */
    fun budgetMonthOf(date: LocalDate): BudgetMonth {
        // A guess from the calendar; shifting can put the answer a month to either side.
        var month = BudgetMonth.of(YearMonth.from(date).plusMonths(nameOffset))
        while (startOf(month) > date) month = month.plusMonths(-1)
        while (startOf(month.plusMonths(1)) <= date) month = month.plusMonths(1)
        return month
    }

    /** How many months the name is ahead of the base month. */
    private val nameOffset: Long
        get() = if (!rule.isCalendarMonth && rule.naming == MonthNaming.END_MONTH) 1L else 0L
}

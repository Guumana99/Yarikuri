package com.studioguu.nenkanyarikuri.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When the notice at the start of a budget month is due (docs/お知らせ通知_仕様.md).
 * Start days come from [MonthPeriod.startOf], so they match what the screens show.
 */
class PaydayNotice(
    rule: MonthRule,
    calendar: BusinessCalendar = BusinessCalendar.JAPAN,
) {
    private val period = MonthPeriod(rule, calendar)

    /**
     * The next time to post: 9:00 on the start day of the month [now] falls in, if that is still
     * ahead; otherwise 9:00 on the start day of the month after.
     */
    fun nextAt(now: LocalDateTime): LocalDateTime {
        val month = period.budgetMonthOf(now.toLocalDate())
        val thisStart = period.startOf(month).atTime(TIME)
        return if (thisStart > now) thisStart else period.startOf(month.plusMonths(1)).atTime(TIME)
    }

    /**
     * Whether [today] is the first day of its budget month. A notice that arrives on another day
     * (the device was off for long) is not posted: a month gone by is not announced late.
     */
    fun isStartDay(today: LocalDate): Boolean = period.startOf(period.budgetMonthOf(today)) == today

    /** The month the notice names: the budget month [today] falls in. */
    fun monthOf(today: LocalDate): BudgetMonth = period.budgetMonthOf(today)

    companion object {
        val TIME: LocalTime = LocalTime.of(9, 0)

        /** How long after [TIME] the system may post it; no exact-alarm permission is used. */
        const val WINDOW_MINUTES = 30L
    }
}

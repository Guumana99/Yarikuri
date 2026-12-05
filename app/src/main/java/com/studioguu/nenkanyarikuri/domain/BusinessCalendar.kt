package com.studioguu.nenkanyarikuri.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

/**
 * Which days are days off: weekends, the national holidays in [holidays], and 12/31 to 1/3.
 * A year the holiday data does not cover is judged by weekends and the new year days alone.
 */
class BusinessCalendar(private val holidays: Set<LocalDate>) {
    fun isDayOff(date: LocalDate): Boolean =
        date.dayOfWeek == DayOfWeek.SATURDAY ||
            date.dayOfWeek == DayOfWeek.SUNDAY ||
            isYearEnd(date) ||
            date in holidays

    private fun isYearEnd(date: LocalDate): Boolean =
        (date.month == Month.DECEMBER && date.dayOfMonth == 31) ||
            (date.month == Month.JANUARY && date.dayOfMonth <= 3)

    companion object {
        val JAPAN = BusinessCalendar(JapaneseHolidays.dates)
    }
}

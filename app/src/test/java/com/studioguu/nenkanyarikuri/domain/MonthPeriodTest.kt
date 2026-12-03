package com.studioguu.nenkanyarikuri.domain

import com.studioguu.nenkanyarikuri.domain.MonthNaming.END_MONTH
import com.studioguu.nenkanyarikuri.domain.MonthNaming.START_MONTH
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthPeriodTest {
    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)

    private fun assertPeriod(
        year: Int,
        month: Int,
        startDay: Int,
        naming: MonthNaming,
        start: LocalDate,
        end: LocalDate,
    ) = assertEquals(
        DatePeriod(start, end),
        MonthPeriod.periodOf(BudgetMonth(year, month), startDay, naming),
    )

    private fun assertMonth(date: LocalDate, startDay: Int, naming: MonthNaming, year: Int, month: Int) =
        assertEquals(BudgetMonth(year, month), MonthPeriod.budgetMonthOf(date, startDay, naming))

    @Test
    fun startingOnTheFirstIsTheCalendarMonth() {
        for (naming in MonthNaming.entries) {
            assertPeriod(2026, 12, 1, naming, date(2026, 12, 1), date(2026, 12, 31))
            assertPeriod(2027, 1, 1, naming, date(2027, 1, 1), date(2027, 1, 31))
            assertMonth(date(2026, 12, 1), 1, naming, 2026, 12)
            assertMonth(date(2026, 12, 31), 1, naming, 2026, 12)
            assertMonth(date(2027, 1, 1), 1, naming, 2027, 1)
        }
    }

    @Test
    fun namedAfterTheStartingMonth() {
        assertPeriod(2026, 12, 25, START_MONTH, date(2026, 12, 25), date(2027, 1, 24))
        assertMonth(date(2026, 12, 24), 25, START_MONTH, 2026, 11)
        assertMonth(date(2026, 12, 25), 25, START_MONTH, 2026, 12)
        assertMonth(date(2027, 1, 1), 25, START_MONTH, 2026, 12)
        assertMonth(date(2027, 1, 24), 25, START_MONTH, 2026, 12)
        assertMonth(date(2027, 1, 25), 25, START_MONTH, 2027, 1)
    }

    @Test
    fun namedAfterTheEndingMonth() {
        assertPeriod(2027, 1, 25, END_MONTH, date(2026, 12, 25), date(2027, 1, 24))
        assertPeriod(2026, 12, 25, END_MONTH, date(2026, 11, 25), date(2026, 12, 24))
        assertMonth(date(2026, 12, 24), 25, END_MONTH, 2026, 12)
        assertMonth(date(2026, 12, 25), 25, END_MONTH, 2027, 1)
        assertMonth(date(2027, 1, 24), 25, END_MONTH, 2027, 1)
        assertMonth(date(2027, 1, 25), 25, END_MONTH, 2027, 2)
    }

    @Test
    fun februaryInACommonYear() {
        assertPeriod(2027, 2, 1, START_MONTH, date(2027, 2, 1), date(2027, 2, 28))
        assertPeriod(2027, 2, 25, START_MONTH, date(2027, 2, 25), date(2027, 3, 24))
        assertPeriod(2027, 2, 25, END_MONTH, date(2027, 1, 25), date(2027, 2, 24))
        assertPeriod(2027, 2, 28, START_MONTH, date(2027, 2, 28), date(2027, 3, 27))
        assertPeriod(2027, 1, 28, START_MONTH, date(2027, 1, 28), date(2027, 2, 27))
        assertMonth(date(2027, 2, 28), 28, START_MONTH, 2027, 2)
        assertMonth(date(2027, 2, 27), 28, START_MONTH, 2027, 1)
    }

    @Test
    fun februaryInALeapYear() {
        assertPeriod(2028, 2, 1, START_MONTH, date(2028, 2, 1), date(2028, 2, 29))
        assertPeriod(2028, 1, 28, START_MONTH, date(2028, 1, 28), date(2028, 2, 27))
        assertPeriod(2028, 2, 28, START_MONTH, date(2028, 2, 28), date(2028, 3, 27))
        assertPeriod(2028, 3, 25, END_MONTH, date(2028, 2, 25), date(2028, 3, 24))
        assertMonth(date(2028, 2, 29), 1, START_MONTH, 2028, 2)
        assertMonth(date(2028, 2, 29), 28, START_MONTH, 2028, 2)
        assertMonth(date(2028, 2, 29), 25, END_MONTH, 2028, 3)
    }

    /** Every day lies in the period of its own month, and the next period starts the day after. */
    @Test
    fun bothDirectionsAgreeForEveryDayAndSetting() {
        for (startDay in 1..28) {
            for (naming in MonthNaming.entries) {
                var day = date(2026, 1, 1)
                while (day <= date(2029, 1, 1)) {
                    val month = MonthPeriod.budgetMonthOf(day, startDay, naming)
                    val period = MonthPeriod.periodOf(month, startDay, naming)
                    assertTrue("$day $startDay $naming $month $period", day in period)
                    val dayAfter = period.endInclusive.plusDays(1)
                    val next = MonthPeriod.budgetMonthOf(dayAfter, startDay, naming)
                    assertEquals(dayAfter, MonthPeriod.periodOf(next, startDay, naming).start)
                    day = day.plusDays(1)
                }
            }
        }
    }

    @Test
    fun startDayOutsideOneToTwentyEightIsRejected() {
        for (startDay in listOf(0, 29)) {
            assertThrows(IllegalArgumentException::class.java) {
                MonthPeriod.periodOf(BudgetMonth(2026, 12), startDay, START_MONTH)
            }
            assertThrows(IllegalArgumentException::class.java) {
                MonthPeriod.budgetMonthOf(date(2026, 12, 1), startDay, START_MONTH)
            }
        }
    }

    @Test
    fun storedKeyIsYearAndMonth() {
        assertEquals(202612, BudgetMonth(2026, 12).key)
        assertEquals(BudgetMonth(2027, 1), BudgetMonth.fromKey(202701))
        assertThrows(IllegalArgumentException::class.java) { BudgetMonth.fromKey(202613) }
    }
}

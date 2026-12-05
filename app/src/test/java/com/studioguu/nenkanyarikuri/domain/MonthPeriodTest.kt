package com.studioguu.nenkanyarikuri.domain

import com.studioguu.nenkanyarikuri.domain.HolidayShift.NEXT_BUSINESS_DAY
import com.studioguu.nenkanyarikuri.domain.HolidayShift.NONE
import com.studioguu.nenkanyarikuri.domain.HolidayShift.PREVIOUS_BUSINESS_DAY
import com.studioguu.nenkanyarikuri.domain.MonthNaming.END_MONTH
import com.studioguu.nenkanyarikuri.domain.MonthNaming.START_MONTH
import com.studioguu.nenkanyarikuri.domain.MonthRule.Companion.MONTH_END
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthPeriodTest {
    private fun date(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)

    private fun period(startDay: Int, shift: HolidayShift = NONE, naming: MonthNaming = START_MONTH) =
        MonthPeriod(MonthRule(startDay, shift, naming))

    private fun MonthPeriod.assertPeriod(year: Int, month: Int, start: LocalDate, end: LocalDate) =
        assertEquals(DatePeriod(start, end), periodOf(BudgetMonth(year, month)))

    private fun MonthPeriod.assertMonth(date: LocalDate, year: Int, month: Int) =
        assertEquals(BudgetMonth(year, month), budgetMonthOf(date))

    @Test
    fun startingOnTheFirstWithoutShiftIsTheCalendarMonth() {
        for (naming in MonthNaming.entries) {
            val p = period(1, NONE, naming)
            p.assertPeriod(2026, 12, date(2026, 12, 1), date(2026, 12, 31))
            p.assertPeriod(2027, 1, date(2027, 1, 1), date(2027, 1, 31))
            p.assertMonth(date(2026, 12, 1), 2026, 12)
            p.assertMonth(date(2026, 12, 31), 2026, 12)
            p.assertMonth(date(2027, 1, 1), 2027, 1)
        }
    }

    /** Changed from the first version: starting on the 1st still uses the naming once it shifts. */
    @Test
    fun startingOnTheFirstWithShiftUsesTheNaming() {
        // 2027/1/1..3 are days off, 1/4 is a Monday; 2027/2/1 is a Monday.
        period(1, NEXT_BUSINESS_DAY, START_MONTH).assertPeriod(2027, 1, date(2027, 1, 4), date(2027, 1, 31))
        period(1, NEXT_BUSINESS_DAY, END_MONTH).assertPeriod(2027, 2, date(2027, 1, 4), date(2027, 1, 31))
    }

    @Test
    fun namedAfterTheStartingMonth() {
        val p = period(25, NONE, START_MONTH)
        p.assertPeriod(2026, 12, date(2026, 12, 25), date(2027, 1, 24))
        p.assertMonth(date(2026, 12, 24), 2026, 11)
        p.assertMonth(date(2026, 12, 25), 2026, 12)
        p.assertMonth(date(2027, 1, 1), 2026, 12)
        p.assertMonth(date(2027, 1, 24), 2026, 12)
        p.assertMonth(date(2027, 1, 25), 2027, 1)
    }

    @Test
    fun namedAfterTheEndingMonth() {
        val p = period(25, NONE, END_MONTH)
        p.assertPeriod(2027, 1, date(2026, 12, 25), date(2027, 1, 24))
        p.assertPeriod(2026, 12, date(2026, 11, 25), date(2026, 12, 24))
        p.assertMonth(date(2026, 12, 24), 2026, 12)
        p.assertMonth(date(2026, 12, 25), 2027, 1)
        p.assertMonth(date(2027, 1, 24), 2027, 1)
        p.assertMonth(date(2027, 1, 25), 2027, 2)
    }

    @Test
    fun februaryInCommonAndLeapYears() {
        period(1).assertPeriod(2027, 2, date(2027, 2, 1), date(2027, 2, 28))
        period(1).assertPeriod(2028, 2, date(2028, 2, 1), date(2028, 2, 29))
        period(28).assertPeriod(2027, 1, date(2027, 1, 28), date(2027, 2, 27))
        period(28).assertPeriod(2028, 2, date(2028, 2, 28), date(2028, 3, 27))
        period(25, NONE, END_MONTH).assertPeriod(2028, 3, date(2028, 2, 25), date(2028, 3, 24))
        period(25, NONE, END_MONTH).assertMonth(date(2028, 2, 29), 2028, 3)
    }

    @Test
    fun startingOnTheThirtiethUsesTheLastDayOfFebruary() {
        val p = period(30)
        p.assertPeriod(2027, 1, date(2027, 1, 30), date(2027, 2, 27))
        p.assertPeriod(2027, 2, date(2027, 2, 28), date(2027, 3, 29))
        p.assertPeriod(2027, 3, date(2027, 3, 30), date(2027, 4, 29))
        p.assertPeriod(2028, 2, date(2028, 2, 29), date(2028, 3, 29))
        p.assertMonth(date(2027, 2, 27), 2027, 1)
        p.assertMonth(date(2027, 2, 28), 2027, 2)
    }

    @Test
    fun startingAtTheMonthEnd() {
        val p = period(MONTH_END)
        p.assertPeriod(2027, 1, date(2027, 1, 31), date(2027, 2, 27))
        p.assertPeriod(2027, 2, date(2027, 2, 28), date(2027, 3, 30))
        p.assertPeriod(2027, 4, date(2027, 4, 30), date(2027, 5, 30))
        p.assertPeriod(2028, 2, date(2028, 2, 29), date(2028, 3, 30))
        period(MONTH_END, NONE, END_MONTH).assertPeriod(2027, 3, date(2027, 2, 28), date(2027, 3, 30))
    }

    @Test
    fun previousBusinessDayFromAWeekend() {
        // 2027/12/25 is a Saturday.
        val p = period(25, PREVIOUS_BUSINESS_DAY)
        p.assertPeriod(2027, 12, date(2027, 12, 24), date(2028, 1, 24))
        p.assertMonth(date(2027, 12, 23), 2027, 11)
        p.assertMonth(date(2027, 12, 24), 2027, 12)
    }

    @Test
    fun shiftingOffAHoliday() {
        // 2026/2/23 (Monday) is the Emperor's birthday, after a weekend.
        assertEquals(date(2026, 2, 20), period(23, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(2026, 2)))
        assertEquals(date(2026, 2, 24), period(23, NEXT_BUSINESS_DAY).startOf(BudgetMonth(2026, 2)))
    }

    @Test
    fun shiftingOverARunOfDaysOff() {
        // 2026/5/2..6: a weekend, then holidays up to the substitute holiday on the 6th.
        assertEquals(date(2026, 5, 1), period(5, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(2026, 5)))
        assertEquals(date(2026, 5, 7), period(5, NEXT_BUSINESS_DAY).startOf(BudgetMonth(2026, 5)))
        // 2026/9/19..23.
        assertEquals(date(2026, 9, 18), period(22, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(2026, 9)))
        assertEquals(date(2026, 9, 24), period(22, NEXT_BUSINESS_DAY).startOf(BudgetMonth(2026, 9)))
    }

    @Test
    fun nextBusinessDayMayCrossIntoTheNextMonthAndKeepsTheName() {
        // 2027/1/31 and 2027/2/28 are Sundays.
        val p = period(MONTH_END, NEXT_BUSINESS_DAY)
        p.assertPeriod(2027, 1, date(2027, 2, 1), date(2027, 2, 28))
        p.assertPeriod(2027, 2, date(2027, 3, 1), date(2027, 3, 30))
        p.assertMonth(date(2027, 1, 31), 2026, 12)
        p.assertMonth(date(2027, 2, 1), 2027, 1)
        p.assertMonth(date(2027, 2, 28), 2027, 1)
        p.assertMonth(date(2027, 3, 1), 2027, 2)
    }

    @Test
    fun newYearDaysAreDaysOff() {
        // 2026/12/31 is a Thursday: a day off only because of the new year.
        assertEquals(date(2026, 12, 30), period(MONTH_END, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(2026, 12)))
        assertEquals(date(2027, 1, 4), period(MONTH_END, NEXT_BUSINESS_DAY).startOf(BudgetMonth(2026, 12)))
        assertEquals(date(2026, 12, 30), period(2, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(2027, 1)))
    }

    @Test
    fun yearsOutsideTheDataKnowOnlyWeekendsAndTheNewYear() {
        // 2/11 is a holiday every year, but 2019 and 2030 are not in the data; both are Mondays.
        for (year in listOf(2019, 2030)) {
            assertEquals(date(year, 2, 11), period(11, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(year, 2)))
        }
        // 2030/1/2 is a Wednesday; 2029/12/29..30 is a weekend and 12/31 a new year day.
        assertEquals(date(2029, 12, 28), period(2, PREVIOUS_BUSINESS_DAY).startOf(BudgetMonth(2030, 1)))
        assertEquals(date(2030, 1, 4), period(2, NEXT_BUSINESS_DAY).startOf(BudgetMonth(2030, 1)))
    }

    @Test
    fun theDayBeforeAndOfAShiftedBoundary() {
        val previous = period(25, PREVIOUS_BUSINESS_DAY, END_MONTH)
        previous.assertMonth(date(2027, 12, 23), 2027, 12)
        previous.assertMonth(date(2027, 12, 24), 2028, 1)
        val next = period(25, NEXT_BUSINESS_DAY, START_MONTH)
        next.assertMonth(date(2027, 12, 26), 2027, 11)
        next.assertMonth(date(2027, 12, 27), 2027, 12)
    }

    @Test
    fun theHolidayDataCoversItsYears() {
        assertEquals(2020, JapaneseHolidays.FIRST_YEAR)
        assertEquals(2027, JapaneseHolidays.LAST_YEAR)
        for (year in JapaneseHolidays.FIRST_YEAR..JapaneseHolidays.LAST_YEAR) {
            assertTrue("$year", JapaneseHolidays.dates.count { it.year == year } >= 16)
        }
        assertTrue(BusinessCalendar.JAPAN.isDayOff(date(2027, 3, 22)))
        assertFalse(BusinessCalendar.JAPAN.isDayOff(date(2027, 3, 23)))
    }

    /** Every day lies in the period of its own month, and the next period starts the day after. */
    @Test
    fun bothDirectionsAgreeForEveryDayAndRule() {
        for (startDay in 1..MONTH_END) {
            for (shift in HolidayShift.entries) {
                for (naming in MonthNaming.entries) {
                    val p = period(startDay, shift, naming)
                    var day = date(2019, 6, 1)
                    while (day <= date(2029, 6, 1)) {
                        val month = p.budgetMonthOf(day)
                        val range = p.periodOf(month)
                        assertTrue("$day $startDay $shift $naming $month $range", day in range)
                        val dayAfter = range.endInclusive.plusDays(1)
                        assertEquals(month.plusMonths(1), p.budgetMonthOf(dayAfter))
                        assertEquals(dayAfter, p.startOf(month.plusMonths(1)))
                        day = dayAfter
                    }
                }
            }
        }
    }

    @Test
    fun startDayOutsideTheChoicesIsRejected() {
        for (startDay in listOf(0, 32)) {
            assertThrows(IllegalArgumentException::class.java) { MonthRule(startDay) }
        }
    }

    @Test
    fun storedKeyIsYearAndMonth() {
        assertEquals(202612, BudgetMonth(2026, 12).key)
        assertEquals(BudgetMonth(2027, 1), BudgetMonth.fromKey(202701))
        assertThrows(IllegalArgumentException::class.java) { BudgetMonth.fromKey(202613) }
    }
}

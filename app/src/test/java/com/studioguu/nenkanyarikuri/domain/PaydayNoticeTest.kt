package com.studioguu.nenkanyarikuri.domain

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaydayNoticeTest {
    /** Weekends and 12/31 to 1/3 only, so the cases do not hang on the holiday data. */
    private val plain = BusinessCalendar(emptySet())

    private fun notice(
        startDay: Int,
        shift: HolidayShift = HolidayShift.NONE,
        naming: MonthNaming = MonthNaming.START_MONTH,
    ) = PaydayNotice(MonthRule(startDay, shift, naming), plain)

    private fun at(text: String) = LocalDateTime.parse(text)

    @Test
    fun calendarMonthsGoOffOnTheFirst() {
        assertEquals(at("2027-02-01T09:00"), notice(1).nextAt(at("2027-01-10T10:00")))
    }

    @Test
    fun startDay25BeforeAndAfterNineOnTheDay() {
        val notice = notice(25)
        assertEquals(at("2027-03-25T09:00"), notice.nextAt(at("2027-03-10T12:00")))
        assertEquals(at("2027-03-25T09:00"), notice.nextAt(at("2027-03-25T08:59")))
        // At or after 9:00 on the day, that month is not announced any more.
        assertEquals(at("2027-04-25T09:00"), notice.nextAt(at("2027-03-25T09:00")))
        assertEquals(at("2027-04-25T09:00"), notice.nextAt(at("2027-03-25T10:00")))
    }

    @Test
    fun monthEndAndADayTheMonthDoesNotHave() {
        assertEquals(at("2027-02-28T09:00"), notice(MonthRule.MONTH_END).nextAt(at("2027-02-10T09:00")))
        assertEquals(at("2027-03-31T09:00"), notice(MonthRule.MONTH_END).nextAt(at("2027-02-28T10:00")))
        // 30 in February is its last day.
        assertEquals(at("2027-02-28T09:00"), notice(30).nextAt(at("2027-02-10T09:00")))
        assertEquals(at("2027-03-30T09:00"), notice(30).nextAt(at("2027-02-28T10:00")))
    }

    @Test
    fun aStartDayOnADayOffMovesLikeTheScreens() {
        // 2027-09-25 is a Saturday.
        assertEquals(
            at("2027-09-24T09:00"),
            notice(25, HolidayShift.PREVIOUS_BUSINESS_DAY).nextAt(at("2027-09-10T09:00")),
        )
        assertEquals(
            at("2027-09-27T09:00"),
            notice(25, HolidayShift.NEXT_BUSINESS_DAY).nextAt(at("2027-09-10T09:00")),
        )
    }

    @Test
    fun theNewYearDaysAreDaysOff() {
        // 2028 has no holiday data yet: weekends and 12/31 to 1/3, as the screens judge it.
        val notice = PaydayNotice(MonthRule(1, HolidayShift.NEXT_BUSINESS_DAY), BusinessCalendar.JAPAN)
        assertEquals(at("2028-01-04T09:00"), notice.nextAt(at("2027-12-20T09:00")))
        val previous = PaydayNotice(MonthRule(1, HolidayShift.PREVIOUS_BUSINESS_DAY), BusinessCalendar.JAPAN)
        assertEquals(at("2027-12-30T09:00"), previous.nextAt(at("2027-12-20T09:00")))
    }

    @Test
    fun theMonthIsNamedAsTheAppNamesIt() {
        assertEquals(BudgetMonth(2027, 3), notice(25).monthOf(LocalDate.of(2027, 3, 25)))
        assertEquals(BudgetMonth(2027, 4), notice(25, naming = MonthNaming.END_MONTH).monthOf(LocalDate.of(2027, 3, 25)))
        // Calendar months ignore the naming.
        assertEquals(BudgetMonth(2027, 3), notice(1, naming = MonthNaming.END_MONTH).monthOf(LocalDate.of(2027, 3, 1)))
    }

    @Test
    fun onlyTheStartDayCounts() {
        val notice = notice(25, HolidayShift.PREVIOUS_BUSINESS_DAY)
        assertTrue(notice.isStartDay(LocalDate.of(2027, 9, 24)))
        assertFalse(notice.isStartDay(LocalDate.of(2027, 9, 25)))
        assertFalse(notice.isStartDay(LocalDate.of(2027, 9, 26)))
    }
}

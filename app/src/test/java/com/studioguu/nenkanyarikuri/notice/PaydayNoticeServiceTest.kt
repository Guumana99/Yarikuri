package com.studioguu.nenkanyarikuri.notice

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PaydayNoticeServiceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    private val settings = SettingsRepository(db)
    private val alarm = FakeAlarm()
    private val poster = FakePoster()
    private val marks = FakeMarks()
    private val service = PaydayNoticeService(settings, alarm, poster, marks)

    @After
    fun close() = db.close()

    private fun at(text: String) = LocalDateTime.parse(text)

    /** Start day 25 (2027-03-25 is a Thursday), months named after their start. */
    private suspend fun turnOn() {
        settings.setMonthRule(25, HolidayShift.NONE, MonthNaming.START_MONTH)
        settings.setPaydayNoticeEnabled(true)
    }

    @Test
    fun offByDefaultSetsNoAlarm() = runBlocking {
        service.reschedule(at("2027-03-10T12:00"))
        assertNull(alarm.at)
        assertEquals(1, alarm.cancels)
    }

    @Test
    fun turnedOnTheNextStartDayIsSet() = runBlocking {
        turnOn()
        service.reschedule(at("2027-03-10T12:00"))
        assertEquals(at("2027-03-25T09:00"), alarm.at)
    }

    @Test
    fun turnedOffTheAlarmGoes() = runBlocking {
        turnOn()
        service.reschedule(at("2027-03-10T12:00"))
        settings.setPaydayNoticeEnabled(false)
        service.reschedule(at("2027-03-10T12:00"))
        assertNull(alarm.at)
    }

    @Test
    fun onTheStartDayItPostsTheMonthAndSetsTheNext() = runBlocking {
        turnOn()
        service.onAlarm(at("2027-03-25T09:05"))
        assertEquals(listOf(3), poster.posted)
        assertEquals(at("2027-04-25T09:00"), alarm.at)
    }

    @Test
    fun theMonthFollowsTheNaming() = runBlocking {
        settings.setMonthRule(25, HolidayShift.NONE, MonthNaming.END_MONTH)
        settings.setPaydayNoticeEnabled(true)
        service.onAlarm(at("2027-03-25T09:05"))
        assertEquals(listOf(4), poster.posted)
    }

    @Test
    fun anAlarmComingEarlyOnTheDayDoesNotPostTwice() = runBlocking {
        turnOn()
        service.onAlarm(at("2027-03-25T08:30"))
        assertEquals(at("2027-04-25T09:00"), alarm.at)
    }

    @Test
    fun notAllowedItStaysQuietButKeepsTheNextAlarm() = runBlocking {
        turnOn()
        poster.allowed = false
        service.onAlarm(at("2027-03-25T09:05"))
        assertEquals(emptyList<Int>(), poster.posted)
        assertEquals(at("2027-04-25T09:00"), alarm.at)
    }

    @Test
    fun aLateAlarmDoesNotAnnounceAMonthGoneBy() = runBlocking {
        turnOn()
        service.onAlarm(at("2027-03-27T07:00"))
        assertEquals(emptyList<Int>(), poster.posted)
        assertEquals(at("2027-04-25T09:00"), alarm.at)
    }

    @Test
    fun turnedOffBeforeTheAlarmNothingIsPostedOrSet() = runBlocking {
        settings.setMonthRule(25, HolidayShift.NONE, MonthNaming.START_MONTH)
        service.onAlarm(at("2027-03-25T09:05"))
        assertEquals(emptyList<Int>(), poster.posted)
        assertNull(alarm.at)
    }

    @Test
    fun changingTheMonthRuleMovesTheAlarm() = runBlocking {
        turnOn()
        service.reschedule(at("2027-03-10T12:00"))
        settings.setMonthRule(MONTH_END, HolidayShift.NONE, MonthNaming.START_MONTH)
        service.reschedule(at("2027-03-10T12:00"))
        assertEquals(at("2027-03-31T09:00"), alarm.at)
    }

    @Test
    fun aRescheduleBeforeTodaysAlarmWentOffKeepsIt() = runBlocking {
        turnOn()
        service.reschedule(at("2027-03-24T20:00"))
        assertEquals(at("2027-03-25T09:00"), alarm.at)
        // Opened at 9:10, the window (or Doze) has not let it go off yet.
        service.reschedule(at("2027-03-25T09:10"))
        assertEquals(at("2027-03-25T09:00"), alarm.at)
        service.onAlarm(at("2027-03-25T09:20"))
        assertEquals(listOf(3), poster.posted)
        assertEquals(at("2027-04-25T09:00"), alarm.at)
        // Opened again afterwards: no second notice today.
        service.reschedule(at("2027-03-25T10:00"))
        assertEquals(at("2027-04-25T09:00"), alarm.at)
    }

    @Test
    fun turnedOnAfterNineOnTheStartDayThatMonthIsSkipped() = runBlocking {
        settings.setMonthRule(25, HolidayShift.NONE, MonthNaming.START_MONTH)
        service.reschedule(at("2027-03-25T10:00"))
        settings.setPaydayNoticeEnabled(true)
        service.reschedule(at("2027-03-25T10:00"))
        assertEquals(at("2027-04-25T09:00"), alarm.at)
    }

    @Test
    fun anEarlyAlarmThenALaunchBeforeNineDoesNotPostTwice() = runBlocking {
        turnOn()
        service.onAlarm(at("2027-03-25T08:30"))
        service.reschedule(at("2027-03-25T08:45"))
        assertEquals(at("2027-04-25T09:00"), alarm.at)
        service.onAlarm(at("2027-03-25T09:00"))
        assertEquals(listOf(3), poster.posted)
    }

    private class FakeMarks : NoticeMarks {
        override var pendingDay: java.time.LocalDate? = null
        override var postedDay: java.time.LocalDate? = null
    }

    private class FakeAlarm : NoticeAlarm {
        var at: LocalDateTime? = null
        var cancels = 0

        override fun schedule(at: LocalDateTime) {
            this.at = at
        }

        override fun cancel() {
            at = null
            cancels++
        }
    }

    private class FakePoster : NoticePoster {
        var allowed = true
        val posted = mutableListOf<Int>()

        override fun canPost() = allowed

        override fun post(month: Int) {
            posted += month
        }
    }

    private companion object {
        const val MONTH_END = 31
    }
}

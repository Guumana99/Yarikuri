package com.studioguu.nenkanyarikuri.notice

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.studioguu.nenkanyarikuri.R
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NoticeAndroidTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val app = context as Application
    private val notifications = context.getSystemService(NotificationManager::class.java)

    @Test
    fun theAlarmIsOneWindowFromNineForThirtyMinutes() {
        val scheduler = PaydayNoticeScheduler(context)
        val at = LocalDateTime.parse("2027-03-25T09:00")
        scheduler.schedule(at)
        scheduler.schedule(at) // set again: still one
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertEquals(1, alarms.size)
        val alarm = alarms.single()
        assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
        assertEquals(at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarm.triggerAtMs)
        assertEquals(30 * 60_000L, alarm.windowLengthMs)
        scheduler.cancel()
        assertTrue(shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.isEmpty())
    }

    @Test
    fun theMarksSurviveANewInstance() {
        val day = java.time.LocalDate.of(2027, 3, 25)
        PrefsNoticeMarks(context).apply {
            pendingDay = day
            postedDay = null
        }
        val again = PrefsNoticeMarks(context)
        assertEquals(day, again.pendingDay)
        assertNull(again.postedDay)
        again.pendingDay = null
        assertNull(PrefsNoticeMarks(context).pendingDay)
    }

    @Test
    @Config(sdk = [33])
    fun android13NeedsThePermission() {
        val notifier = PaydayNotifier(context)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertFalse(notifier.canPost())
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertTrue(notifier.canPost())
    }

    @Test
    @Config(sdk = [32])
    fun android12NeedsNoPermissionButNotificationsOn() {
        val notifier = PaydayNotifier(context)
        assertTrue(notifier.hasPermission())
        assertTrue(notifier.canPost())
        shadowOf(notifications).setNotificationsEnabled(false)
        assertFalse(notifier.canPost())
    }

    @Test
    fun aBlockedChannelStopsIt() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifier = PaydayNotifier(context)
        assertTrue(notifier.canPost())
        val channel = notifications.getNotificationChannel(PaydayNotifier.CHANNEL_ID)
        assertNotNull(channel)
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
        assertFalse(channel.canShowBadge())
        channel.importance = NotificationManager.IMPORTANCE_NONE
        notifications.createNotificationChannel(channel)
        assertFalse(notifier.canPost())
    }

    @Test
    fun theNoticeNamesTheMonthAndNothingElse() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val notifier = PaydayNotifier(context)
        notifier.post(4)
        notifier.post(4)
        val posted = shadowOf(notifications).allNotifications
        assertEquals(1, posted.size)
        val notice = shadowOf(posted.single())
        assertEquals(context.getString(R.string.notice_title), notice.contentTitle)
        assertEquals("4月分が始まりました。口座ごとの振り分け額を見てみましょう", notice.contentText)
        assertNotNull(posted.single().contentIntent)
        assertTrue(posted.single().flags and android.app.Notification.FLAG_AUTO_CANCEL != 0)
        assertNull(NotificationManagerCompat.from(context).getNotificationChannel("missing"))
    }
}

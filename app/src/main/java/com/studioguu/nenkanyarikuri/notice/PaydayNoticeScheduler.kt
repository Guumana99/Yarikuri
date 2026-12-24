package com.studioguu.nenkanyarikuri.notice

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.studioguu.nenkanyarikuri.domain.PaydayNotice
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps the one alarm for the next notice. The next time is never stored: it is worked out anew. */
interface NoticeAlarm {
    fun schedule(at: LocalDateTime)
    fun cancel()
}

/**
 * The alarm through AlarmManager.setWindow: no exact-alarm permission, and unlike plain set() it
 * is not pushed back by up to 3/4 of the wait on Android 11 and earlier.
 */
@Singleton
class PaydayNoticeScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : NoticeAlarm {
    private val alarms: AlarmManager get() = context.getSystemService(AlarmManager::class.java)

    override fun schedule(at: LocalDateTime) {
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Setting the same PendingIntent replaces the alarm there was: there is only ever one.
        alarms.setWindow(AlarmManager.RTC_WAKEUP, millis, PaydayNotice.WINDOW_MINUTES * 60_000L, pendingIntent())
    }

    override fun cancel() {
        alarms.cancel(pendingIntent())
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, PaydayNoticeReceiver::class.java).setAction(ACTION_NOTICE),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val REQUEST_CODE = 501
        const val ACTION_NOTICE = "com.studioguu.nenkanyarikuri.action.PAYDAY_NOTICE"
    }
}

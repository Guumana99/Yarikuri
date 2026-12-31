package com.studioguu.nenkanyarikuri.notice

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Two days kept outside the database: the day the alarm is set for, and the day a notice last went
 * out. They let a reschedule during the morning of a start day keep that day's alarm (instead of
 * moving it to next month before it went off), and stop a second notice on the same day.
 */
interface NoticeMarks {
    var pendingDay: LocalDate?
    var postedDay: LocalDate?
}

@Singleton
class PrefsNoticeMarks @Inject constructor(
    @ApplicationContext context: Context,
) : NoticeMarks {
    private val prefs = context.getSharedPreferences("payday_notice", Context.MODE_PRIVATE)

    override var pendingDay: LocalDate?
        get() = read(PENDING)
        set(value) = write(PENDING, value)

    override var postedDay: LocalDate?
        get() = read(POSTED)
        set(value) = write(POSTED, value)

    private fun read(key: String): LocalDate? =
        if (prefs.contains(key)) LocalDate.ofEpochDay(prefs.getLong(key, 0)) else null

    private fun write(key: String, day: LocalDate?) {
        prefs.edit().apply { if (day == null) remove(key) else putLong(key, day.toEpochDay()) }.apply()
    }

    private companion object {
        const val PENDING = "pending_day"
        const val POSTED = "posted_day"
    }
}

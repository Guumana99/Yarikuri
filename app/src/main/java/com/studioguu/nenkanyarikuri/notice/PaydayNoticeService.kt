package com.studioguu.nenkanyarikuri.notice

import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.PaydayNotice
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Keeps the alarm in step with the settings, and posts the notice when the alarm goes off. */
@Singleton
class PaydayNoticeService @Inject constructor(
    private val settings: SettingsRepository,
    private val alarm: NoticeAlarm,
    private val poster: NoticePoster,
    private val marks: NoticeMarks,
) {
    /** Puts the alarm right for the settings as they are now (device restart, clock change, ...). */
    suspend fun reschedule(now: LocalDateTime = LocalDateTime.now()) {
        val current = settings.settings.first()
        apply(current.paydayNoticeEnabled, current.monthRule, now)
    }

    /**
     * While the app is open: on launch, and whenever the switch or the month rule changes (the
     * settings screen, a CSV import, undoing one).
     */
    suspend fun keepScheduled() {
        settings.settings
            .map { it.paydayNoticeEnabled to it.monthRule }
            .distinctUntilChanged()
            .collect { (enabled, rule) -> apply(enabled, rule, LocalDateTime.now()) }
    }

    /** The alarm went off: post if it is still wanted and allowed, and set the next one. */
    suspend fun onAlarm(now: LocalDateTime = LocalDateTime.now()) {
        val current = settings.settings.first()
        if (!current.paydayNoticeEnabled) {
            cancel()
            return
        }
        val notice = PaydayNotice(current.monthRule)
        val today = now.toLocalDate()
        var from = now
        if (notice.isStartDay(today)) {
            if (marks.postedDay != today) {
                if (poster.canPost()) poster.post(notice.monthOf(today).month)
                marks.postedDay = today
            }
            // Never today's 9:00 again, even if the alarm came early (the clock was changed).
            val todayAt = today.atTime(PaydayNotice.TIME)
            if (todayAt > from) from = todayAt
        }
        schedule(notice.nextAt(from))
    }

    private fun apply(enabled: Boolean, rule: MonthRule, now: LocalDateTime) {
        if (!enabled) {
            cancel()
            return
        }
        val notice = PaydayNotice(rule)
        val today = now.toLocalDate()
        // Today's alarm has not gone off yet (Doze or the window delayed it): keep it rather than
        // skipping to next month. Set for a moment gone by, it goes off at once.
        if (marks.pendingDay == today && marks.postedDay != today && notice.isStartDay(today)) {
            schedule(today.atTime(PaydayNotice.TIME))
            return
        }
        // Already posted today (an early alarm): not today's 9:00 again.
        val todayAt = today.atTime(PaydayNotice.TIME)
        val from = if (marks.postedDay == today && todayAt > now) todayAt else now
        schedule(notice.nextAt(from))
    }

    private fun schedule(at: LocalDateTime) {
        alarm.schedule(at)
        marks.pendingDay = at.toLocalDate()
    }

    private fun cancel() {
        alarm.cancel()
        marks.pendingDay = null
    }
}

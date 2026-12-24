package com.studioguu.nenkanyarikuri.notice

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Reads the database off the main thread, holding the broadcast open until done. */
private fun BroadcastReceiver.work(context: Context, block: suspend PaydayNoticeService.() -> Unit) {
    val pending = goAsync()
    val service = EntryPointAccessors
        .fromApplication(context.applicationContext, NoticeEntryPoint::class.java)
        .paydayNoticeService()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            service.block()
        } catch (e: Exception) {
            // A failed read must not crash the app in the background; the next launch sets it again.
            Log.w("PaydayNotice", "notice work failed", e)
        } finally {
            pending.finish()
        }
    }
}

/** The alarm for the notice. Not exported: only this app's PendingIntent reaches it. */
class PaydayNoticeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PaydayNoticeScheduler.ACTION_NOTICE) return
        work(context) { onAlarm() }
    }
}

/**
 * The device restarted, the app was updated, or the clock or time zone changed: alarms are gone
 * or point at the wrong moment, so they are set again. Not exported; the system still delivers these.
 */
class NoticeRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        work(context) { reschedule() }
    }

    companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

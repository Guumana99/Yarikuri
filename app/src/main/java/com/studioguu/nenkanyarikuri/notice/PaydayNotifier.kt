package com.studioguu.nenkanyarikuri.notice

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.studioguu.nenkanyarikuri.MainActivity
import com.studioguu.nenkanyarikuri.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Whether a notice can be shown, and showing it. */
interface NoticePoster {
    /** Allowed for the app as a whole and for the notice channel. */
    fun canPost(): Boolean

    /** Names only the month: no amounts or account names, as the lock screen shows it. */
    fun post(month: Int)
}

@Singleton
class PaydayNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
) : NoticePoster {
    private val manager = NotificationManagerCompat.from(context)

    /** Safe to call again: it changes nothing the user has set for the channel. */
    fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notice_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.notice_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    override fun canPost(): Boolean {
        if (!hasPermission()) return false
        if (!manager.areNotificationsEnabled()) return false
        ensureChannel()
        val channel = manager.getNotificationChannel(CHANNEL_ID) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Android 13 and later ask for it; earlier versions have no such permission. */
    fun hasPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission") // checked by canPost() just before
    override fun post(month: Int) {
        ensureChannel()
        val open = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val content = PendingIntent.getActivity(
            context,
            OPEN_REQUEST_CODE,
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notice_title))
            .setContentText(context.getString(R.string.notice_text, month))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(content)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Taken away between the check and now: nothing to show.
        }
    }

    companion object {
        const val CHANNEL_ID = "payday_notice"
        const val NOTIFICATION_ID = 1
        const val OPEN_REQUEST_CODE = 502

        /** What the notice opens the app with; the home tab answers it (A3). */
        const val ACTION_OPEN_HOME = "com.studioguu.nenkanyarikuri.action.OPEN_HOME"

        /** This app's notification settings on the device. */
        fun settingsIntent(context: Context): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

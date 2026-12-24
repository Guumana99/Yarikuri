package com.studioguu.nenkanyarikuri.notice

import android.os.Build

/** What the settings row does when the switch is turned on (docs/お知らせ通知_仕様.md 4.). */
enum class NoticeSwitchStep {
    /** Allowed: turn it on and set the alarm. */
    TURN_ON,

    /** Android 13 and later, not yet allowed: ask now (only ever from the switch). */
    ASK_PERMISSION,

    /** Notifications are blocked on the device: stay off, say so, offer the device settings. */
    BLOCKED,
}

/** After the permission dialog. */
enum class NoticeAskResult {
    TURN_ON,

    /** Stay off and say why. */
    DENIED,

    /** Stay off, say why, and offer the device settings: the dialog will not come again. */
    DENIED_FOR_GOOD,
}

/** What the row shows under the switch. */
enum class NoticeRowState {
    OFF,
    ON,

    /** On, but the device stops notifications (all of them, or the notice channel): the setting stays on. */
    ON_BUT_BLOCKED,
}

object NoticePermission {
    fun onSwitchOn(
        permissionGranted: Boolean,
        notificationsEnabled: Boolean,
        sdk: Int = Build.VERSION.SDK_INT,
    ): NoticeSwitchStep = when {
        sdk >= Build.VERSION_CODES.TIRAMISU && !permissionGranted -> NoticeSwitchStep.ASK_PERMISSION
        !notificationsEnabled -> NoticeSwitchStep.BLOCKED
        else -> NoticeSwitchStep.TURN_ON
    }

    /** [canAskAgain] is shouldShowRequestPermissionRationale after the answer. */
    fun afterAsking(granted: Boolean, canAskAgain: Boolean): NoticeAskResult = when {
        granted -> NoticeAskResult.TURN_ON
        canAskAgain -> NoticeAskResult.DENIED
        else -> NoticeAskResult.DENIED_FOR_GOOD
    }

    fun rowState(enabled: Boolean, canPost: Boolean): NoticeRowState = when {
        !enabled -> NoticeRowState.OFF
        canPost -> NoticeRowState.ON
        else -> NoticeRowState.ON_BUT_BLOCKED
    }
}

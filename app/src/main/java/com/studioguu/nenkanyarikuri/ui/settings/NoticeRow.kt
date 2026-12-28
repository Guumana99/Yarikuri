package com.studioguu.nenkanyarikuri.ui.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.studioguu.nenkanyarikuri.R
import com.studioguu.nenkanyarikuri.notice.NoticeAskResult
import com.studioguu.nenkanyarikuri.notice.NoticePermission
import com.studioguu.nenkanyarikuri.notice.NoticeRowState
import com.studioguu.nenkanyarikuri.notice.NoticeSwitchStep
import com.studioguu.nenkanyarikuri.notice.PaydayNotifier
import com.studioguu.nenkanyarikuri.ui.common.Note
import com.studioguu.nenkanyarikuri.ui.common.PAGE_PADDING
import com.studioguu.nenkanyarikuri.ui.common.QuietButton
import com.studioguu.nenkanyarikuri.ui.common.SettingRow
import com.studioguu.nenkanyarikuri.ui.support.findActivity

/** Why the switch could not be turned on, kept until it is turned on or the device allows it. */
enum class NoticeRefusal { NONE, DENIED, DENIED_FOR_GOOD }

/** The line under the row (docs/お知らせ通知_仕様.md 4.). */
enum class NoticeNote(val text: Int?, val offersDeviceSettings: Boolean) {
    NONE(null, false),

    /** Refused just now; the dialog may come again. */
    NOT_ALLOWED(R.string.notice_not_allowed, false),

    /** Refused, and only the device settings can allow it now. */
    NOT_ALLOWED_GO_TO_SETTINGS(R.string.notice_not_allowed, true),

    /** On, but the device stops it: the setting stays on. */
    STOPPED(R.string.notice_stopped, true),
    ;

    companion object {
        fun of(enabled: Boolean, canPost: Boolean, refusal: NoticeRefusal): NoticeNote =
            if (enabled) {
                when (NoticePermission.rowState(enabled = true, canPost = canPost)) {
                    NoticeRowState.ON_BUT_BLOCKED -> STOPPED
                    else -> NONE
                }
            } else {
                when (refusal) {
                    NoticeRefusal.NONE -> NONE
                    NoticeRefusal.DENIED -> NOT_ALLOWED
                    NoticeRefusal.DENIED_FOR_GOOD -> NOT_ALLOWED_GO_TO_SETTINGS
                }
            }
    }
}

/**
 * The payday notice's row: the switch asks for the permission when it is turned on, and only
 * then; the alarm follows the setting (MainActivity keeps it in step).
 */
@Composable
fun PaydayNoticeRow(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val notifier = remember(context) { PaydayNotifier(context.applicationContext) }
    var canPost by remember { mutableStateOf(notifier.canPost()) }
    var refusal by rememberSaveable { mutableStateOf(NoticeRefusal.NONE) }
    // Back from the device settings (or anywhere): read again what the device allows.
    LifecycleResumeEffect(notifier) {
        canPost = notifier.canPost()
        if (canPost) refusal = NoticeRefusal.NONE
        onPauseOrDispose {}
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val canAskAgain = context.findActivity()?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
        } ?: false
        // The dialog closed without an answer also gives false and false: the button to the device
        // settings is shown then too, which does no harm (the switch asks again).
        when (NoticePermission.afterAsking(granted, canAskAgain)) {
            NoticeAskResult.TURN_ON -> {
                refusal = NoticeRefusal.NONE
                canPost = notifier.canPost()
                onEnabledChange(true)
            }
            NoticeAskResult.DENIED -> refusal = NoticeRefusal.DENIED
            NoticeAskResult.DENIED_FOR_GOOD -> refusal = NoticeRefusal.DENIED_FOR_GOOD
        }
    }
    NoticeRowContent(
        enabled = enabled,
        note = NoticeNote.of(enabled, canPost, refusal),
        onCheckedChange = { on ->
            if (!on) {
                refusal = NoticeRefusal.NONE
                onEnabledChange(false)
                return@NoticeRowContent
            }
            canPost = notifier.canPost()
            when (NoticePermission.onSwitchOn(notifier.hasPermission(), canPost)) {
                NoticeSwitchStep.TURN_ON -> {
                    refusal = NoticeRefusal.NONE
                    onEnabledChange(true)
                }
                NoticeSwitchStep.ASK_PERMISSION -> ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                NoticeSwitchStep.BLOCKED -> refusal = NoticeRefusal.DENIED_FOR_GOOD
            }
        },
        onOpenDeviceSettings = { openNoticeSettings(context) },
    )
}

/** What the row looks like, apart from the device: for the screenshots. */
@Composable
fun NoticeRowContent(
    enabled: Boolean,
    note: NoticeNote,
    onCheckedChange: (Boolean) -> Unit,
    onOpenDeviceSettings: () -> Unit,
) {
    val label = stringResource(R.string.menu_notice)
    Column {
        SettingRow(
            title = label,
            summary = stringResource(R.string.menu_notice_summary),
            trailing = {
                Switch(
                    checked = enabled,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.semantics { contentDescription = label },
                )
            },
        )
        note.text?.let {
            val bottom = if (note.offersDeviceSettings) 0.dp else 8.dp
            Note(stringResource(it), Modifier.padding(start = PAGE_PADDING, end = PAGE_PADDING, top = 4.dp, bottom = bottom))
        }
        if (note.offersDeviceSettings) {
            QuietButton(
                stringResource(R.string.notice_open_device_settings),
                onOpenDeviceSettings,
                Modifier.padding(start = PAGE_PADDING - 12.dp, end = PAGE_PADDING, bottom = 4.dp),
            )
        }
    }
}

private fun openNoticeSettings(context: Context) {
    try {
        context.startActivity(PaydayNotifier.settingsIntent(context))
    } catch (_: ActivityNotFoundException) {
        // A device without the page: nothing more can be done from here.
    }
}

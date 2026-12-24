package com.studioguu.nenkanyarikuri.notice

import org.junit.Assert.assertEquals
import org.junit.Test

class NoticePermissionTest {
    @Test
    fun android13AndLaterAskWhenNotYetAllowed() {
        assertEquals(NoticeSwitchStep.ASK_PERMISSION, NoticePermission.onSwitchOn(false, false, sdk = 33))
        assertEquals(NoticeSwitchStep.TURN_ON, NoticePermission.onSwitchOn(true, true, sdk = 33))
    }

    @Test
    fun android12AndEarlierHaveNoDialog() {
        assertEquals(NoticeSwitchStep.TURN_ON, NoticePermission.onSwitchOn(true, true, sdk = 32))
        assertEquals(NoticeSwitchStep.BLOCKED, NoticePermission.onSwitchOn(true, false, sdk = 32))
        assertEquals(NoticeSwitchStep.BLOCKED, NoticePermission.onSwitchOn(true, false, sdk = 26))
    }

    @Test
    fun aRefusalKeepsItOffAndOffersTheSettingsOnceTheDialogWillNotCome() {
        assertEquals(NoticeAskResult.TURN_ON, NoticePermission.afterAsking(granted = true, canAskAgain = false))
        assertEquals(NoticeAskResult.DENIED, NoticePermission.afterAsking(granted = false, canAskAgain = true))
        assertEquals(NoticeAskResult.DENIED_FOR_GOOD, NoticePermission.afterAsking(granted = false, canAskAgain = false))
    }

    @Test
    fun blockedLaterStaysOnWithAWarning() {
        assertEquals(NoticeRowState.OFF, NoticePermission.rowState(enabled = false, canPost = false))
        assertEquals(NoticeRowState.ON, NoticePermission.rowState(enabled = true, canPost = true))
        assertEquals(NoticeRowState.ON_BUT_BLOCKED, NoticePermission.rowState(enabled = true, canPost = false))
    }
}

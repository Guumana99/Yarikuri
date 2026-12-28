package com.studioguu.nenkanyarikuri.ui.shots

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.studioguu.nenkanyarikuri.ui.settings.NoticeNote
import com.studioguu.nenkanyarikuri.ui.settings.NoticeRefusal
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The payday notice's row in the settings (docs/お知らせ通知_仕様.md 4.), and the notice opening the
 * home tab. The pictures (off, on, not allowed, stopped on the device) are written only when asked for:
 *
 *     ./gradlew recordRoborazziDebug --tests "*NoticeShotsTest" --console=plain
 */
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h740dp-xxhdpi")
class NoticeShotsTest : ShotBase() {
    private val dir = File("../docs/images/design")
    private val app = context as Application
    private val notifications = context.getSystemService(NotificationManager::class.java)

    private fun noticeEnabled() = runBlocking { settings.settings.first().paydayNoticeEnabled }

    private fun openSettings() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
        text("お知らせ通知").performScrollTo()
    }

    private fun switch() = compose.onNodeWithContentDescription("お知らせ通知")

    @Test
    fun theNoteFollowsTheSwitchTheDeviceAndTheRefusal() {
        assertEquals(NoticeNote.NONE, NoticeNote.of(enabled = false, canPost = true, NoticeRefusal.NONE))
        assertEquals(NoticeNote.NONE, NoticeNote.of(enabled = true, canPost = true, NoticeRefusal.NONE))
        assertEquals(NoticeNote.STOPPED, NoticeNote.of(enabled = true, canPost = false, NoticeRefusal.NONE))
        assertEquals(NoticeNote.NOT_ALLOWED, NoticeNote.of(enabled = false, canPost = false, NoticeRefusal.DENIED))
        assertEquals(
            NoticeNote.NOT_ALLOWED_GO_TO_SETTINGS,
            NoticeNote.of(enabled = false, canPost = false, NoticeRefusal.DENIED_FOR_GOOD),
        )
        // On, an old refusal says nothing: only whether the device stops it.
        assertEquals(NoticeNote.NONE, NoticeNote.of(enabled = true, canPost = true, NoticeRefusal.DENIED))
        assertFalse(NoticeNote.NOT_ALLOWED.offersDeviceSettings)
        assertTrue(NoticeNote.STOPPED.offersDeviceSettings)
    }

    @Test
    fun offAtFirstUnderTheCardRow() {
        openSettings()
        switch().assertIsOff()
        assertFalse(noticeEnabled())
        capture(File(dir, "notice-off-dark.png"))
    }

    @Test
    fun allowedItTurnsOnAndIsSaved() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        openSettings()
        switch().performClick()
        compose.waitUntil(10_000) { noticeEnabled() }
        switch().assertIsOn()
        assertTrue(compose.onAllNodesWithTextCount("端末の設定を開く") == 0)
        capture(File(dir, "notice-on-dark.png"))
    }

    @Test
    fun blockedOnTheDeviceItStaysOffAndSaysWhy() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(notifications).setNotificationsEnabled(false)
        openSettings()
        switch().performClick()
        waitFor("通知が許可されていないため、オンにできません")
        waitFor("端末の設定を開く")
        switch().assertIsOff()
        assertFalse(noticeEnabled())
        capture(File(dir, "notice-not-allowed-dark.png"))
    }

    @Test
    fun onButStoppedOnTheDeviceItStaysOn() {
        runBlocking { settings.setPaydayNoticeEnabled(true) }
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(notifications).setNotificationsEnabled(false)
        openSettings()
        waitFor("端末の設定で通知が止まっています")
        switch().assertIsOn()
        assertTrue(noticeEnabled())
        capture(File(dir, "notice-stopped-dark.png"))
    }

    @Test
    fun turnedOffItIsSavedOff() {
        runBlocking { settings.setPaydayNoticeEnabled(true) }
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        openSettings()
        switch().performClick()
        compose.waitUntil(10_000) { !noticeEnabled() }
        switch().assertIsOff()
    }

    @Test
    fun theNoticeOpensTheHomeTabFromAnotherTab() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        compose.runOnUiThread { appViewModel.requestHome() }
        waitFor("口座ごとの振り分け額")
        waitGone("小計")
        compose.waitUntil(10_000) { !appViewModel.homeRequested.value }
    }

    @Test
    fun afterTheNoticeBackFromATabStillEndsAtHome() {
        runBlocking { settings.setOnboardingDone() }
        show()
        waitFor("口座ごとの振り分け額")
        compose.runOnUiThread { appViewModel.requestHome() }
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        tab("ホーム")
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("口座ごとの振り分け額")
    }

    @Test
    @Config(sdk = [32])
    fun onAndroid12WithNotificationsOffItStaysOffAndOffersTheSettings() {
        shadowOf(notifications).setNotificationsEnabled(false)
        openSettings()
        switch().performClick()
        waitFor("通知が許可されていないため、オンにできません")
        waitFor("端末の設定を開く")
        switch().assertIsOff()
        assertFalse(noticeEnabled())
    }

    @Test
    fun theNoticeOpensTheHomeTabFromTheSettings() {
        openSettings()
        compose.runOnUiThread { appViewModel.requestHome() }
        waitFor("口座ごとの振り分け額")
        waitGone("月の区切り")
    }

    @Test
    fun theNoticeLeavesAnItemBeingEditedAsItIs() {
        openSettings()
        compose.onAllNodesWithText("項目").onFirst().performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTextCount("項目を追加") > 0 }
        compose.onAllNodesWithText("項目を追加").onFirst().performClick()
        waitFor("項目の追加")
        compose.runOnUiThread { appViewModel.requestHome() }
        compose.waitUntil(10_000) { !appViewModel.homeRequested.value }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
        waitFor("項目の追加")
        assertEquals(0, compose.onAllNodesWithTextCount("口座ごとの振り分け額"))
        assertEquals(0, compose.onAllNodesWithTextCount("小計"))
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextCount(text: String) =
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
}

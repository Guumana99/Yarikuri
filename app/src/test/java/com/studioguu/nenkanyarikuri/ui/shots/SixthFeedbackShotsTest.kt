package com.studioguu.nenkanyarikuri.ui.shots

import android.app.Application
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.studioguu.nenkanyarikuri.ui.year.cellTag
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The screens of the sixth round of device feedback (docs/決定事項.md, 2026/12/17), at a phone's width (360dp)
 * where the old texts wrapped badly: the amount dialog with its two-line heading, the threshold field with its
 * "%", and the compare screen's three-line note. Written only when asked for:
 *
 *     ./gradlew recordRoborazziDebug --tests "*SixthFeedbackShotsTest" --console=plain
 */
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h740dp-xxhdpi")
class SixthFeedbackShotsTest : ShotBase() {
    private val dir = File("../docs/images/design")

    private fun itemId(name: String) = runBlocking { db.itemDao().all().first { it.name == name }.id }

    @Test
    fun amountDialog() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
        tab("年間表")
        waitFor("小計")
        freezeClock()
        compose.onNodeWithTag(cellTag("item:${itemId("電気")}", 12), useUnmergedTree = true).performClick()
        compose.mainClock.advanceTimeBy(1000)
        capture(File(dir, "amount-dialog-dark.png"))
    }

    @Test
    fun thresholdDialog() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
        text("比較のしきい値").performScrollTo().performClick()
        freezeClock()
        waitForFrozen("しきい値")
        capture(File(dir, "threshold-dialog-dark.png"))
    }

    @Test
    fun compareNote() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
        tab("比較")
        waitFor("緑は計画より良い")
        capture(File(dir, "compare-note-dark.png"))
    }
}

package com.studioguu.nenkanyarikuri.ui.shots

import android.app.Application
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.ui.compare.COMPARE_LIST_TAG
import com.studioguu.nenkanyarikuri.ui.compare.compareTag
import com.studioguu.nenkanyarikuri.ui.year.TableMode
import com.studioguu.nenkanyarikuri.ui.year.modeTag
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The raw screens of the store screenshots (docs/store/スクリーンショットの案.md), from the sample of
 * [ShotSample] on 2026-12-10, dark, upright. The phone is 411 x 657 dp, the shape of the place the picture is
 * given on a 1080 x 1920 sheet. There is no ad (none loads in a test). Run:
 *
 *     ./gradlew recordRoborazziDebug --tests "*StoreShotsTest" --console=plain
 *     python3 tools/make_store.py
 */
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h657dp-xxhdpi")
class StoreShotsTest : ShotBase() {
    private val dir = shotsDir("store")

    private fun itemId(name: String) = runBlocking { db.itemDao().all().first { it.name == name }.id }

    private fun start() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
    }

    private fun shot(name: String) = capture(File(dir, "$name.png"))

    @Test
    fun home() {
        start()
        shot("01_home")
    }

    @Test
    fun yearPlan() {
        start()
        tab("年間表")
        waitFor("小計")
        shot("02_year-plan")
    }

    @Test
    fun actual() {
        start()
        tab("実績の入力")
        waitFor("残りをまとめて確定")
        shot("03_actual-input")
    }

    @Test
    fun compare() {
        start()
        tab("比較")
        waitFor("差額")
        compose.onNodeWithTag(COMPARE_LIST_TAG).performScrollToNode(hasTestTag(compareTag("item:${itemId("家賃")}")))
        shot("04_compare-month")
    }

    @Test
    fun yearCompare() {
        start()
        tab("年間表")
        waitFor("小計")
        compose.onNodeWithTag(modeTag(TableMode.COMPARE)).performClick()
        compose.waitForIdle()
        shot("05_year-compare")
    }

    @Test
    fun period() {
        sample()
        runBlocking { settings.setMonthRule(25, HolidayShift.NONE, MonthNaming.END_MONTH) }
        show()
        waitFor("口座ごとの振り分け額")
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
        text("月の区切り").performScrollTo().performClick()
        waitFor("今月は")
        shot("06_period")
    }

    @Test
    fun csvExport() {
        start()
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
        text("CSV で書き出す").performScrollTo().performClick()
        waitFor("書き出す年")
        shot("07_csv-export")
    }
}

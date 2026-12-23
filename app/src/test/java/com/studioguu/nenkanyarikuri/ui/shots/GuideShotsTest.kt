package com.studioguu.nenkanyarikuri.ui.shots

import android.net.Uri
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.ui.actual.ACTUAL_LIST_TAG
import com.studioguu.nenkanyarikuri.ui.actual.CONFIRM_ALL_TAG
import com.studioguu.nenkanyarikuri.ui.compare.COMPARE_LIST_TAG
import com.studioguu.nenkanyarikuri.ui.compare.compareTag
import com.studioguu.nenkanyarikuri.ui.data.IMPORT_BUTTON_TAG
import com.studioguu.nenkanyarikuri.ui.data.IMPORT_LIST_TAG
import com.studioguu.nenkanyarikuri.ui.home.HOME_TAG
import com.studioguu.nenkanyarikuri.ui.year.YEAR_ADD_ITEM_TAG
import com.studioguu.nenkanyarikuri.ui.year.YEAR_COPY_TAG
import com.studioguu.nenkanyarikuri.ui.year.cellTag
import com.studioguu.nenkanyarikuri.ui.year.modeTag
import com.studioguu.nenkanyarikuri.ui.year.TableMode
import com.studioguu.nenkanyarikuri.domain.csv.CsvRead
import com.studioguu.nenkanyarikuri.domain.csv.CsvReader
import com.studioguu.nenkanyarikuri.domain.csv.FileInfo
import java.io.File
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Test

/**
 * The raw screens of the guide (docs/guide/画像の一覧.md), 20 of them, from the sample of [ShotSample]
 * on 2026-12-10, in the dark theme, upright. Each is written with the places of the things to be
 * circled (the anchors); tools/make_guide.py puts the marks of tools/guide_marks.json on them. Run:
 *
 *     ./gradlew recordRoborazziDebug --tests "*GuideShotsTest" --console=plain
 *     python3 tools/make_guide.py
 */
class GuideShotsTest : ShotBase() {
    private val dir = shotsDir("guide")

    private fun exact(text: String, index: Int = 0): SemanticsNodeInteraction {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().size > index }
        return compose.onAllNodesWithText(text)[index]
    }

    private fun itemId(name: String) = runBlocking { db.itemDao().all().first { it.name == name }.id }

    private fun start() {
        sample()
        show()
        waitFor("口座ごとの振り分け額")
    }

    private fun openSettings() {
        compose.onNodeWithContentDescription("設定").performClick()
        waitFor("月の区切り")
    }

    /** A row of the settings menu, scrolled into view and pressed. */
    private fun openRow(title: String) {
        exact(title).performScrollTo().performClick()
    }

    // 1. The idea

    @Test
    fun concept1() {
        start()
        record(dir, "01_concept_1", anchors = mapOf(
            "main" to { exact("メイン口座") },
            "living" to { exact("生活費口座") },
            "saving" to { exact("貯金口座") },
            "invest" to { exact("投資口座") },
        ))
    }

    @Test
    fun concept2() {
        start()
        record(dir, "01_concept_2", anchors = mapOf(
            "plan_head" to { exact("計画") },
            "invest_plan" to { exact("20,000") },
            "actual_head" to { exact("実績") },
        ))
    }

    // 2. First steps

    @Test
    fun start1() {
        sample()
        runBlocking { settings.setMonthRule(25, HolidayShift.NONE, MonthNaming.END_MONTH) }
        show()
        waitFor("口座ごとの振り分け額")
        openSettings()
        openRow("月の区切り")
        waitFor("今月は")
        record(dir, "02_start_1", anchors = mapOf(
            "day" to { exact("25日") },
            "example" to { compose.onAllNodes(hasText("今月は", substring = true))[0] },
        ))
    }

    @Test
    fun start2() {
        start()
        openSettings()
        openRow("口座")
        waitFor("口座を追加")
        record(dir, "02_start_2", anchors = mapOf("add" to { exact("口座を追加") }))
    }

    @Test
    fun start3() {
        start()
        openSettings()
        openRow("項目")
        exact("項目を追加").performClick()
        waitFor("項目の名前")
        record(dir, "02_start_3", anchors = mapOf(
            "income" to { exact("収入") },
            "name" to { exact("項目の名前") },
        ))
    }

    // 3. Plans

    @Test
    fun plan1() {
        start()
        tab("年間表")
        waitFor("小計")
        record(dir, "03_plan_1", anchors = mapOf(
            "mode" to { compose.onNodeWithTag(modeTag(TableMode.PLAN)) },
            "cell" to { compose.onNodeWithTag(cellTag("item:${itemId("電気")}", 12), useUnmergedTree = true) },
            "add" to { compose.onNodeWithTag(YEAR_ADD_ITEM_TAG) },
        ))
    }

    @Test
    fun plan2() {
        start()
        tab("年間表")
        waitFor("小計")
        freezeClock()
        compose.onNodeWithTag(cellTag("item:${itemId("電気")}", 12), useUnmergedTree = true).performClick()
        compose.mainClock.advanceTimeBy(1000)
        // A text field keeps Compose from being idle, so the dialog is shot without asking about it.
        capture(File(dir, "03_plan_2.png"))
        File(dir, "03_plan_2.json").writeText("{\"width\":1233,\"height\":2673,\"actionBar\":$ACTION_BAR_PX,\"anchors\":{}}\n")
    }

    @Test
    fun plan3() {
        start()
        tab("年間表")
        waitFor("小計")
        compose.onNodeWithTag(YEAR_ADD_ITEM_TAG).performClick()
        waitFor("項目の名前")
        record(dir, "03_plan_3", anchors = mapOf(
            "every" to { exact("毎月同じ額").also { it.performScrollTo() } },
            "pick" to { exact("月を選んで入れる") },
        ))
    }

    @Test
    fun plan4() {
        start()
        tab("年間表")
        waitFor("小計")
        compose.onNodeWithContentDescription("次の年").performClick()
        waitFor("前の年の計画をコピー")
        record(dir, "03_plan_4", anchors = mapOf("copy" to { compose.onNodeWithTag(YEAR_COPY_TAG) }))
    }

    // 4. Actuals

    private fun actual() {
        start()
        tab("実績の入力")
        waitFor("残りをまとめて確定")
    }

    @Test
    fun actual1() {
        actual()
        record(dir, "04_actual_1", anchors = mapOf(
            "check" to { compose.onNodeWithContentDescription("確定：賞与") },
            "row" to { exact("賞与") },
        ))
    }

    @Test
    fun actual2() {
        actual()
        record(dir, "04_actual_2", anchors = mapOf("all" to { compose.onNodeWithTag(CONFIRM_ALL_TAG) }))
    }

    @Test
    fun actual3() {
        actual()
        compose.onNodeWithTag(ACTUAL_LIST_TAG).performScrollToNode(hasText("計画にない支出を追加"))
        record(dir, "04_actual_3", anchors = mapOf("add" to { exact("計画にない支出を追加") }))
    }

    // 5. Compare

    private fun compare() {
        start()
        tab("比較")
        waitFor("差額")
    }

    private fun lineOf(name: String) = { compose.onNodeWithTag(compareTag("item:${itemId(name)}"), useUnmergedTree = true) }

    @Test
    fun compare1() {
        compare()
        record(dir, "05_compare_1", anchors = mapOf("green" to lineOf("電気"), "red" to lineOf("ガス")))
    }

    @Test
    fun compare2() {
        compare()
        compose.onNodeWithTag(COMPARE_LIST_TAG).performScrollToNode(hasTestTag(compareTag("item:${itemId("カード")}")))
        record(dir, "05_compare_2", anchors = mapOf("expense" to lineOf("カード"), "saving" to lineOf("積立貯金")))
    }

    @Test
    fun compare3() {
        // A month that has gone by with one thing left out.
        sample()
        runBlocking { amounts.unconfirm(itemId("積立貯金"), com.studioguu.nenkanyarikuri.domain.BudgetMonth(2026, 11)) }
        show()
        waitFor("口座ごとの振り分け額")
        tab("比較")
        waitFor("差額")
        compose.onNodeWithContentDescription("前の月").performClick()
        waitFor("11月分")
        compose.onNodeWithTag(COMPARE_LIST_TAG).performScrollToNode(hasText("使い道の合計"))
        waitFor("未入力")
        record(dir, "05_compare_3", anchors = mapOf(
            "missing" to { exact("未入力") },
            "outflow" to { exact("使い道の合計") },
        ))
    }

    // 6. Cards

    @Test
    fun card1() {
        start()
        openSettings()
        exact("カードの機能").performScrollTo()
        record(dir, "06_card_1", anchors = mapOf("card" to { exact("カードの機能") }))
    }

    @Test
    fun card2() {
        start()
        openSettings()
        openRow("項目")
        exact("カード").performScrollTo().performClick()
        waitFor("引き落とし口座")
        record(dir, "06_card_2", anchors = mapOf(
            "card" to { exact("カード", 1) },
            "account" to { exact("引き落とし口座") },
        ))
    }

    @Test
    fun card3() {
        start()
        compose.onNodeWithTag(HOME_TAG).performScrollToNode(hasText("カードの引き落とし予定"))
        record(dir, "06_card_3", anchors = mapOf("cards" to { exact("カードの引き落とし予定") }, "card" to { exact("カード") }))
    }

    // 7. CSV

    private fun tableCsv(): String {
        val header = "種類,項目,口座,区分,1月分,2月分,3月分,4月分,5月分,6月分,7月分,8月分,9月分,10月分,11月分,12月分"
        return listOf(
                "#年間やりくり帳,形式=表,版=2,アプリ=1.0.0,書き出し=2026-12-10 20:00,年=2027",
                header,
                "支出,家賃,生活費口座,計画,78000,78000,78000,78000,78000,78000,78000,78000,78000,78000,78000,78000",
                "支出,食費,生活費口座,計画,46000,46000,46000,46000,46000,46000,46000,46000,46000,46000,46000,46000",
                "貯蓄,旅行の積立,貯金口座,計画,10000,10000,10000,10000,10000,10000,10000,10000,10000,10000,10000,10000",
        ).joinToString("\r\n")
    }

    private fun pickTable() {
        val file = File(context.cacheDir, "picked.csv")
        file.writeText(tableCsv())
        compose.runOnUiThread { testData.viewModel.open(Uri.fromFile(file)) }
    }

    @Test
    fun csv1() {
        start()
        openSettings()
        openRow("CSV で書き出す")
        waitFor("すべてのデータ")
        record(dir, "07_csv_1", inDialog = true, anchors = mapOf(
            "table" to { exact("表の形") },
            "all" to { exact("すべてのデータ") },
        ))
    }

    @Test
    fun csv2() {
        start()
        openSettings()
        pickTable()
        waitFor("件数")
        record(dir, "07_csv_2", anchors = mapOf(
            "counts" to { exact("件数") },
            "import" to { compose.onNodeWithTag(IMPORT_BUTTON_TAG) },
        ))
    }

    @Test
    fun csv3() {
        // The table is taken in first, so that there is something to go back to. The copy is dated the
        // day of the sample, not today.
        sample()
        val read = CsvReader.read(tableCsv().toByteArray()) as CsvRead.Table
        runBlocking { testData.transfer.addTable(read.file, 2027, emptyMap(), FileInfo("1.0.0", LocalDateTime.of(2026, 12, 10, 20, 0))) }
        show()
        waitFor("口座ごとの振り分け額")
        openSettings()
        exact("取り込む前に戻す").performScrollTo()
        record(dir, "07_csv_3", anchors = mapOf("undo" to { exact("取り込む前に戻す") }))
    }
}

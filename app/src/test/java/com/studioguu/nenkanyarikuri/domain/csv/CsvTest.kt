package com.studioguu.nenkanyarikuri.domain.csv

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.csv.CsvProblem.*
import java.io.File
import java.nio.charset.Charset
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvTest {
    private val info = FileInfo("1.0.0", LocalDateTime.of(2026, 12, 6, 12, 0))

    private val data = AllData(
        settings = DataSettings(31, HolidayShift.PREVIOUS_BUSINESS_DAY, MonthNaming.END_MONTH, true, 15),
        accounts = listOf(DataAccount("みどり銀行", 0), DataAccount("=SUM(A1)", 1), DataAccount("\"あお\",銀行", 3)),
        categories = listOf(
            DataCategory("収入", CategoryType.INCOME, 0),
            DataCategory("支出", CategoryType.EXPENSE, 1),
            DataCategory("@貯蓄", CategoryType.SAVING, 2),
        ),
        items = listOf(
            DataItem("給料", "収入", "みどり銀行", isCard = false, isActive = true, order = 0),
            DataItem("+手当", "収入", null, isCard = false, isActive = true, order = 1),
            DataItem("家賃, 共益費", "支出", "=SUM(A1)", isCard = false, isActive = true, order = 0),
            DataItem("カード \"A\"", "支出", "\"あお\",銀行", isCard = true, isActive = true, order = 1),
            DataItem("-やめた保険", "支出", null, isCard = false, isActive = false, order = 2),
            DataItem("'つみたて", "@貯蓄", null, isCard = false, isActive = true, order = 0),
        ),
        amounts = listOf(
            DataAmount("収入", "給料", BudgetMonth(2026, 1), false, 300_000),
            DataAmount("収入", "給料", BudgetMonth(2026, 1), true, 0),
            DataAmount("収入", "+手当", BudgetMonth(2027, 12), false, 9_999_999_999),
            DataAmount("支出", "家賃, 共益費", BudgetMonth(2026, 3), true, 80_000),
            DataAmount("支出", "カード \"A\"", BudgetMonth(2026, 2), false, 1_000),
            DataAmount("支出", "-やめた保険", BudgetMonth(2026, 2), false, 5_000),
            DataAmount("@貯蓄", "'つみたて", BudgetMonth(2000, 1), false, 1),
        ),
        skippedYears = listOf(2025, 2028),
    )

    private fun text(bytes: ByteArray) = String(bytes, Charsets.UTF_8)

    private fun bytes(vararg lines: String) = lines.joinToString("\r\n", postfix = "\r\n").toByteArray()

    private fun all(bytes: ByteArray) = CsvReader.read(bytes) as CsvRead.Everything

    private fun table(bytes: ByteArray) = CsvReader.read(bytes) as CsvRead.Table

    private fun problems(bytes: ByteArray) = CsvReader.read(bytes).errors.map { it.line to it.problem }

    private val none = emptyList<Pair<Int?, CsvProblem>>()

    // Writing and reading back.

    @Test
    fun everythingComesBackAsItWas() {
        val read = all(CsvWriter.all(data, info))
        assertEquals(emptyList<CsvError>(), read.errors)
        assertEquals(data, read.data)
        assertEquals(info.writtenAt, read.writtenAt)
        assertEquals(info.writtenAt, CsvReader.writtenAt(CsvWriter.all(data, info)))
    }

    @Test
    fun theFileStartsWithABomAndTheInfoLineAndEndsLinesWithCrlf() {
        val bytes = CsvWriter.all(data, info)
        assertEquals(listOf(0xEF, 0xBB, 0xBF), bytes.take(3).map { it.toInt() and 0xFF })
        val lines = text(bytes).removePrefix("﻿").split("\r\n")
        assertEquals("#年間やりくり帳,形式=全部,版=2,アプリ=1.0.0,書き出し=2026-12-06 12:00", lines[0])
        assertTrue(lines.none { '\n' in it })
    }

    @Test
    fun namesThatWouldRunAsFormulasAreGuarded() {
        val written = text(CsvWriter.all(data, info))
        assertTrue("口座,'=SUM(A1),1" in written)
        assertTrue("種類,'@貯蓄,貯める,2" in written)
        assertTrue("項目,'+手当,収入,,いいえ,はい,1" in written)
        assertTrue("項目,'-やめた保険,支出,,いいえ,いいえ,2" in written)
        assertTrue("口座,\"\"\"あお\"\",銀行\",3" in written)
    }

    @Test
    fun theTableShowsTheItemsOfTheYearlyTableOnly() {
        val read = table(CsvWriter.table(data.copy(settings = data.settings.copy(cardEnabled = false)), 2026, info))
        assertEquals(emptyList<CsvError>(), read.errors)
        assertEquals(2026, read.file.year)
        // No item out of use, and with the card feature off no card; two rows each.
        assertEquals(
            listOf("給料", "+手当", "家賃, 共益費", "'つみたて").flatMap { listOf(it to false, it to true) },
            read.file.lines.map { it.item to it.isActual },
        )
        assertEquals(mapOf(1 to 300_000L), read.file.lines[0].amounts)
        assertEquals(mapOf(1 to 0L), read.file.lines[1].amounts)
        assertEquals(emptyMap<Int, Long>(), read.file.lines[2].amounts)
        assertEquals("=SUM(A1)", read.file.lines[4].account)
        assertTrue("カード \"A\"" in table(CsvWriter.table(data, 2026, info)).file.lines.map { it.item })
    }

    @Test
    fun theTableHasItsHeaderAndTotals() {
        val lines = text(CsvWriter.table(data, 2026, info)).split("\r\n")
        assertTrue(lines[0].endsWith(",年=2026"))
        assertEquals("種類,項目,口座,区分,1月分,2月分,3月分,4月分,5月分,6月分,7月分,8月分,9月分,10月分,11月分,12月分,合計", lines[1])
        assertEquals("収入,給料,みどり銀行,計画,300000,,,,,,,,,,,,300000", lines[2])
        assertEquals("収入,給料,みどり銀行,実績,0,,,,,,,,,,,,0", lines[3])
        // Nothing to add up leaves the total empty.
        assertEquals("収入,'+手当,,実績,,,,,,,,,,,,,", lines[5])
    }

    @Test
    fun theYearsOfTheTableAreThoseWithAmountsInIt() {
        assertEquals(listOf(2000, 2026, 2027), CsvWriter.tableYears(data))
        assertEquals(emptyList<Int>(), CsvWriter.tableYears(data.copy(amounts = emptyList())))
        // An item out of use does not make a year of its own.
        val only = data.copy(amounts = listOf(DataAmount("支出", "-やめた保険", BudgetMonth(2030, 1), false, 1)))
        assertEquals(emptyList<Int>(), CsvWriter.tableYears(only))
    }

    @Test
    fun fileNames() {
        val day = LocalDate.of(2026, 12, 4)
        assertEquals("年間やりくり帳_表_2026_20261204.csv", csvFileName(CsvForm.TABLE, 2026, day))
        assertEquals("年間やりくり帳_全部_20261204.csv", csvFileName(CsvForm.ALL, 2026, day))
    }

    // Encodings and spellings.

    private val header = "種類,項目,口座,区分,1月分,2月分,3月分,4月分,5月分,6月分,7月分,8月分,9月分,10月分,11月分,12月分,合計"

    /** A table row: the four names, the months given from January on, the rest empty. */
    private fun row(names: String, vararg months: String) =
        names + "," + (months.toList() + List(12 - months.size) { "" }).joinToString(",") + ","

    @Test
    fun utf8WithAndWithoutABomAndShiftJisAreRead() {
        val text = "$header\r\n${row("支出,①食費㈱髙,みどり銀行,計画", "1000")}\r\n"
        val plain = text.toByteArray(Charsets.UTF_8)
        val marked = ("﻿$text").toByteArray(Charsets.UTF_8)
        val shiftJis = text.toByteArray(Charset.forName("windows-31j"))
        for (bytes in listOf(plain, marked, shiftJis)) {
            val read = table(bytes)
            assertEquals(emptyList<CsvError>(), read.errors)
            assertEquals("①食費㈱髙", read.file.lines.single().item)
            assertNull(read.file.year)
        }
    }

    @Test
    fun amountsWithCommasAndYenAreRead() {
        val read = table(
            bytes(header, row("支出,食費,,計画", "\"1,000\"", "1000円", "\"12,345円\"", " 0 ", "\"9,999,999,999\"")),
        )
        assertEquals(emptyList<CsvError>(), read.errors)
        assertEquals(
            mapOf(1 to 1_000L, 2 to 1_000L, 3 to 12_345L, 4 to 0L, 5 to 9_999_999_999L),
            read.file.lines.single().amounts,
        )
    }

    @Test
    fun namesLoseTheirGuardAndSurroundingSpace() {
        val line = table(bytes(header, row(" 支出 , '=食費 ,  ,計画", "1"))).file.lines.single()
        assertEquals("支出", line.category)
        assertEquals("=食費", line.item)
        assertNull(line.account)
    }

    @Test
    fun aFileSavedAgainByASpreadsheetIsStillRead() {
        // Every row padded to the same width, and an empty row left at the end.
        val written = text(CsvWriter.all(data, info)).removePrefix("﻿").trimEnd().split("\r\n")
        val padded = written.joinToString("\n") { "$it,,," } + "\n,,,,,,,,\n"
        val read = all(padded.toByteArray(Charset.forName("windows-31j")))
        assertEquals(emptyList<CsvError>(), read.errors)
        assertEquals(data, read.data)
    }

    // The file as a whole.

    @Test
    fun aNewerVersionAsksForAnUpdate() {
        val newer = text(CsvWriter.all(data, info)).replace("版=2", "版=3").toByteArray()
        assertEquals(listOf(null to NEWER_VERSION), problems(newer))
        assertEquals(listOf(1 to BAD_VERSION), problems(bytes("#年間やりくり帳,形式=全部,版=x")))
        assertEquals(listOf(1 to UNKNOWN_FORM), problems(bytes("#年間やりくり帳,形式=他,版=1")))
    }

    @Test
    fun otherFilesAreNotRead() {
        assertEquals(listOf(null to UNREADABLE), problems(bytes("日付,金額", "1,2")))
        assertEquals(listOf(null to UNREADABLE), problems(ByteArray(0)))
        assertEquals(listOf(2 to BAD_HEADER), problems(bytes("#年間やりくり帳,形式=表,版=1", "種類,項目")))
        assertEquals(listOf(null to UNKNOWN_ENCODING), problems(byteArrayOf(0x82.toByte(), 0x20, 0xFF.toByte())))
        assertEquals(listOf(2 to UNCLOSED_QUOTE), problems(bytes(header, "支出,\"食費,,計画")))
    }

    @Test
    fun overFiveMegabytesIsRefused() {
        assertEquals(listOf(null to TOO_LARGE), problems(ByteArray(CsvText.MAX_BYTES + 1) { 'a'.code.toByte() }))
        val start = (header + "\r\n").toByteArray()
        assertEquals(none, problems(start + ByteArray(CsvText.MAX_BYTES - start.size) { '\n'.code.toByte() }))
    }

    @Test
    fun aFileOfEndlessTinyRowsIsRefused() {
        val tiny = (header + "\r\n" + "a\n".repeat(CsvText.MAX_ROWS + 10)).toByteArray()
        assertEquals(listOf(null to TOO_LARGE), problems(tiny))
    }

    @Test
    fun emptyRowsAreCountedInTheRowNumbers() {
        assertEquals(listOf(4 to UNKNOWN_KIND), problems(bytes(header, "", ",,,", row("支出,食費,,予定"))))
    }

    // The rows of a table.

    @Test
    fun badAmountsAreNamedWithTheirRow() {
        val read = table(
            bytes(header, row("支出,食費,,計画", "-1", "−5", "10000000000", "abc", "1.5", "99999999999999999999")),
        )
        assertEquals(
            listOf(
                AMOUNT_NEGATIVE, AMOUNT_NEGATIVE, AMOUNT_TOO_LARGE,
                AMOUNT_NOT_NUMBER, AMOUNT_NOT_NUMBER, AMOUNT_TOO_LARGE,
            ),
            read.errors.map { it.problem },
        )
        assertTrue(read.errors.all { it.line == 2 })
        assertEquals("1月分「-1」", read.errors[0].detail)
    }

    @Test
    fun badNamesKindsAndColumnsInATable() {
        val long = "あ".repeat(21)
        assertEquals(
            listOf(2 to NAME_TOO_LONG, 3 to NAME_EMPTY, 4 to UNKNOWN_KIND, 5 to TOO_MANY_COLUMNS),
            problems(
                bytes(
                    header,
                    row("支出,$long,,計画", "1"),
                    row(",食費,,計画", "1"),
                    row("支出,食費,,予定", "1"),
                    row("支出,食費,,計画", "1") + ",よけい",
                ),
            ),
        )
        assertEquals(none, problems(bytes(header, row("支出,${"あ".repeat(20)},,計画", "1"))))
    }

    @Test
    fun theSameItemMonthAndKindTwiceIsAnError() {
        assertEquals(
            listOf(3 to DUPLICATE_AMOUNT),
            problems(bytes(header, row("支出,食費,,計画", "1"), row("支出,食費,,計画", "2"))),
        )
        // Different months, or the other kind, are not the same.
        assertEquals(
            none,
            problems(bytes(header, row("支出,食費,,計画", "1"), row("支出,食費,,計画", "", "2"), row("支出,食費,,実績", "1"))),
        )
    }

    // The rows of the form with everything.

    private val amountHeader = "種別,種類の名前,項目の名前,年月,計画か実績か,金額"

    private val minimum = listOf(
        "#年間やりくり帳,形式=全部,版=2",
        "種別,開始日,休みの日の扱い,呼び方,カードの機能,比較のしきい値",
        "設定,1,そのまま,始まりの月で呼ぶ,オフ,10",
        "種別,名前,並び順",
        "口座,銀行,0",
        "種別,名前,区分,並び順",
        "種類,収入,収入,0",
        "種類,支出,支出,1",
        "種別,名前,種類の名前,口座の名前,カードかどうか,使用中,並び順",
        "項目,食費,支出,,いいえ,はい,0",
        amountHeader,
        "種別,年",
    )

    private fun file(lines: List<String>) = bytes(*lines.toTypedArray())

    /** [minimum] with [rows] added after the last line that starts with [after]. */
    private fun with(after: String, vararg rows: String): ByteArray {
        val at = minimum.indexOfLast { it.startsWith(after) }
        return file(minimum.take(at + 1) + rows + minimum.drop(at + 1))
    }

    private fun withAmounts(vararg rows: String) = with(amountHeader, *rows)

    private fun found(bytes: ByteArray) = all(bytes).errors.map { it.problem }

    private val nothing = emptyList<CsvProblem>()

    @Test
    fun theSmallestFileWithEverythingIsRead() {
        assertEquals(nothing, found(file(minimum)))
    }

    @Test
    fun accountsAreTenAtMostAndNamedApart() {
        val nine = (1..9).map { "口座,銀行$it,$it" }.toTypedArray()
        assertEquals(nothing, found(with("口座,", *nine)))
        assertEquals(listOf(ACCOUNT_LIMIT), found(with("口座,", *nine, "口座,銀行10,10")))
        assertEquals(listOf(NAME_DUPLICATE), found(with("口座,", "口座,銀行,1")))
    }

    @Test
    fun namesAreCheckedInEverySection() {
        assertEquals(listOf(NAME_DUPLICATE), found(with("種類,", "種類,支出,支出,2")))
        assertEquals(listOf(NAME_DUPLICATE), found(with("項目,", "項目,食費,支出,,いいえ,はい,1")))
        // The same item name under another category is another item.
        assertEquals(nothing, found(with("項目,", "項目,食費,収入,,いいえ,はい,1")))
        assertEquals(listOf(NAME_TOO_LONG), found(with("口座,", "口座,${"a".repeat(21)},1")))
        assertEquals(listOf(NAME_EMPTY), found(with("口座,", "口座, ,1")))
    }

    @Test
    fun amountsMustPointAtAnItemInRangeAndOnce() {
        assertEquals(nothing, found(withAmounts("金額,支出,食費,200001,計画,1", "金額,支出,食費,210012,実績,1")))
        for (month in listOf("199912", "210101", "202613", "202600", "2026/1", "20261")) {
            assertEquals(month, listOf(BAD_MONTH), found(withAmounts("金額,支出,食費,$month,計画,1")))
        }
        assertEquals(listOf(UNKNOWN_KIND), found(withAmounts("金額,支出,食費,202601,見込み,1")))
        assertEquals(listOf(UNKNOWN_ITEM), found(withAmounts("金額,支出,家賃,202601,計画,1")))
        assertEquals(listOf(AMOUNT_NEGATIVE), found(withAmounts("金額,支出,食費,202601,計画,-1")))
        assertEquals(listOf(AMOUNT_TOO_LARGE), found(withAmounts("金額,支出,食費,202601,計画,10000000000")))
        assertEquals(listOf(AMOUNT_NOT_NUMBER), found(withAmounts("金額,支出,食費,202601,計画,")))
        assertEquals(
            listOf(DUPLICATE_AMOUNT),
            found(withAmounts("金額,支出,食費,202601,計画,1", "金額,支出,食費,202601,計画,1")),
        )
        // A comma that was not quoted would move everything along: it is not read past.
        assertEquals(listOf(TOO_MANY_COLUMNS), found(withAmounts("金額,支出,食費,202601,計画,1,000")))
    }

    @Test
    fun cardsNeedAnAccountAndIncomeCannotBeOne() {
        assertEquals(listOf(CARD_NEEDS_ACCOUNT), found(with("項目,", "項目,カード,支出,,はい,はい,1")))
        assertEquals(listOf(CARD_ON_INCOME), found(with("項目,", "項目,給料,収入,銀行,はい,はい,0")))
        assertEquals(listOf(UNKNOWN_ACCOUNT), found(with("項目,", "項目,光熱費,支出,別の銀行,いいえ,はい,1")))
        assertEquals(listOf(UNKNOWN_CATEGORY), found(with("項目,", "項目,光熱費,固定費,,いいえ,はい,1")))
    }

    @Test
    fun thereHasToBeAnIncomeCategoryAndOneRowOfSettings() {
        assertEquals(listOf(NO_INCOME_CATEGORY), found(file(minimum - "種類,収入,収入,0")))
        assertEquals(listOf(MISSING_SETTINGS), found(file(minimum.filterNot { it.startsWith("設定,") })))
        assertEquals(listOf(DUPLICATE_SETTINGS), found(with("設定,", "設定,1,そのまま,始まりの月で呼ぶ,オフ,10")))
    }

    @Test
    fun unknownTypesChoicesAndHeaders() {
        assertEquals(listOf(UNKNOWN_ROW_TYPE), found(with("種別,年", "メモ,a")))
        assertEquals(listOf(BAD_HEADER), found(with("種別,年", "種別,なにか")))
        assertEquals(listOf(BAD_YEAR), found(with("種別,年", "コピーしない年,1999")))
        assertEquals(listOf(BAD_CHOICE), found(with("種類,", "種類,投資,出ていくお金,2")))
        assertEquals(listOf(BAD_ORDER), found(with("種類,", "種類,投資,投資,後")))
        for (settings in listOf(
            "設定,31,そのまま,始まりの月で呼ぶ,オフ,10",
            "設定,1,前,始まりの月で呼ぶ,オフ,10",
            "設定,1,そのまま,始まりの月で呼ぶ,あり,10",
            "設定,1,そのまま,始まりの月で呼ぶ,オフ,0",
        )) {
            val lines = minimum.map { if (it.startsWith("設定,")) settings else it }
            assertTrue(settings, BAD_CHOICE in found(file(lines)))
        }
        assertTrue(NO_HEADER in found(file(minimum - "種別,名前,並び順")))
    }

    // Files of version 1.

    private fun versionOne(vararg categories: String) = bytes(
        "#年間やりくり帳,形式=全部,版=1",
        "種別,開始日,休みの日の扱い,呼び方,カードの機能,比較のしきい値",
        "設定,1,そのまま,始まりの月で呼ぶ,オフ,10",
        "種別,名前,並び順",
        "種別,名前,収入か出ていくお金か,並び順",
        *categories,
        "種別,名前,種類の名前,口座の名前,カードかどうか,使用中,並び順",
        amountHeader,
        "種別,年",
    )

    @Test
    fun versionOneOutflowIsExpenseOrByItsNameSavingOrInvestment() {
        val read = all(
            versionOne(
                "種類,収入,収入,0",
                "種類,固定費,出ていくお金,1",
                "種類,貯蓄,出ていくお金,2",
                "種類,貯金,出ていくお金,3",
                "種類,投資,出ていくお金,4",
            ),
        )
        assertEquals(emptyList<CsvError>(), read.errors)
        assertEquals(
            listOf(
                CategoryType.INCOME, CategoryType.EXPENSE, CategoryType.SAVING,
                CategoryType.SAVING, CategoryType.INVESTMENT,
            ),
            read.data.categories.map { it.type },
        )
        // The new words belong to version 2 only.
        assertEquals(listOf(BAD_CHOICE), found(versionOne("種類,収入,収入,0", "種類,ためる,貯める,1")))
    }

    @Test
    fun theTypesOfVersionTwoComeBack() {
        val categories = CategoryType.entries.mapIndexed { index, type -> DataCategory("区分$index", type, index) }
        val written = CsvWriter.all(data.copy(categories = categories, items = emptyList(), amounts = emptyList()), info)
        for (line in listOf("種別,名前,区分,並び順", "種類,区分1,支出,1", "種類,区分2,貯める,2", "種類,区分3,投資,3")) {
            assertTrue(line, line in text(written))
        }
        assertEquals(categories, all(written).data.categories)
    }

    @Test
    fun theSampleFilesOfBothVersionsAreRead() {
        for (name in listOf("csv_all.csv", "csv_all_v1.csv", "csv_table.csv", "csv_table_v1.csv")) {
            assertEquals(name, emptyList<CsvError>(), CsvReader.read(File("../docs/samples/$name").readBytes()).errors)
        }
    }

    // Adding a table.

    private fun plan(year: Int, vararg rows: String): TablePlan =
        planTable(table(bytes(header, *rows)).file, data, year)

    @Test
    fun emptyCellsAreLeftAndFilledOnesAddOrOverwrite() {
        val plan = plan(2026, row("収入,給料,みどり銀行,計画", "300000", "310000"), row("収入,給料,みどり銀行,実績", "5"))
        assertEquals(3, plan.writes.size)
        assertEquals(1, plan.added)
        // January's plan and actual are there already; one of the two amounts differs.
        assertEquals(2, plan.overwritten)
        assertEquals(1, plan.changed)
        assertEquals(2, plan.planned)
        assertEquals(1, plan.entered)
        assertTrue(plan.writes.none { it.month.month > 2 })
        assertEquals(emptyList<NewItem>(), plan.newItems)
    }

    @Test
    fun whatIsNotThereIsMadeAndNamedOnce() {
        val plan = plan(
            2026,
            row("固定費,通信費,,計画", "1"),
            row("固定費,通信費,あお銀行,実績", "1"),
            row("支出,食費,みどり銀行,計画"),
        )
        assertEquals(listOf("固定費"), plan.newCategories)
        assertEquals(listOf("あお銀行"), plan.newAccounts)
        assertEquals(listOf(NewItem("固定費", "通信費", "あお銀行"), NewItem("支出", "食費", "みどり銀行")), plan.newItems)
        assertEquals(emptyList<CsvError>(), plan.errors)
    }

    @Test
    fun anItemThereKeepsItsAccount() {
        val plan = plan(2026, row("収入,給料,あお銀行,計画", "1"), row("収入,給料,あお銀行,実績", "1"), row("収入,+手当,,計画", "1"))
        assertEquals(listOf(KeptAccount("収入", "給料", "みどり銀行", "あお銀行")), plan.keptAccounts)
        // An account only an item there names is not made.
        assertEquals(emptyList<String>(), plan.newAccounts)
    }

    @Test
    fun anEleventhAccountIsRefusedAndSoAreTwoAccountsForOneNewItem() {
        val rows = (1..8).map { row("支出,項目$it,銀行$it,計画", "1") }
        val plan = plan(2026, *rows.toTypedArray())
        assertEquals(listOf(9 to ACCOUNT_LIMIT), plan.errors.map { it.line to it.problem })
        assertEquals(emptyList<CsvError>(), plan(2026, *rows.dropLast(1).toTypedArray()).errors)
        val twice = plan(2026, row("支出,食費,A,計画", "1"), row("支出,食費,B,実績", "1"))
        assertEquals(listOf(3 to ACCOUNT_CONFLICT), twice.errors.map { it.line to it.problem })
    }
}

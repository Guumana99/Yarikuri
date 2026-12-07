package com.studioguu.nenkanyarikuri.domain.csv

import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.MonthRule
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The words of the two forms, shared by writing and reading. */
internal object CsvFormat {
    /** Raised when the columns change; reading keeps a conversion for every older one. */
    const val VERSION = 2

    const val MARK = "#年間やりくり帳"
    const val FORM = "形式"
    const val FORM_TABLE = "表"
    const val FORM_ALL = "全部"
    const val VERSION_KEY = "版"
    const val APP_KEY = "アプリ"
    const val WRITTEN_KEY = "書き出し"
    const val YEAR_KEY = "年"

    val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd")

    val YEARS = 2000..2100

    // The table form.
    val TABLE_COLUMNS: List<String> = listOf("種類", "項目", "口座", "区分") + (1..12).map { "${it}月分" }
    const val TOTAL_COLUMN = "合計"
    const val PLAN = "計画"
    const val ACTUAL = "実績"

    // The form with everything.
    const val TYPE_COLUMN = "種別"

    enum class Section(val word: String, val columns: List<String>) {
        SETTINGS("設定", listOf("開始日", "休みの日の扱い", "呼び方", "カードの機能", "比較のしきい値")),
        ACCOUNT("口座", listOf("名前", "並び順")),
        CATEGORY("種類", listOf("名前", "区分", "並び順")),
        ITEM("項目", listOf("名前", "種類の名前", "口座の名前", "カードかどうか", "使用中", "並び順")),
        AMOUNT("金額", listOf("種類の名前", "項目の名前", "年月", "計画か実績か", "金額")),
        SKIPPED("コピーしない年", listOf("年")),
        ;

        val header: List<String> get() = listOf(TYPE_COLUMN) + columns

        /** The columns as a file of [version] names them. */
        fun columnsIn(version: Int): List<String> =
            if (version == 1 && this == CATEGORY) listOf("名前", "収入か出ていくお金か", "並び順") else columns
    }

    const val MONTH_END = "月末"
    val SHIFTS: Map<String, HolidayShift> = mapOf(
        "そのまま" to HolidayShift.NONE,
        "前の営業日" to HolidayShift.PREVIOUS_BUSINESS_DAY,
        "次の営業日" to HolidayShift.NEXT_BUSINESS_DAY,
    )
    val NAMINGS: Map<String, MonthNaming> = mapOf(
        "始まりの月で呼ぶ" to MonthNaming.START_MONTH,
        "終わりの月で呼ぶ" to MonthNaming.END_MONTH,
    )
    val SWITCH: Map<String, Boolean> = mapOf("オン" to true, "オフ" to false)
    val YES_NO: Map<String, Boolean> = mapOf("はい" to true, "いいえ" to false)
    val TYPES: Map<String, CategoryType> = mapOf(
        "収入" to CategoryType.INCOME,
        "支出" to CategoryType.EXPENSE,
        "貯める" to CategoryType.SAVING,
        "投資" to CategoryType.INVESTMENT,
    )

    /** Version 1 told only income (true) from money going out. */
    val V1_DIRECTIONS: Map<String, Boolean> = mapOf("収入" to true, "出ていくお金" to false)
    val KINDS: Map<String, Boolean> = mapOf(PLAN to false, ACTUAL to true)

    fun <T> word(choices: Map<String, T>, value: T): String = choices.entries.first { it.value == value }.key

    fun startDay(day: Int): String = if (day == MonthRule.MONTH_END) MONTH_END else day.toString()

    /** A name starting like this would run as a formula in a spreadsheet. */
    private const val FORMULA_STARTS = "=+-@"
    private const val GUARD = "'"

    /**
     * The name as written into a cell. A name that itself starts with the guard gets one too, so
     * that taking one off on reading gives every name back.
     */
    fun guard(name: String): String =
        if (name.isNotEmpty() && (name[0] in FORMULA_STARTS || name.startsWith(GUARD))) GUARD + name else name

    /** The name a cell stands for. */
    fun unguard(cell: String): String = cell.trim().removePrefix(GUARD).trim()

    fun fileName(form: CsvForm, year: Int, day: LocalDate): String = when (form) {
        CsvForm.TABLE -> "年間やりくり帳_表_${year}_${DAY.format(day)}.csv"
        CsvForm.ALL -> "年間やりくり帳_全部_${DAY.format(day)}.csv"
    }
}

fun csvFileName(form: CsvForm, year: Int, day: LocalDate): String = CsvFormat.fileName(form, year, day)

/** The years a file may hold amounts of. */
val CSV_YEARS: IntRange get() = CsvFormat.YEARS

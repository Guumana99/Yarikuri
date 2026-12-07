package com.studioguu.nenkanyarikuri.domain.csv

import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import java.time.LocalDateTime

// Everything the app holds, tied together by names instead of ids, as the files have it.

data class DataSettings(
    /** 1..30, or 31 for "month end". */
    val startDay: Int,
    val holidayShift: HolidayShift,
    val naming: MonthNaming,
    val cardEnabled: Boolean,
    val threshold: Int,
)

data class DataAccount(val name: String, val order: Int)

data class DataCategory(val name: String, val type: CategoryType, val order: Int) {
    val isIncome: Boolean get() = type.isIncome
}

data class DataItem(
    val name: String,
    val category: String,
    val account: String?,
    val isCard: Boolean,
    val isActive: Boolean,
    val order: Int,
)

data class DataAmount(
    val category: String,
    val item: String,
    val month: BudgetMonth,
    val isActual: Boolean,
    val amount: Long,
)

data class AllData(
    val settings: DataSettings,
    val accounts: List<DataAccount>,
    val categories: List<DataCategory>,
    val items: List<DataItem>,
    val amounts: List<DataAmount>,
    val skippedYears: List<Int>,
)

enum class CsvForm { TABLE, ALL }

/** What the first line of a file written by the app says, besides its form and version. */
data class FileInfo(val appVersion: String, val writtenAt: LocalDateTime)

/** A row of the table form: one item, planned or actual, and the months that have an amount. */
data class TableLine(
    val line: Int,
    val category: String,
    val item: String,
    val account: String?,
    val isActual: Boolean,
    /** Month (1..12) to yen; an empty cell is not here. */
    val amounts: Map<Int, Long>,
)

/** @param year from the first line, if it names one. */
data class TableFile(val year: Int?, val lines: List<TableLine>)

/** Why a file, or a row of it, cannot be taken in. */
enum class CsvProblem {
    TOO_LARGE,
    UNKNOWN_ENCODING,
    UNCLOSED_QUOTE,
    UNREADABLE,
    NEWER_VERSION,
    BAD_VERSION,
    UNKNOWN_FORM,
    BAD_HEADER,
    NO_HEADER,
    TOO_MANY_COLUMNS,
    UNKNOWN_ROW_TYPE,
    UNKNOWN_KIND,
    BAD_CHOICE,
    BAD_ORDER,
    MISSING_SETTINGS,
    DUPLICATE_SETTINGS,
    AMOUNT_NOT_NUMBER,
    AMOUNT_NEGATIVE,
    AMOUNT_TOO_LARGE,
    NAME_EMPTY,
    NAME_TOO_LONG,
    NAME_DUPLICATE,
    ACCOUNT_LIMIT,
    BAD_MONTH,
    BAD_YEAR,
    NO_INCOME_CATEGORY,
    UNKNOWN_CATEGORY,
    UNKNOWN_ACCOUNT,
    UNKNOWN_ITEM,
    CARD_NEEDS_ACCOUNT,
    CARD_ON_INCOME,
    DUPLICATE_AMOUNT,
    ACCOUNT_CONFLICT,
}

/**
 * @param line the row as a spreadsheet numbers it, from 1; null for the file as a whole.
 * @param detail the text at fault, or the name of the column.
 */
data class CsvError(val line: Int?, val problem: CsvProblem, val detail: String = "")

/** What came of reading a file. Rows without fault are there even when others have errors. */
sealed interface CsvRead {
    val errors: List<CsvError>

    data class Table(val file: TableFile, override val errors: List<CsvError>) : CsvRead

    data class Everything(
        val data: AllData,
        val writtenAt: LocalDateTime?,
        override val errors: List<CsvError>,
    ) : CsvRead

    /** Nothing in it could be made out. */
    data class Unreadable(override val errors: List<CsvError>) : CsvRead
}

package com.studioguu.nenkanyarikuri.domain.csv

import com.studioguu.nenkanyarikuri.domain.CategoryType
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.HolidayShift
import com.studioguu.nenkanyarikuri.domain.MonthNaming
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.Rules
import com.studioguu.nenkanyarikuri.domain.SaveError
import com.studioguu.nenkanyarikuri.domain.csv.CsvFormat.Section
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

/** Reads either form and checks all of it; a file with any error is not to be taken in. */
object CsvReader {
    fun read(bytes: ByteArray): CsvRead {
        if (bytes.size > CsvText.MAX_BYTES) return unreadable(CsvError(null, CsvProblem.TOO_LARGE))
        val text = CsvText.decode(bytes) ?: return unreadable(CsvError(null, CsvProblem.UNKNOWN_ENCODING))
        val parsed = CsvText.parse(text)
        if (parsed.tooMany) return unreadable(CsvError(null, CsvProblem.TOO_LARGE))
        parsed.unclosedAt?.let { return unreadable(CsvError(it, CsvProblem.UNCLOSED_QUOTE)) }
        val rows = parsed.rows.map { Row(it.number, it.cells) }
        val first = rows.firstOrNull() ?: return unreadable(CsvError(null, CsvProblem.UNREADABLE))

        if (!first.cell(0).startsWith(CsvFormat.MARK)) {
            // Without the first line it may still be a table, made in a spreadsheet.
            if (!isTableHeader(first)) return unreadable(CsvError(null, CsvProblem.UNREADABLE))
            return table(rows, year = null)
        }
        val info = info(first)
        val version = info[CsvFormat.VERSION_KEY]?.toIntOrNull()
        if (version == null || version < 1) return unreadable(CsvError(1, CsvProblem.BAD_VERSION))
        if (version > CsvFormat.VERSION) return unreadable(CsvError(null, CsvProblem.NEWER_VERSION))
        return when (info[CsvFormat.FORM]) {
            CsvFormat.FORM_TABLE -> {
                val header = rows.getOrNull(1)
                if (header == null || !isTableHeader(header)) unreadable(CsvError(2, CsvProblem.BAD_HEADER))
                else table(rows.drop(1), info[CsvFormat.YEAR_KEY]?.toIntOrNull()?.takeIf { it in CsvFormat.YEARS })
            }
            CsvFormat.FORM_ALL -> AllReader(version, writtenAt(info)).read(rows.drop(1))
            else -> unreadable(CsvError(1, CsvProblem.UNKNOWN_FORM))
        }
    }

    /** When a file of the app's was written, from its first line alone. */
    fun writtenAt(bytes: ByteArray): LocalDateTime? {
        val end = bytes.indexOfFirst { it == '\n'.code.toByte() }
        val text = CsvText.decode(if (end < 0) bytes else bytes.copyOf(end)) ?: return null
        val first = CsvText.parse(text).rows.firstOrNull() ?: return null
        return writtenAt(info(Row(first.number, first.cells)))
    }

    /** An amount as typed in a spreadsheet: "1000", "1,000" or "1000円". */
    internal fun amount(cell: String): Pair<Long?, CsvProblem?> {
        val text = cell.trim()
        val digits = text.removeSuffix("円").trim()
        if (digits.startsWith("-") || digits.startsWith("−")) {
            val rest = digits.drop(1)
            return null to if (NUMBER.matches(rest)) CsvProblem.AMOUNT_NEGATIVE else CsvProblem.AMOUNT_NOT_NUMBER
        }
        if (!NUMBER.matches(digits)) return null to CsvProblem.AMOUNT_NOT_NUMBER
        val value = digits.replace(",", "").toLongOrNull()
        return if (value == null || value > Rules.MAX_AMOUNT) null to CsvProblem.AMOUNT_TOO_LARGE else value to null
    }

    private val NUMBER = Regex("[0-9]+(,[0-9]+)*")
    private val YEAR_MONTH = Regex("[0-9]{6}")

    private class Row(val number: Int, val cells: List<String>) {
        fun cell(index: Int): String = cells.getOrNull(index)?.trim().orEmpty()

        /** Whether anything is written from [index] on; spreadsheets pad rows with empty cells. */
        fun hasMoreThan(count: Int): Boolean = cells.drop(count).any { it.isNotBlank() }

        /** The cells without the empty ones at the end. */
        val trimmed: List<String> get() = cells.map { it.trim() }.dropLastWhile { it.isEmpty() }
    }

    private fun unreadable(error: CsvError) = CsvRead.Unreadable(listOf(error))

    private fun info(row: Row): Map<String, String> = row.cells.drop(1)
        .filter { '=' in it }
        .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }

    private fun writtenAt(info: Map<String, String>): LocalDateTime? = try {
        info[CsvFormat.WRITTEN_KEY]?.let { LocalDateTime.parse(it, CsvFormat.TIME) }
    } catch (e: DateTimeParseException) {
        null
    }

    // The table form.

    private fun isTableHeader(row: Row): Boolean {
        val columns = CsvFormat.TABLE_COLUMNS
        val cells = row.trimmed
        return cells == columns || cells == columns + CsvFormat.TOTAL_COLUMN
    }

    /** [rows] start with the header. */
    private fun table(rows: List<Row>, year: Int?): CsvRead.Table {
        val width = rows.first().trimmed.size
        val errors = mutableListOf<CsvError>()
        val lines = mutableListOf<TableLine>()
        // An item, planned or actual, and a month: each may be given once.
        val given = mutableSetOf<List<Any>>()
        for (row in rows.drop(1)) {
            val before = errors.size
            fun fail(problem: CsvProblem, detail: String = "") = errors.add(CsvError(row.number, problem, detail))
            if (row.hasMoreThan(width)) fail(CsvProblem.TOO_MANY_COLUMNS)
            val columns = CsvFormat.TABLE_COLUMNS
            val category = name(row, 0, columns[0], errors)
            val item = name(row, 1, columns[1], errors)
            val account = optionalName(row, 2, columns[2], errors)
            val isActual = CsvFormat.KINDS[row.cell(3)]
            if (isActual == null) fail(CsvProblem.UNKNOWN_KIND, row.cell(3))
            val amounts = mutableMapOf<Int, Long>()
            for (month in 1..12) {
                val cell = row.cell(3 + month)
                if (cell.isEmpty()) continue
                val (value, problem) = amount(cell)
                if (value != null) amounts[month] = value else fail(problem!!, "${columns[3 + month]}「$cell」")
            }
            if (category == null || item == null || isActual == null) continue
            for (month in amounts.keys) {
                if (!given.add(listOf(category, item, isActual, month))) {
                    fail(CsvProblem.DUPLICATE_AMOUNT, columns[3 + month])
                }
            }
            if (errors.size == before) {
                lines.add(TableLine(row.number, category, item, account, isActual, amounts))
            }
        }
        return CsvRead.Table(TableFile(year, lines), errors)
    }

    /** A name that has to be there; null, with the reason noted, when it cannot be used. */
    private fun name(row: Row, index: Int, column: String, errors: MutableList<CsvError>): String? {
        val name = CsvFormat.unguard(row.cell(index))
        val problem = when (Rules.nameError(name, emptyList())) {
            null -> return name
            SaveError.NAME_TOO_LONG -> CsvProblem.NAME_TOO_LONG
            else -> CsvProblem.NAME_EMPTY
        }
        errors.add(CsvError(row.number, problem, if (problem == CsvProblem.NAME_EMPTY) column else name))
        return null
    }

    /** A name that may be left out. */
    private fun optionalName(row: Row, index: Int, column: String, errors: MutableList<CsvError>): String? =
        if (CsvFormat.unguard(row.cell(index)).isEmpty()) null else name(row, index, column, errors)

    // Everything.

    private class AllReader(private val version: Int, private val writtenAt: LocalDateTime?) {
        private val errors = mutableListOf<CsvError>()
        private val headers = mutableSetOf<Section>()
        private var settings: DataSettings? = null
        private var settingsRows = 0
        private val accounts = mutableListOf<Pair<Row, DataAccount>>()
        private val categories = mutableListOf<Pair<Row, DataCategory>>()
        private val items = mutableListOf<Pair<Row, DataItem>>()
        private val amounts = mutableListOf<Pair<Row, DataAmount>>()
        private val skipped = mutableListOf<Int>()

        fun read(rows: List<Row>): CsvRead {
            for (row in rows) {
                val word = row.cell(0)
                if (word == CsvFormat.TYPE_COLUMN) {
                    val section = Section.entries.find { listOf(CsvFormat.TYPE_COLUMN) + it.columnsIn(version) == row.trimmed }
                    if (section == null) fail(row, CsvProblem.BAD_HEADER) else headers.add(section)
                    continue
                }
                val section = Section.entries.find { it.word == word }
                when {
                    section == null -> fail(row, CsvProblem.UNKNOWN_ROW_TYPE, word)
                    section !in headers -> fail(row, CsvProblem.NO_HEADER, word)
                    row.hasMoreThan(section.header.size) -> fail(row, CsvProblem.TOO_MANY_COLUMNS)
                    else -> row(section, row)
                }
            }
            if (settingsRows == 0) errors.add(CsvError(null, CsvProblem.MISSING_SETTINGS))
            checkAccounts()
            checkCategories()
            checkItems()
            checkAmounts()
            val data = AllData(
                settings ?: DataSettings(1, HolidayShift.NONE, MonthNaming.START_MONTH, false, Rules.DEFAULT_THRESHOLD),
                accounts.map { it.second },
                categories.map { it.second },
                items.map { it.second },
                amounts.map { it.second },
                skipped.distinct(),
            )
            return CsvRead.Everything(data, writtenAt, errors.sortedBy { it.line ?: 0 })
        }

        private fun fail(row: Row, problem: CsvProblem, detail: String = "") {
            errors.add(CsvError(row.number, problem, detail))
        }

        /** The cell of [section]'s column [index]; the first column of the file is the row's type. */
        private fun <T> choice(section: Section, row: Row, index: Int, choices: Map<String, T>): T? {
            val cell = row.cell(index + 1)
            val value = choices[cell]
            if (value == null) fail(row, CsvProblem.BAD_CHOICE, "${section.columnsIn(version)[index]}「$cell」")
            return value
        }

        private fun order(row: Row, index: Int): Int? {
            val value = row.cell(index + 1).toIntOrNull()
            if (value == null) fail(row, CsvProblem.BAD_ORDER, row.cell(index + 1))
            return value
        }

        private fun nameOf(section: Section, row: Row, index: Int) =
            name(row, index + 1, section.columns[index], errors)

        private fun row(section: Section, row: Row) {
            when (section) {
                Section.SETTINGS -> settingsRow(row)
                Section.ACCOUNT -> {
                    val name = nameOf(section, row, 0)
                    val order = order(row, 1)
                    if (name != null && order != null) accounts.add(row to DataAccount(name, order))
                }
                Section.CATEGORY -> {
                    val name = nameOf(section, row, 0)
                    val type = categoryType(section, row, name)
                    val order = order(row, 2)
                    if (name != null && type != null && order != null) {
                        categories.add(row to DataCategory(name, type, order))
                    }
                }
                Section.ITEM -> {
                    val name = nameOf(section, row, 0)
                    val category = nameOf(section, row, 1)
                    val account = optionalName(row, 3, section.columns[2], errors)
                    val isCard = choice(section, row, 3, CsvFormat.YES_NO)
                    val isActive = choice(section, row, 4, CsvFormat.YES_NO)
                    val order = order(row, 5)
                    if (name != null && category != null && isCard != null && isActive != null && order != null) {
                        items.add(row to DataItem(name, category, account, isCard, isActive, order))
                    }
                }
                Section.AMOUNT -> amountRow(row)
                Section.SKIPPED -> {
                    val year = row.cell(1).toIntOrNull()?.takeIf { it in CsvFormat.YEARS }
                    if (year == null) fail(row, CsvProblem.BAD_YEAR, row.cell(1)) else skipped.add(year)
                }
            }
        }

        private fun categoryType(section: Section, row: Row, name: String?): CategoryType? {
            if (version > 1) return choice(section, row, 1, CsvFormat.TYPES)
            val isIncome = choice(section, row, 1, CsvFormat.V1_DIRECTIONS) ?: return null
            return if (isIncome) CategoryType.INCOME else CategoryType.ofOutflowName(name.orEmpty())
        }

        private fun settingsRow(row: Row) {
            val section = Section.SETTINGS
            if (++settingsRows > 1) {
                fail(row, CsvProblem.DUPLICATE_SETTINGS)
                return
            }
            val days = (1..MonthRule.MAX_NUMBERED_START_DAY).associateBy { it.toString() } +
                (CsvFormat.MONTH_END to MonthRule.MONTH_END)
            val startDay = choice(section, row, 0, days)
            val shift = choice(section, row, 1, CsvFormat.SHIFTS)
            val naming = choice(section, row, 2, CsvFormat.NAMINGS)
            val card = choice(section, row, 3, CsvFormat.SWITCH)
            val threshold = Rules.parseThreshold(row.cell(5))
            if (threshold == null) fail(row, CsvProblem.BAD_CHOICE, "${section.columns[4]}「${row.cell(5)}」")
            if (startDay != null && shift != null && naming != null && card != null && threshold != null) {
                settings = DataSettings(startDay, shift, naming, card, threshold)
            }
        }

        private fun amountRow(row: Row) {
            val section = Section.AMOUNT
            val category = nameOf(section, row, 0)
            val item = nameOf(section, row, 1)
            val monthText = row.cell(3)
            val month = monthText.takeIf { YEAR_MONTH.matches(it) }?.toInt()
                ?.takeIf { it / 100 in CsvFormat.YEARS && it % 100 in 1..12 }
                ?.let(BudgetMonth::fromKey)
            if (month == null) fail(row, CsvProblem.BAD_MONTH, monthText)
            val isActual = CsvFormat.KINDS[row.cell(4)]
            if (isActual == null) fail(row, CsvProblem.UNKNOWN_KIND, row.cell(4))
            val (value, problem) = amount(row.cell(5))
            if (value == null) fail(row, problem!!, row.cell(5))
            if (category != null && item != null && month != null && isActual != null && value != null) {
                amounts.add(row to DataAmount(category, item, month, isActual, value))
            }
        }

        // The checks that need the whole file.

        private fun checkAccounts() {
            val seen = mutableSetOf<String>()
            accounts.forEachIndexed { index, (row, account) ->
                if (!seen.add(account.name)) fail(row, CsvProblem.NAME_DUPLICATE, account.name)
                if (index == Rules.MAX_ACCOUNTS) fail(row, CsvProblem.ACCOUNT_LIMIT)
            }
        }

        private fun checkCategories() {
            val seen = mutableSetOf<String>()
            for ((row, category) in categories) {
                if (!seen.add(category.name)) fail(row, CsvProblem.NAME_DUPLICATE, category.name)
            }
            if (categories.none { it.second.isIncome }) errors.add(CsvError(null, CsvProblem.NO_INCOME_CATEGORY))
        }

        private fun checkItems() {
            val accountNames = accounts.map { it.second.name }.toSet()
            val income = categories.associate { it.second.name to it.second.isIncome }
            val seen = mutableSetOf<Pair<String, String>>()
            for ((row, item) in items) {
                if (!seen.add(item.category to item.name)) fail(row, CsvProblem.NAME_DUPLICATE, item.name)
                val isIncome = income[item.category]
                if (isIncome == null) fail(row, CsvProblem.UNKNOWN_CATEGORY, item.category)
                if (item.account != null && item.account !in accountNames) {
                    fail(row, CsvProblem.UNKNOWN_ACCOUNT, item.account)
                }
                when (Rules.cardError(item.isCard, item.account?.let { 1L }, isIncome == true)) {
                    SaveError.CARD_ON_INCOME -> fail(row, CsvProblem.CARD_ON_INCOME, item.name)
                    SaveError.CARD_NEEDS_ACCOUNT -> fail(row, CsvProblem.CARD_NEEDS_ACCOUNT, item.name)
                    else -> Unit
                }
            }
        }

        private fun checkAmounts() {
            val known = items.map { it.second.category to it.second.name }.toSet()
            val seen = mutableSetOf<List<Any>>()
            for ((row, amount) in amounts) {
                if ((amount.category to amount.item) !in known) {
                    fail(row, CsvProblem.UNKNOWN_ITEM, "${amount.category}／${amount.item}")
                }
                if (!seen.add(listOf(amount.category, amount.item, amount.month, amount.isActual))) {
                    fail(row, CsvProblem.DUPLICATE_AMOUNT)
                }
            }
        }
    }
}

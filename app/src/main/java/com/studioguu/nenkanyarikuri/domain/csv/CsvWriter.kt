package com.studioguu.nenkanyarikuri.domain.csv

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.csv.CsvFormat.Section

object CsvWriter {
    /** Everything, for keeping and for moving to another device. */
    fun all(data: AllData, info: FileInfo): ByteArray {
        val rows = mutableListOf(infoRow(CsvFormat.FORM_ALL, info))
        fun section(section: Section, values: List<List<String>>) {
            rows.add(section.header)
            values.forEach { rows.add(listOf(section.word) + it) }
        }
        val settings = data.settings
        section(
            Section.SETTINGS,
            listOf(
                listOf(
                    CsvFormat.startDay(settings.startDay),
                    CsvFormat.word(CsvFormat.SHIFTS, settings.holidayShift),
                    CsvFormat.word(CsvFormat.NAMINGS, settings.naming),
                    CsvFormat.word(CsvFormat.SWITCH, settings.cardEnabled),
                    settings.threshold.toString(),
                ),
            ),
        )
        section(Section.ACCOUNT, data.accounts.map { listOf(CsvFormat.guard(it.name), it.order.toString()) })
        section(
            Section.CATEGORY,
            data.categories.map {
                listOf(CsvFormat.guard(it.name), CsvFormat.word(CsvFormat.DIRECTIONS, it.isIncome), it.order.toString())
            },
        )
        section(
            Section.ITEM,
            data.items.map {
                listOf(
                    CsvFormat.guard(it.name),
                    CsvFormat.guard(it.category),
                    CsvFormat.guard(it.account.orEmpty()),
                    CsvFormat.word(CsvFormat.YES_NO, it.isCard),
                    CsvFormat.word(CsvFormat.YES_NO, it.isActive),
                    it.order.toString(),
                )
            },
        )
        section(
            Section.AMOUNT,
            data.amounts.map {
                listOf(
                    CsvFormat.guard(it.category),
                    CsvFormat.guard(it.item),
                    it.month.key.toString(),
                    CsvFormat.word(CsvFormat.KINDS, it.isActual),
                    it.amount.toString(),
                )
            },
        )
        section(Section.SKIPPED, data.skippedYears.map { listOf(it.toString()) })
        return CsvText.write(rows)
    }

    /** One year as a table: two rows, planned and actual, for each item the yearly table shows. */
    fun table(data: AllData, year: Int, info: FileInfo): ByteArray {
        val rows = mutableListOf(
            infoRow(CsvFormat.FORM_TABLE, info) + "${CsvFormat.YEAR_KEY}=$year",
            CsvFormat.TABLE_COLUMNS + CsvFormat.TOTAL_COLUMN,
        )
        val amounts = data.amounts.associate { Key(it.category, it.item, it.month, it.isActual) to it.amount }
        for (item in tableItems(data)) {
            for (isActual in listOf(false, true)) {
                val months = (1..12).map { amounts[Key(item.category, item.name, BudgetMonth(year, it), isActual)] }
                val entered = months.filterNotNull()
                rows.add(
                    listOf(
                        CsvFormat.guard(item.category),
                        CsvFormat.guard(item.name),
                        CsvFormat.guard(item.account.orEmpty()),
                        CsvFormat.word(CsvFormat.KINDS, isActual),
                    ) + months.map { it?.toString().orEmpty() } +
                        if (entered.isEmpty()) "" else entered.sum().toString(),
                )
            }
        }
        return CsvText.write(rows)
    }

    /** The years the table form has something to say about, in order. */
    fun tableYears(data: AllData): List<Int> {
        val shown = tableItems(data).map { it.category to it.name }.toSet()
        return data.amounts.filter { (it.category to it.item) in shown }
            .map { it.month.year }
            .filter { it in CsvFormat.YEARS }
            .distinct()
            .sorted()
    }

    /** The items of the yearly table, in its order: those in use, cards only with the card feature on. */
    private fun tableItems(data: AllData): List<DataItem> {
        val categoryOrder = data.categories.sortedBy { it.order }.map { it.name }
        return data.items
            .filter { it.isActive && (data.settings.cardEnabled || !it.isCard) }
            .sortedWith(compareBy({ categoryOrder.indexOf(it.category) }, { it.order }))
    }

    private data class Key(val category: String, val item: String, val month: BudgetMonth, val isActual: Boolean)

    private fun infoRow(form: String, info: FileInfo): List<String> = listOf(
        CsvFormat.MARK,
        "${CsvFormat.FORM}=$form",
        "${CsvFormat.VERSION_KEY}=${CsvFormat.VERSION}",
        "${CsvFormat.APP_KEY}=${info.appVersion}",
        "${CsvFormat.WRITTEN_KEY}=${CsvFormat.TIME.format(info.writtenAt)}",
    )
}

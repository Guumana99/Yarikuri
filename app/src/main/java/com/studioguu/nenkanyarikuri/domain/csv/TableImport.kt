package com.studioguu.nenkanyarikuri.domain.csv

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Rules

data class NewItem(val category: String, val name: String, val account: String?)

/** An item whose account in the file differs from the one it has, which it keeps. */
data class KeptAccount(val category: String, val item: String, val current: String?, val inFile: String)

/**
 * What adding a table to the data of [year] would do. Nothing is to be done while there are
 * [errors].
 */
data class TablePlan(
    val newAccounts: List<String>,
    val newCategories: List<String>,
    val newItems: List<NewItem>,
    /** Every amount the file gives. */
    val writes: List<DataAmount>,
    /** How many of them replace an amount already there, and how many of those differ from it. */
    val overwritten: Int,
    val changed: Int,
    val keptAccounts: List<KeptAccount>,
    val errors: List<CsvError>,
) {
    val added: Int get() = writes.size - overwritten
    val planned: Int get() = writes.count { !it.isActual }
    val entered: Int get() = writes.count { it.isActual }
    val isEmpty: Boolean
        get() = writes.isEmpty() && newItems.isEmpty() && newAccounts.isEmpty() && newCategories.isEmpty()
}

/**
 * Items are matched by their category and name. What is not there yet is made: items in use and not
 * cards. An item that is there keeps its account, and empty cells leave amounts as they are.
 */
fun planTable(file: TableFile, current: AllData, year: Int): TablePlan {
    val errors = mutableListOf<CsvError>()
    val accountNames = current.accounts.map { it.name }.toSet()
    val categoryNames = current.categories.map { it.name }.toSet()
    val items = current.items.associateBy { it.category to it.name }

    val newCategories = linkedSetOf<String>()
    val newAccounts = linkedSetOf<String>()
    val newItems = linkedMapOf<Pair<String, String>, NewItem>()
    val kept = linkedMapOf<Pair<String, String>, KeptAccount>()
    for (line in file.lines) {
        val key = line.category to line.item
        if (line.category !in categoryNames) newCategories.add(line.category)
        val existing = items[key]
        if (existing != null) {
            if (line.account != null && line.account != existing.account) {
                kept.getOrPut(key) { KeptAccount(line.category, line.item, existing.account, line.account) }
            }
            continue
        }
        val made = newItems.getOrPut(key) { NewItem(line.category, line.item, null) }
        val account = line.account ?: continue
        if (made.account == null) {
            newItems[key] = made.copy(account = account)
            if (account !in accountNames && newAccounts.add(account) &&
                accountNames.size + newAccounts.size == Rules.MAX_ACCOUNTS + 1
            ) {
                errors.add(CsvError(line.line, CsvProblem.ACCOUNT_LIMIT))
            }
        } else if (made.account != account) {
            errors.add(CsvError(line.line, CsvProblem.ACCOUNT_CONFLICT, line.item))
        }
    }

    val before = current.amounts.associate { listOf(it.category, it.item, it.month, it.isActual) to it.amount }
    var overwritten = 0
    var changed = 0
    val writes = file.lines.flatMap { line ->
        line.amounts.map { (month, amount) ->
            val written = DataAmount(line.category, line.item, BudgetMonth(year, month), line.isActual, amount)
            before[listOf(written.category, written.item, written.month, written.isActual)]?.let {
                overwritten++
                if (it != amount) changed++
            }
            written
        }
    }
    return TablePlan(
        newAccounts.toList(),
        newCategories.toList(),
        newItems.values.toList(),
        writes,
        overwritten,
        changed,
        kept.values.toList(),
        errors,
    )
}

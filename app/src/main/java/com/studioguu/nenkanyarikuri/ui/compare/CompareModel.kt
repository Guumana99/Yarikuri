package com.studioguu.nenkanyarikuri.ui.compare

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.domain.Tone
import com.studioguu.nenkanyarikuri.domain.formatAmount
import com.studioguu.nenkanyarikuri.domain.formatDifference
import com.studioguu.nenkanyarikuri.ui.year.TableRow
import com.studioguu.nenkanyarikuri.ui.year.rowComparison

/** One line of the comparison screen; null where there is no figure. */
data class CompareLine(
    val plan: String? = null,
    val actual: String? = null,
    /** A planned month went by without an actual amount. */
    val notEntered: Boolean = false,
    /** The free allowance of a month is held back while something is unconfirmed. */
    val incomplete: Boolean = false,
    val difference: String? = null,
    val percent: Long? = null,
    val unplanned: Boolean = false,
    val tone: Tone = Tone.NEUTRAL,
)

/**
 * The line of [row] over [months] (one month, or a year's twelve). Where something is confirmed,
 * plan and actual are those of the confirmed cells; an item with nothing confirmed in a single
 * month still shows its plan.
 */
fun compareLine(ledger: Ledger, row: TableRow, months: List<BudgetMonth>): CompareLine {
    val result = rowComparison(ledger, row, months)
    if (result != null) {
        return CompareLine(
            plan = formatAmount(result.plan),
            actual = formatAmount(result.actual),
            difference = result.difference?.let(::formatDifference),
            percent = result.percent,
            unplanned = row is TableRow.Item && result.isUnplanned,
            tone = result.tone,
        )
    }
    if (row == TableRow.Free) {
        return CompareLine(incomplete = months.singleOrNull()?.let(ledger::isFreeIncomplete) == true)
    }
    if (row !is TableRow.Item) return CompareLine()
    val plan = months.singleOrNull()?.let { ledger.cell(row.item.id, it).plan }
    return CompareLine(
        plan = plan?.let(::formatAmount),
        notEntered = months.any { ledger.isNotEntered(row.item.id, it) },
    )
}

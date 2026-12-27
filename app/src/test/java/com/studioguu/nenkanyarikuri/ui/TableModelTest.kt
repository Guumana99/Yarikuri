package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.Ledger
import com.studioguu.nenkanyarikuri.domain.LedgerAccount
import com.studioguu.nenkanyarikuri.domain.LedgerCategory
import com.studioguu.nenkanyarikuri.domain.LedgerEntry
import com.studioguu.nenkanyarikuri.domain.LedgerItem
import com.studioguu.nenkanyarikuri.domain.MonthRule
import com.studioguu.nenkanyarikuri.domain.Tone
import com.studioguu.nenkanyarikuri.ui.compare.CompareLine
import com.studioguu.nenkanyarikuri.ui.compare.compareLine
import com.studioguu.nenkanyarikuri.ui.year.CellView
import com.studioguu.nenkanyarikuri.ui.year.TableMode.ACTUAL
import com.studioguu.nenkanyarikuri.ui.year.TableMode.COMPARE
import com.studioguu.nenkanyarikuri.ui.year.TableMode.PLAN
import com.studioguu.nenkanyarikuri.ui.year.TableRow
import com.studioguu.nenkanyarikuri.ui.year.cellView
import com.studioguu.nenkanyarikuri.ui.year.tableRows
import com.studioguu.nenkanyarikuri.domain.CategoryType
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the cells of the yearly table say. Today is in December 2026. */
class TableModelTest {
    private val pay = LedgerCategory(1, "収入", CategoryType.INCOME, 0)
    private val spend = LedgerCategory(2, "支出", CategoryType.EXPENSE, 1)
    private val bank = LedgerAccount(1, "銀行", 0)
    private val rent = LedgerItem(1, "家賃", 2, accountId = 1)
    private val old = LedgerItem(2, "やめた保険", 2, accountId = 1, isActive = false, sortOrder = 1)
    private val card = LedgerItem(3, "カード", 2, accountId = 1, isCard = true, sortOrder = 2)

    private fun month(n: Int) = BudgetMonth(2026, n)

    private fun ledger(cards: Boolean = true) = Ledger(
        listOf(pay, spend),
        listOf(bank),
        listOf(rent, old, card),
        listOf(
            LedgerEntry(1, month(10), false, 80_000),
            LedgerEntry(1, month(11), false, 80_000),
            LedgerEntry(1, month(11), true, 0),
            LedgerEntry(1, month(12), false, 80_000),
            LedgerEntry(2, month(12), false, 5_000),
            LedgerEntry(3, month(12), false, 1_000),
        ),
        MonthRule(),
        LocalDate.of(2026, 12, 5),
        cards,
        10,
    )

    private fun view(row: TableRow, mode: com.studioguu.nenkanyarikuri.ui.year.TableMode, n: Int?, cards: Boolean = true) =
        cellView(ledger(cards), row, mode, 2026, n?.let(::month))

    @Test
    fun rowsLeaveOutItemsNotInUseAndCardsWhenOff() {
        fun names(cards: Boolean) = tableRows(ledger(cards)).filterIsInstance<TableRow.Item>().map { it.item.name }
        assertEquals(listOf("家賃", "カード"), names(true))
        assertEquals(listOf("家賃"), names(false))
    }

    @Test
    fun planCells() {
        assertEquals("80,000", view(TableRow.Item(rent), PLAN, 10).text)
        assertEquals(CellView(), view(TableRow.Item(rent), PLAN, 9))
        assertEquals("240,000", view(TableRow.Item(rent), PLAN, null).text)
        // The item no longer in use is in the sums all the same.
        assertEquals("86,000", view(TableRow.Subtotal(spend), PLAN, 12).text)
        assertEquals("85,000", view(TableRow.Subtotal(spend), PLAN, 12, cards = false).text)
        assertEquals("−86,000", view(TableRow.Free, PLAN, 12).text)
        assertEquals(true, view(TableRow.Free, PLAN, 12).negative)
        assertEquals("86,000", view(TableRow.Account(bank), PLAN, 12).text)
    }

    @Test
    fun actualCells() {
        // Planned and unconfirmed, over or not: not entered. Confirmed, zero too: the amount.
        val missing = CellView(notEntered = true, faded = true)
        assertEquals(missing, view(TableRow.Item(rent), ACTUAL, 10))
        assertEquals(CellView(), view(TableRow.Item(rent), ACTUAL, 9))
        assertEquals(CellView("0"), view(TableRow.Item(rent), ACTUAL, 11))
        assertEquals(missing, view(TableRow.Item(rent), ACTUAL, 12))
        // Sums take what has been entered alone, and are blank where nothing has been.
        assertEquals("0", view(TableRow.Item(rent), ACTUAL, null).text)
        assertEquals("0", view(TableRow.Outflow, ACTUAL, 11).text)
        assertEquals(CellView(), view(TableRow.Outflow, ACTUAL, 12))
        assertEquals(CellView(), view(TableRow.Subtotal(spend), ACTUAL, 10))
    }

    @Test
    fun comparisonCells() {
        // October went by without being entered; November was confirmed at zero.
        assertEquals(CellView(faded = true, notEntered = true), view(TableRow.Item(rent), COMPARE, 10))
        val confirmed = view(TableRow.Item(rent), COMPARE, 11)
        assertEquals("−80,000", confirmed.text)
        assertEquals(0L, confirmed.percent)
        // Less going out than planned is welcome.
        assertEquals(Tone.GOOD, confirmed.tone)
        assertEquals(false, confirmed.negative)
        assertEquals(CellView(), view(TableRow.Item(rent), COMPARE, 12))
        // Sums and totals take the confirmed month alone.
        assertEquals("−80,000", view(TableRow.Item(rent), COMPARE, null).text)
        assertEquals(CellView(), view(TableRow.Subtotal(spend), COMPARE, 10))
        // The outflow total gives its amounts alone, even with one type under it.
        assertEquals(CellView("0"), view(TableRow.Outflow, COMPARE, null))
        assertEquals(CellView("0"), view(TableRow.Outflow, COMPARE, 11))
        assertEquals(CellView(), view(TableRow.Outflow, COMPARE, 10))
        assertEquals(
            CompareLine(plan = "80,000", actual = "0"),
            compareLine(ledger(), TableRow.Outflow, listOf(month(11))),
        )
        assertEquals(Tone.GOOD, view(TableRow.Account(bank), COMPARE, 11).tone)
        // More left over than planned is welcome too.
        assertEquals("+80,000", view(TableRow.Free, COMPARE, 11).text)
        assertEquals(CellView(), view(TableRow.Income, COMPARE, 10))
    }

    @Test
    fun theFreeAllowanceSaysWhenAMonthIsIncomplete() {
        // October went by unentered; November is whole; December, under way, has nothing entered yet.
        assertEquals(CellView(faded = true, incomplete = true), view(TableRow.Free, COMPARE, 10))
        assertEquals(CellView(), view(TableRow.Free, COMPARE, 12))
        assertEquals("+80,000", view(TableRow.Free, COMPARE, null).text)
        val l = ledger()
        assertEquals(CompareLine(incomplete = true), compareLine(l, TableRow.Free, listOf(month(10))))
        assertEquals(CompareLine(), compareLine(l, TableRow.Free, listOf(month(12))))
        assertEquals("+80,000", compareLine(l, TableRow.Free, Ledger.monthsOf(2026)).difference)
        assertEquals(CompareLine(), compareLine(l, TableRow.Free, listOf(month(10), month(12))))
    }

    @Test
    fun aSumOfDifferentTypesShowsTheActualAmountAndNoColour() {
        val save = LedgerCategory(3, "貯蓄", CategoryType.SAVING, 2)
        val fund = LedgerItem(4, "積立", 3, accountId = 1)
        val l = Ledger(
            listOf(pay, spend, save),
            listOf(bank),
            listOf(rent, fund),
            listOf(
                LedgerEntry(1, month(12), false, 80_000),
                LedgerEntry(1, month(12), true, 100_000),
                LedgerEntry(4, month(12), false, 20_000),
                LedgerEntry(4, month(12), true, 30_000),
            ),
            MonthRule(),
            LocalDate.of(2026, 12, 5),
            true,
            10,
        )
        val row = TableRow.Account(bank)
        assertEquals(CellView("130,000"), cellView(l, row, COMPARE, 2026, month(12)))
        assertEquals(CompareLine(plan = "100,000", actual = "130,000"), compareLine(l, row, listOf(month(12))))
        assertEquals(CellView("130,000"), cellView(l, TableRow.Outflow, COMPARE, 2026, month(12)))
        // Within one type the subtotals keep their own direction.
        val spent = cellView(l, TableRow.Subtotal(spend), COMPARE, 2026, month(12))
        assertEquals(CellView("+20,000", percent = 125, tone = Tone.BAD), spent)
        val saved = cellView(l, TableRow.Subtotal(save), COMPARE, 2026, month(12))
        assertEquals(CellView("+10,000", percent = 150, tone = Tone.GOOD), saved)
    }

    @Test
    fun theIncomeTotalShowsTheActualAmountAlone() {
        val salary = LedgerItem(5, "給料", pay.id)
        val l = Ledger(
            listOf(pay),
            listOf(bank),
            listOf(salary),
            listOf(LedgerEntry(5, month(12), false, 350_000), LedgerEntry(5, month(12), true, 450_000)),
            MonthRule(),
            LocalDate.of(2026, 12, 5),
            true,
            10,
        )
        assertEquals(CellView("450,000"), cellView(l, TableRow.Income, COMPARE, 2026, month(12)))
        assertEquals(CellView("450,000"), cellView(l, TableRow.Income, COMPARE, 2026, null))
        assertEquals(
            CompareLine(plan = "350,000", actual = "450,000"),
            compareLine(l, TableRow.Income, listOf(month(12))),
        )
        assertEquals("+100,000", cellView(l, TableRow.Subtotal(pay), COMPARE, 2026, month(12)).text)
    }

    @Test
    fun comparisonLines() {
        val l = ledger()
        assertEquals(CompareLine(plan = "80,000", notEntered = true), compareLine(l, TableRow.Item(rent), listOf(month(10))))
        // Still to come: the plan, and no actual to speak of.
        assertEquals(CompareLine(plan = "80,000"), compareLine(l, TableRow.Item(rent), listOf(month(12))))
        val year = compareLine(l, TableRow.Item(rent), Ledger.monthsOf(2026))
        assertEquals("80,000", year.plan)
        assertEquals("0", year.actual)
        assertEquals("−80,000", year.difference)
        assertEquals(CompareLine(), compareLine(l, TableRow.Subtotal(spend), listOf(month(10))))
        assertEquals(CompareLine(notEntered = true), compareLine(l, TableRow.Item(rent), Ledger.monthsOf(2026).take(10)))
    }
}

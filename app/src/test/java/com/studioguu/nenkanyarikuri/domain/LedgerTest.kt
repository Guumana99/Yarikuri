package com.studioguu.nenkanyarikuri.domain

import com.studioguu.nenkanyarikuri.domain.HolidayShift.NEXT_BUSINESS_DAY
import com.studioguu.nenkanyarikuri.domain.HolidayShift.PREVIOUS_BUSINESS_DAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    private val pay = LedgerCategory(1, "収入", CategoryType.INCOME, 0)
    private val spend = LedgerCategory(2, "支出", CategoryType.EXPENSE, 1)
    private val save = LedgerCategory(3, "貯蓄", CategoryType.SAVING, 2)
    private val bank = LedgerAccount(1, "銀行", 0)
    private val other = LedgerAccount(2, "別の銀行", 1)

    private val salary = LedgerItem(1, "給料", 1, accountId = 1)
    private val rent = LedgerItem(2, "家賃", 2, accountId = 1, sortOrder = 0)
    private val card = LedgerItem(3, "カード", 2, accountId = 1, isCard = true, sortOrder = 1)
    private val old = LedgerItem(4, "やめた保険", 2, accountId = 2, isActive = false, sortOrder = 2)
    private val fund = LedgerItem(5, "積立", 3, accountId = 2)
    private val allItems = listOf(salary, rent, card, old, fund)

    private val november = BudgetMonth(2026, 11)
    private val december = BudgetMonth(2026, 12)
    private val january = BudgetMonth(2027, 1)

    private fun plan(item: LedgerItem, month: BudgetMonth, amount: Long) = LedgerEntry(item.id, month, false, amount)

    private fun actual(item: LedgerItem, month: BudgetMonth, amount: Long) = LedgerEntry(item.id, month, true, amount)

    /** November to January, the same plan each month. */
    private val plans = listOf(november, december, january).flatMap {
        listOf(plan(salary, it, 300_000), plan(rent, it, 80_000), plan(card, it, 30_000), plan(old, it, 5_000), plan(fund, it, 20_000))
    }

    private fun ledger(
        entries: List<LedgerEntry> = plans,
        today: LocalDate = LocalDate.of(2026, 12, 5),
        rule: MonthRule = MonthRule(),
        cards: Boolean = true,
        threshold: Int = 10,
        items: List<LedgerItem> = allItems,
    ) = Ledger(listOf(pay, spend, save), listOf(bank, other), items, entries, rule, today, cards, threshold)

    @Test
    fun unconfirmedIsThePlanNowAndLaterButNothingOnceOver() {
        val l = ledger()
        assertEquals(0L, l.cell(rent.id, november).expected)
        assertEquals(80_000L, l.cell(rent.id, december).expected)
        assertEquals(80_000L, l.cell(rent.id, january).expected)
        // The plan itself is untouched.
        assertEquals(80_000L, l.cell(rent.id, november).plan)
    }

    @Test
    fun theEnteredSumCountsWhatIsNotEnteredAsZeroAndNeverTakesThePlan() {
        val l = ledger(plans + actual(rent, december, 81_000) + actual(fund, december, 0))
        // Rent and the saving entered; the card (planned 30,000) and the old insurance are not.
        assertEquals(81_000L, l.actualSum(l.itemsOf(spend.id), december))
        assertEquals(81_000L, l.actualSum(l.paidFrom(bank.id), december))
        assertEquals(0L, l.actualSum(l.paidFrom(other.id), december))
        assertEquals(0L, l.actualSum(l.itemsOf(pay.id), december))
        // A month with nothing entered is 0, however much is planned.
        assertEquals(0L, l.actualSum(l.itemsOf(spend.id), january))
        assertEquals(0L, l.actualSum(l.itemsOf(spend.id), november))
        // The plan side is as before.
        assertEquals(115_000L, l.amounts(l.itemsOf(spend.id), december).plan)
    }

    @Test
    fun anActualWinsInAnyMonthAndZeroIsAnActual() {
        val l = ledger(plans + actual(rent, november, 81_000) + actual(rent, december, 0) + actual(rent, january, 90_000))
        assertEquals(81_000L, l.cell(rent.id, november).expected)
        assertEquals(0L, l.cell(rent.id, december).expected)
        assertTrue(l.cell(rent.id, december).isConfirmed)
        assertEquals(90_000L, l.cell(rent.id, january).expected)
    }

    @Test
    fun anEmptyPlanCountsAsNothing() {
        val l = ledger(emptyList())
        assertNull(l.cell(rent.id, december).plan)
        assertEquals(0L, l.cell(rent.id, december).expected)
        assertEquals(Amounts(), l.free(december))
    }

    @Test
    fun theCurrentMonthFollowsTheStartDayAndItsShift() {
        // 25th, named after the starting month: on 12/24 it is still November.
        val plain = MonthRule(25)
        assertEquals(november, ledger(today = LocalDate.of(2026, 12, 24), rule = plain).currentMonth)
        assertEquals(december, ledger(today = LocalDate.of(2026, 12, 25), rule = plain).currentMonth)
        // 2027/12/25 is a Saturday: moved back, December begins on the 24th; moved on, on the 27th.
        val earlier = MonthRule(25, PREVIOUS_BUSINESS_DAY)
        val later = MonthRule(25, NEXT_BUSINESS_DAY)
        val day = LocalDate.of(2027, 12, 24)
        assertEquals(BudgetMonth(2027, 12), ledger(today = day, rule = earlier).currentMonth)
        assertEquals(BudgetMonth(2027, 11), ledger(today = day, rule = later).currentMonth)
        assertTrue(ledger(today = day, rule = earlier).isPast(BudgetMonth(2027, 11)))
        assertFalse(ledger(today = day, rule = later).isPast(BudgetMonth(2027, 11)))
    }

    @Test
    fun theLastDayOfAMonthIsStillNotOver() {
        val end = MonthRule(MonthRule.MONTH_END)
        val l = ledger(today = LocalDate.of(2026, 12, 30), rule = end)
        assertEquals(november, l.currentMonth)
        assertEquals(80_000L, l.cell(rent.id, november).expected)
        assertEquals(0L, ledger(today = LocalDate.of(2026, 12, 31), rule = end).cell(rent.id, november).expected)
    }

    @Test
    fun totalsByCategoryIncomeOutflowAndFree() {
        val l = ledger(plans + actual(rent, december, 85_000))
        assertEquals(Amounts(115_000, 120_000), l.amounts(l.itemsOf(spend.id), december))
        assertEquals(Amounts(300_000, 300_000), l.amounts(l.income(), december))
        assertEquals(Amounts(135_000, 140_000), l.amounts(l.outflow(), december))
        assertEquals(Amounts(165_000, 160_000), l.free(december))
        // Over and unconfirmed: nothing happened.
        assertEquals(Amounts(165_000, 0), l.free(november))
    }

    @Test
    fun theFreeAllowanceMayBeNegative() {
        val l = ledger(listOf(plan(salary, december, 10), plan(rent, december, 30)))
        assertEquals(Amounts(-20, -20), l.free(december))
    }

    @Test
    fun accountsTakeWhatIsPaidFromThemCardsIncluded() {
        val l = ledger()
        // Rent and the card bill; the salary arriving there is not part of what has to be moved in.
        assertEquals(Amounts(110_000, 110_000), l.amounts(l.paidFrom(bank.id), december))
        assertEquals(Amounts(25_000, 25_000), l.amounts(l.paidFrom(other.id), december))
    }

    @Test
    fun withCardsOffTheyLeaveEverySum() {
        val l = ledger(plans + actual(card, november, 40_000), cards = false)
        assertEquals(listOf(rent, old), l.itemsOf(spend.id))
        assertEquals(Amounts(105_000, 105_000), l.amounts(l.outflow(), december))
        assertEquals(Amounts(195_000, 195_000), l.free(december))
        assertEquals(Amounts(80_000, 80_000), l.amounts(l.paidFrom(bank.id), december))
        assertTrue(l.cards().isEmpty())
        assertNull(l.compare(card.id, november))
        assertEquals(2, l.unconfirmedCount(l.outflow(), december))
    }

    @Test
    fun itemsNoLongerInUseCountButAreNotShownOrWaitedFor() {
        val l = ledger()
        assertEquals(listOf(rent, card), l.shownItemsOf(spend.id))
        assertEquals(115_000L, l.amounts(l.itemsOf(spend.id), december).plan)
        assertEquals(25_000L, l.amounts(l.paidFrom(other.id), december).expected)
        assertEquals(3, l.unconfirmedCount(l.outflow(), december))
    }

    @Test
    fun yearTotalsAddTwelveMonths() {
        val year = (1..12).map { plan(rent, BudgetMonth(2026, it), 1_000) } + actual(rent, BudgetMonth(2026, 1), 700)
        val l = ledger(year)
        // January confirmed, February to November over and unconfirmed, December still to come.
        assertEquals(Amounts(12_000, 1_700), l.yearAmounts(2026) { l.amounts(listOf(rent), it) })
    }

    @Test
    fun onlyConfirmedCellsAreCompared() {
        val l = ledger(plans + actual(rent, december, 100_000))
        assertNull(l.compare(salary.id, december))
        assertNull(l.compare(salary.id, january))
        // November went by without being entered.
        assertNull(l.compare(salary.id, november))
        val confirmed = l.compare(rent.id, december)!!
        // 20,000 more spent than planned, a quarter over: not welcome.
        assertEquals(20_000L, confirmed.difference)
        assertEquals(125L, confirmed.percent)
        assertEquals(Tone.BAD, confirmed.tone)
    }

    @Test
    fun aMonthNotEnteredIsMarkedButStillCountsAsNothingExpected() {
        val l = ledger(plans + actual(rent, november, 80_000))
        assertTrue(l.isNotEntered(salary.id, november))
        assertFalse(l.isNotEntered(rent.id, november))
        // The current and later months are only still to come.
        assertFalse(l.isNotEntered(salary.id, december))
        assertFalse(ledger(emptyList()).isNotEntered(salary.id, november))
        assertEquals(0L, l.cell(salary.id, november).expected)
        assertEquals(-80_000L, l.free(november).expected)
    }

    @Test
    fun monthsNotEnteredStayOutOfComparedSumsPlanAndActualAlike() {
        val l = ledger(plans + actual(rent, november, 70_000) + actual(card, december, 31_000))
        // Of six spending cells with a plan in November and December, two are confirmed.
        val spending = l.compare(l.itemsOf(spend.id), listOf(november, december))!!
        assertEquals(110_000L, spending.plan)
        assertEquals(101_000L, spending.actual)
        val rentYear = l.compare(listOf(rent), Ledger.monthsOf(2026))!!
        assertEquals(80_000L, rentYear.plan)
        assertEquals(70_000L, rentYear.actual)
        assertNull(l.compare(l.income(), Ledger.monthsOf(2026)))
        // The free allowance waits for the whole month.
        assertNull(l.compareFree(listOf(november)))
        assertNull(l.compareFree(listOf(january)))
    }

    private fun confirmedAll(month: BudgetMonth, items: List<LedgerItem> = allItems) = items.map {
        actual(it, month, plans.first { p -> p.itemId == it.id && p.month == month }.amount)
    }

    @Test
    fun theFreeAllowanceIsNotComparedUntilTheWholeMonthIsConfirmed() {
        // The savings item is still unconfirmed.
        val partly = ledger(plans + confirmedAll(november, allItems - old - fund))
        assertFalse(partly.isFreeComplete(november))
        assertTrue(partly.isFreeIncomplete(november))
        assertNull(partly.compareFree(listOf(november)))

        val whole = ledger(plans + confirmedAll(november, allItems - old))
        assertTrue(whole.isFreeComplete(november))
        assertFalse(whole.isFreeIncomplete(november))
        val free = whole.compareFree(listOf(november))!!
        assertEquals(170_000L, free.plan)
        assertEquals(170_000L, free.actual)
    }

    @Test
    fun anItemNoLongerInUseDoesNotHoldTheFreeAllowanceBackButItsAmountsCount() {
        // Everything in use is confirmed; the item no longer in use has a plan nobody can confirm.
        val l = ledger(plans + confirmedAll(november, allItems - old))
        assertTrue(l.isFreeComplete(november))
        assertFalse(l.isFreeIncomplete(november))
        assertNotNull(l.compareFree(listOf(november)))
        // Its amount counts once it is confirmed (it was, before it went out of use).
        val counted = ledger(plans + confirmedAll(november))
        assertEquals(165_000L, counted.compareFree(listOf(november))!!.actual)
    }

    @Test
    fun withTheCardFeatureOffCardsDoNotHoldTheFreeAllowanceBack() {
        val entries = plans + confirmedAll(november, allItems - card)
        assertNull(ledger(entries).compareFree(listOf(november)))
        assertEquals(195_000L, ledger(entries, cards = false).compareFree(listOf(november))!!.actual)
    }

    @Test
    fun itemsWithNeitherPlanNorActualAreNotWaitedFor() {
        val l = ledger(listOf(plan(salary, november, 1_000), actual(salary, november, 1_000), actual(rent, november, 400)))
        assertTrue(l.isFreeComplete(november))
        assertEquals(600L, l.compareFree(listOf(november))!!.actual)
        // A month without any figure has nothing to compare and nothing to wait for.
        assertFalse(l.isFreeComplete(january))
        assertFalse(l.isFreeIncomplete(january))
    }

    @Test
    fun aMonthFromNowOnIsSaidToBeIncompleteOnlyOnceEntryHasBegun() {
        assertTrue(ledger().isFreeIncomplete(november))
        assertFalse(ledger().isFreeIncomplete(december))
        assertFalse(ledger().isFreeIncomplete(january))
        assertTrue(ledger(plans + actual(rent, december, 80_000)).isFreeIncomplete(december))
    }

    @Test
    fun theYearsFreeAllowanceAddsUpTheWholeMonthsOnly() {
        val l = ledger(plans + confirmedAll(november) + actual(rent, december, 0))
        val year = l.compareFree(Ledger.monthsOf(2026))!!
        assertEquals(165_000L, year.plan)
        assertEquals(165_000L, year.actual)
        assertNull(ledger(plans + actual(rent, december, 0)).compareFree(Ledger.monthsOf(2026)))
    }

    private fun toneOf(item: LedgerItem, planned: Long?, entered: Long, threshold: Int = 10): Tone {
        val entries = listOfNotNull(planned?.let { plan(item, december, it) }, actual(item, december, entered))
        return ledger(entries, threshold = threshold).compare(item.id, december)!!.tone
    }

    @Test
    fun spendingMoreIsBadAndSpendingLessIsGood() {
        assertEquals(Tone.BAD, toneOf(rent, 1_000, 1_101))
        assertEquals(Tone.GOOD, toneOf(rent, 1_000, 899))
        assertEquals(Tone.BAD, toneOf(card, 1_000, 2_000))
        assertEquals(Tone.GOOD, toneOf(rent, 1_000, 0))
    }

    @Test
    fun savingAndInvestingMoreIsGoodAndLessIsBad() {
        assertEquals(Tone.GOOD, toneOf(fund, 1_000, 1_101))
        assertEquals(Tone.BAD, toneOf(fund, 1_000, 899))
        assertEquals(Tone.GOOD, toneOf(fund, null, 500))
    }

    @Test
    fun theDifferenceIsActualLessPlanAndTheColourSaysWhetherItIsWelcome() {
        fun of(type: CategoryType, actual: Long) = Comparison(12_000, actual, 10, type.higherIsBetter)
        for (type in CategoryType.entries) {
            val more = of(type, 14_000)
            val less = of(type, 10_000)
            assertEquals(2_000L, more.difference)
            assertEquals(117L, more.percent)
            assertEquals(-2_000L, less.difference)
            assertEquals(83L, less.percent)
            val spending = type == CategoryType.EXPENSE
            assertEquals(if (spending) Tone.BAD else Tone.GOOD, more.tone)
            assertEquals(if (spending) Tone.GOOD else Tone.BAD, less.tone)
        }
    }

    @Test
    fun unplannedMoneyIsAPlusOfEveryType() {
        for (type in CategoryType.entries) {
            val result = Comparison(0, 500, 10, type.higherIsBetter)
            assertEquals(500L, result.difference)
            assertNull(result.percent)
            assertEquals(if (type == CategoryType.EXPENSE) Tone.BAD else Tone.GOOD, result.tone)
        }
    }

    @Test
    fun aSumOfDifferentTypesHasAmountsOnly() {
        val l = ledger(plans + actual(rent, december, 0) + actual(fund, december, 90_000))
        val mixed = l.compare(l.outflow(), listOf(december))!!
        assertEquals(100_000L, mixed.plan)
        assertEquals(90_000L, mixed.actual)
        assertNull(mixed.difference)
        assertNull(mixed.percent)
        assertEquals(Tone.NEUTRAL, mixed.tone)
        // One type only, even if not all of its items are in the sum.
        assertEquals(-80_000L, l.compare(l.itemsOf(spend.id), listOf(december))!!.difference)
        assertEquals(70_000L, l.compare(listOf(fund), listOf(december))!!.difference)
        // The item no longer in use, with nothing confirmed, does not make the sum a mixed one.
        assertEquals(70_000L, l.compare(listOf(old, fund), listOf(december))!!.difference)
    }

    @Test
    fun whatIsMovedIntoAnAccountCountsExpenseSavingAndInvestmentAlike() {
        val invest = LedgerCategory(4, "投資", CategoryType.INVESTMENT, 3)
        val stock = LedgerItem(6, "投信", 4, accountId = 1)
        val l = Ledger(
            listOf(pay, spend, save, invest), listOf(bank), allItems + stock,
            plans + plan(stock, december, 10_000), MonthRule(), LocalDate.of(2026, 12, 5), true, 10,
        )
        assertEquals(120_000L, l.amounts(l.paidFrom(bank.id), december).plan)
    }

    @Test
    fun earningMoreIsGoodAndEarningLessIsBad() {
        assertEquals(Tone.GOOD, toneOf(salary, 1_000, 1_101))
        assertEquals(Tone.BAD, toneOf(salary, 1_000, 899))
    }

    @Test
    fun exactlyAtTheThresholdHasNoColour() {
        for (item in listOf(salary, rent)) {
            assertEquals(Tone.NEUTRAL, toneOf(item, 1_000, 1_100))
            assertEquals(Tone.NEUTRAL, toneOf(item, 1_000, 900))
            assertEquals(Tone.NEUTRAL, toneOf(item, 1_000, 1_250, threshold = 25))
        }
    }

    @Test
    fun theFreeAllowanceTurnsLikeIncome() {
        fun free(spent: Long) = ledger(
            listOf(plan(salary, december, 1_000), actual(salary, december, 1_000), plan(rent, december, 500), actual(rent, december, spent)),
        ).compareFree(listOf(december))!!
        assertEquals(Tone.BAD, free(700).tone)
        assertEquals(Tone.GOOD, free(300).tone)
        assertEquals(Tone.NEUTRAL, free(550).tone)
    }

    @Test
    fun withoutAPlanThereIsADifferenceButNoShare() {
        for (planned in listOf(null, 0L)) {
            val entries = listOfNotNull(planned?.let { plan(rent, december, it) }, actual(rent, december, 500))
            val result = ledger(entries).compare(rent.id, december)!!
            assertEquals(500L, result.difference)
            assertNull(result.percent)
            assertFalse(result.exceeds)
            assertTrue(result.isUnplanned)
        }
    }

    @Test
    fun unplannedMoneyIsColouredByItsDirection() {
        assertEquals(Tone.BAD, toneOf(rent, null, 500))
        assertEquals(Tone.BAD, toneOf(rent, 0, 500))
        assertEquals(Tone.GOOD, toneOf(salary, null, 500))
        // Nothing planned and nothing moved is nothing to colour.
        assertEquals(Tone.NEUTRAL, toneOf(rent, null, 0))
    }

    @Test
    fun theThresholdIsPassedOnlyBeyondIt() {
        fun of(amount: Long, threshold: Int = 10) =
            ledger(listOf(plan(rent, december, 1_000), actual(rent, december, amount)), threshold = threshold)
                .compare(rent.id, december)!!
        assertFalse(of(1_100).exceeds)
        assertTrue(of(1_101).exceeds)
        assertFalse(of(900).exceeds)
        assertTrue(of(899).exceeds)
        assertFalse(of(1_250, threshold = 25).exceeds)
    }

    @Test
    fun theShareIsActualOverPlanRoundedAndNeverSigned() {
        fun share(plan: Long, actual: Long) = Comparison(plan, actual, 1, false).percent
        assertEquals(102L, share(10_000, 10_200))
        assertEquals(98L, share(10_000, 9_800))
        assertEquals(83L, share(12_000, 10_000))
        assertEquals(0L, share(1_000, 0))
        assertEquals(1_250L, share(1_000, 12_500))
        // Half rounds up.
        assertEquals(101L, share(200, 202))
        assertEquals(51L, share(200, 101))
        assertEquals(Tone.GOOD, Comparison(12_000, 10_000, 1, false).tone)
        assertEquals("1,250", formatAmount(share(1_000, 12_500)!!))
    }

    @Test
    fun theSameAmountIsPlusMinusZeroAndAHundredPercentWithoutColour() {
        for (type in CategoryType.entries) {
            for (amount in listOf(0L, 12_000L)) {
                val same = Comparison(amount, amount, 1, type.higherIsBetter)
                assertEquals(0L, same.difference)
                assertEquals(100L, same.percent)
                assertEquals(Tone.NEUTRAL, same.tone)
            }
        }
        assertEquals("±0", formatDifference(0))
    }

    @Test
    fun aOnePercentThresholdIsPassedOnlyBeyondIt() {
        fun of(amount: Long) = Comparison(10_000, amount, 1, false)
        assertEquals(Tone.NEUTRAL, of(10_100).tone)
        assertEquals(Tone.NEUTRAL, of(9_900).tone)
        assertEquals(Tone.BAD, of(10_101).tone)
        assertEquals(Tone.GOOD, of(9_899).tone)
        // Judged before rounding: 101.01% shows as 101% and is coloured all the same.
        assertEquals(101L, of(10_101).percent)
    }

    @Test
    fun theThresholdStartsAtOnePercent() {
        assertEquals(1, Rules.DEFAULT_THRESHOLD)
        assertEquals(1, com.studioguu.nenkanyarikuri.data.local.SettingsEntity().compareThreshold)
    }

    @Test
    fun whatIsLeftToConfirmWithItsPlan() {
        val l = ledger(plans.filterNot { it.itemId == fund.id } + actual(rent, december, 1))
        // Rent is confirmed, the old insurance is not in use, the fund has no plan.
        assertEquals(mapOf(salary.id to 300_000L, card.id to 30_000L, fund.id to 0L), l.planToConfirm(december))
        assertEquals(setOf(salary.id, fund.id), ledger(plans + actual(rent, december, 1), cards = false).planToConfirm(december).keys)
    }

    @Test
    fun theNamingDecidesWhichMonthAPeriodIs() {
        // 11/25 to 12/24, looked at on 12/5.
        val starting = ledger(rule = MonthRule(25, naming = MonthNaming.START_MONTH))
        val ending = ledger(rule = MonthRule(25, naming = MonthNaming.END_MONTH))
        assertEquals(november, starting.currentMonth)
        assertEquals(december, ending.currentMonth)
        assertEquals(starting.period.periodOf(november), ending.period.periodOf(december))
        assertEquals(LocalDate.of(2026, 11, 25), ending.period.periodOf(december).start)
        assertEquals(LocalDate.of(2026, 12, 24), ending.period.periodOf(december).endInclusive)
    }

    @Test
    fun lastYearsPlanIsOfferedOnlyToAnEmptyYear() {
        val l = ledger()
        // 2027 already has January.
        assertFalse(l.offersCopyInto(2027, emptySet(), allItems))
        assertTrue(l.offersCopyInto(2028, emptySet(), allItems))
        assertFalse(l.offersCopyInto(2028, setOf(2028), allItems))
        assertFalse(l.offersCopyInto(2029, emptySet(), allItems))
        // Nothing to copy when only items no longer in use were planned.
        assertFalse(ledger(listOf(plan(old, december, 1))).offersCopyInto(2027, emptySet(), allItems))
        // Actual amounts are not a plan.
        assertTrue(ledger(plans + actual(rent, BudgetMonth(2028, 1), 1)).offersCopyInto(2028, emptySet(), allItems))
    }

    @Test
    fun planScopes() {
        val from = BudgetMonth(2026, 10)
        assertEquals(listOf(from), PlanScope.THIS_MONTH.months(from))
        assertEquals(listOf(10, 11, 12), PlanScope.TO_DECEMBER.months(from).map { it.month })
        assertEquals((1..12).toList(), PlanScope.WHOLE_YEAR.months(from).map { it.month })
    }

    @Test
    fun amountsAreWrittenWithCommas() {
        assertEquals("12,345円", formatYen(12_345))
        assertEquals("−12,345円", formatYen(-12_345))
        assertEquals("0円", formatYen(0))
        assertEquals("+1,200", formatDifference(1_200))
        assertEquals("−300", formatDifference(-300))
        assertEquals("±0", formatDifference(0))
    }

    @Test
    fun theSplashIsCountedFromTheStartOfTheLaunch() {
        assertEquals(2_000L, splashRemaining(launchStartedAt = 100, now = 100))
        assertEquals(1_200L, splashRemaining(100, 900))
        assertEquals(0L, splashRemaining(100, 5_000))
    }
}

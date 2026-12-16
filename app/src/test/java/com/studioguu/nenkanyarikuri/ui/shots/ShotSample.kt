package com.studioguu.nenkanyarikuri.ui.shots

import com.studioguu.nenkanyarikuri.data.AmountRepository
import com.studioguu.nenkanyarikuri.data.ItemDraft
import com.studioguu.nenkanyarikuri.data.RegistryRepository
import com.studioguu.nenkanyarikuri.data.SettingsRepository
import com.studioguu.nenkanyarikuri.data.local.AppDatabase
import com.studioguu.nenkanyarikuri.domain.BudgetMonth
import com.studioguu.nenkanyarikuri.domain.PlanScope
import kotlinx.coroutines.runBlocking

/**
 * The one sample that the guide pictures and the store screenshots are both taken from (docs/guide,
 * docs/store). It exists only in these tests; the app's own first data is untouched.
 *
 * December 2026 is the month on screen. Four accounts, the card feature on, the year 2026 planned,
 * January to November entered (some above the plan, some below, some exactly as planned) and December
 * entered in part: [UNCONFIRMED_IN_DECEMBER] are still open. No real company, bank or person.
 */
object ShotSample {
    const val YEAR = 2026

    val ACCOUNTS = listOf("メイン口座", "生活費口座", "貯金口座", "投資口座")

    /** Items still to be entered in December. */
    val UNCONFIRMED_IN_DECEMBER = listOf("賞与", "食費", "日用品")

    private class Line(
        val name: String,
        val category: String,
        val account: String?,
        val plan: Long,
        /** January to November. Null: exactly the plan every month. */
        val actuals: List<Long>? = null,
        val december: Long = plan,
        val isCard: Boolean = false,
    )

    private val lines = listOf(
        Line("給与", "収入", "メイン口座", 300_000, List(11) { if (it == 6) 312_500 else 300_000 }),
        Line("賞与", "収入", "メイン口座", 250_000),
        Line("家賃", "支出", "生活費口座", 78_000),
        Line("電気", "支出", "生活費口座", 8_500,
            listOf(10_200, 10_800, 9_600, 8_100, 7_300, 7_600, 9_900, 11_400, 9_200, 7_800, 7_900), 7_600),
        Line("ガス", "支出", "生活費口座", 4_500,
            listOf(7_800, 8_200, 6_900, 5_100, 3_900, 3_400, 3_200, 3_300, 3_600, 4_100, 5_400), 6_200),
        Line("水道", "支出", "生活費口座", 3_800,
            listOf(3_800, 3_800, 3_900, 3_800, 3_800, 4_100, 4_300, 4_400, 4_000, 3_800, 3_800)),
        Line("通信", "支出", "生活費口座", 9_800),
        Line("保険", "支出", "生活費口座", 12_000),
        Line("食費", "支出", "生活費口座", 45_000,
            listOf(47_200, 43_800, 49_600, 44_100, 46_300, 41_900, 50_800, 48_700, 43_300, 45_800, 44_600)),
        Line("日用品", "支出", "生活費口座", 8_000,
            listOf(7_400, 9_100, 6_800, 8_600, 7_900, 10_200, 7_200, 8_800, 6_500, 7_700, 8_400)),
        Line("カード", "支出", "生活費口座", 35_000,
            listOf(31_200, 36_800, 42_100, 33_400, 29_800, 38_600, 44_500, 34_100, 30_900, 36_200, 39_800), 28_000, isCard = true),
        Line("積立貯金", "貯蓄", "貯金口座", 30_000, List(11) { if (it == 5) 60_000 else 30_000 }, 35_000),
        Line("積立投資", "投資", "投資口座", 20_000),
    )

    /** Fills [db] with the sample. */
    fun build(db: AppDatabase, settings: SettingsRepository, registry: RegistryRepository, amounts: AmountRepository) = runBlocking {
        ACCOUNTS.forEach { registry.addAccount(it) }
        val account = db.accountDao().all().associate { it.name to it.id }
        val category = db.categoryDao().all().associate { it.name to it.id }
        lines.forEach {
            registry.addItem(ItemDraft(it.name, category.getValue(it.category), it.account?.let(account::getValue), it.isCard))
        }
        val id = db.itemDao().all().associate { it.name to it.id }
        settings.setCardEnabled(true)
        // The first value that docs/決定事項.md (2026/12/14) fixes: ±1%. (A new database still starts at ±10%: see the report.)
        settings.setCompareThreshold(1)
        for (line in lines) {
            val item = id.getValue(line.name)
            if (line.name == "賞与") {
                // Paid in June and December only.
                listOf(6, 12).forEach { amounts.setPlan(item, BudgetMonth(YEAR, it), PlanScope.THIS_MONTH, line.plan) }
                amounts.confirm(item, BudgetMonth(YEAR, 6), line.plan)
                continue
            }
            amounts.setPlan(item, BudgetMonth(YEAR, 1), PlanScope.WHOLE_YEAR, line.plan)
            for (month in 1..11) amounts.confirm(item, BudgetMonth(YEAR, month), line.actuals?.get(month - 1) ?: line.plan)
            if (line.name !in UNCONFIRMED_IN_DECEMBER) amounts.confirm(item, BudgetMonth(YEAR, 12), line.december)
        }
        settings.setOnboardingDone()
    }

    /** What [name] was entered as in [month] (1 to 11), to check the sample against the screens. */
    fun actualOf(name: String, month: Int): Long = lines.first { it.name == name }.let { it.actuals?.get(month - 1) ?: it.plan }
}

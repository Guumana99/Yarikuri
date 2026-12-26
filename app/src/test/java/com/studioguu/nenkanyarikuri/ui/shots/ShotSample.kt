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
        Line("給与", "収入", "メイン口座", 236_000, List(11) { if (it == 6) 243_800 else 236_000 }, 241_200),
        Line("賞与", "収入", "メイン口座", 180_000),
        Line("家賃", "支出", "生活費口座", 54_000, december = 55_800),
        Line("電気", "支出", "生活費口座", 5_600,
            listOf(6_700, 7_100, 6_300, 5_300, 4_800, 5_000, 6_500, 7_500, 6_100, 5_100, 5_200), 5_000),
        Line("ガス", "支出", "生活費口座", 3_200,
            listOf(5_500, 5_800, 4_900, 3_600, 2_800, 2_400, 2_300, 2_300, 2_600, 2_900, 3_800), 4_400),
        Line("水道", "支出", "生活費口座", 2_400,
            listOf(2_400, 2_400, 2_500, 2_400, 2_400, 2_600, 2_700, 2_800, 2_500, 2_400, 2_400)),
        Line("通信", "支出", "生活費口座", 6_300),
        // Taken out of the account the salary comes into, so that the main account is not a row of zeros.
        Line("保険", "支出", "メイン口座", 7_200),
        Line("食費", "支出", "生活費口座", 33_000,
            listOf(34_600, 32_100, 36_400, 32_300, 34_000, 30_700, 37_200, 35_700, 31_800, 33_600, 32_700)),
        Line("日用品", "支出", "生活費口座", 5_000,
            listOf(4_600, 5_700, 4_200, 5_400, 4_900, 6_400, 4_500, 5_500, 4_100, 4_800, 5_200)),
        Line("カード", "支出", "生活費口座", 22_000,
            listOf(19_600, 23_100, 26_500, 21_000, 18_700, 24_300, 28_000, 21_400, 19_400, 22_800, 25_000), 17_600, isCard = true),
        Line("積立貯金", "貯蓄", "貯金口座", 18_000, List(11) { if (it == 5) 40_000 else 18_000 }, 22_000),
        Line("積立投資", "投資", "投資口座", 13_000),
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

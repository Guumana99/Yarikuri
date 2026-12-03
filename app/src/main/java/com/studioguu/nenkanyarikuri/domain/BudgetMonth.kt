package com.studioguu.nenkanyarikuri.domain

/** A budget month, "month M of year Y". It is not a date: its days depend on the settings. */
data class BudgetMonth(val year: Int, val month: Int) : Comparable<BudgetMonth> {
    init {
        require(month in 1..12) { "month must be 1..12: $month" }
    }

    /** The stored form, yyyyMM (202612 = December 2026). */
    val key: Int get() = year * 100 + month

    override fun compareTo(other: BudgetMonth): Int = key.compareTo(other.key)

    companion object {
        fun fromKey(key: Int): BudgetMonth = BudgetMonth(key / 100, key % 100)
    }
}

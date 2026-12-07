package com.studioguu.nenkanyarikuri.domain

/** What a category is for. Everything but [INCOME] is money moved into the accounts each month. */
enum class CategoryType {
    INCOME, EXPENSE, SAVING, INVESTMENT;

    val isIncome: Boolean get() = this == INCOME

    /** Whether more than planned is the welcome direction; for expenses it is less. */
    val higherIsBetter: Boolean get() = this != EXPENSE

    companion object {
        /**
         * The type of a category that was only known to be "money going out" (database version 3
         * and CSV version 1), told by its name.
         */
        fun ofOutflowName(name: String): CategoryType = when (name) {
            "貯蓄", "貯金" -> SAVING
            "投資" -> INVESTMENT
            else -> EXPENSE
        }
    }
}

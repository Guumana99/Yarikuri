package com.studioguu.nenkanyarikuri.domain

/** Why something could not be saved or deleted. */
enum class SaveError {
    NAME_EMPTY,
    NAME_TOO_LONG,
    NAME_DUPLICATE,
    ACCOUNT_LIMIT,
    ACCOUNT_HAS_CARDS,
    CATEGORY_HAS_ITEMS,
    CATEGORY_TYPE_LOCKED,
    LAST_INCOME_CATEGORY,
    ITEM_HAS_AMOUNTS,
    CARD_NEEDS_ACCOUNT,
    CARD_ON_INCOME,
    AMOUNT_OUT_OF_RANGE,
    NOT_FOUND,
}

object Rules {
    const val MAX_NAME_LENGTH = 20
    const val MAX_ACCOUNTS = 10
    const val MIN_THRESHOLD = 1
    const val MAX_THRESHOLD = 100
    const val DEFAULT_THRESHOLD = 10

    /** Amounts stay below ten billion yen (the limit the CSV spec sets too). */
    const val MAX_AMOUNT = 9_999_999_999L

    /** The form a name is stored in. */
    fun normalizeName(raw: String): String = raw.trim()

    /** [others] are the names already taken, not counting the one being renamed. */
    fun nameError(raw: String, others: Collection<String>): SaveError? {
        val name = normalizeName(raw)
        return when {
            name.isEmpty() -> SaveError.NAME_EMPTY
            name.codePointCount(0, name.length) > MAX_NAME_LENGTH -> SaveError.NAME_TOO_LONG
            name in others -> SaveError.NAME_DUPLICATE
            else -> null
        }
    }

    fun canAddAccount(count: Int): Boolean = count < MAX_ACCOUNTS

    /** An account that cards are paid from stays until those cards are given another one. */
    fun accountDeleteError(linkedCards: Int): SaveError? =
        if (linkedCards > 0) SaveError.ACCOUNT_HAS_CARDS else null

    /** A category goes only when it is empty and is not the last one for income. */
    fun categoryDeleteError(itemCount: Int, isIncome: Boolean, incomeCategories: Int): SaveError? = when {
        isIncome && incomeCategories <= 1 -> SaveError.LAST_INCOME_CATEGORY
        itemCount > 0 -> SaveError.CATEGORY_HAS_ITEMS
        else -> null
    }

    /**
     * Whether a category may change type. Expense, saving and investment swap freely: only the
     * direction of the comparison changes. To or from income needs the category to be empty.
     */
    fun typeChangeError(itemCount: Int, from: CategoryType, to: CategoryType, incomeCategories: Int): SaveError? =
        when {
            from.isIncome == to.isIncome -> null
            itemCount > 0 -> SaveError.CATEGORY_TYPE_LOCKED
            from.isIncome && incomeCategories <= 1 -> SaveError.LAST_INCOME_CATEGORY
            else -> null
        }

    fun itemDeleteError(hasAmounts: Boolean): SaveError? =
        if (hasAmounts) SaveError.ITEM_HAS_AMOUNTS else null

    fun cardError(isCard: Boolean, accountId: Long?, isIncome: Boolean): SaveError? = when {
        !isCard -> null
        isIncome -> SaveError.CARD_ON_INCOME
        accountId == null -> SaveError.CARD_NEEDS_ACCOUNT
        else -> null
    }

    /** The text of an amount field, digits only; null when empty or too large. */
    fun parseAmount(text: String): Long? = text.toLongOrNull()?.takeIf { it in 0..MAX_AMOUNT }

    fun parseThreshold(text: String): Int? = text.toIntOrNull()?.takeIf { it in MIN_THRESHOLD..MAX_THRESHOLD }

    /** [list] with the element at [from] moved to [to]. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> =
        list.toMutableList().apply { add(to, removeAt(from)) }
}

/** The planned amounts typed in while adding an item. */
sealed interface PlanInput {
    val amount: Long

    /** The same amount in all twelve months of [year]. */
    data class EveryMonth(override val amount: Long, val year: Int) : PlanInput

    /** The amount only in the chosen [months] of [year]. */
    data class SelectedMonths(override val amount: Long, val year: Int, val months: Set<Int>) : PlanInput

    fun targetMonths(): List<BudgetMonth> = when (this) {
        is EveryMonth -> (1..12).map { BudgetMonth(year, it) }
        is SelectedMonths -> months.sorted().map { BudgetMonth(year, it) }
    }
}

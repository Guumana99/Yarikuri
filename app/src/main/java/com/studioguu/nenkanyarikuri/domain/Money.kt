package com.studioguu.nenkanyarikuri.domain

import java.util.Locale
import kotlin.math.abs

/** The sign shown for negative amounts. */
const val MINUS = "−"

/** "12,345", or "−12,345". */
fun formatAmount(amount: Long): String {
    val digits = String.format(Locale.JAPAN, "%,d", abs(amount))
    return if (amount < 0) MINUS + digits else digits
}

/** "12,345円". */
fun formatYen(amount: Long): String = formatAmount(amount) + "円"

/** A difference, with its sign: "+1,200", "−300", and "±0" for none. */
fun formatDifference(amount: Long): String = when {
    amount > 0 -> "+" + formatAmount(amount)
    amount == 0L -> "±0"
    else -> formatAmount(amount)
}

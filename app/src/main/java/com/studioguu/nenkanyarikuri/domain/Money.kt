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

/** A difference, with its direction: "+1,200", "−300", "0". */
fun formatDifference(amount: Long): String = if (amount > 0) "+" + formatAmount(amount) else formatAmount(amount)

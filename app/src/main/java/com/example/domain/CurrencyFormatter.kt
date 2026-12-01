package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {
    private val wholeFormat = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
    private val decimalFormat = DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))

    val PRESET_CURRENCIES = listOf("PKR", "USD", "EUR", "GBP", "SAR", "AED", "INR")

    fun format(amount: Double, currencyCode: String): String {
        val safeAmount = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val roundedCents = kotlin.math.round(safeAmount * 100.0) / 100.0
        val isWhole = abs(roundedCents - roundedCents.toLong().toDouble()) < 0.001
        val numStr = if (isWhole) {
            wholeFormat.format(roundedCents.toLong())
        } else {
            decimalFormat.format(roundedCents)
        }
        return "$currencyCode $numStr"
    }

    fun formatCompactNumber(amount: Double): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        return when {
            safe >= 1_000_000 -> "%.1fM".format(Locale.US, safe / 1_000_000.0)
            safe >= 10_000 -> "%.0fK".format(Locale.US, safe / 1_000.0)
            safe >= 1_000 -> "%.1fK".format(Locale.US, safe / 1_000.0)
            else -> wholeFormat.format(kotlin.math.round(safe).toLong())
        }
    }
}

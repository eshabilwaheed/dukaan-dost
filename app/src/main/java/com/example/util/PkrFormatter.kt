package com.example.util

import com.example.data.model.SupportedCurrency
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Formats currency amounts cleanly using standard comma grouping
 * and compact summaries for KPI cards and chart axes.
 * Wraps outputs in Unicode LTR isolates so prices and percentages stay
 * readable inside Right-to-Left Urdu screens.
 */
object PkrFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US).apply {
        groupingSeparator = ','
        decimalSeparator = '.'
    }
    private val integerFormat = DecimalFormat("#,##0", symbols)

    private fun prefixFor(currencyCode: String): String {
        val symbol = SupportedCurrency.fromCode(currencyCode).symbol
        return if (symbol.length > 1) "$symbol " else symbol
    }

    /** e.g. 145000.0, "PKR" -> "Rs. 145,000"; 1450.0, "USD" -> "$1,450" */
    fun format(
        amount: Double,
        showPrefix: Boolean = true,
        currencyCode: String = SupportedCurrency.PKR.code
    ): String {
        val rounded = Math.round(amount)
        val sign = if (rounded < 0) "-" else ""
        val formatted = integerFormat.format(abs(rounded))
        val raw = if (showPrefix) "$sign${prefixFor(currencyCode)}$formatted" else "$sign$formatted"
        return LocaleHelper.ltr(raw)
    }

    /** e.g. 1250000.0, "PKR" -> "Rs. 1.25M", 48500.0, "USD" -> "$48.5K" */
    fun formatCompact(
        amount: Double,
        showPrefix: Boolean = true,
        currencyCode: String = SupportedCurrency.PKR.code
    ): String {
        val prefix = if (showPrefix) prefixFor(currencyCode) else ""
        val sign = if (amount < 0) "-" else ""
        val value = abs(amount)
        val body = when {
            value >= 1_000_000 -> String.format(Locale.US, "%.2fM", value / 1_000_000.0).trimEnd('0').trimEnd('.')
            value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0).replace(".0K", "K")
            else -> Math.round(value).toString()
        }
        return LocaleHelper.ltr("$sign$prefix$body")
    }

    /** e.g. +12.4 -> "+12.4%", -3.1 -> "-3.1%" */
    fun formatPercent(value: Double): String {
        val sign = if (value > 0) "+" else ""
        return LocaleHelper.ltr(String.format(Locale.US, "%s%.1f%%", sign, value))
    }
}

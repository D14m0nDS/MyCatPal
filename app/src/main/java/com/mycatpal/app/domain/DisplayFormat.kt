package com.mycatpal.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/** kcal for display: whole number, half up, no grouping (SPEC §4). */
fun formatKcal(kcal: Double, locale: Locale): String = format(kcal, locale, maxFractionDigits = 0)

/** Amounts and energy densities for display: at most one decimal, locale separator, no grouping. */
fun formatDecimal(value: Double, locale: Locale): String = format(value, locale, maxFractionDigits = 1)

private fun format(value: Double, locale: Locale, maxFractionDigits: Int): String {
    require(value.isFinite()) { "Cannot format non-finite value $value" }
    val formatter = NumberFormat.getNumberInstance(locale).apply {
        maximumFractionDigits = maxFractionDigits
        minimumFractionDigits = 0
        isGroupingUsed = false
        roundingMode = RoundingMode.HALF_UP
    }
    // BigDecimal.valueOf uses the shortest decimal form of the double, so 12.45 rounds to 12.5.
    return formatter.format(BigDecimal.valueOf(value))
}

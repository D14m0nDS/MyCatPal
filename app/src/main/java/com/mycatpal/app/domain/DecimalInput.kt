package com.mycatpal.app.domain

private val decimalInput = Regex("""^(\d+([.,]\d*)?|[.,]\d+)$""")

/**
 * Parses a user-typed non-negative decimal. Accepts `.` or `,` as the separator (EN and BG
 * keyboards); rejects signs, grouping, exponents and words like NaN/Infinity. Returns null if
 * the text is not a plain decimal.
 */
fun parseDecimalInput(text: String): Double? {
    val trimmed = text.trim()
    if (!decimalInput.matches(trimmed)) return null
    return trimmed.replace(',', '.').toDouble()
}

/**
 * Text for editing a stored value: exact (no rounding, unlike display formatting), no grouping,
 * no exponent, no trailing zeros. Accepted by [parseDecimalInput] for non-negative values.
 */
fun decimalInputText(value: Double, separator: Char = '.'): String {
    require(value.isFinite()) { "Cannot edit non-finite value $value" }
    return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', separator)
}

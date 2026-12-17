package com.mycatpal.app.aiimport

/** Chat apps often wrap JSON in a Markdown code fence; only that wrapper is removed. */
internal fun withoutCodeFence(text: String): String {
    val trimmed = text.trim()
    if (!trimmed.startsWith("```") || !trimmed.endsWith("```") || trimmed.length < 6) return trimmed
    return trimmed.removeSuffix("```").substringAfter('\n', missingDelimiterValue = "").trim()
}

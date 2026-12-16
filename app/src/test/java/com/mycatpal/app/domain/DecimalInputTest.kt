package com.mycatpal.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DecimalInputTest {
    @Test
    fun `parses whole numbers`() = assertEquals(350.0, parseDecimalInput("350")!!, 0.0)

    @Test
    fun `parses a dot as decimal separator`() = assertEquals(12.5, parseDecimalInput("12.5")!!, 0.0)

    @Test
    fun `parses a comma as decimal separator`() = assertEquals(12.5, parseDecimalInput("12,5")!!, 0.0)

    @Test
    fun `ignores surrounding whitespace`() = assertEquals(3.0, parseDecimalInput("  3 ")!!, 0.0)

    @Test
    fun `parses a leading separator`() = assertEquals(0.5, parseDecimalInput(",5")!!, 0.0)

    @Test
    fun `parses a trailing separator`() = assertEquals(12.0, parseDecimalInput("12.")!!, 0.0)

    @Test
    fun `rejects empty input`() = assertNull(parseDecimalInput(" "))

    @Test
    fun `rejects letters`() = assertNull(parseDecimalInput("12a"))

    @Test
    fun `rejects NaN and Infinity words`() {
        assertNull(parseDecimalInput("NaN"))
        assertNull(parseDecimalInput("Infinity"))
    }

    @Test
    fun `rejects signs`() {
        assertNull(parseDecimalInput("-5"))
        assertNull(parseDecimalInput("+5"))
    }

    @Test
    fun `rejects more than one separator`() {
        assertNull(parseDecimalInput("1.2.3"))
        assertNull(parseDecimalInput("1,2.3"))
    }

    @Test
    fun `rejects grouping separators and exponents`() {
        assertNull(parseDecimalInput("1 200"))
        assertNull(parseDecimalInput("1e3"))
    }
}

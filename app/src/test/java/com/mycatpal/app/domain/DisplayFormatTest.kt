package com.mycatpal.app.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayFormatTest {
    private val en = Locale.ENGLISH
    private val bg = Locale.forLanguageTag("bg")

    @Test
    fun `kcal is rounded half up to a whole number`() {
        assertEquals("42", formatKcal(41.5, en))
        assertEquals("41", formatKcal(41.49, en))
        assertEquals("43", formatKcal(42.5, en))
    }

    @Test
    fun `decimal shows at most one fraction digit`() {
        assertEquals("12.5", formatDecimal(12.5, en))
        assertEquals("12.4", formatDecimal(12.44, en))
        assertEquals("12.5", formatDecimal(12.45, en))
    }

    @Test
    fun `decimal drops a zero fraction`() = assertEquals("350", formatDecimal(350.0, en))

    @Test
    fun `decimal uses the locale separator`() = assertEquals("12,5", formatDecimal(12.5, bg))

    @Test
    fun `numbers are not grouped`() {
        assertEquals("1200", formatKcal(1200.0, en))
        assertEquals("1200", formatDecimal(1200.0, bg))
    }
}

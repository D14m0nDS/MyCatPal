package com.mycatpal.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DaySummaryTest {
    private val day1 = LocalDate.of(2026, 12, 14)
    private val day2 = LocalDate.of(2026, 12, 15)
    private val day3 = LocalDate.of(2026, 12, 16)

    @Test
    fun `no entries give no days`() {
        assertEquals(emptyList<DaySummary>(), daySummaries(emptyList()))
    }

    @Test
    fun `entries are summed per day with their count`() {
        val summaries = daySummaries(
            listOf(DatedKcal(day2, 42.5), DatedKcal(day2, 7.5), DatedKcal(day1, 100.0))
        )

        assertEquals(listOf(DaySummary(day2, 50.0, 2), DaySummary(day1, 100.0, 1)), summaries)
    }

    @Test
    fun `days are ordered newest first whatever the input order`() {
        val summaries = daySummaries(
            listOf(DatedKcal(day1, 1.0), DatedKcal(day3, 3.0), DatedKcal(day2, 2.0), DatedKcal(day1, 1.0))
        )

        assertEquals(listOf(day3, day2, day1), summaries.map { it.date })
        assertEquals(2.0, summaries.last().totalKcal, 0.0)
    }

    @Test
    fun `a day's total equals the daily total of its entries in the given order`() {
        val kcal = listOf(0.1, 0.2, 0.3, 150.4)

        val summary = daySummaries(kcal.map { DatedKcal(day3, it) }).single()

        assertEquals(dailyTotalKcal(kcal), summary.totalKcal, 0.0)
    }
}

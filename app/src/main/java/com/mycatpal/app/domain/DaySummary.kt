package com.mycatpal.app.domain

import java.time.LocalDate

/** One entry's stored kcal on its date, as needed for per-day totals. */
data class DatedKcal(val date: LocalDate, val energyKcal: Double)

/** A day with entries: its total kcal and number of entries (SPEC §3 History). */
data class DaySummary(val date: LocalDate, val totalKcal: Double, val entryCount: Int)

/**
 * Per-day totals, newest day first. Each day's total is [dailyTotalKcal] over its entries in the
 * given order, so passing entries in logging order gives exactly the total Today shows.
 */
fun daySummaries(entries: List<DatedKcal>): List<DaySummary> = entries
    .groupBy(DatedKcal::date)
    .map { (date, dayEntries) -> DaySummary(date, dailyTotalKcal(dayEntries.map { it.energyKcal }), dayEntries.size) }
    .sortedByDescending(DaySummary::date)

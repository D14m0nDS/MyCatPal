package com.mycatpal.app.data

import androidx.room.ColumnInfo

/** Two columns of a `meal_entry` row, read for per-day totals (not an entity, no schema change). */
data class DatedKcalRow(
    /** ISO `yyyy-MM-dd`. */
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "energy_kcal") val energyKcal: Double
)

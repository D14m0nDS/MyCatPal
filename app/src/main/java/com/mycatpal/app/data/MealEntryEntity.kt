package com.mycatpal.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A logged meal with its snapshot (SPEC §4). The entry survives deletion of its food. */
@Entity(
    tableName = "meal_entry",
    foreignKeys = [
        ForeignKey(
            entity = FoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["food_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("local_date"), Index("food_id")]
)
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Device-local calendar date, ISO `yyyy-MM-dd`. */
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "food_id") val foodId: Long?,
    @ColumnInfo(name = "food_name_snapshot") val foodNameSnapshot: String,
    @ColumnInfo(name = "energy_density_snapshot") val energyDensitySnapshot: Double,
    /** Stable storage key, see [FoodUnitColumn]. */
    @ColumnInfo(name = "unit_snapshot") val unitSnapshot: String,
    val amount: Double,
    @ColumnInfo(name = "energy_kcal") val energyKcal: Double,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

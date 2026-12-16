package com.mycatpal.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "food")
data class FoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brand: String?,
    /** Stable storage key: "G", "ML" or "PIECE" (see [FoodUnitColumn]). */
    val unit: String,
    /** Per 100 g/ml or per 1 piece; null = draft. */
    @ColumnInfo(name = "energy_kcal") val energyKcal: Double?,
    @ColumnInfo(name = "image_path") val imagePath: String?,
    val notes: String?,
    val archived: Boolean,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

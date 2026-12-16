package com.mycatpal.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** The single cat profile row (SPEC §4); [id] is always [CatProfileEntity.SINGLE_ID]. */
@Entity(tableName = "cat_profile")
data class CatProfileEntity(
    @PrimaryKey val id: Long = SINGLE_ID,
    val name: String,
    /** ISO `yyyy-MM-dd`. */
    @ColumnInfo(name = "birth_date") val birthDate: String?,
    @ColumnInfo(name = "weight_kg") val weightKg: Double?,
    /** Stable storage key, see [ProfileColumns]. */
    val neutered: String?,
    /** Stable storage key, see [ProfileColumns]. */
    @ColumnInfo(name = "activity_level") val activityLevel: String?,
    val notes: String?,
    @ColumnInfo(name = "daily_target_kcal") val dailyTargetKcal: Double?,
    /** Stable storage key, see [ProfileColumns]. */
    @ColumnInfo(name = "target_source") val targetSource: String?,
    /** Epoch milliseconds. */
    @ColumnInfo(name = "updated_at") val updatedAt: Long
) {
    companion object {
        const val SINGLE_ID = 1L
    }
}

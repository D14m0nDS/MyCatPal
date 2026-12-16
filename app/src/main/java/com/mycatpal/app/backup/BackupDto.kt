package com.mycatpal.app.backup

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Backup file contract `mycatpal.backup` v1 (see progress.md Decisions). Every key is required;
 * optional values are written as `null`. These DTOs never reach Room directly: they are validated
 * by [decodeBackup] and mapped by `BackupMapping`.
 */
@Serializable
data class BackupFileDto(
    val schema: String,
    val version: Int,
    /** Epoch milliseconds. */
    @SerialName("exported_at") val exportedAt: Long,
    val profile: BackupProfileDto?,
    val foods: List<BackupFoodDto>,
    val entries: List<BackupEntryDto>
)

@Serializable
data class BackupProfileDto(
    val name: String,
    /** ISO `yyyy-MM-dd`. */
    @SerialName("birth_date") val birthDate: String?,
    @SerialName("weight_kg") val weightKg: Double?,
    /** `yes` | `no` | `unknown`. */
    val neutered: String?,
    /** `low` | `normal` | `high`. */
    @SerialName("activity_level") val activityLevel: String?,
    val notes: String?,
    @SerialName("daily_target_kcal") val dailyTargetKcal: Double?,
    /** `manual` | `ai_estimate`; set exactly when the target is set. */
    @SerialName("target_source") val targetSource: String?,
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
data class BackupFoodDto(
    val id: Long,
    val name: String,
    val brand: String?,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    /** Per 100 g/ml or per piece; null = draft. */
    @SerialName("energy_kcal") val energyKcal: Double?,
    val notes: String?,
    val archived: Boolean,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
data class BackupEntryDto(
    val id: Long,
    /** ISO `yyyy-MM-dd`. */
    @SerialName("local_date") val localDate: String,
    /** A food in this file, or null when the food was deleted. */
    @SerialName("food_id") val foodId: Long?,
    @SerialName("food_name") val foodName: String,
    @SerialName("energy_density") val energyDensity: Double,
    /** `g` | `ml` | `piece`. */
    val unit: String,
    val amount: Double,
    @SerialName("energy_kcal") val energyKcal: Double,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long
)

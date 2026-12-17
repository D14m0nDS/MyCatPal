package com.mycatpal.app.aiimport

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `mycatpal.food` v1 as pasted from an AI answer (SPEC §7). Untrusted: never stored directly;
 * [decodeFoodImport] validates it and maps it to a [FoodImport] for review.
 * Optional keys may be missing; required keys are schema, version, name and unit.
 */
@Serializable
data class FoodImportDto(
    val schema: String,
    val version: Int,
    val name: String,
    val brand: String? = null,
    /** "g", "ml" or "piece". */
    val unit: String,
    @SerialName("kcal_per_100") val kcalPer100: Double? = null,
    @SerialName("kcal_per_piece") val kcalPerPiece: Double? = null,
    val notes: String? = null
)

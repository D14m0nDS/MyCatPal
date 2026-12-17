package com.mycatpal.app.aiimport

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * `mycatpal.target` v1 as pasted from an AI answer (SPEC §7). Untrusted: [decodeTargetImport]
 * validates it and maps it to a [TargetImport] for review. Required keys are schema, version and
 * daily_kcal_estimate; the others may be missing or null.
 */
@Serializable
data class TargetImportDto(
    val schema: String,
    val version: Int,
    @SerialName("daily_kcal_estimate") val dailyKcalEstimate: Double,
    @SerialName("range_low") val rangeLow: Double? = null,
    @SerialName("range_high") val rangeHigh: Double? = null,
    val assumptions: List<String>? = null,
    val caveats: String? = null
)

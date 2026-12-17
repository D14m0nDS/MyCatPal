package com.mycatpal.app.aiimport

import com.mycatpal.app.domain.TARGET_SCHEMA
import com.mycatpal.app.domain.TARGET_VERSION
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.validateDailyTarget
import com.mycatpal.app.json.hasInt
import com.mycatpal.app.json.hasStrictTypes
import com.mycatpal.app.json.hasString
import com.mycatpal.app.json.parseJsonObject
import com.mycatpal.app.json.strictJson
import kotlinx.serialization.SerializationException

/** A validated daily target estimate, shown for review; accepting it sets only the target. */
data class TargetImport(
    val dailyKcal: Double,
    val rangeLow: Double?,
    val rangeHigh: Double?,
    /** Trimmed, without blank lines; empty when the AI gave none. */
    val assumptions: List<String>,
    val caveats: String?
)

/** Why pasted text cannot be used as an estimate; nothing is saved. */
data class TargetImportIssue(
    val kind: Kind,
    /** For [Kind.INVALID_ESTIMATE]: the validation problem, to word the message. */
    val estimateIssue: ValidationIssue? = null
) {
    enum class Kind {
        /** Not exactly one JSON object (code fences around it are fine). */
        NOT_JSON,
        UNKNOWN_SCHEMA,
        UNSUPPORTED_VERSION,

        /** Missing required keys, unknown keys or wrongly typed values. */
        WRONG_FIELDS,
        INVALID_ESTIMATE,

        /** An end of the range is not a positive number. */
        INVALID_RANGE,

        /** The range does not contain the estimate (or its ends are swapped). */
        CONTRADICTORY_RANGE
    }
}

sealed interface TargetImportResult {
    data class Valid(val target: TargetImport) : TargetImportResult

    data class Invalid(val issue: TargetImportIssue) : TargetImportResult
}

/**
 * Parses pasted text as a `mycatpal.target` v1 object (SPEC §7); the estimate and the range ends
 * pass the same check as a manually typed target (SPEC §6).
 */
fun decodeTargetImport(text: String): TargetImportResult {
    val root = parseJsonObject(withoutCodeFence(text)) ?: return invalid(TargetImportIssue.Kind.NOT_JSON)
    if (!root.hasString("schema", TARGET_SCHEMA)) return invalid(TargetImportIssue.Kind.UNKNOWN_SCHEMA)
    if (!root.hasInt("version", TARGET_VERSION)) return invalid(TargetImportIssue.Kind.UNSUPPORTED_VERSION)
    if (!hasStrictTypes(root, TargetImportDto.serializer().descriptor)) {
        return invalid(TargetImportIssue.Kind.WRONG_FIELDS)
    }
    val dto = try {
        strictJson.decodeFromJsonElement(TargetImportDto.serializer(), root)
    } catch (e: SerializationException) {
        return invalid(TargetImportIssue.Kind.WRONG_FIELDS)
    }
    return validate(dto)
}

private fun validate(dto: TargetImportDto): TargetImportResult {
    val estimateCheck = validateDailyTarget(dto.dailyKcalEstimate)
    if (estimateCheck is ValidationResult.Error) {
        return TargetImportResult.Invalid(
            TargetImportIssue(TargetImportIssue.Kind.INVALID_ESTIMATE, estimateCheck.issue)
        )
    }
    val low = dto.rangeLow
    val high = dto.rangeHigh
    if (listOfNotNull(low, high).any { validateDailyTarget(it) is ValidationResult.Error }) {
        return invalid(TargetImportIssue.Kind.INVALID_RANGE)
    }
    if ((low != null && low > dto.dailyKcalEstimate) || (high != null && high < dto.dailyKcalEstimate)) {
        return invalid(TargetImportIssue.Kind.CONTRADICTORY_RANGE)
    }
    return TargetImportResult.Valid(
        TargetImport(
            dailyKcal = dto.dailyKcalEstimate,
            rangeLow = low,
            rangeHigh = high,
            assumptions = dto.assumptions.orEmpty().map(String::trim).filter(String::isNotEmpty),
            caveats = dto.caveats
        )
    )
}

private fun invalid(kind: TargetImportIssue.Kind) = TargetImportResult.Invalid(TargetImportIssue(kind))

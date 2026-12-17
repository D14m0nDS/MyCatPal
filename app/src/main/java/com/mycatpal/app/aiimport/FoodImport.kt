package com.mycatpal.app.aiimport

import com.mycatpal.app.domain.FOOD_SCHEMA
import com.mycatpal.app.domain.FOOD_VERSION
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.validateFoodEnergy
import com.mycatpal.app.domain.validateFoodName
import com.mycatpal.app.json.hasInt
import com.mycatpal.app.json.hasStrictTypes
import com.mycatpal.app.json.hasString
import com.mycatpal.app.json.parseJsonObject
import com.mycatpal.app.json.strictJson
import kotlinx.serialization.SerializationException

/** A validated food from an AI answer, to be reviewed and saved by the user (never saved directly). */
data class FoodImport(
    val name: String,
    val brand: String?,
    val unit: FoodUnit,
    /** Per 100 g/ml or per 1 piece; null means the food is saved as a draft. */
    val energyKcal: Double?,
    val notes: String?
)

/** Why pasted text cannot be imported; nothing is saved. */
data class FoodImportIssue(
    val kind: Kind,
    /** For [Kind.INVALID_ENERGY]: the unit and the validation problem, to word the message. */
    val unit: FoodUnit? = null,
    val energyIssue: ValidationIssue? = null
) {
    enum class Kind {
        /** Not exactly one JSON object (code fences around it are fine). */
        NOT_JSON,
        UNKNOWN_SCHEMA,
        UNSUPPORTED_VERSION,

        /** Missing required keys, unknown keys or wrongly typed values. */
        WRONG_FIELDS,

        /** The filled energy field does not belong to the unit. */
        CONTRADICTORY_ENERGY,
        UNKNOWN_UNIT,
        BLANK_NAME,
        INVALID_ENERGY
    }
}

sealed interface FoodImportResult {
    data class Valid(val food: FoodImport) : FoodImportResult

    data class Invalid(val issue: FoodImportIssue) : FoodImportResult
}

/**
 * Parses pasted text as a `mycatpal.food` v1 object (SPEC §7) and runs the same validation as
 * manual input (SPEC §6). Energy warnings pass here: the food editor asks to confirm them on save.
 */
fun decodeFoodImport(text: String): FoodImportResult {
    val root = parseJsonObject(withoutCodeFence(text)) ?: return invalid(FoodImportIssue.Kind.NOT_JSON)
    if (!root.hasString("schema", FOOD_SCHEMA)) return invalid(FoodImportIssue.Kind.UNKNOWN_SCHEMA)
    if (!root.hasInt("version", FOOD_VERSION)) return invalid(FoodImportIssue.Kind.UNSUPPORTED_VERSION)
    if (!hasStrictTypes(root, FoodImportDto.serializer().descriptor)) return invalid(FoodImportIssue.Kind.WRONG_FIELDS)
    val dto = try {
        strictJson.decodeFromJsonElement(FoodImportDto.serializer(), root)
    } catch (e: SerializationException) {
        return invalid(FoodImportIssue.Kind.WRONG_FIELDS)
    }
    return validate(dto)
}

private fun validate(dto: FoodImportDto): FoodImportResult {
    val unit = unitFromToken(dto.unit) ?: return invalid(FoodImportIssue.Kind.UNKNOWN_UNIT)
    // Only the field that matches the unit may hold a value (SPEC §7).
    val (energy, other) = if (unit ==
        FoodUnit.PIECE
    ) {
        dto.kcalPerPiece to dto.kcalPer100
    } else {
        dto.kcalPer100 to dto.kcalPerPiece
    }
    if (other != null) return invalid(FoodImportIssue.Kind.CONTRADICTORY_ENERGY)
    if (validateFoodName(dto.name) is ValidationResult.Error) return invalid(FoodImportIssue.Kind.BLANK_NAME)
    val energyCheck = validateFoodEnergy(unit, energy)
    if (energyCheck is ValidationResult.Error) {
        return FoodImportResult.Invalid(FoodImportIssue(FoodImportIssue.Kind.INVALID_ENERGY, unit, energyCheck.issue))
    }
    return FoodImportResult.Valid(FoodImport(dto.name, dto.brand, unit, energy, dto.notes))
}

/**
 * The food as `mycatpal.food` v1 JSON, to hand it to the review screen; [decodeFoodImport] reads it
 * back unchanged.
 */
fun encodeFoodImport(food: FoodImport): String = strictJson.encodeToString(
    FoodImportDto.serializer(),
    FoodImportDto(
        schema = FOOD_SCHEMA,
        version = FOOD_VERSION,
        name = food.name,
        brand = food.brand,
        unit = unitToken(food.unit),
        kcalPer100 = food.energyKcal.takeIf { food.unit != FoodUnit.PIECE },
        kcalPerPiece = food.energyKcal.takeIf { food.unit == FoodUnit.PIECE },
        notes = food.notes
    )
)

/** Chat apps often wrap JSON in a Markdown code fence; only that wrapper is removed. */
private fun withoutCodeFence(text: String): String {
    val trimmed = text.trim()
    if (!trimmed.startsWith("```") || !trimmed.endsWith("```") || trimmed.length < 6) return trimmed
    return trimmed.removeSuffix("```").substringAfter('\n', missingDelimiterValue = "").trim()
}

private fun invalid(kind: FoodImportIssue.Kind) = FoodImportResult.Invalid(FoodImportIssue(kind))

private fun unitToken(unit: FoodUnit) = when (unit) {
    FoodUnit.G -> "g"
    FoodUnit.ML -> "ml"
    FoodUnit.PIECE -> "piece"
}

private fun unitFromToken(token: String) = FoodUnit.entries.find { unitToken(it) == token }

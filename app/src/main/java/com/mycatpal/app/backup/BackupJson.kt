package com.mycatpal.app.backup

import com.mycatpal.app.data.CatProfileEntity
import com.mycatpal.app.data.DatabaseSnapshot
import com.mycatpal.app.data.FoodEntity
import com.mycatpal.app.data.FoodUnitColumn
import com.mycatpal.app.data.MealEntryEntity
import com.mycatpal.app.data.ProfileColumns
import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.kcalFor
import com.mycatpal.app.domain.validateAmount
import com.mycatpal.app.domain.validateBirthDate
import com.mycatpal.app.domain.validateCatName
import com.mycatpal.app.domain.validateDailyTarget
import com.mycatpal.app.domain.validateFoodEnergy
import com.mycatpal.app.domain.validateFoodName
import com.mycatpal.app.domain.validateLogDate
import com.mycatpal.app.domain.validateWeight
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.math.abs
import kotlin.math.max
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

const val BACKUP_SCHEMA = "mycatpal.backup"
const val BACKUP_VERSION = 1

/** Why a file cannot be imported. [position] is the 1-based food or entry in the file. */
data class BackupIssue(val kind: Kind, val position: Int? = null) {
    enum class Kind {
        /** Not JSON, wrong value types, or missing / unknown keys. */
        NOT_A_BACKUP,
        UNKNOWN_SCHEMA,
        UNSUPPORTED_VERSION,
        INVALID_PROFILE,
        INVALID_FOOD,
        INVALID_ENTRY
    }
}

sealed interface BackupDecodeResult {
    /** Fully validated: safe to map with [backupToSnapshot] and import. */
    data class Valid(val backup: BackupFileDto) : BackupDecodeResult

    data class Invalid(val issue: BackupIssue) : BackupDecodeResult
}

private val json = Json {
    ignoreUnknownKeys = false
    isLenient = false
    explicitNulls = true
    coerceInputValues = false
    allowSpecialFloatingPointValues = false
    prettyPrint = true
}

fun encodeBackup(backup: BackupFileDto): String = json.encodeToString(BackupFileDto.serializer(), backup)

/**
 * Parses and validates an untrusted backup file with the same rules as manual input (SPEC §6).
 * The schema and version are checked first, so a newer file is reported as such.
 */
fun decodeBackup(text: String, today: LocalDate): BackupDecodeResult {
    val root = try {
        json.parseToJsonElement(text)
    } catch (e: SerializationException) {
        return invalid(BackupIssue.Kind.NOT_A_BACKUP)
    } as? JsonObject ?: return invalid(BackupIssue.Kind.NOT_A_BACKUP)

    val schema = root["schema"] as? JsonPrimitive
    if (schema == null || !schema.isString || schema.content != BACKUP_SCHEMA) {
        return invalid(BackupIssue.Kind.UNKNOWN_SCHEMA)
    }
    val version = root["version"] as? JsonPrimitive
    if (version == null || version.isString || version.intOrNull != BACKUP_VERSION) {
        return invalid(BackupIssue.Kind.UNSUPPORTED_VERSION)
    }

    if (!hasStrictTypes(root, BackupFileDto.serializer().descriptor)) return invalid(BackupIssue.Kind.NOT_A_BACKUP)
    val backup = try {
        json.decodeFromJsonElement(BackupFileDto.serializer(), root)
    } catch (e: SerializationException) {
        return invalid(BackupIssue.Kind.NOT_A_BACKUP)
    }
    return validate(backup, today)?.let { BackupDecodeResult.Invalid(it) } ?: BackupDecodeResult.Valid(backup)
}

private fun invalid(kind: BackupIssue.Kind) = BackupDecodeResult.Invalid(BackupIssue(kind))

/**
 * The JSON decoder accepts numbers and booleans written as strings ("85"); a backup must not.
 * Checks every present value against the expected kind; missing keys are left to the decoder.
 */
private fun hasStrictTypes(element: JsonElement, descriptor: SerialDescriptor): Boolean {
    if (element is JsonNull) return descriptor.isNullable
    return when (descriptor.kind) {
        StructureKind.CLASS ->
            element is JsonObject &&
                (0 until descriptor.elementsCount).all { i ->
                    val value = element[descriptor.getElementName(i)]
                    value == null || hasStrictTypes(value, descriptor.getElementDescriptor(i))
                }

        StructureKind.LIST ->
            element is JsonArray &&
                element.all { hasStrictTypes(it, descriptor.getElementDescriptor(0)) }

        PrimitiveKind.STRING -> element is JsonPrimitive && element.isString

        is PrimitiveKind -> element is JsonPrimitive && !element.isString

        else -> false
    }
}

private fun validate(backup: BackupFileDto, today: LocalDate): BackupIssue? {
    backup.profile?.let { if (!isValidProfile(it, today)) return BackupIssue(BackupIssue.Kind.INVALID_PROFILE) }

    val foodIds = mutableSetOf<Long>()
    backup.foods.forEachIndexed { index, food ->
        if (!isValidFood(food) || !foodIds.add(food.id)) return BackupIssue(BackupIssue.Kind.INVALID_FOOD, index + 1)
    }

    val entryIds = mutableSetOf<Long>()
    backup.entries.forEachIndexed { index, entry ->
        val validReference = entry.foodId == null || entry.foodId in foodIds
        if (!isValidEntry(entry, today) || !validReference || !entryIds.add(entry.id)) {
            return BackupIssue(BackupIssue.Kind.INVALID_ENTRY, index + 1)
        }
    }
    return null
}

private fun isValidProfile(profile: BackupProfileDto, today: LocalDate): Boolean {
    val birthDate = profile.birthDate?.let { parseDate(it) ?: return false }
    return validateCatName(profile.name) == ValidationResult.Ok &&
        validateBirthDate(birthDate, today) == ValidationResult.Ok &&
        validateWeight(profile.weightKg) == ValidationResult.Ok &&
        (profile.neutered == null || neuteredFromToken(profile.neutered) != null) &&
        (profile.activityLevel == null || activityFromToken(profile.activityLevel) != null) &&
        validateDailyTarget(profile.dailyTargetKcal) == ValidationResult.Ok &&
        (profile.dailyTargetKcal == null) == (profile.targetSource == null) &&
        (profile.targetSource == null || targetSourceFromToken(profile.targetSource) != null)
}

private fun isValidFood(food: BackupFoodDto): Boolean {
    val unit = unitFromToken(food.unit) ?: return false
    return food.id > 0 &&
        validateFoodName(food.name) == ValidationResult.Ok &&
        validateFoodEnergy(unit, food.energyKcal) !is ValidationResult.Error
}

private fun isValidEntry(entry: BackupEntryDto, today: LocalDate): Boolean {
    val unit = unitFromToken(entry.unit) ?: return false
    val date = parseDate(entry.localDate) ?: return false
    if (entry.id <= 0 || entry.foodName.isBlank()) return false
    if (validateLogDate(date, today) != ValidationResult.Ok) return false
    if (validateFoodEnergy(unit, entry.energyDensity) is ValidationResult.Error) return false
    if (validateAmount(entry.amount) != ValidationResult.Ok) return false
    // The stored kcal is the snapshot's own result (SPEC §5); a file that contradicts it is refused.
    val expected = kcalFor(unit, entry.energyDensity, entry.amount)
    return expected.isFinite() && entry.energyKcal.isFinite() &&
        abs(entry.energyKcal - expected) <= KCAL_TOLERANCE * max(1.0, expected)
}

/** Relative tolerance for the stored kcal check; exported doubles round-trip exactly. */
private const val KCAL_TOLERANCE = 1e-9

private fun parseDate(text: String): LocalDate? = try {
    LocalDate.parse(text)
} catch (e: DateTimeParseException) {
    null
}

// Explicit tokens: renaming an enum never changes the file format.

private fun unitToken(unit: FoodUnit) = when (unit) {
    FoodUnit.G -> "g"
    FoodUnit.ML -> "ml"
    FoodUnit.PIECE -> "piece"
}

private fun unitFromToken(token: String) = FoodUnit.entries.find { unitToken(it) == token }

private fun neuteredToken(value: Neutered) = when (value) {
    Neutered.YES -> "yes"
    Neutered.NO -> "no"
    Neutered.UNKNOWN -> "unknown"
}

private fun neuteredFromToken(token: String) = Neutered.entries.find { neuteredToken(it) == token }

private fun activityToken(value: ActivityLevel) = when (value) {
    ActivityLevel.LOW -> "low"
    ActivityLevel.NORMAL -> "normal"
    ActivityLevel.HIGH -> "high"
}

private fun activityFromToken(token: String) = ActivityLevel.entries.find { activityToken(it) == token }

private fun targetSourceToken(value: TargetSource) = when (value) {
    TargetSource.MANUAL -> "manual"
    TargetSource.AI_ESTIMATE -> "ai_estimate"
}

private fun targetSourceFromToken(token: String) = TargetSource.entries.find { targetSourceToken(it) == token }

/** Every stored row as a backup file. Images are not included (SPEC §3). */
fun snapshotToBackup(snapshot: DatabaseSnapshot, exportedAt: Long) = BackupFileDto(
    schema = BACKUP_SCHEMA,
    version = BACKUP_VERSION,
    exportedAt = exportedAt,
    profile = snapshot.profile?.let { profile ->
        BackupProfileDto(
            name = profile.name,
            birthDate = profile.birthDate,
            weightKg = profile.weightKg,
            neutered = profile.neutered?.let { neuteredToken(ProfileColumns.neuteredFromColumn(it)) },
            activityLevel = profile.activityLevel?.let { activityToken(ProfileColumns.activityLevelFromColumn(it)) },
            notes = profile.notes,
            dailyTargetKcal = profile.dailyTargetKcal,
            targetSource = profile.targetSource?.let { targetSourceToken(ProfileColumns.targetSourceFromColumn(it)) },
            updatedAt = profile.updatedAt
        )
    },
    foods = snapshot.foods.map { food ->
        BackupFoodDto(
            id = food.id,
            name = food.name,
            brand = food.brand,
            unit = unitToken(FoodUnitColumn.fromColumn(food.unit)),
            energyKcal = food.energyKcal,
            notes = food.notes,
            archived = food.archived,
            createdAt = food.createdAt,
            updatedAt = food.updatedAt
        )
    },
    entries = snapshot.entries.map { entry ->
        BackupEntryDto(
            id = entry.id,
            localDate = entry.localDate,
            foodId = entry.foodId,
            foodName = entry.foodNameSnapshot,
            energyDensity = entry.energyDensitySnapshot,
            unit = unitToken(FoodUnitColumn.fromColumn(entry.unitSnapshot)),
            amount = entry.amount,
            energyKcal = entry.energyKcal,
            createdAt = entry.createdAt,
            updatedAt = entry.updatedAt
        )
    }
)

/** Rows to store for a backup that [decodeBackup] accepted. Foods get no image (not in backups). */
fun backupToSnapshot(backup: BackupFileDto) = DatabaseSnapshot(
    profile = backup.profile?.let { profile ->
        CatProfileEntity(
            name = profile.name,
            birthDate = profile.birthDate,
            weightKg = profile.weightKg,
            neutered = profile.neutered?.let { ProfileColumns.toColumn(checked(neuteredFromToken(it), it)) },
            activityLevel = profile.activityLevel?.let { ProfileColumns.toColumn(checked(activityFromToken(it), it)) },
            notes = profile.notes,
            dailyTargetKcal = profile.dailyTargetKcal,
            targetSource = profile.targetSource?.let {
                ProfileColumns.toColumn(checked(targetSourceFromToken(it), it))
            },
            updatedAt = profile.updatedAt
        )
    },
    foods = backup.foods.map { food ->
        FoodEntity(
            id = food.id,
            name = food.name,
            brand = food.brand,
            unit = FoodUnitColumn.toColumn(checked(unitFromToken(food.unit), food.unit)),
            energyKcal = food.energyKcal,
            imagePath = null,
            notes = food.notes,
            archived = food.archived,
            createdAt = food.createdAt,
            updatedAt = food.updatedAt
        )
    },
    entries = backup.entries.map { entry ->
        MealEntryEntity(
            id = entry.id,
            localDate = entry.localDate,
            foodId = entry.foodId,
            foodNameSnapshot = entry.foodName,
            energyDensitySnapshot = entry.energyDensity,
            unitSnapshot = FoodUnitColumn.toColumn(checked(unitFromToken(entry.unit), entry.unit)),
            amount = entry.amount,
            energyKcal = entry.energyKcal,
            createdAt = entry.createdAt,
            updatedAt = entry.updatedAt
        )
    }
)

private fun <T : Any> checked(value: T?, token: String): T =
    requireNotNull(value) { "Unvalidated backup value '$token'; call decodeBackup first" }

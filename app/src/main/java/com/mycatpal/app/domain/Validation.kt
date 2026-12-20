package com.mycatpal.app.domain

import java.time.LocalDate

/** Why a value is refused or needs explicit confirmation. */
enum class ValidationIssue {
    BLANK_NAME,

    /** Typed text is not a plain decimal number. */
    NOT_A_NUMBER,
    NOT_FINITE,
    NOT_POSITIVE,
    ENERGY_TOO_HIGH,
    ENERGY_UNUSUALLY_HIGH,

    /** A meal date after today. */
    FUTURE_DATE,

    /** No food picked for a meal. */
    FOOD_REQUIRED,

    /** A finite amount whose kcal overflows (e.g. hundreds of digits). */
    KCAL_TOO_LARGE
}

sealed interface ValidationResult {
    data object Ok : ValidationResult

    /** Allowed only after the user explicitly confirms. */
    data class Warning(val issue: ValidationIssue) : ValidationResult

    /** Never allowed. */
    data class Error(val issue: ValidationIssue) : ValidationResult
}

/** Energy thresholds per unit (SPEC §6). [rejectAt] null means there is no hard limit. */
data class EnergyLimits(val warnAt: Double, val rejectAt: Double?)

fun energyLimits(unit: FoodUnit): EnergyLimits = when (unit) {
    FoodUnit.G -> EnergyLimits(warnAt = 600.0, rejectAt = 1000.0)
    FoodUnit.ML -> EnergyLimits(warnAt = 1000.0, rejectAt = null)
    FoodUnit.PIECE -> EnergyLimits(warnAt = 50.0, rejectAt = 500.0)
}

/** SPEC §6: non-blank after trimming. */
fun validateFoodName(name: String): ValidationResult =
    if (name.isBlank()) ValidationResult.Error(ValidationIssue.BLANK_NAME) else ValidationResult.Ok

/** SPEC §6 energy rules; `null` energy is a valid draft. See [energyLimits] for thresholds. */
fun validateFoodEnergy(unit: FoodUnit, energyKcal: Double?): ValidationResult {
    if (energyKcal == null) return ValidationResult.Ok
    positiveFiniteIssue(energyKcal)?.let { return ValidationResult.Error(it) }
    val limits = energyLimits(unit)
    return when {
        limits.rejectAt != null && energyKcal >= limits.rejectAt ->
            ValidationResult.Error(ValidationIssue.ENERGY_TOO_HIGH)

        energyKcal >= limits.warnAt -> ValidationResult.Warning(ValidationIssue.ENERGY_UNUSUALLY_HIGH)

        else -> ValidationResult.Ok
    }
}

/** SPEC §6: amounts must be finite and > 0. */
fun validateAmount(amount: Double): ValidationResult =
    positiveFiniteIssue(amount)?.let { ValidationResult.Error(it) } ?: ValidationResult.Ok

/** SPEC §6: all numbers are finite, so the kcal a meal amount gives must be finite too. */
fun validateMealKcal(kcal: Double): ValidationResult =
    if (kcal.isFinite()) ValidationResult.Ok else ValidationResult.Error(ValidationIssue.KCAL_TOO_LARGE)

/** The cat's name is required (SPEC §4): non-blank after trimming. */
fun validateCatName(name: String): ValidationResult =
    if (name.isBlank()) ValidationResult.Error(ValidationIssue.BLANK_NAME) else ValidationResult.Ok

/** SPEC §6: a daily target, if set, is finite and > 0. */
fun validateDailyTarget(kcal: Double?): ValidationResult =
    kcal?.let(::positiveFiniteIssue)?.let { ValidationResult.Error(it) } ?: ValidationResult.Ok

/** SPEC §6: a weight, if set, is finite and > 0. */
fun validateWeight(weightKg: Double?): ValidationResult =
    weightKg?.let(::positiveFiniteIssue)?.let { ValidationResult.Error(it) } ?: ValidationResult.Ok

/** A birth date, if set, is not after today. */
fun validateBirthDate(date: LocalDate?, today: LocalDate): ValidationResult =
    if (date != null && date > today) ValidationResult.Error(ValidationIssue.FUTURE_DATE) else ValidationResult.Ok

private fun positiveFiniteIssue(value: Double): ValidationIssue? = when {
    !value.isFinite() -> ValidationIssue.NOT_FINITE
    value <= 0.0 -> ValidationIssue.NOT_POSITIVE
    else -> null
}

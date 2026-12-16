package com.mycatpal.app.domain

import java.time.LocalDate

/**
 * What a meal entry freezes at save time (SPEC §2): the food's name, energy density and unit, the
 * amount and the computed kcal. Later food edits never change it.
 */
data class MealSnapshot(
    val foodId: Long,
    val foodName: String,
    val energyDensity: Double,
    val unit: FoodUnit,
    val amount: Double,
    val energyKcal: Double
)

/** A logged meal on a device-local calendar date. [foodId] is null once the food was deleted. */
data class MealEntry(
    val id: Long,
    val date: LocalDate,
    val foodId: Long?,
    val foodName: String,
    val energyDensity: Double,
    val unit: FoodUnit,
    val amount: Double,
    val energyKcal: Double
)

/** Snapshot of [food] for [amount]. The caller must pass a completed food and a valid amount. */
fun mealSnapshot(food: Food, amount: Double): MealSnapshot {
    val density = requireNotNull(food.energyKcal) { "Draft food ${food.id} cannot be logged" }
    require(validateAmount(amount) == ValidationResult.Ok) { "Invalid amount $amount" }
    return MealSnapshot(
        foodId = food.id,
        foodName = food.name,
        energyDensity = density,
        unit = food.unit,
        amount = amount,
        energyKcal = kcalFor(food.unit, density, amount)
    )
}

/** SPEC §3: meals can be logged for today or earlier, never for a future date. */
fun validateLogDate(date: LocalDate, today: LocalDate): ValidationResult =
    if (date.isAfter(today)) ValidationResult.Error(ValidationIssue.FUTURE_DATE) else ValidationResult.Ok

/** SPEC §5: the daily total is the sum of the entries' stored kcal (no recalculation). */
fun dailyTotalKcal(entryKcal: List<Double>): Double = entryKcal.sum()

/** kcal for a changed [amount] of an existing entry, using the entry's own snapshot (SPEC §3). */
fun amountEditKcal(entry: MealEntry, amount: Double): Double {
    require(validateAmount(amount) == ValidationResult.Ok) { "Invalid amount $amount" }
    return kcalFor(entry.unit, entry.energyDensity, amount)
}

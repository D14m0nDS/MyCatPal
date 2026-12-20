package com.mycatpal.app.domain

import com.mycatpal.app.domain.ValidationIssue.BLANK_NAME
import com.mycatpal.app.domain.ValidationIssue.ENERGY_TOO_HIGH
import com.mycatpal.app.domain.ValidationIssue.ENERGY_UNUSUALLY_HIGH
import com.mycatpal.app.domain.ValidationIssue.KCAL_TOO_LARGE
import com.mycatpal.app.domain.ValidationIssue.NOT_FINITE
import com.mycatpal.app.domain.ValidationIssue.NOT_POSITIVE
import org.junit.Assert.assertEquals
import org.junit.Test

class FoodValidationTest {
    private val ok = ValidationResult.Ok

    private fun error(issue: ValidationIssue) = ValidationResult.Error(issue)

    private fun warning(issue: ValidationIssue) = ValidationResult.Warning(issue)

    // Name

    @Test
    fun `accepts a normal name`() = assertEquals(ok, validateFoodName("Wet food"))

    @Test
    fun `rejects an empty name`() = assertEquals(error(BLANK_NAME), validateFoodName(""))

    @Test
    fun `rejects a whitespace-only name`() = assertEquals(error(BLANK_NAME), validateFoodName("   \t"))

    // Energy: shared rules

    @Test
    fun `missing energy is a valid draft for every unit`() {
        FoodUnit.entries.forEach { assertEquals(ok, validateFoodEnergy(it, null)) }
    }

    @Test
    fun `rejects zero energy for every unit`() {
        FoodUnit.entries.forEach { assertEquals(error(NOT_POSITIVE), validateFoodEnergy(it, 0.0)) }
    }

    @Test
    fun `rejects negative energy for every unit`() {
        FoodUnit.entries.forEach { assertEquals(error(NOT_POSITIVE), validateFoodEnergy(it, -1.0)) }
    }

    @Test
    fun `rejects NaN and infinite energy for every unit`() {
        FoodUnit.entries.forEach { unit ->
            listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
                assertEquals(error(NOT_FINITE), validateFoodEnergy(unit, it))
            }
        }
    }

    // Energy: g

    @Test
    fun `accepts a small positive g energy`() = assertEquals(ok, validateFoodEnergy(FoodUnit.G, 0.1))

    @Test
    fun `accepts just below 600 kcal per 100 g`() = assertEquals(ok, validateFoodEnergy(FoodUnit.G, 599.9))

    @Test
    fun `warns at 600 kcal per 100 g`() =
        assertEquals(warning(ENERGY_UNUSUALLY_HIGH), validateFoodEnergy(FoodUnit.G, 600.0))

    @Test
    fun `warns just below 1000 kcal per 100 g`() =
        assertEquals(warning(ENERGY_UNUSUALLY_HIGH), validateFoodEnergy(FoodUnit.G, 999.9))

    @Test
    fun `rejects 1000 kcal per 100 g`() = assertEquals(error(ENERGY_TOO_HIGH), validateFoodEnergy(FoodUnit.G, 1000.0))

    @Test
    fun `rejects above 1000 kcal per 100 g`() =
        assertEquals(error(ENERGY_TOO_HIGH), validateFoodEnergy(FoodUnit.G, 1200.0))

    // Energy: ml

    @Test
    fun `accepts just below 1000 kcal per 100 ml`() = assertEquals(ok, validateFoodEnergy(FoodUnit.ML, 999.9))

    @Test
    fun `accepts 700 kcal per 100 ml without warning`() = assertEquals(ok, validateFoodEnergy(FoodUnit.ML, 700.0))

    @Test
    fun `warns at 1000 kcal per 100 ml`() =
        assertEquals(warning(ENERGY_UNUSUALLY_HIGH), validateFoodEnergy(FoodUnit.ML, 1000.0))

    @Test
    fun `never hard-rejects high ml energy`() =
        assertEquals(warning(ENERGY_UNUSUALLY_HIGH), validateFoodEnergy(FoodUnit.ML, 5000.0))

    // Energy: piece

    @Test
    fun `accepts just below 50 kcal per piece`() = assertEquals(ok, validateFoodEnergy(FoodUnit.PIECE, 49.9))

    @Test
    fun `warns at 50 kcal per piece`() =
        assertEquals(warning(ENERGY_UNUSUALLY_HIGH), validateFoodEnergy(FoodUnit.PIECE, 50.0))

    @Test
    fun `warns just below 500 kcal per piece`() =
        assertEquals(warning(ENERGY_UNUSUALLY_HIGH), validateFoodEnergy(FoodUnit.PIECE, 499.9))

    @Test
    fun `rejects 500 kcal per piece`() = assertEquals(error(ENERGY_TOO_HIGH), validateFoodEnergy(FoodUnit.PIECE, 500.0))

    // Amount

    @Test
    fun `accepts a positive amount`() = assertEquals(ok, validateAmount(0.5))

    @Test
    fun `rejects a zero amount`() = assertEquals(error(NOT_POSITIVE), validateAmount(0.0))

    @Test
    fun `rejects a negative amount`() = assertEquals(error(NOT_POSITIVE), validateAmount(-3.0))

    @Test
    fun `rejects NaN and infinite amounts`() {
        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach {
            assertEquals(error(NOT_FINITE), validateAmount(it))
        }
    }

    @Test
    fun `accepts the kcal of a normal meal`() = assertEquals(ok, validateMealKcal(42.5))

    @Test
    fun `rejects a meal whose kcal overflows`() {
        // 85 kcal/100 g × 1e307 g overflows to Infinity although the amount itself is finite.
        assertEquals(error(KCAL_TOO_LARGE), validateMealKcal(kcalFor(FoodUnit.G, 850.0, 1e307)))
        assertEquals(error(KCAL_TOO_LARGE), validateMealKcal(Double.NaN))
    }
}

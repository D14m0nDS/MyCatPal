package com.mycatpal.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MealSnapshotTest {
    private fun food(unit: FoodUnit, energy: Double?, archived: Boolean = false) = Food(
        id = 7,
        name = "Wet food",
        brand = "Brand",
        unit = unit,
        energyKcal = energy,
        notes = null,
        archived = archived
    )

    @Test
    fun `snapshot copies name, density and unit and computes kcal for grams`() {
        val snapshot = mealSnapshot(food(FoodUnit.G, 85.0), amount = 50.0)

        assertEquals(7L, snapshot.foodId)
        assertEquals("Wet food", snapshot.foodName)
        assertEquals(85.0, snapshot.energyDensity, 0.0)
        assertEquals(FoodUnit.G, snapshot.unit)
        assertEquals(50.0, snapshot.amount, 0.0)
        assertEquals(42.5, snapshot.energyKcal, 1e-9)
    }

    @Test
    fun `snapshot computes kcal for millilitres`() =
        assertEquals(17.5, mealSnapshot(food(FoodUnit.ML, 70.0), amount = 25.0).energyKcal, 1e-9)

    @Test
    fun `snapshot computes kcal for fractional pieces`() =
        assertEquals(1.25, mealSnapshot(food(FoodUnit.PIECE, 2.5), amount = 0.5).energyKcal, 1e-9)

    @Test
    fun `a draft cannot be snapshotted`() {
        assertThrows(IllegalArgumentException::class.java) { mealSnapshot(food(FoodUnit.G, null), 10.0) }
    }

    @Test
    fun `an invalid amount cannot be snapshotted`() {
        assertThrows(IllegalArgumentException::class.java) { mealSnapshot(food(FoodUnit.G, 85.0), 0.0) }
    }

    @Test
    fun `only completed active foods are loggable`() {
        assertEquals(true, food(FoodUnit.G, 85.0).isLoggable)
        assertEquals(false, food(FoodUnit.G, null).isLoggable)
        assertEquals(false, food(FoodUnit.G, 85.0, archived = true).isLoggable)
    }
}

class LogDateTest {
    private val today = LocalDate.of(2026, 12, 16)

    @Test
    fun `accepts today`() = assertEquals(ValidationResult.Ok, validateLogDate(today, today))

    @Test
    fun `accepts a past date`() = assertEquals(ValidationResult.Ok, validateLogDate(today.minusYears(1), today))

    @Test
    fun `rejects tomorrow`() = assertEquals(
        ValidationResult.Error(ValidationIssue.FUTURE_DATE),
        validateLogDate(today.plusDays(1), today)
    )
}

class DailyTotalTest {
    @Test
    fun `sums the stored kcal of the entries`() = assertEquals(60.25, dailyTotalKcal(listOf(42.5, 17.5, 0.25)), 1e-9)

    @Test
    fun `an empty day totals zero`() = assertEquals(0.0, dailyTotalKcal(emptyList()), 0.0)
}

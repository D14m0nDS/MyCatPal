package com.mycatpal.app.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class FoodPickerOrderTest {
    private fun food(id: Long, name: String, brand: String? = null) =
        Food(id, name, brand, FoodUnit.G, 100.0, notes = null, archived = false)

    private val alpha = food(1, "Alpha")
    private val beta = food(2, "beta")
    private val gamma = food(3, "Gamma")
    private val delta = food(4, "Delta")
    private val foods = listOf(alpha, beta, gamma, delta)

    @Test
    fun `without history foods are alphabetical ignoring case`() =
        assertEquals(listOf(alpha, beta, delta, gamma), pickerOrder(foods, recentFoodIds = emptyList()))

    @Test
    fun `recently used foods come first, most recent first, then the rest alphabetically`() =
        assertEquals(listOf(gamma, alpha, beta, delta), pickerOrder(foods, recentFoodIds = listOf(3, 1)))

    @Test
    fun `only the most recent foods up to the limit are moved to the top`() = assertEquals(
        listOf(delta, gamma, alpha, beta),
        pickerOrder(foods, recentFoodIds = listOf(4, 3, 2), recentLimit = 2)
    )

    @Test
    fun `recent ids of foods that are not offered are skipped`() =
        assertEquals(listOf(beta, alpha, delta, gamma), pickerOrder(foods, recentFoodIds = listOf(99, 2)))

    @Test
    fun `each food appears once`() = assertEquals(4, pickerOrder(foods, recentFoodIds = listOf(1, 1, 2)).size)
}

class FoodSearchTest {
    private val bg = Locale.forLanguageTag("bg")
    private val wet = Food(1, "Wet food chicken", "Purrfect", FoodUnit.G, 85.0, null, false)
    private val treats = Food(2, "Лакомства", "Котешко", FoodUnit.PIECE, 2.5, null, false)
    private val foods = listOf(wet, treats)

    @Test
    fun `blank query returns every food in the given order`() = assertEquals(foods, searchFoods(foods, "  ", bg))

    @Test
    fun `matches part of the name ignoring case`() = assertEquals(listOf(wet), searchFoods(foods, "CHICK", bg))

    @Test
    fun `matches the brand`() = assertEquals(listOf(wet), searchFoods(foods, "purr", bg))

    @Test
    fun `matches Cyrillic ignoring case`() = assertEquals(listOf(treats), searchFoods(foods, "ЛАКОМ", bg))

    @Test
    fun `no match returns an empty list`() = assertEquals(emptyList<Food>(), searchFoods(foods, "fish", bg))
}

class AmountEditTest {
    private val entry = MealEntry(
        id = 1,
        date = java.time.LocalDate.of(2026, 12, 1),
        foodId = 5,
        foodName = "Wet food",
        energyDensity = 80.0,
        unit = FoodUnit.G,
        amount = 50.0,
        energyKcal = 40.0
    )

    @Test
    fun `new amount uses the entry's own density`() = assertEquals(60.0, amountEditKcal(entry, 75.0), 1e-9)

    @Test
    fun `pieces use the entry's per-piece density`() = assertEquals(
        7.5,
        amountEditKcal(entry.copy(unit = FoodUnit.PIECE, energyDensity = 2.5), 3.0),
        1e-9
    )

    @Test(expected = IllegalArgumentException::class)
    fun `an invalid amount is refused`() {
        amountEditKcal(entry, -1.0)
    }
}

package com.mycatpal.app.logging

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeFoodDao
import com.mycatpal.app.data.FakeMealEntryDao
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodInput
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddMealViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val foodRepository = FoodRepository(FakeFoodDao(), clock = { 0L })
    private val mealDao = FakeMealEntryDao()
    private val mealRepository = MealRepository(mealDao, clock = { 0L })

    private suspend fun addFood(name: String, unit: FoodUnit, energy: Double?, archived: Boolean = false): Long {
        val id = foodRepository.addFood(FoodInput(name, null, unit, energy, null))
        if (archived) foodRepository.setArchived(id, true)
        return id
    }

    private fun viewModel(initialDate: LocalDate = today) =
        AddMealViewModel(foodRepository, mealRepository, initialDate, today = { today })

    private fun AddMealViewModel.food(name: String): Food = uiState.value.foods.single { it.name == name }

    @Test
    fun `picker offers only completed active foods, alphabetically`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        addFood("Draft", FoodUnit.G, null)
        addFood("Archived", FoodUnit.G, 90.0, archived = true)
        addFood("Milk", FoodUnit.ML, 70.0)

        val viewModel = viewModel()

        assertFalse(viewModel.uiState.value.isLoadingFoods)
        assertEquals(listOf("Milk", "Wet food"), viewModel.uiState.value.foods.map { it.name })
    }

    @Test
    fun `date defaults to the day selected on Today`() {
        val viewModel = viewModel(initialDate = today.minusDays(3))

        assertEquals(today.minusDays(3), viewModel.uiState.value.date)
        assertEquals(today, viewModel.uiState.value.maxDate)
    }

    @Test
    fun `live kcal follows food and amount for every unit`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        addFood("Milk", FoodUnit.ML, 70.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val viewModel = viewModel()

        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("50")
        assertEquals(42.5, viewModel.uiState.value.previewKcal!!, 1e-9)

        viewModel.onFoodSelect(viewModel.food("Milk"))
        assertEquals(35.0, viewModel.uiState.value.previewKcal!!, 1e-9)

        viewModel.onFoodSelect(viewModel.food("Treats"))
        viewModel.onAmountChange("1,5")
        assertEquals(3.75, viewModel.uiState.value.previewKcal!!, 1e-9)
    }

    @Test
    fun `no live kcal without a valid amount`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onFoodSelect(viewModel.food("Wet food"))

        listOf("", "abc", "0").forEach {
            viewModel.onAmountChange(it)
            assertNull(viewModel.uiState.value.previewKcal)
        }
    }

    @Test
    fun `saving stores a snapshot entry on the chosen date`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("50")
        viewModel.onDateChange(today.minusDays(1))

        viewModel.onSave()

        assertTrue(viewModel.uiState.value.isDone)
        val stored = mealDao.entries.value.single()
        assertEquals("2026-12-15", stored.localDate)
        assertEquals("Wet food", stored.foodNameSnapshot)
        assertEquals(85.0, stored.energyDensitySnapshot, 0.0)
        assertEquals("G", stored.unitSnapshot)
        assertEquals(50.0, stored.amount, 0.0)
        assertEquals(42.5, stored.energyKcal, 1e-9)
    }

    @Test
    fun `saving without a food or amount shows errors and stores nothing`() {
        val viewModel = viewModel()

        viewModel.onSave()

        assertEquals(ValidationIssue.FOOD_REQUIRED, viewModel.uiState.value.foodError)
        assertEquals(ValidationIssue.NOT_A_NUMBER, viewModel.uiState.value.amountError)
        assertFalse(viewModel.uiState.value.isDone)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `zero amount is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("0")

        viewModel.onSave()

        assertEquals(ValidationIssue.NOT_POSITIVE, viewModel.uiState.value.amountError)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `a future date is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("10")
        viewModel.onDateChange(today.plusDays(1))

        viewModel.onSave()

        assertEquals(ValidationIssue.FUTURE_DATE, viewModel.uiState.value.dateError)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `fixing a field clears its error`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onDateChange(today.plusDays(1))
        viewModel.onSave()

        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("10")
        viewModel.onDateChange(today)

        assertNull(viewModel.uiState.value.foodError)
        assertNull(viewModel.uiState.value.amountError)
        assertNull(viewModel.uiState.value.dateError)
    }

    @Test
    fun `a picked food that gets archived is dropped from the form`() = runTest {
        val id = addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onFoodSelect(viewModel.food("Wet food"))

        foodRepository.setArchived(id, true)

        assertNull(viewModel.uiState.value.selectedFood)
        assertTrue(viewModel.uiState.value.foods.isEmpty())
    }

    @Test
    fun `saving twice stores one entry`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = viewModel()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("10")

        viewModel.onSave()
        viewModel.onSave()

        assertEquals(1, mealDao.entries.value.size)
    }
}

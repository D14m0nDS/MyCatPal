package com.mycatpal.app.logging

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeFoodDao
import com.mycatpal.app.data.FakeMealEntryDao
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.data.unusedImageStore
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodInput
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MealEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private var now = 0L
    private val mealDao = FakeMealEntryDao()
    private val foodRepository =
        FoodRepository(FakeFoodDao(entryCount = mealDao::countFor), unusedImageStore(), clock = { now })
    private val mealRepository = MealRepository(mealDao, clock = { now })

    private suspend fun addFood(name: String, unit: FoodUnit, energy: Double?, archived: Boolean = false): Long {
        val id = foodRepository.addFood(FoodInput(name, null, unit, energy, null, imagePath = null))
        if (archived) foodRepository.setArchived(id, true)
        return id
    }

    private fun newMeal(initialDate: LocalDate = today) =
        MealEditorViewModel(foodRepository, mealRepository, entryId = null, initialDate, today = { today })

    private fun editMeal(entryId: Long) = MealEditorViewModel(
        foodRepository,
        mealRepository,
        entryId = entryId,
        initialDate = today,
        today = { today },
        decimalSeparator = ','
    )

    private fun MealEditorViewModel.food(name: String): Food = uiState.value.foods.single { it.name == name }

    private suspend fun logged(name: String, amount: Double, date: LocalDate = today): Long =
        mealRepository.addEntry(foodRepository.getFood(foodId(name))!!, amount, date)

    private suspend fun foodId(name: String): Long =
        foodRepository.observeFoods(includeArchived = true).first().single { it.name == name }.id

    // --- Adding -------------------------------------------------------------------------------

    @Test
    fun `picker offers only completed active foods, alphabetically without history`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        addFood("Draft", FoodUnit.G, null)
        addFood("Archived", FoodUnit.G, 90.0, archived = true)
        addFood("milk", FoodUnit.ML, 70.0)

        val viewModel = newMeal()

        assertFalse(viewModel.uiState.value.isLoadingFoods)
        assertEquals(listOf("milk", "Wet food"), viewModel.uiState.value.foods.map { it.name })
        assertEquals(viewModel.uiState.value.foods, viewModel.uiState.value.visibleFoods)
    }

    @Test
    fun `recently used foods come first in the picker`() = runTest {
        addFood("Alpha", FoodUnit.G, 85.0)
        addFood("Beta", FoodUnit.G, 85.0)
        addFood("Gamma", FoodUnit.G, 85.0)
        now = 1
        logged("Gamma", 10.0)
        now = 2
        logged("Beta", 10.0)

        val viewModel = newMeal()

        assertEquals(listOf("Beta", "Gamma", "Alpha"), viewModel.uiState.value.foods.map { it.name })
    }

    @Test
    fun `typing filters the picker by name or brand`() = runTest {
        addFood("Wet food chicken", FoodUnit.G, 85.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val viewModel = newMeal()

        viewModel.onFoodQueryChange("CHICK")

        assertEquals(listOf("Wet food chicken"), viewModel.uiState.value.visibleFoods.map { it.name })
    }

    @Test
    fun `picking a food shows its name and the full list again`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val viewModel = newMeal()
        viewModel.onFoodQueryChange("tre")

        viewModel.onFoodSelect(viewModel.food("Treats"))

        assertEquals("Treats", viewModel.uiState.value.foodQuery)
        assertEquals(2, viewModel.uiState.value.visibleFoods.size)
        assertEquals(FoodUnit.PIECE, viewModel.uiState.value.unit)
    }

    @Test
    fun `typing over a picked food clears the pick`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("50")

        viewModel.onFoodQueryChange("Wet foo")

        assertNull(viewModel.uiState.value.selectedFood)
        assertNull(viewModel.uiState.value.previewKcal)
        assertNull(viewModel.uiState.value.unit)
    }

    @Test
    fun `date defaults to the day selected on Today`() {
        val viewModel = newMeal(initialDate = today.minusDays(3))

        assertEquals(today.minusDays(3), viewModel.uiState.value.date)
        assertEquals(today, viewModel.uiState.value.maxDate)
    }

    @Test
    fun `live kcal follows food and amount for every unit`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        addFood("Milk", FoodUnit.ML, 70.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val viewModel = newMeal()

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
        val viewModel = newMeal()
        viewModel.onFoodSelect(viewModel.food("Wet food"))

        listOf("", "abc", "0").forEach {
            viewModel.onAmountChange(it)
            assertNull(viewModel.uiState.value.previewKcal)
        }
    }

    @Test
    fun `saving stores a snapshot entry on the chosen date`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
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
        val viewModel = newMeal()

        viewModel.onSave()

        assertEquals(ValidationIssue.FOOD_REQUIRED, viewModel.uiState.value.foodError)
        assertEquals(ValidationIssue.NOT_A_NUMBER, viewModel.uiState.value.amountError)
        assertFalse(viewModel.uiState.value.isDone)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `a partial search without a pick is not a food`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
        viewModel.onFoodQueryChange("Wet")
        viewModel.onAmountChange("10")

        viewModel.onSave()

        assertEquals(ValidationIssue.FOOD_REQUIRED, viewModel.uiState.value.foodError)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `zero amount is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("0")

        viewModel.onSave()

        assertEquals(ValidationIssue.NOT_POSITIVE, viewModel.uiState.value.amountError)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `an amount whose kcal overflows is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("1" + "0".repeat(308))

        viewModel.onSave()

        assertEquals(ValidationIssue.KCAL_TOO_LARGE, viewModel.uiState.value.amountError)
        assertNull(viewModel.uiState.value.previewKcal)
        assertTrue(mealDao.entries.value.isEmpty())
    }

    @Test
    fun `editing an amount so its kcal overflows is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val id = logged("Wet food", 50.0)
        val viewModel = editMeal(id)
        viewModel.onAmountChange("1" + "0".repeat(308))

        viewModel.onSave()

        assertEquals(ValidationIssue.KCAL_TOO_LARGE, viewModel.uiState.value.amountError)
        assertEquals(50.0, mealDao.entries.value.single().amount, 0.0)
    }

    @Test
    fun `a future date is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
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
        val viewModel = newMeal()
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
        val viewModel = newMeal()
        viewModel.onFoodSelect(viewModel.food("Wet food"))

        foodRepository.setArchived(id, true)

        assertNull(viewModel.uiState.value.selectedFood)
        assertEquals("", viewModel.uiState.value.foodQuery)
        assertTrue(viewModel.uiState.value.foods.isEmpty())
    }

    @Test
    fun `saving twice stores one entry`() = runTest {
        addFood("Wet food", FoodUnit.G, 85.0)
        val viewModel = newMeal()
        viewModel.onFoodSelect(viewModel.food("Wet food"))
        viewModel.onAmountChange("10")

        viewModel.onSave()
        viewModel.onSave()

        assertEquals(1, mealDao.entries.value.size)
    }

    @Test
    fun `adding offers no delete`() {
        val viewModel = newMeal()

        viewModel.onDeleteRequest()

        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
    }

    // --- Editing ------------------------------------------------------------------------------

    @Test
    fun `editing loads the entry with its own snapshot, amount and date`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 12.5, date = today.minusDays(4))

        val state = editMeal(id).uiState.value

        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertFalse(state.showsPicker)
        assertEquals("Wet food", state.entry?.foodName)
        assertEquals("12,5", state.amount)
        assertEquals(today.minusDays(4), state.date)
        assertEquals(FoodUnit.G, state.unit)
        assertEquals(10.0, state.previewKcal!!, 1e-9)
    }

    @Test
    fun `editing an old entry after the food's kcal changed keeps the old density`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 50.0)
        foodRepository.updateFood(
            foodId("Wet food"),
            FoodInput("Wet food", null, FoodUnit.G, 120.0, null, imagePath = null)
        )
        val viewModel = editMeal(id)

        viewModel.onAmountChange("75")
        assertEquals(60.0, viewModel.uiState.value.previewKcal!!, 1e-9)
        viewModel.onSave()

        assertTrue(viewModel.uiState.value.isDone)
        val stored = mealDao.entries.value.single()
        assertEquals(80.0, stored.energyDensitySnapshot, 0.0)
        assertEquals(75.0, stored.amount, 0.0)
        assertEquals(60.0, stored.energyKcal, 1e-9)
    }

    @Test
    fun `editing works after the food was archived`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 50.0)
        foodRepository.setArchived(foodId("Wet food"), true)
        val viewModel = editMeal(id)

        viewModel.onAmountChange("25")
        viewModel.onSave()

        assertEquals(20.0, mealDao.entries.value.single().energyKcal, 1e-9)
    }

    @Test
    fun `editing can move the entry to another past date`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 50.0)
        val viewModel = editMeal(id)

        viewModel.onDateChange(today.minusDays(2))
        viewModel.onSave()

        assertEquals("2026-12-14", mealDao.entries.value.single().localDate)
    }

    @Test
    fun `switching food replaces the snapshot with the new food's current values`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val id = logged("Wet food", 50.0)
        val viewModel = editMeal(id)

        viewModel.onChangeFood()
        assertTrue(viewModel.uiState.value.showsPicker)
        assertNull(viewModel.uiState.value.unit)
        viewModel.onFoodSelect(viewModel.food("Treats"))
        viewModel.onAmountChange("3")
        assertEquals(7.5, viewModel.uiState.value.previewKcal!!, 1e-9)
        viewModel.onSave()

        val stored = mealDao.entries.value.single()
        assertEquals(foodId("Treats"), stored.foodId)
        assertEquals("Treats", stored.foodNameSnapshot)
        assertEquals("PIECE", stored.unitSnapshot)
        assertEquals(2.5, stored.energyDensitySnapshot, 0.0)
        assertEquals(7.5, stored.energyKcal, 1e-9)
    }

    @Test
    fun `starting a switch without picking a food is refused`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 50.0)
        val viewModel = editMeal(id)

        viewModel.onChangeFood()
        viewModel.onSave()

        assertEquals(ValidationIssue.FOOD_REQUIRED, viewModel.uiState.value.foodError)
        assertEquals("Wet food", mealDao.entries.value.single().foodNameSnapshot)
    }

    @Test
    fun `keeping the original food after starting a switch keeps the snapshot`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val id = logged("Wet food", 50.0)
        foodRepository.updateFood(
            foodId("Wet food"),
            FoodInput("Wet food", null, FoodUnit.G, 120.0, null, imagePath = null)
        )
        val viewModel = editMeal(id)
        viewModel.onChangeFood()
        viewModel.onFoodSelect(viewModel.food("Treats"))

        viewModel.onKeepFood()
        viewModel.onSave()

        val stored = mealDao.entries.value.single()
        assertEquals("Wet food", stored.foodNameSnapshot)
        assertEquals(80.0, stored.energyDensitySnapshot, 0.0)
        assertEquals(40.0, stored.energyKcal, 1e-9)
    }

    @Test
    fun `delete asks for confirmation, then removes the entry and closes`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 50.0)
        val viewModel = editMeal(id)

        viewModel.onDeleteRequest()
        assertTrue(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(1, mealDao.entries.value.size)

        viewModel.onDeleteConfirm()

        assertTrue(mealDao.entries.value.isEmpty())
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `cancelling delete keeps the entry`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        val id = logged("Wet food", 50.0)
        val viewModel = editMeal(id)

        viewModel.onDeleteRequest()
        viewModel.onDeleteDismiss()

        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(1, mealDao.entries.value.size)
        assertFalse(viewModel.uiState.value.isDone)
    }

    @Test
    fun `an entry that no longer exists closes the editor`() {
        val viewModel = editMeal(entryId = 42)

        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `typing a food's full name picks it`() = runTest {
        addFood("Treats", FoodUnit.PIECE, 2.5)
        addFood("Treats deluxe", FoodUnit.PIECE, 3.0)
        val viewModel = newMeal()
        viewModel.onSave()

        viewModel.onFoodQueryChange("treats ")
        viewModel.onAmountChange("2")

        assertEquals("Treats", viewModel.uiState.value.selectedFood?.name)
        assertNull(viewModel.uiState.value.foodError)
        assertEquals(5.0, viewModel.uiState.value.previewKcal!!, 1e-9)
    }

    @Test
    fun `a name shared by two foods is not picked by typing`() = runTest {
        addFood("Treats", FoodUnit.PIECE, 2.5)
        addFood("Treats", FoodUnit.G, 350.0)
        val viewModel = newMeal()

        viewModel.onFoodQueryChange("Treats")

        assertNull(viewModel.uiState.value.selectedFood)
    }

    @Test
    fun `switching to a food with another unit empties the amount`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        addFood("Treats", FoodUnit.PIECE, 2.5)
        val viewModel = editMeal(logged("Wet food", 50.0))

        viewModel.onChangeFood()
        viewModel.onFoodSelect(viewModel.food("Treats"))

        assertEquals("", viewModel.uiState.value.amount)
        assertNull(viewModel.uiState.value.previewKcal)
    }

    @Test
    fun `switching to a food with the same unit keeps the amount`() = runTest {
        addFood("Wet food", FoodUnit.G, 80.0)
        addFood("Dry food", FoodUnit.G, 350.0)
        val viewModel = editMeal(logged("Wet food", 50.0))

        viewModel.onChangeFood()
        viewModel.onFoodSelect(viewModel.food("Dry food"))

        assertEquals("50", viewModel.uiState.value.amount)
        assertEquals(175.0, viewModel.uiState.value.previewKcal!!, 1e-9)
    }
}

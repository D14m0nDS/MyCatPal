package com.mycatpal.app.foods

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeFoodDao
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AddFoodViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dao = FakeFoodDao()
    private val viewModel = AddFoodViewModel(FoodRepository(dao, clock = { 0L }))
    private val state get() = viewModel.uiState.value

    private fun fill(name: String = "Wet food", unit: FoodUnit = FoodUnit.G, energy: String = "85") {
        viewModel.onNameChange(name)
        viewModel.onUnitChange(unit)
        viewModel.onEnergyChange(energy)
    }

    @Test
    fun `saves a valid food`() {
        fill(energy = "85,5")
        viewModel.onBrandChange("Brand")

        viewModel.onSave()

        assertTrue(state.isSaved)
        val stored = dao.foods.value.single()
        assertEquals("Wet food", stored.name)
        assertEquals("Brand", stored.brand)
        assertEquals("G", stored.unit)
        assertEquals(85.5, stored.energyKcal!!, 0.0)
    }

    @Test
    fun `empty energy saves a draft`() {
        fill(unit = FoodUnit.PIECE, energy = "  ")

        viewModel.onSave()

        assertTrue(state.isSaved)
        assertNull(dao.foods.value.single().energyKcal)
    }

    @Test
    fun `blank name shows an inline error and saves nothing`() {
        fill(name = " ")

        viewModel.onSave()

        assertEquals(ValidationIssue.BLANK_NAME, state.nameError)
        assertFalse(state.isSaved)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `text that is not a number shows an inline error`() {
        fill(energy = "abc")

        viewModel.onSave()

        assertEquals(ValidationIssue.NOT_A_NUMBER, state.energyError)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `zero energy shows an inline error`() {
        fill(energy = "0")

        viewModel.onSave()

        assertEquals(ValidationIssue.NOT_POSITIVE, state.energyError)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `1200 kcal per 100 g is refused`() {
        fill(energy = "1200")

        viewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_TOO_HIGH, state.energyError)
        assertNull(state.pendingWarning)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `700 kcal per 100 g asks for confirmation before saving`() {
        fill(energy = "700")

        viewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_UNUSUALLY_HIGH, state.pendingWarning)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `confirming the warning saves the food`() {
        fill(energy = "700")
        viewModel.onSave()

        viewModel.onConfirmWarning()

        assertNull(state.pendingWarning)
        assertTrue(state.isSaved)
        assertEquals(700.0, dao.foods.value.single().energyKcal!!, 0.0)
    }

    @Test
    fun `dismissing the warning keeps the form and saves nothing`() {
        fill(energy = "700")
        viewModel.onSave()

        viewModel.onDismissWarning()

        assertNull(state.pendingWarning)
        assertFalse(state.isSaved)
        assertEquals("700", state.energy)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `name and energy errors are shown together`() {
        fill(name = "", energy = "-1")

        viewModel.onSave()

        assertEquals(ValidationIssue.BLANK_NAME, state.nameError)
        assertEquals(ValidationIssue.NOT_A_NUMBER, state.energyError)
    }

    @Test
    fun `editing a field clears its error`() {
        fill(name = "", energy = "abc")
        viewModel.onSave()

        viewModel.onNameChange("Food")
        viewModel.onEnergyChange("80")

        assertNull(state.nameError)
        assertNull(state.energyError)
    }

    @Test
    fun `changing the unit clears the energy error and revalidates on save`() {
        fill(energy = "1200")
        viewModel.onSave()

        viewModel.onUnitChange(FoodUnit.ML)
        assertNull(state.energyError)
        viewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_UNUSUALLY_HIGH, state.pendingWarning)
    }

    @Test
    fun `saving twice stores the food once`() {
        fill()

        viewModel.onSave()
        viewModel.onSave()

        assertEquals(1, dao.foods.value.size)
    }
}

package com.mycatpal.app.foods

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeFoodDao
import com.mycatpal.app.data.FoodEntity
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FoodEditorViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val loggedEntries = mutableMapOf<Long, Int>()
    private val dao = FakeFoodDao(entryCount = { loggedEntries[it] ?: 0 })
    private val repository = FoodRepository(dao, clock = { 0L })

    // Add mode

    private val addViewModel by lazy { FoodEditorViewModel(repository, foodId = null) }

    private fun fill(
        viewModel: FoodEditorViewModel = addViewModel,
        name: String = "Wet food",
        unit: FoodUnit = FoodUnit.G,
        energy: String = "85"
    ) {
        viewModel.onNameChange(name)
        viewModel.onUnitChange(unit)
        viewModel.onEnergyChange(energy)
    }

    @Test
    fun `saves a valid new food`() {
        fill(energy = "85,5")
        addViewModel.onBrandChange("Brand")

        addViewModel.onSave()

        assertTrue(addViewModel.uiState.value.isDone)
        val stored = dao.foods.value.single()
        assertEquals("Wet food", stored.name)
        assertEquals("Brand", stored.brand)
        assertEquals("G", stored.unit)
        assertEquals(85.5, stored.energyKcal!!, 0.0)
    }

    @Test
    fun `empty energy saves a draft`() {
        fill(unit = FoodUnit.PIECE, energy = "  ")

        addViewModel.onSave()

        assertTrue(addViewModel.uiState.value.isDone)
        assertNull(dao.foods.value.single().energyKcal)
    }

    @Test
    fun `blank name shows an inline error and saves nothing`() {
        fill(name = " ")

        addViewModel.onSave()

        assertEquals(ValidationIssue.BLANK_NAME, addViewModel.uiState.value.nameError)
        assertFalse(addViewModel.uiState.value.isDone)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `text that is not a number shows an inline error`() {
        fill(energy = "abc")

        addViewModel.onSave()

        assertEquals(ValidationIssue.NOT_A_NUMBER, addViewModel.uiState.value.energyError)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `zero energy shows an inline error`() {
        fill(energy = "0")

        addViewModel.onSave()

        assertEquals(ValidationIssue.NOT_POSITIVE, addViewModel.uiState.value.energyError)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `1200 kcal per 100 g is refused`() {
        fill(energy = "1200")

        addViewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_TOO_HIGH, addViewModel.uiState.value.energyError)
        assertNull(addViewModel.uiState.value.pendingWarning)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `700 kcal per 100 g asks for confirmation before saving`() {
        fill(energy = "700")

        addViewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_UNUSUALLY_HIGH, addViewModel.uiState.value.pendingWarning)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `confirming the warning saves the food`() {
        fill(energy = "700")
        addViewModel.onSave()

        addViewModel.onConfirmWarning()

        assertNull(addViewModel.uiState.value.pendingWarning)
        assertTrue(addViewModel.uiState.value.isDone)
        assertEquals(700.0, dao.foods.value.single().energyKcal!!, 0.0)
    }

    @Test
    fun `dismissing the warning keeps the form and saves nothing`() {
        fill(energy = "700")
        addViewModel.onSave()

        addViewModel.onDismissWarning()

        assertNull(addViewModel.uiState.value.pendingWarning)
        assertFalse(addViewModel.uiState.value.isDone)
        assertEquals("700", addViewModel.uiState.value.energy)
        assertTrue(dao.foods.value.isEmpty())
    }

    @Test
    fun `name and energy errors are shown together`() {
        fill(name = "", energy = "-1")

        addViewModel.onSave()

        assertEquals(ValidationIssue.BLANK_NAME, addViewModel.uiState.value.nameError)
        assertEquals(ValidationIssue.NOT_A_NUMBER, addViewModel.uiState.value.energyError)
    }

    @Test
    fun `editing a field clears its error`() {
        fill(name = "", energy = "abc")
        addViewModel.onSave()

        addViewModel.onNameChange("Food")
        addViewModel.onEnergyChange("80")

        assertNull(addViewModel.uiState.value.nameError)
        assertNull(addViewModel.uiState.value.energyError)
    }

    @Test
    fun `changing the unit clears the energy error and revalidates on save`() {
        fill(energy = "1200")
        addViewModel.onSave()

        addViewModel.onUnitChange(FoodUnit.ML)
        assertNull(addViewModel.uiState.value.energyError)
        addViewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_UNUSUALLY_HIGH, addViewModel.uiState.value.pendingWarning)
    }

    @Test
    fun `saving twice stores the food once`() {
        fill()

        addViewModel.onSave()
        addViewModel.onSave()

        assertEquals(1, dao.foods.value.size)
    }

    @Test
    fun `add mode offers no archive or delete`() {
        addViewModel.onToggleArchived()
        addViewModel.onDeleteRequest()

        assertFalse(addViewModel.uiState.value.isEditing)
        assertFalse(addViewModel.uiState.value.showDeleteConfirmation)
        assertFalse(addViewModel.uiState.value.isDone)
    }

    // Edit mode

    private fun storeFood(
        name: String = "Treats",
        unit: String = "G",
        energy: Double? = 350.5,
        archived: Boolean = false
    ): Long {
        val entity = FoodEntity(
            name = name,
            brand = "Brand",
            unit = unit,
            energyKcal = energy,
            imagePath = null,
            notes = "Note",
            archived = archived,
            createdAt = 0L,
            updatedAt = 0L
        )
        dao.foods.value += entity.copy(id = 42)
        return 42
    }

    private fun editViewModel(id: Long, separator: Char = '.') =
        FoodEditorViewModel(repository, foodId = id, decimalSeparator = separator)

    @Test
    fun `edit mode loads the stored food into the form`() {
        val viewModel = editViewModel(storeFood(), separator = ',')

        val state = viewModel.uiState.value
        assertTrue(state.isEditing)
        assertFalse(state.isLoading)
        assertEquals("Treats", state.name)
        assertEquals("Brand", state.brand)
        assertEquals(FoodUnit.G, state.unit)
        assertEquals("350,5", state.energy)
        assertEquals("Note", state.notes)
        assertFalse(state.archived)
    }

    @Test
    fun `a draft loads with empty energy`() {
        val viewModel = editViewModel(storeFood(energy = null))

        assertEquals("", viewModel.uiState.value.energy)
    }

    @Test
    fun `completing a draft stores its energy`() {
        val id = storeFood(energy = null)
        val viewModel = editViewModel(id)

        viewModel.onEnergyChange("320")
        viewModel.onSave()

        assertTrue(viewModel.uiState.value.isDone)
        assertEquals(320.0, dao.foods.value.single { it.id == id }.energyKcal!!, 0.0)
        assertEquals(1, dao.foods.value.size)
    }

    @Test
    fun `correcting the unit keeps the energy number unconverted`() {
        val id = storeFood(unit = "G", energy = 3.5)
        val viewModel = editViewModel(id)

        viewModel.onUnitChange(FoodUnit.PIECE)
        assertEquals("3.5", viewModel.uiState.value.energy)
        viewModel.onSave()

        val stored = dao.foods.value.single()
        assertEquals("PIECE", stored.unit)
        assertEquals(3.5, stored.energyKcal!!, 0.0)
    }

    @Test
    fun `correcting the unit revalidates against the new unit's limits`() {
        val viewModel = editViewModel(storeFood(unit = "G", energy = 350.0))

        viewModel.onUnitChange(FoodUnit.PIECE)
        viewModel.onSave()

        assertEquals(ValidationIssue.ENERGY_UNUSUALLY_HIGH, viewModel.uiState.value.pendingWarning)
        assertEquals("G", dao.foods.value.single().unit)
    }

    @Test
    fun `edit validation errors save nothing`() {
        val viewModel = editViewModel(storeFood())

        viewModel.onNameChange("")
        viewModel.onSave()

        assertEquals(ValidationIssue.BLANK_NAME, viewModel.uiState.value.nameError)
        assertEquals("Treats", dao.foods.value.single().name)
    }

    @Test
    fun `archive marks the food archived and closes`() {
        val viewModel = editViewModel(storeFood())

        viewModel.onToggleArchived()

        assertTrue(dao.foods.value.single().archived)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `restore unarchives an archived food`() {
        val viewModel = editViewModel(storeFood(archived = true))
        assertTrue(viewModel.uiState.value.archived)

        viewModel.onToggleArchived()

        assertFalse(dao.foods.value.single().archived)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `archive does not save unsaved edits`() {
        val viewModel = editViewModel(storeFood())

        viewModel.onNameChange("Changed")
        viewModel.onToggleArchived()

        assertEquals("Treats", dao.foods.value.single().name)
    }

    @Test
    fun `delete asks for confirmation first`() {
        val viewModel = editViewModel(storeFood())

        viewModel.onDeleteRequest()

        assertTrue(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(1, dao.foods.value.size)
    }

    @Test
    fun `confirming delete removes the food and closes`() {
        val viewModel = editViewModel(storeFood())
        viewModel.onDeleteRequest()

        viewModel.onDeleteConfirm()

        assertTrue(dao.foods.value.isEmpty())
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `cancelling delete keeps the food`() {
        val viewModel = editViewModel(storeFood())
        viewModel.onDeleteRequest()

        viewModel.onDeleteDismiss()

        assertEquals(1, dao.foods.value.size)
        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertFalse(viewModel.uiState.value.isDone)
    }

    @Test
    fun `a missing food closes the editor`() {
        val viewModel = editViewModel(id = 999)

        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `deleting a logged food offers archiving instead of a delete confirmation`() {
        val id = storeFood()
        loggedEntries[id] = 3
        val viewModel = editViewModel(id)

        viewModel.onDeleteRequest()

        assertFalse(viewModel.uiState.value.showDeleteConfirmation)
        assertEquals(3, viewModel.uiState.value.loggedEntryCount)
        assertEquals(1, dao.foods.value.size)
    }

    @Test
    fun `archiving from the logged food dialog archives and closes`() {
        val id = storeFood()
        loggedEntries[id] = 1
        val viewModel = editViewModel(id)
        viewModel.onDeleteRequest()

        viewModel.onLoggedArchive()

        assertNull(viewModel.uiState.value.loggedEntryCount)
        assertTrue(dao.foods.value.single().archived)
        assertTrue(viewModel.uiState.value.isDone)
    }

    @Test
    fun `dismissing the logged food dialog changes nothing`() {
        val id = storeFood()
        loggedEntries[id] = 1
        val viewModel = editViewModel(id)
        viewModel.onDeleteRequest()

        viewModel.onLoggedDismiss()

        assertNull(viewModel.uiState.value.loggedEntryCount)
        assertFalse(dao.foods.value.single().archived)
        assertFalse(viewModel.uiState.value.isDone)
    }

    @Test
    fun `an already archived logged food is only explained, not archived again`() {
        val id = storeFood(archived = true)
        loggedEntries[id] = 2
        val viewModel = editViewModel(id)
        viewModel.onDeleteRequest()

        viewModel.onLoggedArchive()

        assertTrue(dao.foods.value.single().archived)
        assertFalse(viewModel.uiState.value.isDone)
    }

    @Test
    fun `a food logged after the confirmation opened is kept and archiving is offered`() {
        val id = storeFood()
        val viewModel = editViewModel(id)
        viewModel.onDeleteRequest()
        loggedEntries[id] = 1

        viewModel.onDeleteConfirm()

        assertEquals(1, dao.foods.value.size)
        assertEquals(1, viewModel.uiState.value.loggedEntryCount)
        assertFalse(viewModel.uiState.value.isDone)
    }
}

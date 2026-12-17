package com.mycatpal.app.foods

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.aiimport.FoodImport
import com.mycatpal.app.aiimport.FoodImportResult
import com.mycatpal.app.aiimport.decodeFoodImport
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.ImageImporter
import com.mycatpal.app.domain.FoodInput
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.decimalInputText
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.validateFoodEnergy
import com.mycatpal.app.domain.validateFoodName
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FoodEditorUiState(
    /** True when editing an existing food, false when adding a new one. */
    val isEditing: Boolean = false,
    /** A new food filled in from an AI answer: the user reviews every field before saving. */
    val isAiReview: Boolean = false,
    val isLoading: Boolean = false,
    val name: String = "",
    val brand: String = "",
    val unit: FoodUnit = FoodUnit.G,
    val energy: String = "",
    val notes: String = "",
    val archived: Boolean = false,
    /** Packaging image shown in the editor: the stored one, a new pick, or none. */
    val imagePath: String? = null,
    val isImageLoading: Boolean = false,
    /** The picked image could not be read or stored. */
    val imageFailed: Boolean = false,
    val nameError: ValidationIssue? = null,
    val energyError: ValidationIssue? = null,
    /** Non-null while the "unusually high" confirmation is shown. */
    val pendingWarning: ValidationIssue? = null,
    val showDeleteConfirmation: Boolean = false,
    /** Non-null while explaining that a logged food cannot be deleted: its number of entries. */
    val loggedEntryCount: Int? = null,
    val isWorking: Boolean = false,
    /** Saved, archived/restored or deleted: the screen should close. */
    val isDone: Boolean = false
)

/**
 * Adds a food ([foodId] null) or edits an existing one. Editing can complete a draft or correct
 * the unit; the energy number is kept as typed, never converted (SPEC §3).
 */
class FoodEditorViewModel(
    private val repository: FoodRepository,
    private val foodId: Long?,
    private val imageImporter: ImageImporter,
    /** Decimal separator used when showing a stored energy value for editing. */
    private val decimalSeparator: Char = '.',
    /** Add mode only: values from a validated AI answer (SPEC §3.6) to review; nothing is saved yet. */
    aiFood: FoodImport? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(FoodEditorUiState(isEditing = foodId != null, isLoading = foodId != null))
    val uiState: StateFlow<FoodEditorUiState> = _uiState.asStateFlow()

    /** The image the stored food points to; any other image shown is an unsaved pick. */
    private var storedImagePath: String? = null
    private var saved = false

    init {
        if (foodId != null) {
            load(foodId)
        } else if (aiFood != null) {
            _uiState.update {
                it.copy(
                    isAiReview = true,
                    name = aiFood.name,
                    brand = aiFood.brand.orEmpty(),
                    unit = aiFood.unit,
                    energy = aiFood.energyKcal?.let { energy -> decimalInputText(energy, decimalSeparator) }.orEmpty(),
                    notes = aiFood.notes.orEmpty()
                )
            }
        }
    }

    private fun load(id: Long) = viewModelScope.launch {
        val food = repository.getFood(id)
        if (food == null) {
            // Deleted elsewhere (e.g. back stack restored after deletion): nothing to edit.
            _uiState.update { it.copy(isLoading = false, isDone = true) }
            return@launch
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                name = food.name,
                brand = food.brand.orEmpty(),
                unit = food.unit,
                energy = food.energyKcal?.let { energy -> decimalInputText(energy, decimalSeparator) }.orEmpty(),
                notes = food.notes.orEmpty(),
                archived = food.archived,
                imagePath = food.imagePath
            )
        }
        storedImagePath = food.imagePath
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, nameError = null) }

    fun onBrandChange(value: String) = _uiState.update { it.copy(brand = value) }

    fun onUnitChange(value: FoodUnit) = _uiState.update { it.copy(unit = value, energyError = null) }

    fun onEnergyChange(value: String) = _uiState.update { it.copy(energy = value, energyError = null) }

    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }

    /** [uri] comes from the Photo Picker; the image is stored now and used when the food is saved. */
    fun onImagePicked(uri: String) {
        if (!_uiState.value.canAct()) return
        _uiState.update { it.copy(isWorking = true, isImageLoading = true, imageFailed = false) }
        viewModelScope.launch {
            val path = try {
                imageImporter.import(uri)
            } catch (e: IOException) {
                null
            } catch (e: SecurityException) {
                null
            }
            if (path != null) discardUnsaved(_uiState.value.imagePath)
            _uiState.update {
                it.copy(
                    isWorking = false,
                    isImageLoading = false,
                    imagePath = path ?: it.imagePath,
                    imageFailed = path == null
                )
            }
        }
    }

    /** Removes the image from the food; the stored file goes only when the food is saved. */
    fun onRemoveImage() {
        val state = _uiState.value
        if (!state.canAct()) return
        discardUnsaved(state.imagePath)
        _uiState.update { it.copy(imagePath = null, imageFailed = false) }
    }

    /** An unsaved pick is deleted when the editor closes without saving it. */
    override fun onCleared() {
        if (!saved) discardUnsaved(_uiState.value.imagePath)
    }

    private fun discardUnsaved(path: String?) {
        if (path != null && path != storedImagePath) repository.discardImage(path)
    }

    /** Validates; saves directly, or asks for confirmation when the energy is unusually high. */
    fun onSave() {
        val state = _uiState.value
        if (!state.canAct()) return
        val check = check(state)
        when {
            check.nameError != null || check.energyError != null ->
                _uiState.update { it.copy(nameError = check.nameError, energyError = check.energyError) }

            check.warning != null -> _uiState.update { it.copy(pendingWarning = check.warning) }

            else -> save(state, check.energy)
        }
    }

    fun onConfirmWarning() {
        val state = _uiState.value
        _uiState.update { it.copy(pendingWarning = null) }
        val check = check(state)
        if (!state.canAct() || check.nameError != null || check.energyError != null) return
        save(state, check.energy)
    }

    fun onDismissWarning() = _uiState.update { it.copy(pendingWarning = null) }

    /** Archives or restores the food immediately (reversible, so no confirmation). */
    fun onToggleArchived() {
        val state = _uiState.value
        val id = foodId ?: return
        if (!state.canAct()) return
        runAndFinish { repository.setArchived(id, !state.archived) }
    }

    /** Asks to confirm deletion of a never-logged food; a logged food gets the archive offer instead. */
    fun onDeleteRequest() {
        val id = foodId ?: return
        if (!_uiState.value.canAct()) return
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val entries = repository.countEntries(id)
            _uiState.update {
                if (entries == 0) {
                    it.copy(isWorking = false, showDeleteConfirmation = true)
                } else {
                    it.copy(isWorking = false, loggedEntryCount = entries)
                }
            }
        }
    }

    fun onDeleteDismiss() = _uiState.update { it.copy(showDeleteConfirmation = false) }

    fun onDeleteConfirm() {
        val id = foodId ?: return
        val state = _uiState.value
        _uiState.update { it.copy(showDeleteConfirmation = false) }
        if (!state.canAct()) return
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            if (repository.deleteFood(id)) {
                _uiState.update { it.copy(isWorking = false, isDone = true) }
            } else {
                // Logged after the dialog opened: the guard refused, so offer archiving.
                val entries = repository.countEntries(id)
                _uiState.update { it.copy(isWorking = false, loggedEntryCount = entries) }
            }
        }
    }

    /** From the "logged food" dialog: archive instead of deleting. */
    fun onLoggedArchive() {
        val state = _uiState.value
        _uiState.update { it.copy(loggedEntryCount = null) }
        if (!state.archived) onToggleArchived()
    }

    fun onLoggedDismiss() = _uiState.update { it.copy(loggedEntryCount = null) }

    private fun save(state: FoodEditorUiState, energy: Double?) {
        val input = FoodInput(state.name, state.brand, state.unit, energy, state.notes, state.imagePath)
        runAndFinish {
            if (foodId == null) repository.addFood(input) else repository.updateFood(foodId, input)
            saved = true
        }
    }

    private fun runAndFinish(action: suspend () -> Unit) {
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            action()
            _uiState.update { it.copy(isWorking = false, isDone = true) }
        }
    }

    private fun FoodEditorUiState.canAct() = !isLoading && !isWorking && !isDone

    private data class Check(
        val energy: Double?,
        val nameError: ValidationIssue?,
        val energyError: ValidationIssue?,
        val warning: ValidationIssue?
    )

    private fun check(state: FoodEditorUiState): Check {
        val nameError = (validateFoodName(state.name) as? ValidationResult.Error)?.issue
        if (state.energy.isBlank()) return Check(energy = null, nameError, energyError = null, warning = null)
        val energy = parseDecimalInput(state.energy)
            ?: return Check(energy = null, nameError, ValidationIssue.NOT_A_NUMBER, warning = null)
        return when (val result = validateFoodEnergy(state.unit, energy)) {
            ValidationResult.Ok -> Check(energy, nameError, energyError = null, warning = null)
            is ValidationResult.Warning -> Check(energy, nameError, energyError = null, warning = result.issue)
            is ValidationResult.Error -> Check(energy, nameError, energyError = result.issue, warning = null)
        }
    }

    companion object {
        /** Navigation argument holding the id of the food to edit; absent when adding. */
        const val FOOD_ID_ARG = "foodId"

        /** Navigation argument holding a validated AI food as `mycatpal.food` JSON; add mode only. */
        const val AI_FOOD_ARG = "aiFood"

        fun factory(decimalSeparator: Char) = viewModelFactory {
            initializer {
                val handle: SavedStateHandle = createSavedStateHandle()
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                FoodEditorViewModel(
                    repository = container.foodRepository,
                    foodId = handle.get<Long>(FOOD_ID_ARG),
                    imageImporter = container.imageImporter,
                    decimalSeparator = decimalSeparator,
                    aiFood = handle.get<String>(AI_FOOD_ARG)?.let {
                        (decodeFoodImport(it) as? FoodImportResult.Valid)?.food
                    }
                )
            }
        }
    }
}

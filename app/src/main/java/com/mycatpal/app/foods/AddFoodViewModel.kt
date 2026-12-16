package com.mycatpal.app.foods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.NewFood
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.validateFoodEnergy
import com.mycatpal.app.domain.validateFoodName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddFoodUiState(
    val name: String = "",
    val brand: String = "",
    val unit: FoodUnit = FoodUnit.G,
    val energy: String = "",
    val notes: String = "",
    val nameError: ValidationIssue? = null,
    val energyError: ValidationIssue? = null,
    /** Non-null while the "unusually high" confirmation is shown. */
    val pendingWarning: ValidationIssue? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false
)

class AddFoodViewModel(private val repository: FoodRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AddFoodUiState())
    val uiState: StateFlow<AddFoodUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, nameError = null) }

    fun onBrandChange(value: String) = _uiState.update { it.copy(brand = value) }

    fun onUnitChange(value: FoodUnit) = _uiState.update { it.copy(unit = value, energyError = null) }

    fun onEnergyChange(value: String) = _uiState.update { it.copy(energy = value, energyError = null) }

    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }

    /** Validates; saves directly, or asks for confirmation when the energy is unusually high. */
    fun onSave() {
        val state = _uiState.value
        if (state.isSaving || state.isSaved) return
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
        if (state.isSaving || state.isSaved || check.nameError != null || check.energyError != null) return
        save(state, check.energy)
    }

    fun onDismissWarning() = _uiState.update { it.copy(pendingWarning = null) }

    private fun save(state: AddFoodUiState, energy: Double?) {
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.addFood(NewFood(state.name, state.brand, state.unit, energy, state.notes))
            _uiState.update { it.copy(isSaving = false, isSaved = true) }
        }
    }

    private data class Check(
        val energy: Double?,
        val nameError: ValidationIssue?,
        val energyError: ValidationIssue?,
        val warning: ValidationIssue?
    )

    private fun check(state: AddFoodUiState): Check {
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
        val Factory = viewModelFactory {
            initializer {
                AddFoodViewModel((this[APPLICATION_KEY] as MyCatPalApplication).container.foodRepository)
            }
        }
    }
}

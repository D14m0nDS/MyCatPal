package com.mycatpal.app.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.CatProfile
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.decimalInputText
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.targetSourceAfterEdit
import com.mycatpal.app.domain.validateBirthDate
import com.mycatpal.app.domain.validateCatName
import com.mycatpal.app.domain.validateDailyTarget
import com.mycatpal.app.domain.validateWeight
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val birthDate: LocalDate? = null,
    /** Latest selectable birth date (today). */
    val maxBirthDate: LocalDate,
    val weight: String = "",
    val neutered: Neutered? = null,
    val activityLevel: ActivityLevel? = null,
    val notes: String = "",
    val target: String = "",
    /** Source of the saved target; the form shows what it will become, see [targetSource]. */
    val storedTarget: Double? = null,
    val storedTargetSource: TargetSource? = null,
    val nameError: ValidationIssue? = null,
    val birthDateError: ValidationIssue? = null,
    val weightError: ValidationIssue? = null,
    val targetError: ValidationIssue? = null,
    val isWorking: Boolean = false,
    /** Saved: the screen should close. */
    val isDone: Boolean = false
) {
    /** Source the typed target will be saved with; null while the field is empty or not a number. */
    val targetSource: TargetSource?
        get() = parseDecimalInput(target)?.let { targetSourceAfterEdit(storedTarget, storedTargetSource, it) }
}

/** Edits the single cat profile; the daily target is optional and always editable by hand (SPEC §2). */
class ProfileViewModel(
    private val repository: ProfileRepository,
    private val today: () -> LocalDate,
    /** Decimal separator used when showing stored numbers for editing. */
    private val decimalSeparator: Char = '.'
) : ViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState(maxBirthDate = today()))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val profile = repository.getProfile()
            _uiState.update { state ->
                if (profile == null) {
                    state.copy(isLoading = false)
                } else {
                    state.copy(
                        isLoading = false,
                        name = profile.name,
                        birthDate = profile.birthDate,
                        weight = profile.weightKg?.let { decimalInputText(it, decimalSeparator) }.orEmpty(),
                        neutered = profile.neutered,
                        activityLevel = profile.activityLevel,
                        notes = profile.notes.orEmpty(),
                        target = profile.dailyTargetKcal?.let { decimalInputText(it, decimalSeparator) }.orEmpty(),
                        storedTarget = profile.dailyTargetKcal,
                        storedTargetSource = profile.targetSource
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, nameError = null) }

    fun onBirthDateChange(value: LocalDate?) = _uiState.update { it.copy(birthDate = value, birthDateError = null) }

    fun onWeightChange(value: String) = _uiState.update { it.copy(weight = value, weightError = null) }

    /** null clears the choice. */
    fun onNeuteredChange(value: Neutered?) = _uiState.update { it.copy(neutered = value) }

    /** null clears the choice. */
    fun onActivityLevelChange(value: ActivityLevel?) = _uiState.update { it.copy(activityLevel = value) }

    fun onNotesChange(value: String) = _uiState.update { it.copy(notes = value) }

    /** An empty target means no target. */
    fun onTargetChange(value: String) = _uiState.update { it.copy(target = value, targetError = null) }

    fun onSave() {
        val state = _uiState.value
        if (state.isLoading || state.isWorking || state.isDone) return
        val weight = optionalNumber(state.weight, ::validateWeight)
        val target = optionalNumber(state.target, ::validateDailyTarget)
        val nameError = (validateCatName(state.name) as? ValidationResult.Error)?.issue
        val birthDateError = (validateBirthDate(state.birthDate, today()) as? ValidationResult.Error)?.issue
        if (nameError != null || birthDateError != null || weight.error != null || target.error != null) {
            _uiState.update {
                it.copy(
                    nameError = nameError,
                    birthDateError = birthDateError,
                    weightError = weight.error,
                    targetError = target.error
                )
            }
            return
        }
        val profile = CatProfile(
            name = state.name,
            birthDate = state.birthDate,
            weightKg = weight.value,
            neutered = state.neutered,
            activityLevel = state.activityLevel,
            notes = state.notes,
            dailyTargetKcal = target.value,
            targetSource = targetSourceAfterEdit(state.storedTarget, state.storedTargetSource, target.value)
        )
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            repository.saveProfile(profile)
            _uiState.update { it.copy(isWorking = false, isDone = true) }
        }
    }

    private data class OptionalNumber(val value: Double?, val error: ValidationIssue?)

    /** Blank text is "not set"; otherwise it must parse and pass [validate]. */
    private fun optionalNumber(text: String, validate: (Double?) -> ValidationResult): OptionalNumber {
        if (text.isBlank()) return OptionalNumber(null, null)
        val value = parseDecimalInput(text) ?: return OptionalNumber(null, ValidationIssue.NOT_A_NUMBER)
        return OptionalNumber(value, (validate(value) as? ValidationResult.Error)?.issue)
    }

    companion object {
        fun factory(decimalSeparator: Char) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                ProfileViewModel(container.profileRepository, container.today, decimalSeparator)
            }
        }
    }
}

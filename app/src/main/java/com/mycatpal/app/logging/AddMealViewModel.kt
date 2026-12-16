package com.mycatpal.app.logging

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.kcalFor
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.validateAmount
import com.mycatpal.app.domain.validateLogDate
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddMealUiState(
    /** Foods that can be logged: completed and not archived, alphabetical. */
    val foods: List<Food> = emptyList(),
    val isLoadingFoods: Boolean = true,
    val selectedFood: Food? = null,
    val amount: String = "",
    val date: LocalDate,
    /** Latest selectable date (today). */
    val maxDate: LocalDate,
    /** kcal for the current food and amount, or null while either is missing or invalid. */
    val previewKcal: Double? = null,
    val foodError: ValidationIssue? = null,
    val amountError: ValidationIssue? = null,
    val dateError: ValidationIssue? = null,
    val isWorking: Boolean = false,
    val isDone: Boolean = false
)

class AddMealViewModel(
    private val foodRepository: FoodRepository,
    private val mealRepository: MealRepository,
    initialDate: LocalDate,
    private val today: () -> LocalDate
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddMealUiState(date = initialDate, maxDate = today()))
    val uiState: StateFlow<AddMealUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            foodRepository.observeFoods(includeArchived = false).collect { all ->
                val loggable = all.filter { it.isLoggable }
                _uiState.update { state ->
                    // Keep the picked food's latest data; drop it if it is no longer loggable.
                    val selected = state.selectedFood?.let { picked -> loggable.find { it.id == picked.id } }
                    state.copy(foods = loggable, isLoadingFoods = false, selectedFood = selected).withPreview()
                }
            }
        }
    }

    fun onFoodSelect(food: Food) =
        _uiState.update { it.copy(selectedFood = food, foodError = null, amountError = null).withPreview() }

    fun onAmountChange(value: String) = _uiState.update { it.copy(amount = value, amountError = null).withPreview() }

    fun onDateChange(date: LocalDate) = _uiState.update { it.copy(date = date, dateError = null) }

    fun onSave() {
        val state = _uiState.value
        if (state.isWorking || state.isDone) return
        val food = state.selectedFood
        val amount = parseDecimalInput(state.amount)
        val foodError = if (food == null) ValidationIssue.FOOD_REQUIRED else null
        val amountError = when (amount) {
            null -> ValidationIssue.NOT_A_NUMBER
            else -> (validateAmount(amount) as? ValidationResult.Error)?.issue
        }
        val dateError = (validateLogDate(state.date, today()) as? ValidationResult.Error)?.issue
        if (food == null || amount == null || amountError != null || dateError != null) {
            _uiState.update { it.copy(foodError = foodError, amountError = amountError, dateError = dateError) }
            return
        }
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            mealRepository.addEntry(food, amount, state.date)
            _uiState.update { it.copy(isWorking = false, isDone = true) }
        }
    }

    private fun AddMealUiState.withPreview(): AddMealUiState {
        val food = selectedFood
        val density = food?.energyKcal
        val amount = parseDecimalInput(amount)?.takeIf { validateAmount(it) == ValidationResult.Ok }
        val preview = if (density != null && amount != null) kcalFor(food.unit, density, amount) else null
        return copy(previewKcal = preview)
    }

    companion object {
        /** Navigation argument: ISO date preselected in the form (the day shown on Today). */
        const val DATE_ARG = "date"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                val date = createSavedStateHandle().get<String>(DATE_ARG)?.let(LocalDate::parse) ?: container.today()
                AddMealViewModel(container.foodRepository, container.mealRepository, date, container.today)
            }
        }
    }
}

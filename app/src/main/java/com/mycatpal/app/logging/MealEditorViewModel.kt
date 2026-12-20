package com.mycatpal.app.logging

import androidx.lifecycle.SavedStateHandle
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
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.amountEditKcal
import com.mycatpal.app.domain.decimalInputText
import com.mycatpal.app.domain.kcalFor
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.pickerOrder
import com.mycatpal.app.domain.searchFoods
import com.mycatpal.app.domain.validateAmount
import com.mycatpal.app.domain.validateLogDate
import com.mycatpal.app.domain.validateMealKcal
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MealEditorUiState(
    /** True when editing an existing entry, false when logging a new meal. */
    val isEditing: Boolean = false,
    /** True while the entry being edited is loaded. */
    val isLoading: Boolean = false,
    /** Foods that can be logged (completed, not archived): recently used first, then alphabetical. */
    val foods: List<Food> = emptyList(),
    val isLoadingFoods: Boolean = true,
    /** Text in the food picker: the picked food's name, or a search. */
    val foodQuery: String = "",
    /** Foods offered for [foodQuery]; all [foods] while the query is the picked food's name. */
    val visibleFoods: List<Food> = emptyList(),
    /** Entry being edited, with its own snapshot; null when adding. */
    val entry: MealEntry? = null,
    /** Editing only: the user chose to pick a different food (replaces the snapshot on save). */
    val isChangingFood: Boolean = false,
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
    val showDeleteConfirmation: Boolean = false,
    val isWorking: Boolean = false,
    /** Saved or deleted: the screen should close. */
    val isDone: Boolean = false
) {
    /** The picker is shown when adding, or after "Change food" on an existing entry. */
    val showsPicker: Boolean get() = !isEditing || isChangingFood

    /** Unit of the amount field: the picked food's, otherwise the entry's own snapshot unit. */
    val unit: FoodUnit? get() = selectedFood?.unit ?: entry?.unit?.takeIf { !showsPicker }
}

/**
 * Logs a new meal ([entryId] null) or edits an existing entry. Editing keeps the entry's own
 * snapshot for amount and date changes; only deliberately picking another food takes a new
 * snapshot (SPEC §3).
 */
class MealEditorViewModel(
    private val foodRepository: FoodRepository,
    private val mealRepository: MealRepository,
    private val entryId: Long?,
    initialDate: LocalDate,
    private val today: () -> LocalDate,
    /** Decimal separator used when showing a stored amount for editing. */
    private val decimalSeparator: Char = '.',
    /** Locale for case-insensitive food search. */
    private val locale: Locale = Locale.ROOT
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        MealEditorUiState(
            isEditing = entryId != null,
            isLoading = entryId != null,
            date = initialDate,
            maxDate = today()
        )
    )
    val uiState: StateFlow<MealEditorUiState> = _uiState.asStateFlow()

    init {
        if (entryId != null) load(entryId)
        viewModelScope.launch {
            combine(
                foodRepository.observeFoods(includeArchived = false),
                mealRepository.observeRecentFoodIds()
            ) { all, recent -> pickerOrder(all.filter { it.isLoggable }, recent) }
                .collect { foods ->
                    _uiState.update { state ->
                        // Keep the picked food's latest data; drop it if it is no longer loggable.
                        val selected = state.selectedFood?.let { picked -> foods.find { it.id == picked.id } }
                        val query = if (state.selectedFood != null && selected == null) "" else state.foodQuery
                        state.copy(foods = foods, isLoadingFoods = false, selectedFood = selected, foodQuery = query)
                            .withVisibleFoods()
                            .withPreview()
                    }
                }
        }
    }

    private fun load(id: Long) = viewModelScope.launch {
        val entry = mealRepository.getEntry(id)
        if (entry == null) {
            // Deleted elsewhere (e.g. back stack restored after deletion): nothing to edit.
            _uiState.update { it.copy(isLoading = false, isDone = true) }
            return@launch
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                entry = entry,
                amount = decimalInputText(entry.amount, decimalSeparator),
                date = entry.date
            ).withPreview()
        }
    }

    /** Typing searches; typing exactly one food's full name (ignoring case) picks that food. */
    fun onFoodQueryChange(value: String) = _uiState.update { state ->
        val exact = state.foods.filter { it.name.equals(value.trim(), ignoreCase = true) }.singleOrNull()
        val selected = exact ?: state.selectedFood?.takeIf { it.name == value }
        val error = if (selected != null) null else state.foodError
        state.copy(foodQuery = value, selectedFood = selected, foodError = error).withVisibleFoods().withPreview()
    }

    fun onFoodSelect(food: Food) = _uiState.update { state ->
        // Editing: an amount typed for another unit means nothing for this food, so start it empty.
        val previousUnit = state.selectedFood?.unit ?: state.entry?.unit
        val amount = if (state.entry != null && previousUnit != food.unit) "" else state.amount
        state.copy(selectedFood = food, foodQuery = food.name, amount = amount, foodError = null, amountError = null)
            .withVisibleFoods()
            .withPreview()
    }

    /** Editing: start picking a different food for this entry. */
    fun onChangeFood() = _uiState.update {
        if (!it.isEditing) return@update it
        it.copy(isChangingFood = true, selectedFood = null, foodQuery = "").withVisibleFoods().withPreview()
    }

    /** Editing: go back to the entry's own food and snapshot. */
    fun onKeepFood() = _uiState.update {
        it.copy(isChangingFood = false, selectedFood = null, foodQuery = "", foodError = null)
            .withVisibleFoods()
            .withPreview()
    }

    fun onAmountChange(value: String) = _uiState.update { it.copy(amount = value, amountError = null).withPreview() }

    fun onDateChange(date: LocalDate) = _uiState.update { it.copy(date = date, dateError = null) }

    fun onSave() {
        val state = _uiState.value
        if (!state.canAct()) return
        val food = state.selectedFood
        val amount = parseDecimalInput(state.amount)
        val foodError = if (state.showsPicker && food == null) ValidationIssue.FOOD_REQUIRED else null
        val amountError = when (amount) {
            null -> ValidationIssue.NOT_A_NUMBER

            else -> (validateAmount(amount) as? ValidationResult.Error)?.issue
                ?: state.entryKcal(amount)?.let { (validateMealKcal(it) as? ValidationResult.Error)?.issue }
        }
        val dateError = (validateLogDate(state.date, today()) as? ValidationResult.Error)?.issue
        if (foodError != null || amount == null || amountError != null || dateError != null) {
            _uiState.update { it.copy(foodError = foodError, amountError = amountError, dateError = dateError) }
            return
        }
        val entry = state.entry
        runAndFinish {
            when {
                entry == null -> mealRepository.addEntry(food!!, amount, state.date)
                food != null -> mealRepository.switchFood(entry.id, food, amount, state.date)
                else -> mealRepository.updateAmount(entry, amount, state.date)
            }
        }
    }

    fun onDeleteRequest() {
        if (_uiState.value.entry != null && _uiState.value.canAct()) {
            _uiState.update { it.copy(showDeleteConfirmation = true) }
        }
    }

    fun onDeleteDismiss() = _uiState.update { it.copy(showDeleteConfirmation = false) }

    fun onDeleteConfirm() {
        val state = _uiState.value
        _uiState.update { it.copy(showDeleteConfirmation = false) }
        val entry = state.entry ?: return
        if (!state.canAct()) return
        runAndFinish { mealRepository.deleteEntry(entry.id) }
    }

    private fun runAndFinish(action: suspend () -> Unit) {
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            action()
            _uiState.update { it.copy(isWorking = false, isDone = true) }
        }
    }

    private fun MealEditorUiState.canAct() = !isLoading && !isWorking && !isDone

    private fun MealEditorUiState.withVisibleFoods(): MealEditorUiState {
        val showAll = selectedFood != null && foodQuery == selectedFood.name
        return copy(visibleFoods = if (showAll) foods else searchFoods(foods, foodQuery, locale))
    }

    private fun MealEditorUiState.withPreview(): MealEditorUiState {
        val amount = parseDecimalInput(amount)?.takeIf { validateAmount(it) == ValidationResult.Ok }
        // An overflowing kcal is not shown; Save reports it.
        return copy(previewKcal = amount?.let { entryKcal(it) }?.takeIf { validateMealKcal(it) == ValidationResult.Ok })
    }

    /** kcal the entry would get for [amount], the same way the repository computes it; null without a food. */
    private fun MealEditorUiState.entryKcal(amount: Double): Double? {
        val food = selectedFood
        val density = food?.energyKcal
        val entry = entry
        return when {
            food != null && density != null -> kcalFor(food.unit, density, amount)
            !showsPicker && entry != null -> amountEditKcal(entry, amount)
            else -> null
        }
    }

    companion object {
        /** Navigation argument: ISO date preselected when adding (the day shown on Today). */
        const val DATE_ARG = "date"

        /** Navigation argument: id of the entry to edit; absent when adding. */
        const val ENTRY_ID_ARG = "entryId"

        fun factory(decimalSeparator: Char, locale: Locale) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                val handle: SavedStateHandle = createSavedStateHandle()
                MealEditorViewModel(
                    foodRepository = container.foodRepository,
                    mealRepository = container.mealRepository,
                    entryId = handle.get<Long>(ENTRY_ID_ARG),
                    initialDate = handle.get<String>(DATE_ARG)?.let(LocalDate::parse) ?: container.today(),
                    today = container.today,
                    decimalSeparator = decimalSeparator,
                    locale = locale
                )
            }
        }
    }
}

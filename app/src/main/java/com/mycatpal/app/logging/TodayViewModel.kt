package com.mycatpal.app.logging

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.dailyTotalKcal
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class TodayUiState(
    val date: LocalDate,
    val isToday: Boolean,
    val isYesterday: Boolean = false,
    val entries: List<MealEntry> = emptyList(),
    val totalKcal: Double = 0.0,
    val isLoading: Boolean = true
)

/** The selected day's entries and total; the date moves day by day, never past today. */
class TodayViewModel(private val mealRepository: MealRepository, private val today: () -> LocalDate) : ViewModel() {
    private val selectedDate = MutableStateFlow(today())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TodayUiState> = selectedDate
        .flatMapLatest { date ->
            mealRepository.observeEntries(date).map { entries ->
                val now = today()
                TodayUiState(
                    date = date,
                    isToday = date == now,
                    isYesterday = date == now.minusDays(1),
                    entries = entries,
                    totalKcal = dailyTotalKcal(entries.map { it.energyKcal }),
                    isLoading = false
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState(today(), isToday = true))

    fun onPreviousDay() = selectedDate.update { it.minusDays(1) }

    fun onNextDay() = selectedDate.update { date -> if (date < today()) date.plusDays(1) else date }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                TodayViewModel(container.mealRepository, container.today)
            }
        }
    }
}

package com.mycatpal.app.logging

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.TargetStatus
import com.mycatpal.app.domain.dailyTotalKcal
import com.mycatpal.app.domain.targetStatus
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class TodayUiState(
    val date: LocalDate,
    val isToday: Boolean,
    val isYesterday: Boolean = false,
    val entries: List<MealEntry> = emptyList(),
    val totalKcal: Double = 0.0,
    /** The profile's current daily target; null when none is set. */
    val targetKcal: Double? = null,
    val isLoading: Boolean = true
) {
    /** Remaining or over; shown only when a target is set (SPEC §3). */
    val targetStatus: TargetStatus? get() = targetKcal?.let { targetStatus(totalKcal, it) }
}

/** The selected day's entries and total; the date moves day by day, never past today. */
class TodayViewModel(
    private val mealRepository: MealRepository,
    private val profileRepository: ProfileRepository,
    private val today: () -> LocalDate
) : ViewModel() {
    /** The calendar day the screen treats as today; refreshed by [onResume] after midnight. */
    private val currentDay = MutableStateFlow(today())
    private val selectedDate = MutableStateFlow(currentDay.value)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TodayUiState> = combine(selectedDate, currentDay, ::Pair)
        .flatMapLatest { (date, now) ->
            combine(mealRepository.observeEntries(date), profileRepository.observeProfile()) { entries, profile ->
                TodayUiState(
                    date = date,
                    isToday = date == now,
                    isYesterday = date == now.minusDays(1),
                    entries = entries,
                    totalKcal = dailyTotalKcal(entries.map { it.energyKcal }),
                    targetKcal = profile?.dailyTargetKcal,
                    isLoading = false
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState(today(), isToday = true))

    fun onPreviousDay() = selectedDate.update { it.minusDays(1) }

    fun onNextDay() = selectedDate.update { date -> if (date < today()) date.plusDays(1) else date }

    /** Shows [date] (e.g. a day picked in History); a future date shows today instead. */
    fun onSelectDate(date: LocalDate) {
        val now = today()
        selectedDate.value = if (date > now) now else date
    }

    /**
     * Call when the screen becomes visible. If the day changed while the app stayed alive, a
     * screen that was showing today follows to the new today instead of staying on yesterday.
     */
    fun onResume() {
        val previous = currentDay.value
        val now = today()
        if (now == previous) return
        selectedDate.update { if (it == previous || it > now) now else it }
        currentDay.value = now
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                TodayViewModel(container.mealRepository, container.profileRepository, container.today)
            }
        }
    }
}

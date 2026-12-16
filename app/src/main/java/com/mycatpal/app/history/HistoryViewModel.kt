package com.mycatpal.app.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.TargetStatus
import com.mycatpal.app.domain.targetStatus
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** One day in the history list. [targetStatus] is null when no target is set. */
data class HistoryDay(
    val date: LocalDate,
    val totalKcal: Double,
    val entryCount: Int,
    val targetStatus: TargetStatus?,
    val isToday: Boolean,
    val isYesterday: Boolean
)

data class HistoryUiState(val days: List<HistoryDay> = emptyList(), val isLoading: Boolean = true)

/** Days with entries, newest first, each with its total and status against the current target. */
class HistoryViewModel(
    mealRepository: MealRepository,
    profileRepository: ProfileRepository,
    private val today: () -> LocalDate
) : ViewModel() {
    val uiState: StateFlow<HistoryUiState> =
        combine(mealRepository.observeDaySummaries(), profileRepository.observeProfile()) { days, profile ->
            val now = today()
            val target = profile?.dailyTargetKcal
            HistoryUiState(
                days = days.map { day ->
                    HistoryDay(
                        date = day.date,
                        totalKcal = day.totalKcal,
                        entryCount = day.entryCount,
                        targetStatus = target?.let { targetStatus(day.totalKcal, it) },
                        isToday = day.date == now,
                        isYesterday = day.date == now.minusDays(1)
                    )
                },
                isLoading = false
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                HistoryViewModel(container.mealRepository, container.profileRepository, container.today)
            }
        }
    }
}

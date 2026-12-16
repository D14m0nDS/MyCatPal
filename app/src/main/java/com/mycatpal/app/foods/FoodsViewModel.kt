package com.mycatpal.app.foods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.domain.Food
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class FoodsUiState(
    val foods: List<Food> = emptyList(),
    val showArchived: Boolean = false,
    val isLoading: Boolean = true
)

class FoodsViewModel(repository: FoodRepository) : ViewModel() {
    private val showArchived = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<FoodsUiState> = showArchived
        .flatMapLatest { include ->
            repository.observeFoods(include).map { FoodsUiState(foods = it, showArchived = include, isLoading = false) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoodsUiState())

    fun onShowArchivedChange(show: Boolean) {
        showArchived.value = show
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                FoodsViewModel((this[APPLICATION_KEY] as MyCatPalApplication).container.foodRepository)
            }
        }
    }
}

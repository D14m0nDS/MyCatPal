package com.mycatpal.app.foods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.domain.Food
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class FoodsUiState(val foods: List<Food> = emptyList(), val isLoading: Boolean = true)

class FoodsViewModel(repository: FoodRepository) : ViewModel() {
    val uiState: StateFlow<FoodsUiState> = repository.observeActiveFoods()
        .map { FoodsUiState(foods = it, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoodsUiState())

    companion object {
        val Factory = viewModelFactory {
            initializer {
                FoodsViewModel((this[APPLICATION_KEY] as MyCatPalApplication).container.foodRepository)
            }
        }
    }
}

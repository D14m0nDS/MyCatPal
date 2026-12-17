package com.mycatpal.app.foods

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeFoodDao
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.unusedImageStore
import com.mycatpal.app.domain.FoodInput
import com.mycatpal.app.domain.FoodUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FoodsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FoodRepository(FakeFoodDao(), unusedImageStore(), clock = { 0L })

    @Test
    fun `lists active foods and shows archived ones only when toggled`() = runTest {
        val oldId = repository.addFood(FoodInput("Old", null, FoodUnit.G, 80.0, null, imagePath = null))
        repository.addFood(FoodInput("New", null, FoodUnit.G, 90.0, null, imagePath = null))
        repository.setArchived(oldId, true)
        val viewModel = FoodsViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.showArchived)
        assertEquals(listOf("New"), viewModel.uiState.value.foods.map { it.name })

        viewModel.onShowArchivedChange(true)

        assertTrue(viewModel.uiState.value.showArchived)
        assertEquals(listOf("New", "Old"), viewModel.uiState.value.foods.map { it.name })

        viewModel.onShowArchivedChange(false)

        assertEquals(listOf("New"), viewModel.uiState.value.foods.map { it.name })
    }
}

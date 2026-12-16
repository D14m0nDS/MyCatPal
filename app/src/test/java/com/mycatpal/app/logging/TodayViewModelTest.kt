package com.mycatpal.app.logging

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeCatProfileDao
import com.mycatpal.app.data.FakeMealEntryDao
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.CatProfile
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.TargetStatus
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private var today = LocalDate.of(2026, 12, 16)
    private val repository = MealRepository(FakeMealEntryDao(), clock = { 0L })
    private val wetFood = Food(1, "Wet food", null, FoodUnit.G, 85.0, null, archived = false)
    private val treats = Food(2, "Treats", null, FoodUnit.PIECE, 2.5, null, archived = false)

    private val profiles = ProfileRepository(FakeCatProfileDao(), clock = { 0L })

    private suspend fun setTarget(kcal: Double?) = profiles.saveProfile(
        CatProfile("Mia", null, null, null, null, null, kcal, kcal?.let { TargetSource.MANUAL })
    )

    private fun TestScope.viewModel(): TodayViewModel {
        val viewModel = TodayViewModel(repository, profiles, today = { today })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        return viewModel
    }

    @Test
    fun `starts on today with its entries and total`() = runTest {
        repository.addEntry(wetFood, amount = 50.0, date = today)
        repository.addEntry(treats, amount = 3.0, date = today)
        repository.addEntry(wetFood, amount = 100.0, date = today.minusDays(1))

        val state = viewModel().uiState.value

        assertEquals(today, state.date)
        assertTrue(state.isToday)
        assertFalse(state.isLoading)
        assertEquals(listOf("Wet food", "Treats"), state.entries.map { it.foodName })
        assertEquals(50.0, state.totalKcal, 1e-9)
    }

    @Test
    fun `previous day shows that day's entries`() = runTest {
        repository.addEntry(wetFood, amount = 100.0, date = today.minusDays(1))
        val viewModel = viewModel()

        viewModel.onPreviousDay()

        val state = viewModel.uiState.value
        assertEquals(today.minusDays(1), state.date)
        assertFalse(state.isToday)
        assertTrue(state.isYesterday)
        assertEquals(85.0, state.totalKcal, 1e-9)
    }

    @Test
    fun `next day never goes past today`() = runTest {
        val viewModel = viewModel()

        viewModel.onNextDay()
        assertEquals(today, viewModel.uiState.value.date)

        viewModel.onPreviousDay()
        viewModel.onPreviousDay()
        viewModel.onNextDay()
        assertEquals(today.minusDays(1), viewModel.uiState.value.date)
    }

    @Test
    fun `an empty day totals zero`() = runTest {
        val state = viewModel().uiState.value

        assertTrue(state.entries.isEmpty())
        assertEquals(0.0, state.totalKcal, 0.0)
    }

    @Test
    fun `a newly logged meal appears on the selected day`() = runTest {
        val viewModel = viewModel()

        repository.addEntry(treats, amount = 2.0, date = today)

        assertEquals(5.0, viewModel.uiState.value.totalKcal, 1e-9)
    }

    @Test
    fun `after midnight a screen that showed today follows to the new today`() = runTest {
        val viewModel = viewModel()
        today = today.plusDays(1)

        viewModel.onResume()

        val state = viewModel.uiState.value
        assertEquals(LocalDate.of(2026, 12, 17), state.date)
        assertTrue(state.isToday)
    }

    @Test
    fun `after midnight a chosen past day stays, with updated labels`() = runTest {
        val viewModel = viewModel()
        viewModel.onPreviousDay()
        today = today.plusDays(1)

        viewModel.onResume()

        val state = viewModel.uiState.value
        assertEquals(LocalDate.of(2026, 12, 15), state.date)
        assertFalse(state.isYesterday)
    }

    @Test
    fun `resuming on the same day changes nothing`() = runTest {
        val viewModel = viewModel()
        viewModel.onPreviousDay()

        viewModel.onResume()

        assertEquals(today.minusDays(1), viewModel.uiState.value.date)
    }

    @Test
    fun `selecting a day from history shows that day`() = runTest {
        repository.addEntry(wetFood, amount = 100.0, date = today.minusDays(10))
        val viewModel = viewModel()

        viewModel.onSelectDate(today.minusDays(10))

        val state = viewModel.uiState.value
        assertEquals(today.minusDays(10), state.date)
        assertFalse(state.isToday)
        assertEquals(85.0, state.totalKcal, 1e-9)
    }

    @Test
    fun `selecting a future day shows today`() = runTest {
        val viewModel = viewModel()
        viewModel.onPreviousDay()

        viewModel.onSelectDate(today.plusDays(2))

        assertEquals(today, viewModel.uiState.value.date)
    }

    @Test
    fun `without a target there is no target status`() = runTest {
        repository.addEntry(wetFood, amount = 50.0, date = today)

        val state = viewModel().uiState.value

        assertEquals(null, state.targetKcal)
        assertEquals(null, state.targetStatus)
    }

    @Test
    fun `a profile without a target shows no target status`() = runTest {
        setTarget(null)

        assertEquals(null, viewModel().uiState.value.targetStatus)
    }

    @Test
    fun `with a target the day shows what remains`() = runTest {
        setTarget(250.0)
        repository.addEntry(wetFood, amount = 100.0, date = today)

        val state = viewModel().uiState.value

        assertEquals(250.0, state.targetKcal!!, 0.0)
        assertEquals(TargetStatus.Remaining(165), state.targetStatus)
    }

    @Test
    fun `setting, changing and clearing the target updates the open screen`() = runTest {
        repository.addEntry(wetFood, amount = 100.0, date = today)
        val viewModel = viewModel()

        setTarget(80.0)
        assertEquals(TargetStatus.Over(5), viewModel.uiState.value.targetStatus)

        setTarget(100.0)
        assertEquals(TargetStatus.Remaining(15), viewModel.uiState.value.targetStatus)

        setTarget(null)
        assertEquals(null, viewModel.uiState.value.targetStatus)
    }

    @Test
    fun `the target applies to the selected day's total`() = runTest {
        setTarget(250.0)
        repository.addEntry(wetFood, amount = 100.0, date = today.minusDays(1))
        val viewModel = viewModel()

        viewModel.onPreviousDay()

        assertEquals(TargetStatus.Remaining(165), viewModel.uiState.value.targetStatus)
    }
}

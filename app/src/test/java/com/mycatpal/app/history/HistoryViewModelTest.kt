package com.mycatpal.app.history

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
class HistoryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val meals = MealRepository(FakeMealEntryDao(), clock = { 0L })
    private val profiles = ProfileRepository(FakeCatProfileDao(), clock = { 0L })
    private val wetFood = Food(1, "Wet food", null, FoodUnit.G, 85.0, null, archived = false)

    private fun TestScope.viewModel(): HistoryViewModel {
        val viewModel = HistoryViewModel(meals, profiles, today = { today })
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }
        return viewModel
    }

    private suspend fun setTarget(kcal: Double?) = profiles.saveProfile(
        CatProfile("Mia", null, null, null, null, null, kcal, kcal?.let { TargetSource.MANUAL })
    )

    @Test
    fun `no entries show no days`() = runTest {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(emptyList<HistoryDay>(), state.days)
    }

    @Test
    fun `days with entries are listed newest first with totals and counts`() = runTest {
        meals.addEntry(wetFood, amount = 100.0, date = today.minusDays(3))
        meals.addEntry(wetFood, amount = 50.0, date = today)
        meals.addEntry(wetFood, amount = 50.0, date = today)

        val days = viewModel().uiState.value.days

        assertEquals(listOf(today, today.minusDays(3)), days.map { it.date })
        assertEquals(85.0, days[0].totalKcal, 1e-9)
        assertEquals(2, days[0].entryCount)
        assertEquals(85.0, days[1].totalKcal, 1e-9)
        assertEquals(1, days[1].entryCount)
    }

    @Test
    fun `today and yesterday are marked`() = runTest {
        meals.addEntry(wetFood, amount = 10.0, date = today)
        meals.addEntry(wetFood, amount = 10.0, date = today.minusDays(1))
        meals.addEntry(wetFood, amount = 10.0, date = today.minusDays(2))

        val days = viewModel().uiState.value.days

        assertEquals(listOf(true, false, false), days.map { it.isToday })
        assertEquals(listOf(false, true, false), days.map { it.isYesterday })
    }

    @Test
    fun `without a target days have no target status`() = runTest {
        meals.addEntry(wetFood, amount = 100.0, date = today)

        assertEquals(null, viewModel().uiState.value.days.single().targetStatus)
    }

    @Test
    fun `with a target each day shows remaining or over`() = runTest {
        setTarget(100.0)
        meals.addEntry(wetFood, amount = 100.0, date = today)
        meals.addEntry(wetFood, amount = 200.0, date = today.minusDays(1))

        val statuses = viewModel().uiState.value.days.map { it.targetStatus }

        assertEquals(listOf(TargetStatus.Remaining(15), TargetStatus.Over(70)), statuses)
    }

    @Test
    fun `the list follows new entries and target changes`() = runTest {
        val viewModel = viewModel()

        meals.addEntry(wetFood, amount = 100.0, date = today.minusDays(5))
        assertEquals(1, viewModel.uiState.value.days.size)

        setTarget(80.0)
        assertTrue(viewModel.uiState.value.days.single().targetStatus is TargetStatus.Over)

        setTarget(null)
        assertEquals(null, viewModel.uiState.value.days.single().targetStatus)
    }
}

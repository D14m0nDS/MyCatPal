package com.mycatpal.app.profile

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeCatProfileDao
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.CatProfile
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.ValidationIssue
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProfileViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 16)
    private val dao = FakeCatProfileDao()
    private val repository = ProfileRepository(dao, clock = { 0L })

    private fun viewModel(separator: Char = '.') = ProfileViewModel(repository, today = { today }, separator)

    private suspend fun stored(target: Double? = 230.0, source: TargetSource? = TargetSource.AI_ESTIMATE) =
        repository.saveProfile(
            CatProfile(
                name = "Mia",
                birthDate = LocalDate.of(2022, 4, 3),
                weightKg = 4.25,
                neutered = Neutered.YES,
                activityLevel = ActivityLevel.HIGH,
                notes = "Indoor",
                dailyTargetKcal = target,
                targetSource = source
            )
        )

    private suspend fun saved(): CatProfile = repository.getProfile()!!

    @Test
    fun `a new profile starts empty without a target`() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals("", state.name)
        assertEquals("", state.target)
        assertNull(state.targetSource)
        assertEquals(today, state.maxBirthDate)
    }

    @Test
    fun `a saved profile fills the form with the local decimal separator`() = runTest {
        stored()

        val state = viewModel(separator = ',').uiState.value

        assertEquals("Mia", state.name)
        assertEquals(LocalDate.of(2022, 4, 3), state.birthDate)
        assertEquals("4,25", state.weight)
        assertEquals(Neutered.YES, state.neutered)
        assertEquals(ActivityLevel.HIGH, state.activityLevel)
        assertEquals("Indoor", state.notes)
        assertEquals("230", state.target)
        assertEquals(TargetSource.AI_ESTIMATE, state.targetSource)
    }

    @Test
    fun `saves every field and closes`() = runTest {
        val viewModel = viewModel()
        viewModel.onNameChange(" Mia ")
        viewModel.onBirthDateChange(LocalDate.of(2022, 4, 3))
        viewModel.onWeightChange("4,2")
        viewModel.onNeuteredChange(Neutered.NO)
        viewModel.onActivityLevelChange(ActivityLevel.LOW)
        viewModel.onNotesChange("Indoor")
        viewModel.onTargetChange("230")

        viewModel.onSave()

        assertTrue(viewModel.uiState.value.isDone)
        assertEquals(
            CatProfile(
                "Mia",
                LocalDate.of(2022, 4, 3),
                4.2,
                Neutered.NO,
                ActivityLevel.LOW,
                "Indoor",
                230.0,
                TargetSource.MANUAL
            ),
            saved()
        )
    }

    @Test
    fun `a name alone is enough and empty fields are saved as not set`() = runTest {
        val viewModel = viewModel()
        viewModel.onNameChange("Mia")

        viewModel.onSave()

        assertTrue(viewModel.uiState.value.isDone)
        assertEquals(CatProfile("Mia", null, null, null, null, null, null, null), saved())
    }

    @Test
    fun `a blank name is refused and nothing is saved`() = runTest {
        val viewModel = viewModel()
        viewModel.onNameChange("  ")
        viewModel.onTargetChange("230")

        viewModel.onSave()

        assertEquals(ValidationIssue.BLANK_NAME, viewModel.uiState.value.nameError)
        assertFalse(viewModel.uiState.value.isDone)
        assertNull(repository.getProfile())
    }

    @Test
    fun `a zero or unreadable target is refused`() = runTest {
        val viewModel = viewModel()
        viewModel.onNameChange("Mia")
        viewModel.onTargetChange("0")

        viewModel.onSave()
        assertEquals(ValidationIssue.NOT_POSITIVE, viewModel.uiState.value.targetError)

        viewModel.onTargetChange("abc")
        assertNull(viewModel.uiState.value.targetError)
        viewModel.onSave()
        assertEquals(ValidationIssue.NOT_A_NUMBER, viewModel.uiState.value.targetError)
        assertNull(repository.getProfile())
    }

    @Test
    fun `a zero or unreadable weight is refused`() = runTest {
        val viewModel = viewModel()
        viewModel.onNameChange("Mia")
        viewModel.onWeightChange("0")

        viewModel.onSave()
        assertEquals(ValidationIssue.NOT_POSITIVE, viewModel.uiState.value.weightError)

        viewModel.onWeightChange("-1")
        viewModel.onSave()
        assertEquals(ValidationIssue.NOT_A_NUMBER, viewModel.uiState.value.weightError)
        assertNull(repository.getProfile())
    }

    @Test
    fun `a future birth date is refused`() = runTest {
        val viewModel = viewModel()
        viewModel.onNameChange("Mia")
        viewModel.onBirthDateChange(today.plusDays(1))

        viewModel.onSave()

        assertEquals(ValidationIssue.FUTURE_DATE, viewModel.uiState.value.birthDateError)
        assertNull(repository.getProfile())
        viewModel.onBirthDateChange(null)
        assertNull(viewModel.uiState.value.birthDateError)
    }

    @Test
    fun `emptying the target clears the target and its source`() = runTest {
        stored()
        val viewModel = viewModel()

        viewModel.onTargetChange("")
        viewModel.onSave()

        assertNull(saved().dailyTargetKcal)
        assertNull(saved().targetSource)
        assertEquals("Mia", saved().name)
    }

    @Test
    fun `an unchanged AI estimate keeps its source when other fields change`() = runTest {
        stored()
        val viewModel = viewModel()

        viewModel.onWeightChange("4.5")
        viewModel.onSave()

        assertEquals(230.0, saved().dailyTargetKcal!!, 0.0)
        assertEquals(TargetSource.AI_ESTIMATE, saved().targetSource)
    }

    @Test
    fun `editing an AI estimate makes it manual and the form shows that before saving`() = runTest {
        stored()
        val viewModel = viewModel()

        viewModel.onTargetChange("240")
        assertEquals(TargetSource.MANUAL, viewModel.uiState.value.targetSource)
        viewModel.onSave()

        assertEquals(240.0, saved().dailyTargetKcal!!, 0.0)
        assertEquals(TargetSource.MANUAL, saved().targetSource)
    }

    @Test
    fun `choices can be cleared`() = runTest {
        stored()
        val viewModel = viewModel()

        viewModel.onNeuteredChange(null)
        viewModel.onActivityLevelChange(null)
        viewModel.onBirthDateChange(null)
        viewModel.onSave()

        assertNull(saved().neutered)
        assertNull(saved().activityLevel)
        assertNull(saved().birthDate)
    }
}

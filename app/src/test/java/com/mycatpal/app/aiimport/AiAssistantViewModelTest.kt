package com.mycatpal.app.aiimport

import com.mycatpal.app.MainDispatcherRule
import com.mycatpal.app.data.FakeCatProfileDao
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.CatProfile
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.foodFromPackagingPrompt
import com.mycatpal.app.domain.targetEstimatePrompt
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AiAssistantViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.of(2026, 12, 17)
    private val dao = FakeCatProfileDao()
    private val repository = ProfileRepository(dao, clock = { 0L })

    private fun viewModel() = AiAssistantViewModel(repository, today = { today }, decimalSeparator = ',')

    private val profile = CatProfile(
        name = "Mia",
        birthDate = LocalDate.of(2022, 4, 3),
        weightKg = 4.2,
        neutered = Neutered.YES,
        activityLevel = ActivityLevel.NORMAL,
        notes = "Indoor",
        dailyTargetKcal = 200.0,
        targetSource = TargetSource.MANUAL
    )

    private val validAnswer =
        """{"schema":"mycatpal.food","version":1,"name":"Sticks","unit":"piece","kcal_per_piece":2.5}"""

    private val targetAnswer =
        """{"schema":"mycatpal.target","version":1,"daily_kcal_estimate":231.5,"range_low":210,
            "range_high":250,"assumptions":["RER × 1.2"],"caveats":"Ask your vet"}"""

    // Food from packaging (M10)

    @Test
    fun `shows the food prompt`() {
        assertEquals(foodFromPackagingPrompt(), viewModel().uiState.value.foodPrompt)
    }

    @Test
    fun `a valid answer opens the review with the parsed food`() {
        val viewModel = viewModel()
        viewModel.onAnswerChange(validAnswer)

        viewModel.onReview()

        val review = viewModel.uiState.value.reviewFood!!
        assertEquals(
            FoodImport("Sticks", null, FoodUnit.PIECE, 2.5, null),
            (decodeFoodImport(review) as FoodImportResult.Valid).food
        )
        assertNull(viewModel.uiState.value.issue)
    }

    @Test
    fun `an invalid answer shows the reason and opens nothing`() {
        val viewModel = viewModel()
        viewModel.onAnswerChange(validAnswer.replace("\"version\":1", "\"version\":2"))

        viewModel.onReview()

        assertEquals(FoodImportIssue(FoodImportIssue.Kind.UNSUPPORTED_VERSION), viewModel.uiState.value.issue)
        assertNull(viewModel.uiState.value.reviewFood)
    }

    @Test
    fun `editing the answer clears the error`() {
        val viewModel = viewModel()
        viewModel.onAnswerChange("not json")
        viewModel.onReview()

        viewModel.onAnswerChange(validAnswer)

        assertNull(viewModel.uiState.value.issue)
    }

    @Test
    fun `the review opens once`() {
        val viewModel = viewModel()
        viewModel.onAnswerChange(validAnswer)
        viewModel.onReview()

        viewModel.onReviewOpened()

        assertNull(viewModel.uiState.value.reviewFood)
        assertEquals(validAnswer, viewModel.uiState.value.answer)
    }

    // Daily target estimate (M11)

    @Test
    fun `without a profile there is no target prompt`() {
        val state = viewModel().uiState.value

        assertTrue(state.isProfileLoaded)
        assertNull(state.targetPrompt)
    }

    @Test
    fun `the target prompt is built from the stored profile`() = runTest {
        repository.saveProfile(profile)

        assertEquals(targetEstimatePrompt(profile, today), viewModel().uiState.value.targetPrompt)
    }

    @Test
    fun `the target prompt follows profile changes`() = runTest {
        val viewModel = viewModel()

        repository.saveProfile(profile)

        assertEquals(targetEstimatePrompt(profile, today), viewModel.uiState.value.targetPrompt)
    }

    @Test
    fun `a valid target answer opens the review and saves nothing yet`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer)

        viewModel.onReviewTarget()

        val review = viewModel.uiState.value.targetReview!!
        assertEquals(TargetImport(231.5, 210.0, 250.0, listOf("RER × 1.2"), "Ask your vet"), review.estimate)
        assertEquals("231,5", review.kcal)
        assertEquals(200.0, repository.getProfile()!!.dailyTargetKcal!!, 0.0)
    }

    @Test
    fun `an invalid target answer shows the reason`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer.replace("231.5", "300"))

        viewModel.onReviewTarget()

        assertEquals(TargetImportIssue.Kind.CONTRADICTORY_RANGE, viewModel.uiState.value.targetIssue!!.kind)
        assertNull(viewModel.uiState.value.targetReview)
    }

    @Test
    fun `accepting the estimate sets only the target with the AI source`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer)
        viewModel.onReviewTarget()

        viewModel.onAcceptTarget()

        assertEquals(
            profile.copy(dailyTargetKcal = 231.5, targetSource = TargetSource.AI_ESTIMATE),
            repository.getProfile()
        )
        val state = viewModel.uiState.value
        assertNull(state.targetReview)
        assertEquals(231.5, state.acceptedTarget!!, 0.0)
        assertEquals("", state.targetAnswer)
    }

    @Test
    fun `an edited estimate is saved as entered by hand`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer)
        viewModel.onReviewTarget()

        viewModel.onTargetKcalChange("220")
        viewModel.onAcceptTarget()

        assertEquals(profile.copy(dailyTargetKcal = 220.0, targetSource = TargetSource.MANUAL), repository.getProfile())
    }

    @Test
    fun `an invalid edited estimate is refused inline`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer)
        viewModel.onReviewTarget()

        viewModel.onTargetKcalChange("0")
        viewModel.onAcceptTarget()
        assertEquals(ValidationIssue.NOT_POSITIVE, viewModel.uiState.value.targetReview!!.kcalError)

        viewModel.onTargetKcalChange("abc")
        assertNull(viewModel.uiState.value.targetReview!!.kcalError)
        viewModel.onAcceptTarget()
        assertEquals(ValidationIssue.NOT_A_NUMBER, viewModel.uiState.value.targetReview!!.kcalError)

        assertEquals(profile, repository.getProfile())
    }

    @Test
    fun `cancelling the review saves nothing`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer)
        viewModel.onReviewTarget()

        viewModel.onDismissTargetReview()

        assertNull(viewModel.uiState.value.targetReview)
        assertEquals(targetAnswer, viewModel.uiState.value.targetAnswer)
        assertEquals(profile, repository.getProfile())
    }

    @Test
    fun `editing the answer closes an open review so an old estimate cannot be saved`() = runTest {
        repository.saveProfile(profile)
        val viewModel = viewModel()
        viewModel.onTargetAnswerChange(targetAnswer)
        viewModel.onReviewTarget()

        viewModel.onTargetAnswerChange(targetAnswer.replace("231.5", "240"))
        viewModel.onAcceptTarget()

        assertNull(viewModel.uiState.value.targetReview)
        assertEquals(profile, repository.getProfile())
    }
}

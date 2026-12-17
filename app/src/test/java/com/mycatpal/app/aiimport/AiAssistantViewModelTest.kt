package com.mycatpal.app.aiimport

import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.foodFromPackagingPrompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiAssistantViewModelTest {
    private val viewModel = AiAssistantViewModel()

    private val validAnswer =
        """{"schema":"mycatpal.food","version":1,"name":"Sticks","unit":"piece","kcal_per_piece":2.5}"""

    @Test
    fun `shows the food prompt`() {
        assertEquals(foodFromPackagingPrompt(), viewModel.uiState.value.foodPrompt)
    }

    @Test
    fun `a valid answer opens the review with the parsed food`() {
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
        viewModel.onAnswerChange(validAnswer.replace("\"version\":1", "\"version\":2"))

        viewModel.onReview()

        assertEquals(FoodImportIssue(FoodImportIssue.Kind.UNSUPPORTED_VERSION), viewModel.uiState.value.issue)
        assertNull(viewModel.uiState.value.reviewFood)
    }

    @Test
    fun `editing the answer clears the error`() {
        viewModel.onAnswerChange("not json")
        viewModel.onReview()

        viewModel.onAnswerChange(validAnswer)

        assertNull(viewModel.uiState.value.issue)
    }

    @Test
    fun `the review opens once`() {
        viewModel.onAnswerChange(validAnswer)
        viewModel.onReview()

        viewModel.onReviewOpened()

        assertNull(viewModel.uiState.value.reviewFood)
        assertEquals(validAnswer, viewModel.uiState.value.answer)
    }
}

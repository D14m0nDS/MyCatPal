package com.mycatpal.app.aiimport

import androidx.lifecycle.ViewModel
import com.mycatpal.app.domain.foodFromPackagingPrompt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AiAssistantUiState(
    val foodPrompt: String,
    /** The pasted AI answer, as typed. */
    val answer: String = "",
    /** Why the answer was refused; shown inline. Nothing is saved. */
    val issue: FoodImportIssue? = null,
    /** Non-null once a valid answer should open in the food editor: the food as JSON. */
    val reviewFood: String? = null
)

/** The AI assistant (SPEC §3.6): copy the food prompt, paste the answer, open it for review. */
class AiAssistantViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AiAssistantUiState(foodPrompt = foodFromPackagingPrompt()))
    val uiState: StateFlow<AiAssistantUiState> = _uiState.asStateFlow()

    fun onAnswerChange(value: String) = _uiState.update { it.copy(answer = value, issue = null) }

    /** Validates the answer; a valid food is handed to the editor, where the user saves it. */
    fun onReview() {
        when (val result = decodeFoodImport(_uiState.value.answer)) {
            is FoodImportResult.Invalid -> _uiState.update { it.copy(issue = result.issue) }
            is FoodImportResult.Valid -> _uiState.update { it.copy(reviewFood = encodeFoodImport(result.food)) }
        }
    }

    fun onReviewOpened() = _uiState.update { it.copy(reviewFood = null) }
}

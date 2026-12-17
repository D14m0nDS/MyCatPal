package com.mycatpal.app.aiimport

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.mycatpal.app.MyCatPalApplication
import com.mycatpal.app.data.ProfileRepository
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.ValidationResult
import com.mycatpal.app.domain.decimalInputText
import com.mycatpal.app.domain.foodFromPackagingPrompt
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.targetEstimatePrompt
import com.mycatpal.app.domain.targetSourceAfterEdit
import com.mycatpal.app.domain.validateDailyTarget
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A validated estimate under review; [kcal] is the editable number that will be saved. */
data class TargetReview(val estimate: TargetImport, val kcal: String, val kcalError: ValidationIssue? = null)

data class AiAssistantUiState(
    val foodPrompt: String,
    /** The pasted food answer, as typed. */
    val answer: String = "",
    /** Why the food answer was refused; shown inline. Nothing is saved. */
    val issue: FoodImportIssue? = null,
    /** Non-null once a valid answer should open in the food editor: the food as JSON. */
    val reviewFood: String? = null,
    val isProfileLoaded: Boolean = false,
    /** Built from the profile; null while there is no profile (the target is stored in it). */
    val targetPrompt: String? = null,
    val targetAnswer: String = "",
    val targetIssue: TargetImportIssue? = null,
    val targetReview: TargetReview? = null,
    /** The target just saved from an estimate, to confirm it on screen. */
    val acceptedTarget: Double? = null,
    val isWorking: Boolean = false
)

/**
 * The AI assistant (SPEC §3.6): the food prompt and pasted food answers (reviewed in the food
 * editor), and the daily target estimate built from the profile, reviewed and accepted here.
 */
class AiAssistantViewModel(
    private val profiles: ProfileRepository,
    private val today: () -> LocalDate,
    /** Decimal separator used when showing the estimate for editing. */
    private val decimalSeparator: Char = '.'
) : ViewModel() {
    private val _uiState = MutableStateFlow(AiAssistantUiState(foodPrompt = foodFromPackagingPrompt()))
    val uiState: StateFlow<AiAssistantUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            profiles.observeProfile().collect { profile ->
                val prompt = profile?.let { targetEstimatePrompt(it, today()) }
                _uiState.update { it.copy(isProfileLoaded = true, targetPrompt = prompt) }
            }
        }
    }

    fun onAnswerChange(value: String) = _uiState.update { it.copy(answer = value, issue = null) }

    /** Validates the answer; a valid food is handed to the editor, where the user saves it. */
    fun onReview() {
        when (val result = decodeFoodImport(_uiState.value.answer)) {
            is FoodImportResult.Invalid -> _uiState.update { it.copy(issue = result.issue) }
            is FoodImportResult.Valid -> _uiState.update { it.copy(reviewFood = encodeFoodImport(result.food)) }
        }
    }

    fun onReviewOpened() = _uiState.update { it.copy(reviewFood = null) }

    /** A changed answer closes an open review: it showed the previous answer's estimate. */
    fun onTargetAnswerChange(value: String) = _uiState.update {
        it.copy(targetAnswer = value, targetIssue = null, targetReview = null, acceptedTarget = null)
    }

    fun onReviewTarget() {
        when (val result = decodeTargetImport(_uiState.value.targetAnswer)) {
            is TargetImportResult.Invalid -> _uiState.update { it.copy(targetIssue = result.issue) }

            is TargetImportResult.Valid -> _uiState.update {
                val kcal = decimalInputText(result.target.dailyKcal, decimalSeparator)
                it.copy(targetReview = TargetReview(result.target, kcal), acceptedTarget = null)
            }
        }
    }

    fun onTargetKcalChange(value: String) =
        _uiState.update { state -> state.copy(targetReview = state.targetReview?.copy(kcal = value, kcalError = null)) }

    fun onDismissTargetReview() = _uiState.update { it.copy(targetReview = null) }

    /**
     * Saves the reviewed number as the daily target and touches no other profile field (SPEC §7).
     * The source stays AI_ESTIMATE only while the number is the AI's own.
     */
    fun onAcceptTarget() {
        val state = _uiState.value
        val review = state.targetReview ?: return
        if (state.isWorking) return
        val kcal = parseDecimalInput(review.kcal)
        val error = if (kcal == null) {
            ValidationIssue.NOT_A_NUMBER
        } else {
            (validateDailyTarget(kcal) as? ValidationResult.Error)?.issue
        }
        if (kcal == null || error != null) {
            _uiState.update { it.copy(targetReview = review.copy(kcalError = error)) }
            return
        }
        val source = checkNotNull(targetSourceAfterEdit(review.estimate.dailyKcal, TargetSource.AI_ESTIMATE, kcal))
        _uiState.update { it.copy(isWorking = true) }
        viewModelScope.launch {
            val saved = profiles.setTarget(kcal, source)
            _uiState.update {
                // Without a profile nothing is saved; the screen then asks for the profile first.
                it.copy(
                    isWorking = false,
                    targetReview = null,
                    acceptedTarget = kcal.takeIf { saved },
                    targetAnswer = if (saved) "" else it.targetAnswer
                )
            }
        }
    }

    companion object {
        fun factory(decimalSeparator: Char) = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MyCatPalApplication).container
                AiAssistantViewModel(container.profileRepository, container.today, decimalSeparator)
            }
        }
    }
}

package com.mycatpal.app.aiimport

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.foodFromPackagingPrompt
import com.mycatpal.app.domain.formatKcal
import com.mycatpal.app.domain.parseDecimalInput
import com.mycatpal.app.domain.targetSourceAfterEdit
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.validationMessage
import java.text.DecimalFormatSymbols
import kotlinx.coroutines.launch

/** Event callbacks of [AiAssistantScreen]. */
data class AiAssistantActions(
    val onBack: () -> Unit = {},
    val onCopyPrompt: () -> Unit = {},
    val onAnswerChange: (String) -> Unit = {},
    val onReview: () -> Unit = {},
    val onOpenProfile: () -> Unit = {},
    val onCopyTargetPrompt: () -> Unit = {},
    val onTargetAnswerChange: (String) -> Unit = {},
    val onReviewTarget: () -> Unit = {},
    val onTargetKcalChange: (String) -> Unit = {},
    val onAcceptTarget: () -> Unit = {},
    val onDismissTargetReview: () -> Unit = {}
)

/** [onReviewFood] receives a validated food as `mycatpal.food` JSON for the food editor. */
@Composable
fun AiAssistantRoute(onBack: () -> Unit, onReviewFood: (String) -> Unit, onOpenProfile: () -> Unit) {
    val separator = DecimalFormatSymbols.getInstance(currentLocale()).decimalSeparator
    val viewModel: AiAssistantViewModel = viewModel(factory = AiAssistantViewModel.factory(separator))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val foodClipLabel = stringResource(R.string.ai_prompt_clip_label)
    val targetClipLabel = stringResource(R.string.ai_target_clip_label)
    val copy: (String, String?) -> Unit = { label, text ->
        if (text != null) scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text))) }
    }
    LaunchedEffect(state.reviewFood) {
        state.reviewFood?.let {
            viewModel.onReviewOpened()
            onReviewFood(it)
        }
    }
    AiAssistantScreen(
        state = state,
        actions = AiAssistantActions(
            onBack = onBack,
            onCopyPrompt = { copy(foodClipLabel, state.foodPrompt) },
            onAnswerChange = viewModel::onAnswerChange,
            onReview = viewModel::onReview,
            onOpenProfile = onOpenProfile,
            onCopyTargetPrompt = { copy(targetClipLabel, state.targetPrompt) },
            onTargetAnswerChange = viewModel::onTargetAnswerChange,
            onReviewTarget = viewModel::onReviewTarget,
            onTargetKcalChange = viewModel::onTargetKcalChange,
            onAcceptTarget = viewModel::onAcceptTarget,
            onDismissTargetReview = viewModel::onDismissTargetReview
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(state: AiAssistantUiState, actions: AiAssistantActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigate_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.ai_disclaimer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FoodSection(state, actions)
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            if (state.isProfileLoaded) TargetSection(state, actions)
        }
    }
}

@Composable
private fun FoodSection(state: AiAssistantUiState, actions: AiAssistantActions) {
    Text(stringResource(R.string.ai_food_title), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(R.string.ai_food_steps), style = MaterialTheme.typography.bodyLarge)
    PromptBox(state.foodPrompt, actions.onCopyPrompt)
    AnswerField(state.answer, actions.onAnswerChange, state.issue?.let { foodIssueMessage(it) })
    Button(onClick = actions.onReview, enabled = state.answer.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.ai_review_food))
    }
}

@Composable
private fun TargetSection(state: AiAssistantUiState, actions: AiAssistantActions) {
    Text(stringResource(R.string.ai_target_title), style = MaterialTheme.typography.titleMedium)
    val prompt = state.targetPrompt
    if (prompt == null) {
        Text(stringResource(R.string.ai_target_needs_profile), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = actions.onOpenProfile, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ai_open_profile))
        }
        return
    }
    Text(stringResource(R.string.ai_target_steps), style = MaterialTheme.typography.bodyLarge)
    PromptBox(prompt, actions.onCopyTargetPrompt)
    AnswerField(state.targetAnswer, actions.onTargetAnswerChange, state.targetIssue?.let { targetIssueMessage(it) })
    Button(
        onClick = actions.onReviewTarget,
        enabled = state.targetAnswer.isNotBlank() && state.targetReview == null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(R.string.ai_review_target))
    }
    state.targetReview?.let { TargetReviewCard(it, state.isWorking, actions) }
    state.acceptedTarget?.let {
        Text(
            text = stringResource(R.string.ai_target_accepted, formatKcal(it, currentLocale())),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.scrollIntoViewWhenShown()
        )
    }
}

/** The estimate as plain text, with the number editable before it is set as the target. */
@Composable
private fun TargetReviewCard(review: TargetReview, isWorking: Boolean, actions: AiAssistantActions) {
    val locale = currentLocale()
    val estimate = review.estimate
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .scrollIntoViewWhenShown()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.ai_target_review_title), style = MaterialTheme.typography.titleMedium)
            val edited = parseDecimalInput(review.kcal)?.let {
                targetSourceAfterEdit(estimate.dailyKcal, TargetSource.AI_ESTIMATE, it) == TargetSource.MANUAL
            } == true
            OutlinedTextField(
                value = review.kcal,
                onValueChange = actions.onTargetKcalChange,
                label = { Text(stringResource(R.string.ai_target_kcal_label)) },
                isError = review.kcalError != null,
                supportingText = when {
                    review.kcalError != null -> {
                        { Text(validationMessage(review.kcalError, FoodUnit.G)) }
                    }

                    edited -> {
                        { Text(stringResource(R.string.ai_target_edited_hint)) }
                    }

                    else -> null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            val low = estimate.rangeLow?.let { formatKcal(it, locale) }
            val high = estimate.rangeHigh?.let { formatKcal(it, locale) }
            val range = when {
                low != null && high != null -> stringResource(R.string.ai_target_range, low, high)
                low != null -> stringResource(R.string.ai_target_range_low, low)
                high != null -> stringResource(R.string.ai_target_range_high, high)
                else -> null
            }
            range?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (estimate.assumptions.isNotEmpty()) {
                Text(stringResource(R.string.ai_target_assumptions), style = MaterialTheme.typography.labelLarge)
                estimate.assumptions.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
            }
            estimate.caveats?.takeIf { it.isNotBlank() }?.let {
                Text(stringResource(R.string.ai_target_caveats), style = MaterialTheme.typography.labelLarge)
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                text = stringResource(R.string.ai_target_vet_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = actions.onDismissTargetReview) { Text(stringResource(R.string.dialog_cancel)) }
                Button(onClick = actions.onAcceptTarget, enabled = !isWorking) {
                    Text(stringResource(R.string.ai_target_accept))
                }
            }
        }
    }
}

/**
 * Scrolls the screen so this element is visible when it first appears: the target review and the
 * saved message open below the button, often outside the visible part of the screen.
 */
@Composable
private fun Modifier.scrollIntoViewWhenShown(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(requester) {
        withFrameNanos { } // wait until the new element is laid out
        requester.bringIntoView()
    }
    return bringIntoViewRequester(requester)
}

@Composable
private fun PromptBox(prompt: String, onCopy: () -> Unit) {
    Text(stringResource(R.string.ai_prompt_label), style = MaterialTheme.typography.labelLarge)
    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = prompt,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(12.dp)
        )
    }
    OutlinedButton(onClick = onCopy, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.ai_copy_prompt))
    }
}

@Composable
private fun AnswerField(value: String, onValueChange: (String) -> Unit, error: String?) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.ai_answer_label)) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
    )
}

@Composable
private fun foodIssueMessage(issue: FoodImportIssue): String = when (issue.kind) {
    FoodImportIssue.Kind.NOT_JSON -> stringResource(R.string.ai_error_not_json)

    FoodImportIssue.Kind.UNKNOWN_SCHEMA -> stringResource(R.string.ai_error_schema)

    FoodImportIssue.Kind.UNSUPPORTED_VERSION -> stringResource(R.string.ai_error_version)

    FoodImportIssue.Kind.WRONG_FIELDS -> stringResource(R.string.ai_error_fields)

    FoodImportIssue.Kind.CONTRADICTORY_ENERGY -> stringResource(R.string.ai_error_contradictory)

    FoodImportIssue.Kind.UNKNOWN_UNIT -> stringResource(R.string.ai_error_unit)

    FoodImportIssue.Kind.BLANK_NAME -> stringResource(R.string.ai_error_name)

    FoodImportIssue.Kind.INVALID_ENERGY -> stringResource(
        R.string.ai_error_energy,
        validationMessage(checkNotNull(issue.energyIssue), checkNotNull(issue.unit))
    )
}

@Composable
private fun targetIssueMessage(issue: TargetImportIssue): String = when (issue.kind) {
    TargetImportIssue.Kind.NOT_JSON -> stringResource(R.string.ai_error_not_json)

    TargetImportIssue.Kind.UNKNOWN_SCHEMA -> stringResource(R.string.ai_target_error_schema)

    TargetImportIssue.Kind.UNSUPPORTED_VERSION -> stringResource(R.string.ai_target_error_version)

    TargetImportIssue.Kind.WRONG_FIELDS -> stringResource(R.string.ai_error_fields)

    TargetImportIssue.Kind.INVALID_ESTIMATE -> stringResource(
        R.string.ai_target_error_estimate,
        validationMessage(checkNotNull(issue.estimateIssue), FoodUnit.G)
    )

    TargetImportIssue.Kind.INVALID_RANGE -> stringResource(R.string.ai_target_error_range)

    TargetImportIssue.Kind.CONTRADICTORY_RANGE -> stringResource(R.string.ai_target_error_contradictory)
}

@Preview(showBackground = true, heightDp = 1800)
@Composable
private fun AiAssistantScreenPreview() {
    MyCatPalTheme {
        AiAssistantScreen(
            state = AiAssistantUiState(
                foodPrompt = foodFromPackagingPrompt(),
                answer = "{\"schema\":\"mycatpal.food\",\"version\":2}",
                issue = FoodImportIssue(FoodImportIssue.Kind.UNSUPPORTED_VERSION),
                isProfileLoaded = true,
                targetPrompt = "Estimate the daily energy need of my cat …",
                targetAnswer = "{…}",
                targetReview = TargetReview(
                    estimate = TargetImport(231.5, 210.0, 250.0, listOf("RER × 1.2 for a neutered adult"), "Ask a vet"),
                    kcal = "231.5"
                )
            ),
            actions = AiAssistantActions()
        )
    }
}

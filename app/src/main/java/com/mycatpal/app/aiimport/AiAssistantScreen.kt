package com.mycatpal.app.aiimport

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.foodFromPackagingPrompt
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.validationMessage
import kotlinx.coroutines.launch

/** Event callbacks of [AiAssistantScreen]. */
data class AiAssistantActions(
    val onBack: () -> Unit = {},
    val onCopyPrompt: () -> Unit = {},
    val onAnswerChange: (String) -> Unit = {},
    val onReview: () -> Unit = {}
)

/** [onReviewFood] receives a validated food as `mycatpal.food` JSON for the food editor. */
@Composable
fun AiAssistantRoute(
    onBack: () -> Unit,
    onReviewFood: (String) -> Unit,
    viewModel: AiAssistantViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val clipLabel = stringResource(R.string.ai_prompt_clip_label)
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
            onCopyPrompt = {
                scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(clipLabel, state.foodPrompt))) }
            },
            onAnswerChange = viewModel::onAnswerChange,
            onReview = viewModel::onReview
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
            Text(stringResource(R.string.ai_food_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ai_food_steps), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.ai_prompt_label), style = MaterialTheme.typography.labelLarge)
            Surface(
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.foodPrompt,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(12.dp)
                )
            }
            OutlinedButton(onClick = actions.onCopyPrompt, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ai_copy_prompt))
            }
            OutlinedTextField(
                value = state.answer,
                onValueChange = actions.onAnswerChange,
                label = { Text(stringResource(R.string.ai_answer_label)) },
                isError = state.issue != null,
                supportingText = state.issue?.let { issue -> { Text(issueMessage(issue)) } },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp)
            )
            Button(
                onClick = actions.onReview,
                enabled = state.answer.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.ai_review_food))
            }
        }
    }
}

@Composable
private fun issueMessage(issue: FoodImportIssue): String = when (issue.kind) {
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

@Preview(showBackground = true)
@Composable
private fun AiAssistantScreenPreview() {
    MyCatPalTheme {
        AiAssistantScreen(
            state = AiAssistantUiState(
                foodPrompt = foodFromPackagingPrompt(),
                answer = "{\"schema\":\"mycatpal.food\",\"version\":2}",
                issue = FoodImportIssue(FoodImportIssue.Kind.UNSUPPORTED_VERSION)
            ),
            actions = AiAssistantActions()
        )
    }
}

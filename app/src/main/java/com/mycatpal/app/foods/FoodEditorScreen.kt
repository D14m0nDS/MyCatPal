package com.mycatpal.app.foods

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.ui.FoodImage
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.unitLabel
import com.mycatpal.app.ui.validationMessage
import java.text.DecimalFormatSymbols

/** Event callbacks of [FoodEditorScreen]. */
data class FoodEditorActions(
    val onBack: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onBrandChange: (String) -> Unit = {},
    val onUnitChange: (FoodUnit) -> Unit = {},
    val onEnergyChange: (String) -> Unit = {},
    val onNotesChange: (String) -> Unit = {},
    val onPickImage: () -> Unit = {},
    val onRemoveImage: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onConfirmWarning: () -> Unit = {},
    val onDismissWarning: () -> Unit = {},
    val onToggleArchived: () -> Unit = {},
    val onDeleteRequest: () -> Unit = {},
    val onDeleteConfirm: () -> Unit = {},
    val onDeleteDismiss: () -> Unit = {},
    val onLoggedArchive: () -> Unit = {},
    val onLoggedDismiss: () -> Unit = {}
)

/** [onDone] runs after a save or delete; [onBack] when the user leaves without saving. */
@Composable
fun FoodEditorRoute(onDone: () -> Unit, onBack: () -> Unit = onDone) {
    val separator = DecimalFormatSymbols.getInstance(currentLocale()).decimalSeparator
    val viewModel: FoodEditorViewModel = viewModel(factory = FoodEditorViewModel.factory(separator))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { viewModel.onImagePicked(it.toString()) }
    }
    FoodEditorScreen(
        state = state,
        actions = FoodEditorActions(
            onBack = onBack,
            onNameChange = viewModel::onNameChange,
            onBrandChange = viewModel::onBrandChange,
            onUnitChange = viewModel::onUnitChange,
            onEnergyChange = viewModel::onEnergyChange,
            onNotesChange = viewModel::onNotesChange,
            onPickImage = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onRemoveImage = viewModel::onRemoveImage,
            onSave = viewModel::onSave,
            onConfirmWarning = viewModel::onConfirmWarning,
            onDismissWarning = viewModel::onDismissWarning,
            onToggleArchived = viewModel::onToggleArchived,
            onDeleteRequest = viewModel::onDeleteRequest,
            onDeleteConfirm = viewModel::onDeleteConfirm,
            onDeleteDismiss = viewModel::onDeleteDismiss,
            onLoggedArchive = viewModel::onLoggedArchive,
            onLoggedDismiss = viewModel::onLoggedDismiss
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodEditorScreen(state: FoodEditorUiState, actions: FoodEditorActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    val title = when {
                        state.isEditing -> R.string.edit_food_title
                        state.isAiReview -> R.string.ai_review_title
                        else -> R.string.add_food_title
                    }
                    Text(stringResource(title))
                },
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
        if (state.isLoading) return@Scaffold
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (state.archived) {
                Text(
                    text = stringResource(R.string.food_archived_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.isAiReview) {
                Text(
                    text = stringResource(R.string.ai_review_notice),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FoodFields(state, actions)
            // Packaging images are never part of the AI flow (SPEC §3.6); one can be added later.
            if (!state.isAiReview) PackagingImage(state, actions)
            Button(onClick = actions.onSave, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_food_save))
            }
            if (state.isEditing) {
                OutlinedButton(
                    onClick = actions.onToggleArchived,
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(if (state.archived) R.string.food_unarchive else R.string.food_archive))
                }
                TextButton(
                    onClick = actions.onDeleteRequest,
                    enabled = !state.isWorking,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.food_delete))
                }
            }
        }
    }

    state.pendingWarning?.let { warning ->
        AlertDialog(
            onDismissRequest = actions.onDismissWarning,
            title = { Text(stringResource(R.string.warning_energy_title)) },
            text = { Text(validationMessage(warning, state.unit)) },
            confirmButton = {
                TextButton(onClick = actions.onConfirmWarning) { Text(stringResource(R.string.warning_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissWarning) { Text(stringResource(R.string.warning_dismiss)) }
            }
        )
    }

    if (state.showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = actions.onDeleteDismiss,
            title = { Text(stringResource(R.string.delete_food_title)) },
            text = { Text(stringResource(R.string.delete_food_text, state.name.trim())) },
            confirmButton = {
                TextButton(
                    onClick = actions.onDeleteConfirm,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.food_delete)) }
            },
            dismissButton = {
                TextButton(onClick = actions.onDeleteDismiss) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }

    state.loggedEntryCount?.let { count ->
        AlertDialog(
            onDismissRequest = actions.onLoggedDismiss,
            title = { Text(stringResource(R.string.food_logged_title)) },
            text = {
                Text(
                    pluralStringResource(
                        if (state.archived) R.plurals.food_logged_text_archived else R.plurals.food_logged_text,
                        count,
                        count
                    )
                )
            },
            confirmButton = {
                if (state.archived) {
                    TextButton(onClick = actions.onLoggedDismiss) { Text(stringResource(R.string.dialog_ok)) }
                } else {
                    TextButton(onClick = actions.onLoggedArchive) { Text(stringResource(R.string.food_archive)) }
                }
            },
            dismissButton = if (state.archived) {
                null
            } else {
                { TextButton(onClick = actions.onLoggedDismiss) { Text(stringResource(R.string.dialog_cancel)) } }
            }
        )
    }
}

@Composable
private fun FoodFields(state: FoodEditorUiState, actions: FoodEditorActions) {
    OutlinedTextField(
        value = state.name,
        onValueChange = actions.onNameChange,
        label = { Text(stringResource(R.string.add_food_name)) },
        isError = state.nameError != null,
        supportingText = state.nameError?.let { { Text(validationMessage(it, state.unit)) } },
        singleLine = true,
        keyboardOptions = textKeyboard,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = state.brand,
        onValueChange = actions.onBrandChange,
        label = { Text(stringResource(R.string.add_food_brand)) },
        singleLine = true,
        keyboardOptions = textKeyboard,
        modifier = Modifier.fillMaxWidth()
    )
    Text(stringResource(R.string.add_food_unit), style = MaterialTheme.typography.labelLarge)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        FoodUnit.entries.forEachIndexed { index, unit ->
            SegmentedButton(
                selected = state.unit == unit,
                onClick = { actions.onUnitChange(unit) },
                shape = SegmentedButtonDefaults.itemShape(index, FoodUnit.entries.size)
            ) { Text(unitLabel(unit)) }
        }
    }
    if (state.isEditing) {
        Text(
            text = stringResource(R.string.edit_food_unit_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    OutlinedTextField(
        value = state.energy,
        onValueChange = actions.onEnergyChange,
        label = { Text(energyLabel(state.unit)) },
        isError = state.energyError != null,
        supportingText = {
            Text(
                state.energyError?.let { validationMessage(it, state.unit) }
                    ?: stringResource(R.string.add_food_energy_hint)
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = state.notes,
        onValueChange = actions.onNotesChange,
        label = { Text(stringResource(R.string.add_food_notes)) },
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth()
    )
}

private val textKeyboard =
    KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)

@Composable
private fun energyLabel(unit: FoodUnit): String = when (unit) {
    FoodUnit.G -> stringResource(R.string.add_food_energy_g)
    FoodUnit.ML -> stringResource(R.string.add_food_energy_ml)
    FoodUnit.PIECE -> stringResource(R.string.add_food_energy_piece)
}

@Preview(showBackground = true)
@Composable
private fun AddFoodPreview() {
    MyCatPalTheme {
        FoodEditorScreen(
            state = FoodEditorUiState(
                name = "Treats",
                unit = FoodUnit.PIECE,
                energy = "600",
                energyError = ValidationIssue.ENERGY_TOO_HIGH
            ),
            actions = FoodEditorActions()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EditArchivedFoodPreview() {
    MyCatPalTheme {
        FoodEditorScreen(
            state = FoodEditorUiState(isEditing = true, name = "Old food", energy = "85", archived = true),
            actions = FoodEditorActions()
        )
    }
}

/** Packaging photo (SPEC §3, §8): thumbnail with add / replace / remove. */
@Composable
private fun PackagingImage(state: FoodEditorUiState, actions: FoodEditorActions) {
    Text(stringResource(R.string.food_image_label), style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            state.isImageLoading -> CircularProgressIndicator(modifier = Modifier.size(IMAGE_SIZE))

            state.imagePath != null -> FoodImage(
                path = state.imagePath,
                contentDescription = stringResource(R.string.food_image_description),
                size = IMAGE_SIZE
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(onClick = actions.onPickImage, enabled = !state.isWorking) {
                Text(
                    stringResource(
                        if (state.imagePath ==
                            null
                        ) {
                            R.string.food_image_add
                        } else {
                            R.string.food_image_replace
                        }
                    )
                )
            }
            if (state.imagePath != null) {
                TextButton(onClick = actions.onRemoveImage, enabled = !state.isWorking) {
                    Text(stringResource(R.string.food_image_remove))
                }
            }
        }
    }
    if (state.imageFailed) {
        Text(
            text = stringResource(R.string.food_image_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

private val IMAGE_SIZE = 96.dp

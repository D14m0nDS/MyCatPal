package com.mycatpal.app.foods

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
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
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.unitLabel
import com.mycatpal.app.ui.validationMessage

@Composable
fun AddFoodRoute(onDone: () -> Unit, viewModel: AddFoodViewModel = viewModel(factory = AddFoodViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isSaved) { if (state.isSaved) onDone() }
    AddFoodScreen(
        state = state,
        onBack = onDone,
        onNameChange = viewModel::onNameChange,
        onBrandChange = viewModel::onBrandChange,
        onUnitChange = viewModel::onUnitChange,
        onEnergyChange = viewModel::onEnergyChange,
        onNotesChange = viewModel::onNotesChange,
        onSave = viewModel::onSave,
        onConfirmWarning = viewModel::onConfirmWarning,
        onDismissWarning = viewModel::onDismissWarning
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodScreen(
    state: AddFoodUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onBrandChange: (String) -> Unit,
    onUnitChange: (FoodUnit) -> Unit,
    onEnergyChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit,
    onConfirmWarning: () -> Unit,
    onDismissWarning: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_food_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
            OutlinedTextField(
                value = state.name,
                onValueChange = onNameChange,
                label = { Text(stringResource(R.string.add_food_name)) },
                isError = state.nameError != null,
                supportingText = state.nameError?.let { { Text(validationMessage(it, state.unit)) } },
                singleLine = true,
                keyboardOptions = textKeyboard,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.brand,
                onValueChange = onBrandChange,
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
                        onClick = { onUnitChange(unit) },
                        shape = SegmentedButtonDefaults.itemShape(index, FoodUnit.entries.size)
                    ) { Text(unitLabel(unit)) }
                }
            }
            OutlinedTextField(
                value = state.energy,
                onValueChange = onEnergyChange,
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
                onValueChange = onNotesChange,
                label = { Text(stringResource(R.string.add_food_notes)) },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = onSave, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_food_save))
            }
        }
    }

    state.pendingWarning?.let { warning ->
        AlertDialog(
            onDismissRequest = onDismissWarning,
            title = { Text(stringResource(R.string.warning_energy_title)) },
            text = { Text(validationMessage(warning, state.unit)) },
            confirmButton = {
                TextButton(onClick = onConfirmWarning) { Text(stringResource(R.string.warning_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = onDismissWarning) { Text(stringResource(R.string.warning_dismiss)) }
            }
        )
    }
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
private fun AddFoodScreenPreview() {
    MyCatPalTheme {
        AddFoodScreen(
            state = AddFoodUiState(
                name = "Treats",
                unit = FoodUnit.PIECE,
                energy = "600",
                energyError = ValidationIssue.ENERGY_TOO_HIGH
            ),
            onBack = {},
            onNameChange = {},
            onBrandChange = {},
            onUnitChange = {},
            onEnergyChange = {},
            onNotesChange = {},
            onSave = {},
            onConfirmWarning = {},
            onDismissWarning = {}
        )
    }
}

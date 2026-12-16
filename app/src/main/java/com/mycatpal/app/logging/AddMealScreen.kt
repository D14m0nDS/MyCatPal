package com.mycatpal.app.logging

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.formatKcal
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.energyDensityText
import com.mycatpal.app.ui.mediumDateText
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.unitLabel
import com.mycatpal.app.ui.validationMessage
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Event callbacks of [AddMealScreen]. */
data class AddMealActions(
    val onBack: () -> Unit = {},
    val onFoodSelect: (Food) -> Unit = {},
    val onAmountChange: (String) -> Unit = {},
    val onDateChange: (LocalDate) -> Unit = {},
    val onSave: () -> Unit = {}
)

@Composable
fun AddMealRoute(onDone: () -> Unit, viewModel: AddMealViewModel = viewModel(factory = AddMealViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    AddMealScreen(
        state = state,
        actions = AddMealActions(
            onBack = onDone,
            onFoodSelect = viewModel::onFoodSelect,
            onAmountChange = viewModel::onAmountChange,
            onDateChange = viewModel::onDateChange,
            onSave = viewModel::onSave
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMealScreen(state: AddMealUiState, actions: AddMealActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_meal_title)) },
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
            if (!state.isLoadingFoods && state.foods.isEmpty()) {
                Text(stringResource(R.string.add_meal_no_foods), style = MaterialTheme.typography.bodyLarge)
                return@Column
            }
            FoodPicker(state, actions.onFoodSelect)
            AmountField(state, actions.onAmountChange)
            state.previewKcal?.let {
                Text(
                    text = stringResource(R.string.kcal_value, formatKcal(it, currentLocale())),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            DateField(state, actions.onDateChange)
            Button(onClick = actions.onSave, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.add_food_save))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPicker(state: AddMealUiState, onFoodSelect: (Food) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = state.selectedFood?.name.orEmpty(),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.add_meal_food)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            isError = state.foodError != null,
            supportingText = state.foodError?.let { { Text(validationMessage(it, FoodUnit.G)) } },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            state.foods.forEach { food ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(food.name)
                            food.energyKcal?.let {
                                Text(
                                    text = energyDensityText(food.unit, it),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    onClick = {
                        onFoodSelect(food)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AmountField(state: AddMealUiState, onAmountChange: (String) -> Unit) {
    val food = state.selectedFood
    OutlinedTextField(
        value = state.amount,
        onValueChange = onAmountChange,
        label = {
            Text(
                if (food == null) {
                    stringResource(R.string.add_meal_amount)
                } else {
                    stringResource(R.string.add_meal_amount_in_unit, unitLabel(food.unit))
                }
            )
        },
        suffix = food?.let { { Text(unitLabel(it.unit)) } },
        isError = state.amountError != null,
        supportingText = state.amountError?.let { { Text(validationMessage(it, food?.unit ?: FoodUnit.G)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(state: AddMealUiState, onDateChange: (LocalDate) -> Unit) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.add_meal_date), style = MaterialTheme.typography.labelLarge)
        OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
            Text(mediumDateText(state.date))
        }
        state.dateError?.let {
            Text(
                text = validationMessage(it, FoodUnit.G),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    if (!showPicker) return
    val maxMillis = state.maxDate.toUtcMillis()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = state.date.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= maxMillis

            override fun isSelectableYear(year: Int) = year <= state.maxDate.year
        }
    )
    DatePickerDialog(
        onDismissRequest = { showPicker = false },
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { onDateChange(it.toUtcLocalDate()) }
                    showPicker = false
                }
            ) { Text(stringResource(R.string.dialog_ok)) }
        },
        dismissButton = {
            TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.dialog_cancel)) }
        }
    ) {
        DatePicker(state = pickerState)
    }
}

/** Material's DatePicker works with UTC midnight milliseconds. */
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Preview(showBackground = true)
@Composable
private fun AddMealScreenPreview() {
    val food = Food(1, "Wet food chicken", null, FoodUnit.G, 85.0, null, archived = false)
    val date = LocalDate.of(2026, 12, 16)
    MyCatPalTheme {
        AddMealScreen(
            state = AddMealUiState(
                foods = listOf(food),
                isLoadingFoods = false,
                selectedFood = food,
                amount = "50",
                previewKcal = 42.5,
                date = date,
                maxDate = date
            ),
            actions = AddMealActions()
        )
    }
}

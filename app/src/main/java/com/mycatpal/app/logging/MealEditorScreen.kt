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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.OutlinedCard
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
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.formatDecimal
import com.mycatpal.app.domain.formatKcal
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.energyDensityText
import com.mycatpal.app.ui.mediumDateText
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.unitLabel
import com.mycatpal.app.ui.validationMessage
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Event callbacks of [MealEditorScreen]. */
data class MealEditorActions(
    val onBack: () -> Unit = {},
    val onFoodQueryChange: (String) -> Unit = {},
    val onFoodSelect: (Food) -> Unit = {},
    val onChangeFood: () -> Unit = {},
    val onKeepFood: () -> Unit = {},
    val onAmountChange: (String) -> Unit = {},
    val onDateChange: (LocalDate) -> Unit = {},
    val onSave: () -> Unit = {},
    val onDeleteRequest: () -> Unit = {},
    val onDeleteConfirm: () -> Unit = {},
    val onDeleteDismiss: () -> Unit = {}
)

@Composable
fun MealEditorRoute(onDone: () -> Unit) {
    val locale = currentLocale()
    val separator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    val viewModel: MealEditorViewModel = viewModel(factory = MealEditorViewModel.factory(separator, locale))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    MealEditorScreen(
        state = state,
        actions = MealEditorActions(
            onBack = onDone,
            onFoodQueryChange = viewModel::onFoodQueryChange,
            onFoodSelect = viewModel::onFoodSelect,
            onChangeFood = viewModel::onChangeFood,
            onKeepFood = viewModel::onKeepFood,
            onAmountChange = viewModel::onAmountChange,
            onDateChange = viewModel::onDateChange,
            onSave = viewModel::onSave,
            onDeleteRequest = viewModel::onDeleteRequest,
            onDeleteConfirm = viewModel::onDeleteConfirm,
            onDeleteDismiss = viewModel::onDeleteDismiss
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealEditorScreen(state: MealEditorUiState, actions: MealEditorActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (state.isEditing) R.string.edit_meal_title else R.string.add_meal_title))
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
            val entry = state.entry
            when {
                entry != null && !state.isChangingFood -> LoggedFoodCard(entry, actions.onChangeFood)

                !state.isLoadingFoods && state.foods.isEmpty() && !state.isEditing -> {
                    Text(stringResource(R.string.add_meal_no_foods), style = MaterialTheme.typography.bodyLarge)
                    return@Column
                }

                else -> {
                    FoodPicker(state, actions)
                    if (entry != null) {
                        Text(
                            text = stringResource(R.string.meal_change_food_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = actions.onKeepFood) {
                            Text(stringResource(R.string.meal_keep_food, entry.foodName))
                        }
                    }
                }
            }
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
            if (state.isEditing) {
                TextButton(
                    onClick = actions.onDeleteRequest,
                    enabled = !state.isWorking,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.meal_delete))
                }
            }
        }
    }

    val entry = state.entry
    if (state.showDeleteConfirmation && entry != null) {
        val locale = currentLocale()
        AlertDialog(
            onDismissRequest = actions.onDeleteDismiss,
            title = { Text(stringResource(R.string.delete_meal_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.delete_meal_text,
                        entry.foodName,
                        stringResource(
                            R.string.amount_with_unit,
                            formatDecimal(entry.amount, locale),
                            unitLabel(entry.unit)
                        )
                    )
                )
            },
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
}

/** The entry's own food and frozen kcal; amount and date edits keep using them. */
@Composable
private fun LoggedFoodCard(entry: MealEntry, onChangeFood: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.add_meal_food), style = MaterialTheme.typography.labelLarge)
            Text(entry.foodName, style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(
                    R.string.meal_logged_density,
                    energyDensityText(entry.unit, entry.energyDensity)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = onChangeFood) { Text(stringResource(R.string.meal_change_food)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPicker(state: MealEditorUiState, actions: MealEditorActions) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = state.foodQuery,
            onValueChange = {
                actions.onFoodQueryChange(it)
                expanded = true
            },
            singleLine = true,
            label = { Text(stringResource(R.string.add_meal_food)) },
            placeholder = { Text(stringResource(R.string.meal_search_hint)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            isError = state.foodError != null,
            supportingText = state.foodError?.let { { Text(validationMessage(it, FoodUnit.G)) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (state.visibleFoods.isEmpty()) {
                DropdownMenuItem(text = { Text(stringResource(R.string.meal_no_match)) }, onClick = {}, enabled = false)
            }
            state.visibleFoods.forEach { food ->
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
                        actions.onFoodSelect(food)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AmountField(state: MealEditorUiState, onAmountChange: (String) -> Unit) {
    val unit = state.unit
    OutlinedTextField(
        value = state.amount,
        onValueChange = onAmountChange,
        label = {
            Text(
                if (unit == null) {
                    stringResource(R.string.add_meal_amount)
                } else {
                    stringResource(R.string.add_meal_amount_in_unit, unitLabel(unit))
                }
            )
        },
        suffix = unit?.let { { Text(unitLabel(it)) } },
        isError = state.amountError != null,
        supportingText = state.amountError?.let { { Text(validationMessage(it, unit ?: FoodUnit.G)) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(state: MealEditorUiState, onDateChange: (LocalDate) -> Unit) {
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
private fun AddMealPreview() {
    val food = Food(1, "Wet food chicken", null, FoodUnit.G, 85.0, null, archived = false)
    val date = LocalDate.of(2026, 12, 16)
    MyCatPalTheme {
        MealEditorScreen(
            state = MealEditorUiState(
                foods = listOf(food),
                isLoadingFoods = false,
                foodQuery = food.name,
                visibleFoods = listOf(food),
                selectedFood = food,
                amount = "50",
                previewKcal = 42.5,
                date = date,
                maxDate = date
            ),
            actions = MealEditorActions()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun EditMealPreview() {
    val date = LocalDate.of(2026, 12, 15)
    val entry = MealEntry(7, date, 1, "Wet food chicken", 80.0, FoodUnit.G, 50.0, 40.0)
    MyCatPalTheme {
        MealEditorScreen(
            state = MealEditorUiState(
                isEditing = true,
                isLoadingFoods = false,
                entry = entry,
                amount = "50",
                previewKcal = 40.0,
                date = date,
                maxDate = date.plusDays(1)
            ),
            actions = MealEditorActions()
        )
    }
}

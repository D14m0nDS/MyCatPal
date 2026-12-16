package com.mycatpal.app.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.mediumDateText
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.validationMessage
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Event callbacks of [ProfileScreen]. */
data class ProfileActions(
    val onBack: () -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    val onBirthDateChange: (LocalDate?) -> Unit = {},
    val onWeightChange: (String) -> Unit = {},
    val onNeuteredChange: (Neutered?) -> Unit = {},
    val onActivityLevelChange: (ActivityLevel?) -> Unit = {},
    val onNotesChange: (String) -> Unit = {},
    val onTargetChange: (String) -> Unit = {},
    val onSave: () -> Unit = {}
)

@Composable
fun ProfileRoute(onDone: () -> Unit) {
    val separator = DecimalFormatSymbols.getInstance(currentLocale()).decimalSeparator
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(separator))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isDone) { if (state.isDone) onDone() }
    ProfileScreen(
        state = state,
        actions = ProfileActions(
            onBack = onDone,
            onNameChange = viewModel::onNameChange,
            onBirthDateChange = viewModel::onBirthDateChange,
            onWeightChange = viewModel::onWeightChange,
            onNeuteredChange = viewModel::onNeuteredChange,
            onActivityLevelChange = viewModel::onActivityLevelChange,
            onNotesChange = viewModel::onNotesChange,
            onTargetChange = viewModel::onTargetChange,
            onSave = viewModel::onSave
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(state: ProfileUiState, actions: ProfileActions, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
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
            OutlinedTextField(
                value = state.name,
                onValueChange = actions.onNameChange,
                label = { Text(stringResource(R.string.profile_name)) },
                isError = state.nameError != null,
                supportingText = state.nameError?.let { { Text(profileMessage(it)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
            TargetField(state, actions.onTargetChange)
            BirthDateField(state, actions.onBirthDateChange)
            OutlinedTextField(
                value = state.weight,
                onValueChange = actions.onWeightChange,
                label = { Text(stringResource(R.string.profile_weight)) },
                isError = state.weightError != null,
                supportingText = state.weightError?.let { { Text(profileMessage(it)) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            ChoiceRow(
                label = stringResource(R.string.profile_neutered),
                options = Neutered.entries,
                selected = state.neutered,
                optionLabel = { neuteredLabel(it) },
                onSelect = actions.onNeuteredChange
            )
            ChoiceRow(
                label = stringResource(R.string.profile_activity),
                options = ActivityLevel.entries,
                selected = state.activityLevel,
                optionLabel = { activityLabel(it) },
                onSelect = actions.onActivityLevelChange
            )
            Text(
                text = stringResource(R.string.profile_choice_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = state.notes,
                onValueChange = actions.onNotesChange,
                label = { Text(stringResource(R.string.profile_notes)) },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
            Button(onClick = actions.onSave, enabled = !state.isWorking, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.profile_save))
            }
        }
    }
}

@Composable
private fun TargetField(state: ProfileUiState, onTargetChange: (String) -> Unit) {
    val support = when {
        state.targetError != null -> profileMessage(state.targetError)
        state.targetSource == TargetSource.MANUAL -> stringResource(R.string.profile_target_source_manual)
        state.targetSource == TargetSource.AI_ESTIMATE -> stringResource(R.string.profile_target_source_ai)
        else -> stringResource(R.string.profile_target_hint)
    }
    OutlinedTextField(
        value = state.target,
        onValueChange = onTargetChange,
        label = { Text(stringResource(R.string.profile_target)) },
        isError = state.targetError != null,
        supportingText = { Text(support) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(state: ProfileUiState, onBirthDateChange: (LocalDate?) -> Unit) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.profile_birth_date), style = MaterialTheme.typography.labelLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) {
                Text(state.birthDate?.let { mediumDateText(it) } ?: stringResource(R.string.profile_birth_date_not_set))
            }
            if (state.birthDate != null) {
                TextButton(onClick = { onBirthDateChange(null) }) { Text(stringResource(R.string.profile_clear)) }
            }
        }
        state.birthDateError?.let {
            Text(
                text = profileMessage(it),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
    if (!showPicker) return
    val maxMillis = state.maxBirthDate.toUtcMillis()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = state.birthDate?.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= maxMillis

            override fun isSelectableYear(year: Int) = year <= state.maxBirthDate.year
        }
    )
    DatePickerDialog(
        onDismissRequest = { showPicker = false },
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { onBirthDateChange(it.toUtcLocalDate()) }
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

/** Optional single choice: tapping the selected option clears it. */
@Composable
private fun <T> ChoiceRow(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: @Composable (T) -> String,
    onSelect: (T?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selected
                SegmentedButton(
                    selected = isSelected,
                    onClick = { onSelect(if (isSelected) null else option) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size)
                ) {
                    Text(optionLabel(option))
                }
            }
        }
    }
}

@Composable
private fun neuteredLabel(value: Neutered): String = when (value) {
    Neutered.YES -> stringResource(R.string.profile_neutered_yes)
    Neutered.NO -> stringResource(R.string.profile_neutered_no)
    Neutered.UNKNOWN -> stringResource(R.string.profile_neutered_unknown)
}

@Composable
private fun activityLabel(value: ActivityLevel): String = when (value) {
    ActivityLevel.LOW -> stringResource(R.string.profile_activity_low)
    ActivityLevel.NORMAL -> stringResource(R.string.profile_activity_normal)
    ActivityLevel.HIGH -> stringResource(R.string.profile_activity_high)
}

/** Profile fields never raise energy issues; a future date here is a birth date. */
@Composable
private fun profileMessage(issue: ValidationIssue): String = when (issue) {
    ValidationIssue.FUTURE_DATE -> stringResource(R.string.error_birth_date_future)
    else -> validationMessage(issue, FoodUnit.G)
}

/** Material's DatePicker works with UTC midnight milliseconds. */
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    MyCatPalTheme {
        ProfileScreen(
            state = ProfileUiState(
                isLoading = false,
                name = "Mia",
                birthDate = LocalDate.of(2022, 4, 3),
                maxBirthDate = LocalDate.of(2026, 12, 16),
                weight = "4.2",
                neutered = Neutered.YES,
                activityLevel = ActivityLevel.NORMAL,
                target = "230",
                storedTarget = 230.0,
                storedTargetSource = TargetSource.AI_ESTIMATE
            ),
            actions = ProfileActions()
        )
    }
}

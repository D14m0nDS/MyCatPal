package com.mycatpal.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.mycatpal.app.R
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.ValidationIssue
import com.mycatpal.app.domain.energyLimits
import com.mycatpal.app.domain.formatDecimal
import java.util.Locale

/** Locale of the current (per-app) configuration, for number formatting. */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** e.g. "350 kcal / 100 g" or "2.5 kcal / piece". */
@Composable
@ReadOnlyComposable
fun energyDensityText(unit: FoodUnit, energyKcal: Double): String {
    val value = formatDecimal(energyKcal, currentLocale())
    return when (unit) {
        FoodUnit.G -> stringResource(R.string.food_energy_per_100g, value)
        FoodUnit.ML -> stringResource(R.string.food_energy_per_100ml, value)
        FoodUnit.PIECE -> stringResource(R.string.food_energy_per_piece, value)
    }
}

@Composable
@ReadOnlyComposable
fun unitLabel(unit: FoodUnit): String = when (unit) {
    FoodUnit.G -> stringResource(R.string.unit_g)
    FoodUnit.ML -> stringResource(R.string.unit_ml)
    FoodUnit.PIECE -> stringResource(R.string.unit_piece)
}

/** Message for an energy/amount/name validation issue; energy messages name the unit's limit. */
@Composable
@ReadOnlyComposable
fun validationMessage(issue: ValidationIssue, unit: FoodUnit): String = when (issue) {
    ValidationIssue.BLANK_NAME -> stringResource(R.string.error_name_blank)

    ValidationIssue.NOT_A_NUMBER, ValidationIssue.NOT_FINITE -> stringResource(R.string.error_not_a_number)

    ValidationIssue.NOT_POSITIVE -> stringResource(R.string.error_not_positive)

    ValidationIssue.FUTURE_DATE -> stringResource(R.string.error_future_date)

    ValidationIssue.FOOD_REQUIRED -> stringResource(R.string.error_food_required)

    ValidationIssue.KCAL_TOO_LARGE -> stringResource(R.string.error_kcal_too_large)

    ValidationIssue.ENERGY_TOO_HIGH -> {
        val rejectAt = checkNotNull(energyLimits(unit).rejectAt) { "No energy reject limit for $unit" }
        stringResource(R.string.error_energy_too_high, energyDensityText(unit, rejectAt))
    }

    ValidationIssue.ENERGY_UNUSUALLY_HIGH ->
        stringResource(R.string.warning_energy_unusually_high, energyDensityText(unit, energyLimits(unit).warnAt))
}

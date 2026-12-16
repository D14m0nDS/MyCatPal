package com.mycatpal.app.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.TargetStatus
import com.mycatpal.app.domain.formatKcal
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.mediumDateText
import com.mycatpal.app.ui.theme.MyCatPalTheme
import java.time.LocalDate

@Composable
fun HistoryRoute(
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(state = state, onBack = onBack, onOpenDay = onOpenDay)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onBack: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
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
        when {
            state.isLoading -> Unit

            state.days.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }

            else -> LazyColumn(modifier = Modifier.padding(innerPadding)) {
                items(state.days, key = { it.date.toEpochDay() }) { day ->
                    DayRow(day, onClick = { onOpenDay(day.date) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun DayRow(day: HistoryDay, onClick: () -> Unit) {
    val locale = currentLocale()
    val relative = when {
        day.isToday -> stringResource(R.string.today_today)
        day.isYesterday -> stringResource(R.string.today_yesterday)
        else -> null
    }
    ListItem(
        headlineContent = { Text(relative ?: mediumDateText(day.date)) },
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = {
            Column {
                if (relative != null) Text(mediumDateText(day.date))
                Text(pluralStringResource(R.plurals.history_meal_count, day.entryCount, day.entryCount))
                when (val status = day.targetStatus) {
                    null -> Unit

                    is TargetStatus.Remaining ->
                        Text(stringResource(R.string.history_remaining, formatKcal(status.kcal.toDouble(), locale)))

                    is TargetStatus.Over -> Text(
                        text = stringResource(R.string.history_over, formatKcal(status.kcal.toDouble(), locale)),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        trailingContent = {
            Text(
                text = stringResource(R.string.kcal_value, formatKcal(day.totalKcal, locale)),
                style = MaterialTheme.typography.titleMedium
            )
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenPreview() {
    val today = LocalDate.of(2026, 12, 16)
    MyCatPalTheme {
        HistoryScreen(
            state = HistoryUiState(
                days = listOf(
                    HistoryDay(today, 168.0, 3, TargetStatus.Remaining(62), isToday = true, isYesterday = false),
                    HistoryDay(
                        today.minusDays(1),
                        245.5,
                        4,
                        TargetStatus.Over(16),
                        isToday = false,
                        isYesterday = true
                    ),
                    HistoryDay(today.minusDays(4), 210.0, 1, null, isToday = false, isYesterday = false)
                ),
                isLoading = false
            ),
            onBack = {},
            onOpenDay = {}
        )
    }
}

package com.mycatpal.app.logging

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.TargetStatus
import com.mycatpal.app.domain.formatDecimal
import com.mycatpal.app.domain.formatKcal
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.mediumDateText
import com.mycatpal.app.ui.theme.MyCatPalTheme
import com.mycatpal.app.ui.unitLabel
import java.time.LocalDate

@Composable
fun TodayRoute(
    onAddMeal: (LocalDate) -> Unit,
    onOpenEntry: (Long) -> Unit,
    links: TodayLinks,
    /** A day picked in History; shown once, then [onRequestedDateShown] clears the request. */
    requestedDate: LocalDate?,
    onRequestedDateShown: () -> Unit,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {}
    }
    LaunchedEffect(requestedDate) {
        if (requestedDate != null) {
            viewModel.onSelectDate(requestedDate)
            onRequestedDateShown()
        }
    }
    TodayScreen(
        state = state,
        onPreviousDay = viewModel::onPreviousDay,
        onNextDay = viewModel::onNextDay,
        onAddMeal = { onAddMeal(state.date) },
        onOpenEntry = onOpenEntry,
        links = links
    )
}

/** Today's links to the other screens. */
data class TodayLinks(
    val onOpenHistory: () -> Unit = {},
    val onOpenFoods: () -> Unit = {},
    val onOpenProfile: () -> Unit = {},
    val onOpenBackup: () -> Unit = {},
    val onOpenAiAssistant: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    state: TodayUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onAddMeal: () -> Unit,
    onOpenEntry: (Long) -> Unit,
    links: TodayLinks,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = { TopBarActions(links) }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAddMeal) { Text(stringResource(R.string.today_add_meal)) }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            DateBar(state, onPreviousDay, onNextDay)
            TotalCard(state)
            when {
                state.isLoading -> Unit

                state.entries.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.today_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }

                else -> LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(state.entries, key = MealEntry::id) { entry ->
                        EntryRow(entry, onClick = { onOpenEntry(entry.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBarActions(links: TodayLinks) {
    TextButton(onClick = links.onOpenHistory) { Text(stringResource(R.string.today_history)) }
    TextButton(onClick = links.onOpenFoods) { Text(stringResource(R.string.foods_title)) }
    TextButton(onClick = links.onOpenProfile) { Text(stringResource(R.string.today_profile)) }
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.today_more)
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.backup_title)) },
                onClick = {
                    menuOpen = false
                    links.onOpenBackup()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.ai_title)) },
                onClick = {
                    menuOpen = false
                    links.onOpenAiAssistant()
                }
            )
        }
    }
}

@Composable
private fun DateBar(state: TodayUiState, onPreviousDay: () -> Unit, onNextDay: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        IconButton(onClick = onPreviousDay) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_left),
                contentDescription = stringResource(R.string.today_previous_day)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            val relative = when {
                state.isToday -> stringResource(R.string.today_today)
                state.isYesterday -> stringResource(R.string.today_yesterday)
                else -> null
            }
            Text(relative ?: mediumDateText(state.date), style = MaterialTheme.typography.titleMedium)
            if (relative != null) {
                Text(
                    text = mediumDateText(state.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onNextDay, enabled = !state.isToday) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = stringResource(R.string.today_next_day)
            )
        }
    }
}

@Composable
private fun TotalCard(state: TodayUiState) {
    val locale = currentLocale()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(16.dp)) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.today_total), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = stringResource(R.string.kcal_value, formatKcal(state.totalKcal, locale)),
                    style = MaterialTheme.typography.headlineSmall
                )
            }
            val target = state.targetKcal
            val status = state.targetStatus
            if (target != null && status != null) {
                TargetRow(stringResource(R.string.today_target), formatKcal(target, locale))
                when (status) {
                    is TargetStatus.Remaining ->
                        TargetRow(stringResource(R.string.today_remaining), formatKcal(status.kcal.toDouble(), locale))

                    is TargetStatus.Over -> TargetRow(
                        label = stringResource(R.string.today_over),
                        kcal = formatKcal(status.kcal.toDouble(), locale),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun TargetRow(label: String, kcal: String, color: Color = Color.Unspecified) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
        Text(stringResource(R.string.kcal_value, kcal), style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@Composable
private fun EntryRow(entry: MealEntry, onClick: () -> Unit) {
    val locale = currentLocale()
    ListItem(
        headlineContent = { Text(entry.foodName) },
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = {
            Text(stringResource(R.string.amount_with_unit, formatDecimal(entry.amount, locale), unitLabel(entry.unit)))
        },
        trailingContent = {
            Text(
                text = stringResource(R.string.kcal_value, formatKcal(entry.energyKcal, locale)),
                style = MaterialTheme.typography.titleMedium
            )
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun TodayScreenPreview() {
    val date = LocalDate.of(2026, 12, 16)
    MyCatPalTheme {
        TodayScreen(
            state = TodayUiState(
                date = date,
                isToday = true,
                entries = listOf(
                    MealEntry(1, date, 1, "Wet food chicken", 85.0, FoodUnit.G, 50.0, 42.5),
                    MealEntry(2, date, 2, "Cat milk", 70.0, FoodUnit.ML, 25.0, 17.5),
                    MealEntry(3, date, 3, "Treats", 2.5, FoodUnit.PIECE, 3.0, 7.5)
                ),
                totalKcal = 67.5,
                targetKcal = 230.0,
                isLoading = false
            ),
            onPreviousDay = {},
            onNextDay = {},
            onAddMeal = {},
            onOpenEntry = {},
            links = TodayLinks()
        )
    }
}

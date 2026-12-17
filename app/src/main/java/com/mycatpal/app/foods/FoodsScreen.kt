package com.mycatpal.app.foods

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.ui.FoodImage
import com.mycatpal.app.ui.currentLocale
import com.mycatpal.app.ui.energyDensityText
import com.mycatpal.app.ui.theme.MyCatPalTheme

@Composable
fun FoodsRoute(
    onBack: () -> Unit,
    onAddFood: () -> Unit,
    onOpenFood: (Long) -> Unit,
    viewModel: FoodsViewModel = viewModel(factory = FoodsViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FoodsScreen(
        state = state,
        onBack = onBack,
        onAddFood = onAddFood,
        onOpenFood = onOpenFood,
        onShowArchivedChange = viewModel::onShowArchivedChange
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodsScreen(
    state: FoodsUiState,
    onBack: () -> Unit,
    onAddFood: () -> Unit,
    onOpenFood: (Long) -> Unit,
    onShowArchivedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.foods_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigate_back)
                        )
                    }
                },
                actions = {
                    FilterChip(
                        selected = state.showArchived,
                        onClick = { onShowArchivedChange(!state.showArchived) },
                        label = { Text(stringResource(R.string.foods_show_archived)) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onAddFood) { Text(stringResource(R.string.foods_add)) }
        }
    ) { innerPadding ->
        when {
            state.isLoading -> Unit

            state.foods.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.foods_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(bottom = 88.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                items(state.foods, key = Food::id) { food ->
                    FoodRow(food, onClick = { onOpenFood(food.id) })
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun FoodRow(food: Food, onClick: () -> Unit) {
    val energy = food.energyKcal
    ListItem(
        leadingContent = { FoodThumbnail(food) },
        headlineContent = { Text(food.name) },
        supportingContent = {
            val details = listOfNotNull(food.brand, energy?.let { energyDensityText(food.unit, it) })
            if (details.isNotEmpty()) Text(details.joinToString(" · "))
        },
        trailingContent = if (food.isDraft || food.archived) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (food.isDraft) {
                        Badge(R.string.food_draft_badge, MaterialTheme.colorScheme.tertiaryContainer)
                    }
                    if (food.archived) {
                        Badge(R.string.food_archived_badge, MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        } else {
            null
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

/** The packaging photo, or the name's first letter so every row lines up. */
@Composable
private fun FoodThumbnail(food: Food) {
    val path = food.imagePath
    if (path != null) {
        FoodImage(path = path, contentDescription = null, size = THUMBNAIL_SIZE)
        return
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8),
        modifier = Modifier.size(THUMBNAIL_SIZE)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = food.name.trim().take(1).uppercase(currentLocale()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private val THUMBNAIL_SIZE = 48.dp

@Composable
private fun Badge(textRes: Int, color: Color) {
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            text = stringResource(textRes),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FoodsScreenPreview() {
    MyCatPalTheme {
        FoodsScreen(
            state = FoodsUiState(
                foods = listOf(
                    Food(1, "Wet food chicken", "Brand", FoodUnit.G, 85.0, null, archived = false),
                    Food(2, "Cat milk", null, FoodUnit.ML, 70.0, null, archived = true),
                    Food(3, "Treats", null, FoodUnit.PIECE, null, null, archived = false)
                ),
                showArchived = true,
                isLoading = false
            ),
            onBack = {},
            onAddFood = {},
            onOpenFood = {},
            onShowArchivedChange = {}
        )
    }
}

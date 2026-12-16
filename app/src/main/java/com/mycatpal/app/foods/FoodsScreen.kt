package com.mycatpal.app.foods

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mycatpal.app.R
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.ui.energyDensityText
import com.mycatpal.app.ui.theme.MyCatPalTheme

@Composable
fun FoodsRoute(onAddFood: () -> Unit, viewModel: FoodsViewModel = viewModel(factory = FoodsViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FoodsScreen(state = state, onAddFood = onAddFood)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodsScreen(state: FoodsUiState, onAddFood: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(R.string.foods_title)) }) },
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
                    FoodRow(food)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun FoodRow(food: Food) {
    val energy = food.energyKcal
    ListItem(
        headlineContent = { Text(food.name) },
        supportingContent = {
            val details = listOfNotNull(food.brand, energy?.let { energyDensityText(food.unit, it) })
            if (details.isNotEmpty()) Text(details.joinToString(" · "))
        },
        trailingContent = if (energy == null) {
            { DraftBadge() }
        } else {
            null
        }
    )
}

@Composable
private fun DraftBadge() {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
        Text(
            text = stringResource(R.string.food_draft_badge),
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
                    Food(2, "Cat milk", null, FoodUnit.ML, 70.0, null, archived = false),
                    Food(3, "Treats", null, FoodUnit.PIECE, null, null, archived = false)
                ),
                isLoading = false
            ),
            onAddFood = {}
        )
    }
}

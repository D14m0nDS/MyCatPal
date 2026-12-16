package com.mycatpal.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mycatpal.app.foods.FoodEditorRoute
import com.mycatpal.app.foods.FoodEditorViewModel
import com.mycatpal.app.foods.FoodsRoute

private object Routes {
    const val FOODS = "foods"
    const val ADD_FOOD = "foods/add"
    const val EDIT_FOOD = "foods/edit/{${FoodEditorViewModel.FOOD_ID_ARG}}"

    fun editFood(id: Long) = "foods/edit/$id"
}

/** App navigation. Foods is the start screen until Today arrives in M4. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val backToFoods: () -> Unit = { navController.popBackStack(Routes.FOODS, inclusive = false) }
    NavHost(navController = navController, startDestination = Routes.FOODS) {
        composable(Routes.FOODS) {
            FoodsRoute(
                onAddFood = { navController.navigate(Routes.ADD_FOOD) },
                onOpenFood = { navController.navigate(Routes.editFood(it)) }
            )
        }
        composable(Routes.ADD_FOOD) {
            FoodEditorRoute(onDone = backToFoods)
        }
        composable(
            Routes.EDIT_FOOD,
            arguments = listOf(navArgument(FoodEditorViewModel.FOOD_ID_ARG) { type = NavType.LongType })
        ) {
            FoodEditorRoute(onDone = backToFoods)
        }
    }
}

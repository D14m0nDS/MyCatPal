package com.mycatpal.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mycatpal.app.foods.AddFoodRoute
import com.mycatpal.app.foods.FoodsRoute

private object Routes {
    const val FOODS = "foods"
    const val ADD_FOOD = "foods/add"
}

/** App navigation. Foods is the start screen until Today arrives in M4. */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.FOODS) {
        composable(Routes.FOODS) {
            FoodsRoute(onAddFood = { navController.navigate(Routes.ADD_FOOD) })
        }
        composable(Routes.ADD_FOOD) {
            AddFoodRoute(onDone = { navController.popBackStack(Routes.FOODS, inclusive = false) })
        }
    }
}

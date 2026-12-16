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
import com.mycatpal.app.logging.MealEditorRoute
import com.mycatpal.app.logging.MealEditorViewModel
import com.mycatpal.app.logging.TodayRoute
import com.mycatpal.app.profile.ProfileRoute
import java.time.LocalDate

private object Routes {
    const val TODAY = "today"
    const val ADD_MEAL = "meals/add/{${MealEditorViewModel.DATE_ARG}}"
    const val EDIT_MEAL = "meals/edit/{${MealEditorViewModel.ENTRY_ID_ARG}}"
    const val FOODS = "foods"
    const val ADD_FOOD = "foods/add"
    const val EDIT_FOOD = "foods/edit/{${FoodEditorViewModel.FOOD_ID_ARG}}"
    const val PROFILE = "profile"

    fun addMeal(date: LocalDate) = "meals/add/$date"

    fun editMeal(id: Long) = "meals/edit/$id"

    fun editFood(id: Long) = "foods/edit/$id"
}

/** App navigation; Today is the start screen (SPEC §3). */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val backToFoods: () -> Unit = { navController.popBackStack(Routes.FOODS, inclusive = false) }
    val backToToday: () -> Unit = { navController.popBackStack(Routes.TODAY, inclusive = false) }
    NavHost(navController = navController, startDestination = Routes.TODAY) {
        composable(Routes.TODAY) {
            TodayRoute(
                onAddMeal = { navController.navigate(Routes.addMeal(it)) },
                onOpenEntry = { navController.navigate(Routes.editMeal(it)) },
                onOpenFoods = { navController.navigate(Routes.FOODS) },
                onOpenProfile = { navController.navigate(Routes.PROFILE) }
            )
        }
        composable(Routes.PROFILE) {
            ProfileRoute(onDone = backToToday)
        }
        composable(
            Routes.ADD_MEAL,
            arguments = listOf(navArgument(MealEditorViewModel.DATE_ARG) { type = NavType.StringType })
        ) {
            MealEditorRoute(onDone = backToToday)
        }
        composable(
            Routes.EDIT_MEAL,
            arguments = listOf(navArgument(MealEditorViewModel.ENTRY_ID_ARG) { type = NavType.LongType })
        ) {
            MealEditorRoute(onDone = backToToday)
        }
        composable(Routes.FOODS) {
            FoodsRoute(
                onBack = backToToday,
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

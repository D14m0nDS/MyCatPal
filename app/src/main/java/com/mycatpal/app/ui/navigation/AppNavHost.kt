package com.mycatpal.app.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mycatpal.app.aiimport.AiAssistantRoute
import com.mycatpal.app.backup.BackupRoute
import com.mycatpal.app.foods.FoodEditorRoute
import com.mycatpal.app.foods.FoodEditorViewModel
import com.mycatpal.app.foods.FoodsRoute
import com.mycatpal.app.history.HistoryRoute
import com.mycatpal.app.logging.MealEditorRoute
import com.mycatpal.app.logging.MealEditorViewModel
import com.mycatpal.app.logging.TodayLinks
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
    const val HISTORY = "history"
    const val BACKUP = "backup"
    const val AI_ASSISTANT = "ai"
    const val REVIEW_AI_FOOD = "foods/review?${FoodEditorViewModel.AI_FOOD_ARG}={${FoodEditorViewModel.AI_FOOD_ARG}}"

    fun addMeal(date: LocalDate) = "meals/add/$date"

    fun editMeal(id: Long) = "meals/edit/$id"

    fun editFood(id: Long) = "foods/edit/$id"

    fun reviewAiFood(foodJson: String) = "foods/review?${FoodEditorViewModel.AI_FOOD_ARG}=${Uri.encode(foodJson)}"
}

/** Key in Today's saved state for a day picked in History (ISO `yyyy-MM-dd`). */
private const val REQUESTED_DATE_KEY = "requestedDate"

/** App navigation; Today is the start screen (SPEC §3). */
@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val backToFoods: () -> Unit = { navController.popBackStack(Routes.FOODS, inclusive = false) }
    val backToToday: () -> Unit = { navController.popBackStack(Routes.TODAY, inclusive = false) }
    NavHost(navController = navController, startDestination = Routes.TODAY) {
        composable(Routes.TODAY) { entry ->
            // A day picked in History arrives as an ISO date in Today's saved state.
            val requested by entry.savedStateHandle.getStateFlow<String?>(REQUESTED_DATE_KEY, null)
                .collectAsStateWithLifecycle()
            TodayRoute(
                onAddMeal = { navController.navigate(Routes.addMeal(it)) },
                onOpenEntry = { navController.navigate(Routes.editMeal(it)) },
                links = TodayLinks(
                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                    onOpenFoods = { navController.navigate(Routes.FOODS) },
                    onOpenProfile = { navController.navigate(Routes.PROFILE) },
                    onOpenBackup = { navController.navigate(Routes.BACKUP) },
                    onOpenAiAssistant = { navController.navigate(Routes.AI_ASSISTANT) }
                ),
                requestedDate = requested?.let(LocalDate::parse),
                onRequestedDateShown = { entry.savedStateHandle[REQUESTED_DATE_KEY] = null }
            )
        }
        composable(Routes.PROFILE) {
            // Opened from Today or from the AI assistant; pops only itself, so a second call does nothing.
            ProfileRoute(onDone = { navController.popBackStack(Routes.PROFILE, inclusive = true) })
        }
        composable(Routes.BACKUP) {
            BackupRoute(onBack = backToToday)
        }
        composable(Routes.AI_ASSISTANT) {
            AiAssistantRoute(
                onBack = backToToday,
                onReviewFood = { navController.navigate(Routes.reviewAiFood(it)) },
                onOpenProfile = { navController.navigate(Routes.PROFILE) }
            )
        }
        composable(
            Routes.REVIEW_AI_FOOD,
            arguments = listOf(
                navArgument(FoodEditorViewModel.AI_FOOD_ARG) {
                    type = NavType.StringType
                    nullable = true
                }
            )
        ) {
            // After saving, show the new food in the list; Back returns to the pasted answer.
            FoodEditorRoute(
                onDone = { navController.navigate(Routes.FOODS) { popUpTo(Routes.TODAY) } },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.HISTORY) {
            HistoryRoute(
                onBack = backToToday,
                onOpenDay = { date ->
                    navController.getBackStackEntry(Routes.TODAY).savedStateHandle[REQUESTED_DATE_KEY] = date.toString()
                    backToToday()
                }
            )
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

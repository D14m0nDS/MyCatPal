package com.mycatpal.app

import android.content.Context
import com.mycatpal.app.backup.ContentResolverDocuments
import com.mycatpal.app.backup.TextDocuments
import com.mycatpal.app.data.BackupStore
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.data.MyCatPalDatabase
import com.mycatpal.app.data.ProfileRepository
import java.time.LocalDate

/** Manual dependency container (no DI framework), created once by [MyCatPalApplication]. */
class AppContainer(context: Context) {
    private val database = MyCatPalDatabase.build(context)

    val foodRepository = FoodRepository(database.foodDao())

    val mealRepository = MealRepository(database.mealEntryDao())

    val profileRepository = ProfileRepository(database.catProfileDao())

    val backupStore: BackupStore = database.backupDao()

    val documents: TextDocuments = ContentResolverDocuments(context.contentResolver)

    /** Device-local calendar date (SPEC §4). */
    val today: () -> LocalDate = { LocalDate.now() }
}

package com.mycatpal.app

import android.content.Context
import com.mycatpal.app.backup.ContentResolverDocuments
import com.mycatpal.app.backup.TextDocuments
import com.mycatpal.app.data.AndroidImageImporter
import com.mycatpal.app.data.BackupStore
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.ImageImporter
import com.mycatpal.app.data.ImageStore
import com.mycatpal.app.data.MealRepository
import com.mycatpal.app.data.MyCatPalDatabase
import com.mycatpal.app.data.ProfileRepository
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container (no DI framework), created once by [MyCatPalApplication]. */
class AppContainer(context: Context) {
    private val database = MyCatPalDatabase.build(context)

    private val images = ImageStore(File(context.filesDir, "images"))

    val foodRepository = FoodRepository(database.foodDao(), images)

    val imageImporter: ImageImporter = AndroidImageImporter(context.contentResolver, images)

    val mealRepository = MealRepository(database.mealEntryDao())

    val profileRepository = ProfileRepository(database.catProfileDao())

    val backupStore: BackupStore = database.backupDao()

    val documents: TextDocuments = ContentResolverDocuments(context.contentResolver)

    /** Work that outlives any screen, such as removing unused image files. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Device-local calendar date (SPEC §4). */
    val today: () -> LocalDate = { LocalDate.now() }
}

package com.mycatpal.app

import android.content.Context
import com.mycatpal.app.data.FoodRepository
import com.mycatpal.app.data.MyCatPalDatabase

/** Manual dependency container (no DI framework), created once by [MyCatPalApplication]. */
class AppContainer(context: Context) {
    private val database = MyCatPalDatabase.build(context)

    val foodRepository = FoodRepository(database.foodDao())
}

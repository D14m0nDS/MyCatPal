package com.mycatpal.app.domain

import java.util.Locale

/** How many recently used foods are lifted to the top of the meal picker. */
const val RECENT_FOODS_IN_PICKER = 5

/**
 * Meal picker order (SPEC §3): up to [recentLimit] of the most recently used [foods] first (most
 * recent first, following [recentFoodIds]), then every other food alphabetically, ignoring case.
 */
fun pickerOrder(foods: List<Food>, recentFoodIds: List<Long>, recentLimit: Int = RECENT_FOODS_IN_PICKER): List<Food> {
    val byId = foods.associateBy { it.id }
    val recent = recentFoodIds.distinct().mapNotNull { byId[it] }.take(recentLimit)
    val recentIds = recent.map { it.id }.toSet()
    val rest = foods.filter { it.id !in recentIds }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    return recent + rest
}

/** Foods whose name or brand contains [query], ignoring case; a blank query keeps all. */
fun searchFoods(foods: List<Food>, query: String, locale: Locale): List<Food> {
    val needle = query.trim().lowercase(locale)
    if (needle.isEmpty()) return foods
    return foods.filter { food ->
        food.name.lowercase(locale).contains(needle) || food.brand?.lowercase(locale)?.contains(needle) == true
    }
}

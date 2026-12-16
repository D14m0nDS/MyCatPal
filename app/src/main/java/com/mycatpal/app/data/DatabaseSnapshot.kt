package com.mycatpal.app.data

/** Every stored row, read or written together for backup export and import. */
data class DatabaseSnapshot(
    val profile: CatProfileEntity?,
    val foods: List<FoodEntity>,
    val entries: List<MealEntryEntity>
)

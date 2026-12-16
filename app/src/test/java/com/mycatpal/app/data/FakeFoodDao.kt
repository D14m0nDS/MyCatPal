package com.mycatpal.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [FoodDao] for JVM tests; mirrors the real queries. */
class FakeFoodDao : FoodDao {
    val foods = MutableStateFlow<List<FoodEntity>>(emptyList())
    private var nextId = 1L

    override fun observeActive(): Flow<List<FoodEntity>> = foods.map { all ->
        all.filter { !it.archived }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, FoodEntity::name))
    }

    override suspend fun insert(food: FoodEntity): Long {
        val id = nextId++
        foods.value += food.copy(id = id)
        return id
    }
}

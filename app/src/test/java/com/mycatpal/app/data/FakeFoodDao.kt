package com.mycatpal.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [FoodDao] for JVM tests; mirrors the real queries. */
class FakeFoodDao : FoodDao {
    val foods = MutableStateFlow<List<FoodEntity>>(emptyList())
    private var nextId = 1L

    override fun observeFoods(includeArchived: Boolean): Flow<List<FoodEntity>> = foods.map { all ->
        all.filter { includeArchived || !it.archived }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, FoodEntity::name).thenBy(FoodEntity::id))
    }

    override suspend fun getById(id: Long): FoodEntity? = foods.value.find { it.id == id }

    override suspend fun insert(food: FoodEntity): Long {
        val id = nextId++
        foods.update { it + food.copy(id = id) }
        return id
    }

    override suspend fun updateDetails(
        id: Long,
        name: String,
        brand: String?,
        unit: String,
        energyKcal: Double?,
        notes: String?,
        updatedAt: Long
    ) = edit(id) {
        it.copy(name = name, brand = brand, unit = unit, energyKcal = energyKcal, notes = notes, updatedAt = updatedAt)
    }

    override suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long) =
        edit(id) { it.copy(archived = archived, updatedAt = updatedAt) }

    override suspend fun delete(id: Long) = foods.update { all -> all.filterNot { it.id == id } }

    private fun edit(id: Long, change: (FoodEntity) -> FoodEntity) =
        foods.update { all -> all.map { if (it.id == id) change(it) else it } }
}

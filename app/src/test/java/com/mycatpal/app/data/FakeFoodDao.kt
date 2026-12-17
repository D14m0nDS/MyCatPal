package com.mycatpal.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [FoodDao] for JVM tests; mirrors the real queries. [entryCount] stands in for the
 * `meal_entry` table (pass a [FakeMealEntryDao] lookup to test the delete guard).
 */
class FakeFoodDao(private val entryCount: (foodId: Long) -> Int = { 0 }) : FoodDao {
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
        imagePath: String?,
        updatedAt: Long
    ) = edit(id) {
        it.copy(
            name = name,
            brand = brand,
            unit = unit,
            energyKcal = energyKcal,
            notes = notes,
            imagePath = imagePath,
            updatedAt = updatedAt
        )
    }

    override suspend fun imagePaths(): List<String> = foods.value.mapNotNull { it.imagePath }

    override suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long) =
        edit(id) { it.copy(archived = archived, updatedAt = updatedAt) }

    override suspend fun countEntries(id: Long): Int = entryCount(id)

    override suspend fun deleteIfNeverLogged(id: Long): Int {
        if (entryCount(id) > 0 || foods.value.none { it.id == id }) return 0
        foods.update { all -> all.filterNot { it.id == id } }
        return 1
    }

    private fun edit(id: Long, change: (FoodEntity) -> FoodEntity) =
        foods.update { all -> all.map { if (it.id == id) change(it) else it } }
}

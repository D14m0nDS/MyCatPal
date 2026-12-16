package com.mycatpal.app.data

import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FoodRepository(private val dao: FoodDao, private val clock: () -> Long = System::currentTimeMillis) {
    fun observeFoods(includeArchived: Boolean): Flow<List<Food>> =
        dao.observeFoods(includeArchived).map { foods -> foods.map { it.toDomain() } }

    suspend fun getFood(id: Long): Food? = dao.getById(id)?.toDomain()

    /** Stores trimmed text; blank optional text becomes null. Returns the new id. */
    suspend fun addFood(food: FoodInput): Long {
        val now = clock()
        return dao.insert(
            FoodEntity(
                name = food.name.trim(),
                brand = food.brand.trimToNull(),
                unit = FoodUnitColumn.toColumn(food.unit),
                energyKcal = food.energyKcal,
                imagePath = null,
                notes = food.notes.trimToNull(),
                archived = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /** Replaces the editable fields as given; a changed unit converts nothing (SPEC §3). */
    suspend fun updateFood(id: Long, food: FoodInput) = dao.updateDetails(
        id = id,
        name = food.name.trim(),
        brand = food.brand.trimToNull(),
        unit = FoodUnitColumn.toColumn(food.unit),
        energyKcal = food.energyKcal,
        notes = food.notes.trimToNull(),
        updatedAt = clock()
    )

    suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived, updatedAt = clock())

    /** Meal entries arrive in M4; the "never logged" delete guard (SPEC §3) is added in M5. */
    suspend fun deleteFood(id: Long) = dao.delete(id)
}

private fun String?.trimToNull(): String? = this?.trim()?.ifEmpty { null }

private fun FoodEntity.toDomain() = Food(
    id = id,
    name = name,
    brand = brand,
    unit = FoodUnitColumn.fromColumn(unit),
    energyKcal = energyKcal,
    notes = notes,
    archived = archived
)

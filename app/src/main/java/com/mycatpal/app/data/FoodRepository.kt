package com.mycatpal.app.data

import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.NewFood
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FoodRepository(private val dao: FoodDao, private val clock: () -> Long = System::currentTimeMillis) {
    fun observeActiveFoods(): Flow<List<Food>> = dao.observeActive().map { foods -> foods.map { it.toDomain() } }

    /** Stores trimmed text; blank optional text becomes null. Returns the new id. */
    suspend fun addFood(food: NewFood): Long {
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

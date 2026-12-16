package com.mycatpal.app.data

import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.mealSnapshot
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MealRepository(private val dao: MealEntryDao, private val clock: () -> Long = System::currentTimeMillis) {
    fun observeEntries(date: LocalDate): Flow<List<MealEntry>> =
        dao.observeByDate(date.toString()).map { entries -> entries.map { it.toDomain() } }

    /**
     * Logs [amount] of [food] on [date], freezing the food's current name, density and unit.
     * The caller validates the amount and the date first (see `domain`).
     */
    suspend fun addEntry(food: Food, amount: Double, date: LocalDate): Long {
        val snapshot = mealSnapshot(food, amount)
        val now = clock()
        return dao.insert(
            MealEntryEntity(
                localDate = date.toString(),
                foodId = snapshot.foodId,
                foodNameSnapshot = snapshot.foodName,
                energyDensitySnapshot = snapshot.energyDensity,
                unitSnapshot = FoodUnitColumn.toColumn(snapshot.unit),
                amount = snapshot.amount,
                energyKcal = snapshot.energyKcal,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}

private fun MealEntryEntity.toDomain() = MealEntry(
    id = id,
    date = LocalDate.parse(localDate),
    foodId = foodId,
    foodName = foodNameSnapshot,
    energyDensity = energyDensitySnapshot,
    unit = FoodUnitColumn.fromColumn(unitSnapshot),
    amount = amount,
    energyKcal = energyKcal
)

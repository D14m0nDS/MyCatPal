package com.mycatpal.app.data

import com.mycatpal.app.domain.DatedKcal
import com.mycatpal.app.domain.DaySummary
import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.MealEntry
import com.mycatpal.app.domain.amountEditKcal
import com.mycatpal.app.domain.daySummaries
import com.mycatpal.app.domain.mealSnapshot
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MealRepository(private val dao: MealEntryDao, private val clock: () -> Long = System::currentTimeMillis) {
    fun observeEntries(date: LocalDate): Flow<List<MealEntry>> =
        dao.observeByDate(date.toString()).map { entries -> entries.map { it.toDomain() } }

    /** Every day with entries, newest first, with totals summed exactly as for [observeEntries]. */
    fun observeDaySummaries(): Flow<List<DaySummary>> = dao.observeDatedKcal().map { rows ->
        daySummaries(rows.map { DatedKcal(LocalDate.parse(it.localDate), it.energyKcal) })
    }

    /** Ids of foods used in entries, most recently logged first (for the meal picker). */
    fun observeRecentFoodIds(): Flow<List<Long>> = dao.observeRecentFoodIds()

    suspend fun getEntry(id: Long): MealEntry? = dao.getById(id)?.toDomain()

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

    /** Changes amount and date using the entry's own snapshot, even if its food changed since. */
    suspend fun updateAmount(entry: MealEntry, amount: Double, date: LocalDate) = dao.updateAmount(
        id = entry.id,
        localDate = date.toString(),
        amount = amount,
        energyKcal = amountEditKcal(entry, amount),
        updatedAt = clock()
    )

    /** Points the entry at [food] with a fresh snapshot of its current values. */
    suspend fun switchFood(entryId: Long, food: Food, amount: Double, date: LocalDate) {
        val snapshot = mealSnapshot(food, amount)
        dao.updateSnapshot(
            id = entryId,
            localDate = date.toString(),
            foodId = snapshot.foodId,
            foodName = snapshot.foodName,
            energyDensity = snapshot.energyDensity,
            unit = FoodUnitColumn.toColumn(snapshot.unit),
            amount = snapshot.amount,
            energyKcal = snapshot.energyKcal,
            updatedAt = clock()
        )
    }

    suspend fun deleteEntry(id: Long) = dao.delete(id)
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

package com.mycatpal.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [MealEntryDao] for JVM tests; mirrors the real queries. */
class FakeMealEntryDao : MealEntryDao {
    val entries = MutableStateFlow<List<MealEntryEntity>>(emptyList())
    private var nextId = 1L

    /** Entry count per food, for [FakeFoodDao]'s delete guard. */
    fun countFor(foodId: Long): Int = entries.value.count { it.foodId == foodId }

    override fun observeByDate(localDate: String): Flow<List<MealEntryEntity>> = entries.map { all ->
        all.filter { it.localDate == localDate }.sortedWith(compareBy(MealEntryEntity::createdAt, MealEntryEntity::id))
    }

    override fun observeDatedKcal(): Flow<List<DatedKcalRow>> = entries.map { all ->
        all.sortedWith(
            compareByDescending(MealEntryEntity::localDate)
                .thenBy(MealEntryEntity::createdAt)
                .thenBy(MealEntryEntity::id)
        ).map { DatedKcalRow(it.localDate, it.energyKcal) }
    }

    override suspend fun getById(id: Long): MealEntryEntity? = entries.value.find { it.id == id }

    override fun observeRecentFoodIds(): Flow<List<Long>> = entries.map { all ->
        all.filter { it.foodId != null }
            .groupBy { it.foodId!! }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<Long, List<MealEntryEntity>>> { group ->
                    group.value.maxOf { it.createdAt }
                }
                    .thenByDescending { group -> group.value.maxOf { it.id } }
            )
            .map { it.key }
    }

    override suspend fun insert(entry: MealEntryEntity): Long {
        val id = nextId++
        entries.update { it + entry.copy(id = id) }
        return id
    }

    override suspend fun updateAmount(
        id: Long,
        localDate: String,
        amount: Double,
        energyKcal: Double,
        updatedAt: Long
    ) = edit(id) { it.copy(localDate = localDate, amount = amount, energyKcal = energyKcal, updatedAt = updatedAt) }

    override suspend fun updateSnapshot(
        id: Long,
        localDate: String,
        foodId: Long,
        foodName: String,
        energyDensity: Double,
        unit: String,
        amount: Double,
        energyKcal: Double,
        updatedAt: Long
    ) = edit(id) {
        it.copy(
            localDate = localDate,
            foodId = foodId,
            foodNameSnapshot = foodName,
            energyDensitySnapshot = energyDensity,
            unitSnapshot = unit,
            amount = amount,
            energyKcal = energyKcal,
            updatedAt = updatedAt
        )
    }

    override suspend fun delete(id: Long) = entries.update { all -> all.filterNot { it.id == id } }

    private fun edit(id: Long, change: (MealEntryEntity) -> MealEntryEntity) =
        entries.update { all -> all.map { if (it.id == id) change(it) else it } }
}

package com.mycatpal.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MealEntryDao {
    /** Entries of one date (ISO `yyyy-MM-dd`) in the order they were logged. */
    @Query("SELECT * FROM meal_entry WHERE local_date = :localDate ORDER BY created_at, id")
    fun observeByDate(localDate: String): Flow<List<MealEntryEntity>>

    /**
     * Date and kcal of every entry, newest date first and, within a day, in the same order as
     * [observeByDate], so per-day totals are summed exactly as Today sums them.
     */
    @Query("SELECT local_date, energy_kcal FROM meal_entry ORDER BY local_date DESC, created_at, id")
    fun observeDatedKcal(): Flow<List<DatedKcalRow>>

    @Query("SELECT * FROM meal_entry WHERE id = :id")
    suspend fun getById(id: Long): MealEntryEntity?

    /** Ids of foods that still exist in entries, most recently logged first (edits do not count). */
    @Query(
        """
        SELECT food_id FROM meal_entry WHERE food_id IS NOT NULL
        GROUP BY food_id ORDER BY MAX(created_at) DESC, MAX(id) DESC
        """
    )
    fun observeRecentFoodIds(): Flow<List<Long>>

    @Insert
    suspend fun insert(entry: MealEntryEntity): Long

    /** Amount/date edit that keeps the entry's own snapshot; [energyKcal] is computed by the caller. */
    @Query(
        """
        UPDATE meal_entry SET local_date = :localDate, amount = :amount, energy_kcal = :energyKcal,
            updated_at = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateAmount(id: Long, localDate: String, amount: Double, energyKcal: Double, updatedAt: Long)

    /** Replaces the whole snapshot after the user deliberately picked another food. */
    @Query(
        """
        UPDATE meal_entry SET local_date = :localDate, food_id = :foodId, food_name_snapshot = :foodName,
            energy_density_snapshot = :energyDensity, unit_snapshot = :unit, amount = :amount,
            energy_kcal = :energyKcal, updated_at = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateSnapshot(
        id: Long,
        localDate: String,
        foodId: Long,
        foodName: String,
        energyDensity: Double,
        unit: String,
        amount: Double,
        energyKcal: Double,
        updatedAt: Long
    )

    @Query("DELETE FROM meal_entry WHERE id = :id")
    suspend fun delete(id: Long)
}

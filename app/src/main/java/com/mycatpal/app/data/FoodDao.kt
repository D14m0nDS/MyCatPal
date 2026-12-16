package com.mycatpal.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    /** Active foods, plus archived ones when [includeArchived]; sorted by name ignoring case. */
    @Query("SELECT * FROM food WHERE (:includeArchived OR archived = 0) ORDER BY name COLLATE NOCASE, id")
    fun observeFoods(includeArchived: Boolean): Flow<List<FoodEntity>>

    @Query("SELECT * FROM food WHERE id = :id")
    suspend fun getById(id: Long): FoodEntity?

    @Insert
    suspend fun insert(food: FoodEntity): Long

    /** Updates the editable fields only; keeps image, archived flag and createdAt. */
    @Query(
        """
        UPDATE food SET name = :name, brand = :brand, unit = :unit, energy_kcal = :energyKcal,
            notes = :notes, updated_at = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateDetails(
        id: Long,
        name: String,
        brand: String?,
        unit: String,
        energyKcal: Double?,
        notes: String?,
        updatedAt: Long
    )

    @Query("UPDATE food SET archived = :archived, updated_at = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long)

    /** Number of meal entries that still reference the food. */
    @Query("SELECT COUNT(*) FROM meal_entry WHERE food_id = :id")
    suspend fun countEntries(id: Long): Int

    /**
     * Deletes the food only if no meal entry references it (SPEC §3), in one statement.
     * Returns the number of deleted rows: 0 when the food is logged or does not exist.
     */
    @Query("DELETE FROM food WHERE id = :id AND NOT EXISTS (SELECT 1 FROM meal_entry WHERE food_id = :id)")
    suspend fun deleteIfNeverLogged(id: Long): Int
}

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

    @Insert
    suspend fun insert(entry: MealEntryEntity): Long
}

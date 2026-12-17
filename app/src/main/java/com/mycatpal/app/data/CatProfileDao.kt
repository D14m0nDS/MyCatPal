package com.mycatpal.app.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatProfileDao {
    /** The profile row, or null before the first save. */
    @Query("SELECT * FROM cat_profile WHERE id = ${CatProfileEntity.SINGLE_ID}")
    fun observe(): Flow<CatProfileEntity?>

    @Query("SELECT * FROM cat_profile WHERE id = ${CatProfileEntity.SINGLE_ID}")
    suspend fun get(): CatProfileEntity?

    /** Creates or replaces the single row; callers always pass [CatProfileEntity.SINGLE_ID]. */
    @Upsert
    suspend fun upsert(profile: CatProfileEntity)

    /** Sets only the target, its source and the time; returns 0 when there is no profile yet. */
    @Query(
        "UPDATE cat_profile SET daily_target_kcal = :kcal, target_source = :source, updated_at = :updatedAt " +
            "WHERE id = ${CatProfileEntity.SINGLE_ID}"
    )
    suspend fun updateTarget(kcal: Double, source: String, updatedAt: Long): Int
}

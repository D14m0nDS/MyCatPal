package com.mycatpal.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

/** Whole-database reads and writes for backup export and import. */
@Dao
abstract class BackupDao : BackupStore {
    @Query("SELECT * FROM cat_profile WHERE id = ${CatProfileEntity.SINGLE_ID}")
    protected abstract suspend fun profile(): CatProfileEntity?

    @Query("SELECT * FROM food ORDER BY id")
    protected abstract suspend fun foods(): List<FoodEntity>

    @Query("SELECT * FROM meal_entry ORDER BY id")
    protected abstract suspend fun entries(): List<MealEntryEntity>

    @Query("DELETE FROM meal_entry")
    protected abstract suspend fun deleteEntries()

    @Query("DELETE FROM food")
    protected abstract suspend fun deleteFoods()

    @Query("DELETE FROM cat_profile")
    protected abstract suspend fun deleteProfile()

    @Insert
    protected abstract suspend fun insertProfile(profile: CatProfileEntity)

    @Insert
    protected abstract suspend fun insertFoods(foods: List<FoodEntity>)

    @Insert
    protected abstract suspend fun insertEntries(entries: List<MealEntryEntity>)

    /** A consistent copy of every row. */
    @Transaction
    override suspend fun snapshot(): DatabaseSnapshot = DatabaseSnapshot(profile(), foods(), entries())

    /**
     * Deletes everything and stores [snapshot] with its ids, in one transaction: if any insert
     * fails (e.g. an entry points to a missing food), nothing changes.
     */
    @Transaction
    override suspend fun replaceAll(snapshot: DatabaseSnapshot) {
        deleteEntries()
        deleteFoods()
        deleteProfile()
        snapshot.profile?.let { insertProfile(it) }
        insertFoods(snapshot.foods)
        insertEntries(snapshot.entries)
    }
}

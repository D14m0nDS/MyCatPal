package com.mycatpal.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FoodEntity::class, MealEntryEntity::class], version = 2, exportSchema = true)
abstract class MyCatPalDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao

    abstract fun mealEntryDao(): MealEntryDao

    companion object {
        private const val NAME = "mycatpal.db"

        /** No destructive fallback: every schema change needs an explicit migration. */
        fun build(context: Context): MyCatPalDatabase =
            Room.databaseBuilder(context, MyCatPalDatabase::class.java, NAME)
                .addMigrations(*ALL_MIGRATIONS)
                .build()
    }
}

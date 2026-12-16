package com.mycatpal.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FoodEntity::class], version = 1, exportSchema = true)
abstract class MyCatPalDatabase : RoomDatabase() {
    abstract fun foodDao(): FoodDao

    companion object {
        private const val NAME = "mycatpal.db"

        /** No destructive fallback: every schema change needs an explicit migration. */
        fun build(context: Context): MyCatPalDatabase =
            Room.databaseBuilder(context, MyCatPalDatabase::class.java, NAME).build()
    }
}

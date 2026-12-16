package com.mycatpal.app.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 → v2 (M4): adds the `meal_entry` table with snapshots; `food` is unchanged. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `meal_entry` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `local_date` TEXT NOT NULL,
                `food_id` INTEGER,
                `food_name_snapshot` TEXT NOT NULL,
                `energy_density_snapshot` REAL NOT NULL,
                `unit_snapshot` TEXT NOT NULL,
                `amount` REAL NOT NULL,
                `energy_kcal` REAL NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                FOREIGN KEY(`food_id`) REFERENCES `food`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_entry_local_date` ON `meal_entry` (`local_date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_entry_food_id` ON `meal_entry` (`food_id`)")
    }
}

/** v2 → v3 (M6): adds the single-row `cat_profile` table; existing tables are unchanged. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `cat_profile` (
                `id` INTEGER NOT NULL,
                `name` TEXT NOT NULL,
                `birth_date` TEXT,
                `weight_kg` REAL,
                `neutered` TEXT,
                `activity_level` TEXT,
                `notes` TEXT,
                `daily_target_kcal` REAL,
                `target_source` TEXT,
                `updated_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
    }
}

/** Every migration, in order. Registered in [MyCatPalDatabase.build] and used by migration tests. */
val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

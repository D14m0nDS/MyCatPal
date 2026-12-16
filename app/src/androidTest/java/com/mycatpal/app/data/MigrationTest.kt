package com.mycatpal.app.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, MyCatPalDatabase::class.java)

    private fun createV1WithFoods() {
        helper.createDatabase(DB_NAME, 1).apply {
            execSQL(
                """
                INSERT INTO food (id, name, brand, unit, energy_kcal, image_path, notes, archived, created_at, updated_at)
                VALUES (1, 'Wet food', 'Brand', 'G', 85.5, NULL, 'Pouch', 0, 100, 200),
                       (2, 'Draft treats', NULL, 'PIECE', NULL, NULL, NULL, 0, 300, 300),
                       (3, 'Old milk', NULL, 'ML', 70.0, 'img.jpg', NULL, 1, 400, 500)
                """.trimIndent()
            )
            close()
        }
    }

    @Test
    fun `migration 1 to 2 keeps every food unchanged`() {
        createV1WithFoods()

        val db = helper.runMigrationsAndValidate(DB_NAME, 2, true, MIGRATION_1_2)

        db.query("SELECT * FROM food ORDER BY id").use { c ->
            assertEquals(3, c.count)
            c.moveToFirst()
            assertEquals("Wet food", c.getString(c.getColumnIndexOrThrow("name")))
            assertEquals("Brand", c.getString(c.getColumnIndexOrThrow("brand")))
            assertEquals(85.5, c.getDouble(c.getColumnIndexOrThrow("energy_kcal")), 0.0)
            assertEquals(100L, c.getLong(c.getColumnIndexOrThrow("created_at")))
            c.moveToNext()
            assertTrue(c.isNull(c.getColumnIndexOrThrow("energy_kcal")))
            c.moveToNext()
            assertEquals("img.jpg", c.getString(c.getColumnIndexOrThrow("image_path")))
            assertEquals(1, c.getInt(c.getColumnIndexOrThrow("archived")))
        }
        db.query("SELECT COUNT(*) FROM meal_entry").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun `migrated database works through Room with snapshots and food deletion`() = runTest {
        createV1WithFoods()
        helper.runMigrationsAndValidate(DB_NAME, 2, true, MIGRATION_1_2).close()

        val room = Room.databaseBuilder(instrumentation.targetContext, MyCatPalDatabase::class.java, DB_NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
        try {
            val foods = FoodRepository(room.foodDao())
            val meals = MealRepository(room.mealEntryDao())
            val date = LocalDate.of(2026, 12, 16)

            meals.addEntry(foods.getFood(1)!!, amount = 50.0, date = date)
            assertEquals(false, foods.deleteFood(1))
            room.openHelper.writableDatabase.execSQL("DELETE FROM food WHERE id = 1")

            val entry = meals.observeEntries(date).first().single()
            assertEquals(null, entry.foodId)
            assertEquals("Wet food", entry.foodName)
            assertEquals(85.5, entry.energyDensity, 0.0)
            assertEquals(42.75, entry.energyKcal, 1e-9)
        } finally {
            room.close()
        }
    }

    private companion object {
        const val DB_NAME = "migration-test.db"
    }
}

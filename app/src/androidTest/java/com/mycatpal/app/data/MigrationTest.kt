package com.mycatpal.app.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mycatpal.app.domain.CatProfile
import com.mycatpal.app.domain.TargetSource
import java.io.File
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
    private val testImages = ImageStore(File(instrumentation.targetContext.cacheDir, "migration-test-images"))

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
    fun `migration 2 to 3 keeps foods and entries and adds an empty profile table`() {
        helper.createDatabase(DB_NAME, 2).apply {
            execSQL(
                """
                INSERT INTO food (id, name, brand, unit, energy_kcal, image_path, notes, archived, created_at, updated_at)
                VALUES (1, 'Wet food', 'Brand', 'G', 85.5, NULL, NULL, 0, 100, 200)
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO meal_entry (id, local_date, food_id, food_name_snapshot, energy_density_snapshot,
                    unit_snapshot, amount, energy_kcal, created_at, updated_at)
                VALUES (1, '2026-12-15', 1, 'Wet food old', 80.0, 'G', 50.0, 40.0, 300, 300),
                       (2, '2026-12-16', NULL, 'Deleted treats', 2.5, 'PIECE', 3.0, 7.5, 400, 500)
                """.trimIndent()
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(DB_NAME, 3, true, MIGRATION_2_3)

        db.query("SELECT name, energy_kcal FROM food").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("Wet food", c.getString(0))
            assertEquals(85.5, c.getDouble(1), 0.0)
        }
        db.query("SELECT * FROM meal_entry ORDER BY id").use { c ->
            assertEquals(2, c.count)
            c.moveToFirst()
            assertEquals(1L, c.getLong(c.getColumnIndexOrThrow("food_id")))
            assertEquals("Wet food old", c.getString(c.getColumnIndexOrThrow("food_name_snapshot")))
            assertEquals(80.0, c.getDouble(c.getColumnIndexOrThrow("energy_density_snapshot")), 0.0)
            assertEquals(40.0, c.getDouble(c.getColumnIndexOrThrow("energy_kcal")), 0.0)
            c.moveToNext()
            assertTrue(c.isNull(c.getColumnIndexOrThrow("food_id")))
            assertEquals("PIECE", c.getString(c.getColumnIndexOrThrow("unit_snapshot")))
            assertEquals(500L, c.getLong(c.getColumnIndexOrThrow("updated_at")))
        }
        db.query("SELECT COUNT(*) FROM cat_profile").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
    }

    @Test
    fun `database migrated from v1 saves a profile through Room`() = runTest {
        createV1WithFoods()

        val room = Room.databaseBuilder(instrumentation.targetContext, MyCatPalDatabase::class.java, DB_NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .build()
        try {
            val profiles = ProfileRepository(room.catProfileDao())
            val profile = CatProfile("Mia", null, 4.2, null, null, null, 230.0, TargetSource.MANUAL)

            profiles.saveProfile(profile)

            assertEquals(profile, profiles.getProfile())
            assertEquals(
                3,
                FoodRepository(room.foodDao(), testImages).observeFoods(includeArchived = true).first().size
            )
        } finally {
            room.close()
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
            val foods = FoodRepository(room.foodDao(), testImages)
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

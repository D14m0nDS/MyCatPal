package com.mycatpal.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MealEntryDaoTest {
    private lateinit var db: MyCatPalDatabase
    private lateinit var foodDao: FoodDao
    private lateinit var dao: MealEntryDao
    private var foodId = 0L

    @Before
    fun setUp() = runTest {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MyCatPalDatabase::class.java).build()
        foodDao = db.foodDao()
        dao = db.mealEntryDao()
        foodId = foodDao.insert(
            FoodEntity(
                name = "Wet food",
                brand = null,
                unit = "G",
                energyKcal = 85.0,
                imagePath = null,
                notes = null,
                archived = false,
                createdAt = 0,
                updatedAt = 0
            )
        )
    }

    @After
    fun tearDown() = db.close()

    private fun entry(date: String, createdAt: Long, kcal: Double = 10.0) = MealEntryEntity(
        localDate = date,
        foodId = foodId,
        foodNameSnapshot = "Wet food",
        energyDensitySnapshot = 85.0,
        unitSnapshot = "G",
        amount = 12.0,
        energyKcal = kcal,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    @Test
    fun `returns only the entries of the requested date`() = runTest {
        dao.insert(entry("2026-12-15", createdAt = 1))
        dao.insert(entry("2026-12-16", createdAt = 2, kcal = 20.0))
        dao.insert(entry("2026-12-17", createdAt = 3))

        val entries = dao.observeByDate("2026-12-16").first()

        assertEquals(listOf(20.0), entries.map { it.energyKcal })
    }

    @Test
    fun `entries of a date are in logging order`() = runTest {
        dao.insert(entry("2026-12-16", createdAt = 30, kcal = 3.0))
        dao.insert(entry("2026-12-16", createdAt = 10, kcal = 1.0))
        dao.insert(entry("2026-12-16", createdAt = 20, kcal = 2.0))

        assertEquals(listOf(1.0, 2.0, 3.0), dao.observeByDate("2026-12-16").first().map { it.energyKcal })
    }

    @Test
    fun `a date without entries is empty`() = runTest {
        dao.insert(entry("2026-12-16", createdAt = 1))

        assertEquals(emptyList<MealEntryEntity>(), dao.observeByDate("2026-12-01").first())
    }

    @Test
    fun `deleting the food keeps the entry and its snapshot`() = runTest {
        dao.insert(entry("2026-12-16", createdAt = 1, kcal = 10.2))

        foodDao.delete(foodId)

        val stored = dao.observeByDate("2026-12-16").first().single()
        assertNull(stored.foodId)
        assertEquals("Wet food", stored.foodNameSnapshot)
        assertEquals(85.0, stored.energyDensitySnapshot, 0.0)
        assertEquals(10.2, stored.energyKcal, 0.0)
    }
}

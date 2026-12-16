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
    fun `dated kcal lists every entry newest date first and in logging order within a day`() = runTest {
        dao.insert(entry("2026-12-15", createdAt = 5, kcal = 1.0))
        dao.insert(entry("2026-12-16", createdAt = 30, kcal = 3.0))
        dao.insert(entry("2026-12-02", createdAt = 1, kcal = 9.0))
        dao.insert(entry("2026-12-16", createdAt = 10, kcal = 2.0))
        dao.insert(entry("2026-12-15", createdAt = 4, kcal = 0.5))

        val rows = dao.observeDatedKcal().first()

        assertEquals(
            listOf(
                DatedKcalRow("2026-12-16", 2.0),
                DatedKcalRow("2026-12-16", 3.0),
                DatedKcalRow("2026-12-15", 0.5),
                DatedKcalRow("2026-12-15", 1.0),
                DatedKcalRow("2026-12-02", 9.0)
            ),
            rows
        )
    }

    @Test
    fun `dated kcal follows deletions and date moves`() = runTest {
        val first = dao.insert(entry("2026-12-15", createdAt = 1, kcal = 1.0))
        val second = dao.insert(entry("2026-12-16", createdAt = 2, kcal = 2.0))

        dao.delete(first)
        dao.updateAmount(second, localDate = "2026-12-14", amount = 1.0, energyKcal = 4.0, updatedAt = 3)

        assertEquals(listOf(DatedKcalRow("2026-12-14", 4.0)), dao.observeDatedKcal().first())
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

        // The app never deletes a logged food (guarded in FoodDao); the FK still protects entries.
        db.openHelper.writableDatabase.execSQL("DELETE FROM food WHERE id = ?", arrayOf<Any>(foodId))

        val stored = dao.observeByDate("2026-12-16").first().single()
        assertNull(stored.foodId)
        assertEquals("Wet food", stored.foodNameSnapshot)
        assertEquals(85.0, stored.energyDensitySnapshot, 0.0)
        assertEquals(10.2, stored.energyKcal, 0.0)
    }

    @Test
    fun `amount edit changes only amount date kcal and updated time`() = runTest {
        val id = dao.insert(entry("2026-12-16", createdAt = 1))

        dao.updateAmount(id, localDate = "2026-12-14", amount = 20.0, energyKcal = 17.0, updatedAt = 9)

        val stored = dao.getById(id)!!
        assertEquals("2026-12-14", stored.localDate)
        assertEquals(20.0, stored.amount, 0.0)
        assertEquals(17.0, stored.energyKcal, 0.0)
        assertEquals(85.0, stored.energyDensitySnapshot, 0.0)
        assertEquals("Wet food", stored.foodNameSnapshot)
        assertEquals(1L, stored.createdAt)
        assertEquals(9L, stored.updatedAt)
    }

    @Test
    fun `snapshot update replaces the food and its snapshot`() = runTest {
        val id = dao.insert(entry("2026-12-16", createdAt = 1))
        val milkId = foodDao.insert(
            FoodEntity(
                name = "Milk",
                brand = null,
                unit = "ML",
                energyKcal = 70.0,
                imagePath = null,
                notes = null,
                archived = false,
                createdAt = 0,
                updatedAt = 0
            )
        )

        dao.updateSnapshot(
            id = id,
            localDate = "2026-12-16",
            foodId = milkId,
            foodName = "Milk",
            energyDensity = 70.0,
            unit = "ML",
            amount = 20.0,
            energyKcal = 14.0,
            updatedAt = 5
        )

        val stored = dao.getById(id)!!
        assertEquals(milkId, stored.foodId)
        assertEquals("Milk", stored.foodNameSnapshot)
        assertEquals("ML", stored.unitSnapshot)
        assertEquals(14.0, stored.energyKcal, 0.0)
    }

    @Test
    fun `delete removes only that entry`() = runTest {
        val gone = dao.insert(entry("2026-12-16", createdAt = 1))
        val kept = dao.insert(entry("2026-12-16", createdAt = 2))

        dao.delete(gone)

        assertNull(dao.getById(gone))
        assertEquals(listOf(kept), dao.observeByDate("2026-12-16").first().map { it.id })
    }

    @Test
    fun `recent food ids follow the latest use and skip deleted foods`() = runTest {
        val otherId = foodDao.insert(
            FoodEntity(
                name = "Other",
                brand = null,
                unit = "G",
                energyKcal = 50.0,
                imagePath = null,
                notes = null,
                archived = false,
                createdAt = 0,
                updatedAt = 0
            )
        )
        dao.insert(entry("2026-12-16", createdAt = 1))
        dao.insert(entry("2026-12-16", createdAt = 2).copy(foodId = otherId))

        assertEquals(listOf(otherId, foodId), dao.observeRecentFoodIds().first())

        dao.insert(entry("2026-12-10", createdAt = 3))
        assertEquals(listOf(foodId, otherId), dao.observeRecentFoodIds().first())

        db.openHelper.writableDatabase.execSQL("DELETE FROM food WHERE id = ?", arrayOf<Any>(otherId))
        assertEquals(listOf(foodId), dao.observeRecentFoodIds().first())
    }
}

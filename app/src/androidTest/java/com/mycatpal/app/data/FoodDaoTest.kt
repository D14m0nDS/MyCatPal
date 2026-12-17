package com.mycatpal.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoodDaoTest {
    private lateinit var db: MyCatPalDatabase
    private lateinit var dao: FoodDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MyCatPalDatabase::class.java).build()
        dao = db.foodDao()
    }

    @After
    fun tearDown() = db.close()

    private fun food(name: String, unit: String = "G", energy: Double? = 350.0, archived: Boolean = false) = FoodEntity(
        name = name,
        brand = null,
        unit = unit,
        energyKcal = energy,
        imagePath = null,
        notes = null,
        archived = archived,
        createdAt = 1L,
        updatedAt = 1L
    )

    @Test
    fun `inserted food is stored with all fields`() = runTest {
        val id = dao.insert(
            food("Treats", unit = "PIECE", energy = 2.5).copy(brand = "Brand", notes = "Note")
        )

        val stored = dao.observeFoods(includeArchived = false).first().single()
        assertEquals(id, stored.id)
        assertEquals("Treats", stored.name)
        assertEquals("Brand", stored.brand)
        assertEquals("PIECE", stored.unit)
        assertEquals(2.5, stored.energyKcal!!, 0.0)
        assertEquals("Note", stored.notes)
    }

    @Test
    fun `draft food keeps null energy`() = runTest {
        dao.insert(food("Draft", energy = null))

        assertNull(dao.observeFoods(includeArchived = false).first().single().energyKcal)
    }

    @Test
    fun `active foods are sorted by name ignoring case`() = runTest {
        dao.insert(food("beta"))
        dao.insert(food("Alpha"))
        dao.insert(food("Gamma"))

        assertEquals(
            listOf("Alpha", "beta", "Gamma"),
            dao.observeFoods(includeArchived = false).first().map {
                it.name
            }
        )
    }

    @Test
    fun `archived foods are hidden unless included`() = runTest {
        dao.insert(food("Visible"))
        dao.insert(food("Hidden", archived = true))

        assertEquals(listOf("Visible"), dao.observeFoods(includeArchived = false).first().map { it.name })
        assertEquals(listOf("Hidden", "Visible"), dao.observeFoods(includeArchived = true).first().map { it.name })
    }

    @Test
    fun `getById returns the food or null`() = runTest {
        val id = dao.insert(food("Found"))

        assertEquals("Found", dao.getById(id)?.name)
        assertNull(dao.getById(id + 100))
    }

    @Test
    fun `updateDetails changes editable fields and the image and keeps the rest`() = runTest {
        val id = dao.insert(food("Draft", energy = null).copy(imagePath = "img.jpg", archived = true))

        dao.updateDetails(id, "Done", "Brand", "ML", 70.0, "Note", imagePath = "new.jpg", updatedAt = 5L)

        val stored = dao.getById(id)!!
        assertEquals("Done", stored.name)
        assertEquals("Brand", stored.brand)
        assertEquals("ML", stored.unit)
        assertEquals(70.0, stored.energyKcal!!, 0.0)
        assertEquals("Note", stored.notes)
        assertEquals(5L, stored.updatedAt)
        assertEquals(1L, stored.createdAt)
        assertEquals("new.jpg", stored.imagePath)
        assertTrue(stored.archived)
    }

    @Test
    fun `imagePaths lists only foods with an image`() = runTest {
        dao.insert(food("With photo").copy(imagePath = "a.jpg"))
        dao.insert(food("No photo"))
        dao.insert(food("Archived photo", archived = true).copy(imagePath = "b.jpg"))

        assertEquals(setOf("a.jpg", "b.jpg"), dao.imagePaths().toSet())
    }

    @Test
    fun `setArchived archives and restores`() = runTest {
        val id = dao.insert(food("Food"))

        dao.setArchived(id, archived = true, updatedAt = 7L)
        assertTrue(dao.observeFoods(includeArchived = false).first().isEmpty())
        assertEquals(7L, dao.getById(id)!!.updatedAt)

        dao.setArchived(id, archived = false, updatedAt = 8L)
        assertEquals(listOf("Food"), dao.observeFoods(includeArchived = false).first().map { it.name })
    }

    @Test
    fun `delete removes only that never logged food`() = runTest {
        val gone = dao.insert(food("Gone"))
        dao.insert(food("Kept"))

        assertEquals(1, dao.deleteIfNeverLogged(gone))

        assertNull(dao.getById(gone))
        assertEquals(listOf("Kept"), dao.observeFoods(includeArchived = true).first().map { it.name })
    }

    @Test
    fun `a logged food is not deleted`() = runTest {
        val logged = dao.insert(food("Logged"))
        db.mealEntryDao().insert(
            MealEntryEntity(
                localDate = "2026-12-16",
                foodId = logged,
                foodNameSnapshot = "Logged",
                energyDensitySnapshot = 350.0,
                unitSnapshot = "G",
                amount = 10.0,
                energyKcal = 35.0,
                createdAt = 1L,
                updatedAt = 1L
            )
        )

        assertEquals(1, dao.countEntries(logged))
        assertEquals(0, dao.deleteIfNeverLogged(logged))
        assertEquals("Logged", dao.getById(logged)?.name)
    }
}

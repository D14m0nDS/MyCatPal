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

        val stored = dao.observeActive().first().single()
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

        assertNull(dao.observeActive().first().single().energyKcal)
    }

    @Test
    fun `active foods are sorted by name ignoring case`() = runTest {
        dao.insert(food("beta"))
        dao.insert(food("Alpha"))
        dao.insert(food("Gamma"))

        assertEquals(listOf("Alpha", "beta", "Gamma"), dao.observeActive().first().map { it.name })
    }

    @Test
    fun `archived foods are not active`() = runTest {
        dao.insert(food("Visible"))
        dao.insert(food("Hidden", archived = true))

        assertEquals(listOf("Visible"), dao.observeActive().first().map { it.name })
    }
}

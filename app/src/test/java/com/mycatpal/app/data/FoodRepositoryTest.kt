package com.mycatpal.app.data

import com.mycatpal.app.domain.FoodInput
import com.mycatpal.app.domain.FoodUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodRepositoryTest {
    private val loggedFoodIds = mutableSetOf<Long>()
    private val dao = FakeFoodDao(entryCount = { if (it in loggedFoodIds) 1 else 0 })
    private var now = 1_000L
    private val repository = FoodRepository(dao, clock = { now })

    @Test
    fun `adds a food with trimmed text and timestamps`() = runTest {
        repository.addFood(FoodInput(" Wet food ", brand = " Brand ", FoodUnit.G, 85.0, notes = " Pouch "))

        val stored = dao.foods.value.single()
        assertEquals("Wet food", stored.name)
        assertEquals("Brand", stored.brand)
        assertEquals("Pouch", stored.notes)
        assertEquals("G", stored.unit)
        assertEquals(1_000L, stored.createdAt)
        assertEquals(1_000L, stored.updatedAt)
        assertFalse(stored.archived)
    }

    @Test
    fun `blank optional text is stored as null`() = runTest {
        repository.addFood(FoodInput("Milk", brand = "  ", FoodUnit.ML, 70.0, notes = ""))

        val stored = dao.foods.value.single()
        assertNull(stored.brand)
        assertNull(stored.notes)
    }

    @Test
    fun `maps every unit to its storage key and back`() = runTest {
        FoodUnit.entries.forEach { repository.addFood(FoodInput(it.name, null, it, 1.0, null)) }

        assertEquals(listOf("G", "ML", "PIECE"), dao.foods.value.map { it.unit })
        assertEquals(
            FoodUnit.entries.toList(),
            repository.observeFoods(includeArchived = false).first().sortedBy { it.id }.map { it.unit }
        )
    }

    @Test
    fun `food without energy is a draft`() = runTest {
        repository.addFood(FoodInput("Unknown", null, FoodUnit.G, null, null))

        assertTrue(repository.observeFoods(includeArchived = false).first().single().isDraft)
    }

    @Test
    fun `update replaces details and keeps creation time and archive state`() = runTest {
        val id = repository.addFood(FoodInput("Treats", null, FoodUnit.G, null, null))
        repository.setArchived(id, true)
        now = 2_000L

        repository.updateFood(id, FoodInput(" Treats v2 ", " Brand ", FoodUnit.PIECE, 2.5, " "))

        val stored = dao.foods.value.single()
        assertEquals("Treats v2", stored.name)
        assertEquals("Brand", stored.brand)
        assertEquals("PIECE", stored.unit)
        assertEquals(2.5, stored.energyKcal!!, 0.0)
        assertNull(stored.notes)
        assertTrue(stored.archived)
        assertEquals(1_000L, stored.createdAt)
        assertEquals(2_000L, stored.updatedAt)
    }

    @Test
    fun `archived foods are listed only when asked`() = runTest {
        val id = repository.addFood(FoodInput("Old food", null, FoodUnit.G, 80.0, null))
        repository.addFood(FoodInput("New food", null, FoodUnit.G, 90.0, null))

        repository.setArchived(id, true)

        assertEquals(listOf("New food"), repository.observeFoods(includeArchived = false).first().map { it.name })
        assertEquals(
            listOf("New food", "Old food"),
            repository.observeFoods(includeArchived = true).first().map { it.name }
        )

        repository.setArchived(id, false)
        assertFalse(repository.getFood(id)!!.archived)
    }

    @Test
    fun `delete removes the food`() = runTest {
        val id = repository.addFood(FoodInput("Gone", null, FoodUnit.G, 80.0, null))

        val deleted = repository.deleteFood(id)

        assertTrue(deleted)

        assertNull(repository.getFood(id))
    }

    @Test
    fun `a logged food is not deleted`() = runTest {
        val id = repository.addFood(FoodInput("Logged", null, FoodUnit.G, 80.0, null))
        loggedFoodIds += id

        val deleted = repository.deleteFood(id)

        assertFalse(deleted)
        assertEquals("Logged", repository.getFood(id)?.name)
        assertEquals(1, repository.countEntries(id))
    }
}

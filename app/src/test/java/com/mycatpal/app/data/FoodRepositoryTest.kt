package com.mycatpal.app.data

import com.mycatpal.app.domain.FoodUnit
import com.mycatpal.app.domain.NewFood
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodRepositoryTest {
    private val dao = FakeFoodDao()
    private val repository = FoodRepository(dao, clock = { 1_000L })

    @Test
    fun `adds a food with trimmed text and timestamps`() = runTest {
        repository.addFood(NewFood(" Wet food ", brand = " Brand ", FoodUnit.G, 85.0, notes = " Pouch "))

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
        repository.addFood(NewFood("Milk", brand = "  ", FoodUnit.ML, 70.0, notes = ""))

        val stored = dao.foods.value.single()
        assertNull(stored.brand)
        assertNull(stored.notes)
    }

    @Test
    fun `maps every unit to its storage key and back`() = runTest {
        FoodUnit.entries.forEach { repository.addFood(NewFood(it.name, null, it, 1.0, null)) }

        assertEquals(listOf("G", "ML", "PIECE"), dao.foods.value.map { it.unit })
        assertEquals(
            FoodUnit.entries.toList(),
            repository.observeActiveFoods().first().sortedBy { it.id }.map { it.unit }
        )
    }

    @Test
    fun `food without energy is a draft`() = runTest {
        repository.addFood(NewFood("Unknown", null, FoodUnit.G, null, null))

        assertTrue(repository.observeActiveFoods().first().single().isDraft)
    }
}

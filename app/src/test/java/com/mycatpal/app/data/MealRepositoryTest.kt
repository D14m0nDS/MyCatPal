package com.mycatpal.app.data

import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodUnit
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class MealRepositoryTest {
    private val dao = FakeMealEntryDao()
    private val repository = MealRepository(dao, clock = { 5_000L })
    private val date = LocalDate.of(2026, 12, 16)
    private val food = Food(3, "Treats", null, FoodUnit.PIECE, energyKcal = 2.5, notes = null, archived = false)

    @Test
    fun `stores the snapshot with an ISO date and timestamps`() = runTest {
        repository.addEntry(food, amount = 4.0, date = date)

        val stored = dao.entries.value.single()
        assertEquals("2026-12-16", stored.localDate)
        assertEquals(3L, stored.foodId)
        assertEquals("Treats", stored.foodNameSnapshot)
        assertEquals(2.5, stored.energyDensitySnapshot, 0.0)
        assertEquals("PIECE", stored.unitSnapshot)
        assertEquals(4.0, stored.amount, 0.0)
        assertEquals(10.0, stored.energyKcal, 1e-9)
        assertEquals(5_000L, stored.createdAt)
        assertEquals(5_000L, stored.updatedAt)
    }

    @Test
    fun `observes the entries of one date as domain objects`() = runTest {
        repository.addEntry(food, amount = 1.0, date = date.minusDays(1))
        repository.addEntry(food, amount = 2.0, date = date)

        val entries = repository.observeEntries(date).first()

        assertEquals(1, entries.size)
        assertEquals(date, entries.single().date)
        assertEquals(FoodUnit.PIECE, entries.single().unit)
        assertEquals(5.0, entries.single().energyKcal, 1e-9)
    }
}

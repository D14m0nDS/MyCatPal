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
    fun `day summaries total each day newest first`() = runTest {
        repository.addEntry(food, amount = 4.0, date = date.minusDays(2))
        repository.addEntry(food, amount = 1.0, date = date)
        repository.addEntry(food, amount = 2.0, date = date)

        val days = repository.observeDaySummaries().first()

        assertEquals(listOf(date, date.minusDays(2)), days.map { it.date })
        assertEquals(7.5, days[0].totalKcal, 1e-9)
        assertEquals(2, days[0].entryCount)
        assertEquals(10.0, days[1].totalKcal, 1e-9)
    }

    @Test
    fun `a day's summary total equals the total Today shows`() = runTest {
        val ml = Food(4, "Milk", null, FoodUnit.ML, energyKcal = 70.3, notes = null, archived = false)
        listOf(13.7, 0.3, 21.9, 5.5).forEach { repository.addEntry(ml, amount = it, date = date) }

        val todayTotal = repository.observeEntries(date).first().sumOf { it.energyKcal }

        assertEquals(todayTotal, repository.observeDaySummaries().first().single().totalKcal, 0.0)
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

    @Test
    fun `editing the amount recomputes kcal from the entry's own density`() = runTest {
        val id = repository.addEntry(food, amount = 4.0, date = date)
        val entry = repository.getEntry(id)!!

        repository.updateAmount(entry, amount = 6.0, date = date)

        val stored = dao.entries.value.single()
        assertEquals(2.5, stored.energyDensitySnapshot, 0.0)
        assertEquals(6.0, stored.amount, 0.0)
        assertEquals(15.0, stored.energyKcal, 1e-9)
    }

    @Test
    fun `editing can move the entry to another date`() = runTest {
        val id = repository.addEntry(food, amount = 4.0, date = date)

        repository.updateAmount(repository.getEntry(id)!!, amount = 4.0, date = date.minusDays(2))

        assertEquals("2026-12-14", dao.entries.value.single().localDate)
    }

    @Test
    fun `switching food replaces the whole snapshot`() = runTest {
        val id = repository.addEntry(food, amount = 4.0, date = date)
        val milk = Food(9, "Milk", null, FoodUnit.ML, energyKcal = 70.0, notes = null, archived = false)

        repository.switchFood(id, milk, amount = 20.0, date = date)

        val stored = dao.entries.value.single()
        assertEquals(9L, stored.foodId)
        assertEquals("Milk", stored.foodNameSnapshot)
        assertEquals(70.0, stored.energyDensitySnapshot, 0.0)
        assertEquals("ML", stored.unitSnapshot)
        assertEquals(20.0, stored.amount, 0.0)
        assertEquals(14.0, stored.energyKcal, 1e-9)
        assertEquals(5_000L, stored.createdAt)
    }

    @Test
    fun `delete removes the entry`() = runTest {
        val id = repository.addEntry(food, amount = 4.0, date = date)

        repository.deleteEntry(id)

        assertEquals(null, repository.getEntry(id))
    }

    @Test
    fun `recent food ids are ordered by latest logging, not by edits`() = runTest {
        var now = 0L
        val timed = MealRepository(dao, clock = { now })
        val milk = food.copy(id = 9)
        now = 1
        timed.addEntry(food, 1.0, date)
        now = 2
        timed.addEntry(milk, 1.0, date)
        now = 3
        timed.addEntry(food.copy(id = 11), 1.0, date)

        assertEquals(listOf(11L, 9L, 3L), timed.observeRecentFoodIds().first())

        now = 4
        timed.updateAmount(timed.getEntry(1)!!, 2.0, date)
        assertEquals(listOf(11L, 9L, 3L), timed.observeRecentFoodIds().first())
    }
}

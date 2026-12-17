package com.mycatpal.app.data

import com.mycatpal.app.domain.FoodInput
import com.mycatpal.app.domain.FoodUnit
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FoodRepositoryTest {
    private val loggedFoodIds = mutableSetOf<Long>()
    private val dao = FakeFoodDao(entryCount = { if (it in loggedFoodIds) 1 else 0 })
    private var now = 1_000L

    @get:Rule
    val temp = TemporaryFolder()

    private val images by lazy { ImageStore(temp.newFolder("images")) }
    private val repository by lazy { FoodRepository(dao, images, clock = { now }) }

    private fun storedImage(): String = images.newFile().apply { writeText("jpeg") }.path

    private fun food(imagePath: String?) = FoodInput("Wet food", null, FoodUnit.G, 85.0, null, imagePath)

    @Test
    fun `adds a food with trimmed text and timestamps`() = runTest {
        repository.addFood(
            FoodInput(" Wet food ", brand = " Brand ", FoodUnit.G, 85.0, notes = " Pouch ", imagePath = null)
        )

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
        repository.addFood(FoodInput("Milk", brand = "  ", FoodUnit.ML, 70.0, notes = "", imagePath = null))

        val stored = dao.foods.value.single()
        assertNull(stored.brand)
        assertNull(stored.notes)
    }

    @Test
    fun `maps every unit to its storage key and back`() = runTest {
        FoodUnit.entries.forEach { repository.addFood(FoodInput(it.name, null, it, 1.0, null, imagePath = null)) }

        assertEquals(listOf("G", "ML", "PIECE"), dao.foods.value.map { it.unit })
        assertEquals(
            FoodUnit.entries.toList(),
            repository.observeFoods(includeArchived = false).first().sortedBy { it.id }.map { it.unit }
        )
    }

    @Test
    fun `food without energy is a draft`() = runTest {
        repository.addFood(FoodInput("Unknown", null, FoodUnit.G, null, null, imagePath = null))

        assertTrue(repository.observeFoods(includeArchived = false).first().single().isDraft)
    }

    @Test
    fun `update replaces details and keeps creation time and archive state`() = runTest {
        val id = repository.addFood(FoodInput("Treats", null, FoodUnit.G, null, null, imagePath = null))
        repository.setArchived(id, true)
        now = 2_000L

        repository.updateFood(id, FoodInput(" Treats v2 ", " Brand ", FoodUnit.PIECE, 2.5, " ", imagePath = null))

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
        val id = repository.addFood(FoodInput("Old food", null, FoodUnit.G, 80.0, null, imagePath = null))
        repository.addFood(FoodInput("New food", null, FoodUnit.G, 90.0, null, imagePath = null))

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
        val id = repository.addFood(FoodInput("Gone", null, FoodUnit.G, 80.0, null, imagePath = null))

        val deleted = repository.deleteFood(id)

        assertTrue(deleted)

        assertNull(repository.getFood(id))
    }

    @Test
    fun `a logged food is not deleted`() = runTest {
        val id = repository.addFood(FoodInput("Logged", null, FoodUnit.G, 80.0, null, imagePath = null))
        loggedFoodIds += id

        val deleted = repository.deleteFood(id)

        assertFalse(deleted)
        assertEquals("Logged", repository.getFood(id)?.name)
        assertEquals(1, repository.countEntries(id))
    }

    @Test
    fun `a new food keeps its image path`() = runTest {
        val image = storedImage()

        val id = repository.addFood(food(image))

        assertEquals(image, repository.getFood(id)?.imagePath)
    }

    @Test
    fun `replacing the image deletes the old file`() = runTest {
        val old = storedImage()
        val new = storedImage()
        val id = repository.addFood(food(old))

        repository.updateFood(id, food(new))

        assertEquals(new, dao.getById(id)?.imagePath)
        assertFalse(File(old).exists())
        assertTrue(File(new).exists())
    }

    @Test
    fun `removing the image deletes its file`() = runTest {
        val image = storedImage()
        val id = repository.addFood(food(image))

        repository.updateFood(id, food(imagePath = null))

        assertNull(dao.getById(id)?.imagePath)
        assertFalse(File(image).exists())
    }

    @Test
    fun `saving other changes keeps the image file`() = runTest {
        val image = storedImage()
        val id = repository.addFood(food(image))

        repository.updateFood(id, food(image).copy(name = "Renamed"))

        assertTrue(File(image).exists())
    }

    @Test
    fun `deleting a food deletes its image`() = runTest {
        val image = storedImage()
        val id = repository.addFood(food(image))

        assertTrue(repository.deleteFood(id))

        assertFalse(File(image).exists())
    }

    @Test
    fun `a refused delete keeps the image`() = runTest {
        val image = storedImage()
        val id = repository.addFood(food(image))
        loggedFoodIds += id

        assertFalse(repository.deleteFood(id))

        assertTrue(File(image).exists())
    }

    @Test
    fun `unused images are removed and used ones kept`() = runTest {
        val used = storedImage()
        val unsaved = storedImage()
        repository.addFood(food(used))

        assertEquals(1, repository.deleteUnusedImages())

        assertTrue(File(used).exists())
        assertFalse(File(unsaved).exists())
    }
}

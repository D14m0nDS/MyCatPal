package com.mycatpal.app.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mycatpal.app.backup.BackupDecodeResult
import com.mycatpal.app.backup.backupToSnapshot
import com.mycatpal.app.backup.decodeBackup
import com.mycatpal.app.backup.encodeBackup
import com.mycatpal.app.backup.snapshotToBackup
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupDaoTest {
    private lateinit var db: MyCatPalDatabase
    private lateinit var dao: BackupDao

    @Before
    fun setUp() {
        db = newDatabase()
        dao = db.backupDao()
    }

    @After
    fun tearDown() = db.close()

    private fun newDatabase() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        MyCatPalDatabase::class.java
    ).build()

    private fun food(id: Long, name: String) =
        FoodEntity(id, name, null, "G", 85.0, null, null, archived = false, createdAt = id, updatedAt = id)

    private fun entry(id: Long, foodId: Long?, kcal: Double = 42.5) =
        MealEntryEntity(id, "2026-12-16", foodId, "Food $foodId", 85.0, "G", 50.0, kcal, createdAt = id, updatedAt = id)

    private val profile = CatProfileEntity(
        name = "Mia",
        birthDate = null,
        weightKg = 4.2,
        neutered = "NO",
        activityLevel = null,
        notes = null,
        dailyTargetKcal = 230.0,
        targetSource = "MANUAL",
        updatedAt = 1L
    )

    private val current = DatabaseSnapshot(
        profile = profile,
        foods = listOf(food(1, "Old wet"), food(2, "Old dry")),
        entries = listOf(entry(1, 1), entry(2, null))
    )

    private val imported = DatabaseSnapshot(
        profile = null,
        foods = listOf(food(10, "New wet"), food(12, "New treats")),
        entries = listOf(entry(5, 12), entry(9, 10), entry(11, null))
    )

    @Test
    fun `snapshot reads every row`() = runTest {
        dao.replaceAll(current)

        assertEquals(current, dao.snapshot())
    }

    @Test
    fun `replace all removes old rows and keeps the imported ids`() = runTest {
        dao.replaceAll(current)

        dao.replaceAll(imported)

        assertEquals(imported, dao.snapshot())
    }

    @Test
    fun `a failing import changes nothing`() = runTest {
        dao.replaceAll(current)
        val broken = imported.copy(entries = imported.entries + entry(20, foodId = 99))

        val result = runCatching { dao.replaceAll(broken) }

        assertTrue(result.exceptionOrNull() is SQLiteConstraintException)
        assertEquals(current, dao.snapshot())
    }

    @Test
    fun `new rows after an import get fresh ids`() = runTest {
        dao.replaceAll(imported)

        val foodId = db.foodDao().insert(food(0, "Added later"))

        assertFalse(foodId in imported.foods.map { it.id })
    }

    @Test
    fun `a database exported to JSON imports into another unchanged`() = runTest {
        dao.replaceAll(current)
        val text = encodeBackup(snapshotToBackup(dao.snapshot(), exportedAt = 5L))
        val other = newDatabase()
        try {
            val decoded = decodeBackup(text, LocalDate.of(2026, 12, 16)) as BackupDecodeResult.Valid

            other.backupDao().replaceAll(backupToSnapshot(decoded.backup))

            assertEquals(current, other.backupDao().snapshot())
        } finally {
            other.close()
        }
    }
}

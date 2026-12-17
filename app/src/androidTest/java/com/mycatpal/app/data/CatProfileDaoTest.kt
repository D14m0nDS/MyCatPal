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
class CatProfileDaoTest {
    private lateinit var db: MyCatPalDatabase
    private lateinit var dao: CatProfileDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MyCatPalDatabase::class.java).build()
        dao = db.catProfileDao()
    }

    @After
    fun tearDown() = db.close()

    private val profile = CatProfileEntity(
        name = "Mia",
        birthDate = "2022-04-03",
        weightKg = 4.2,
        neutered = "YES",
        activityLevel = "NORMAL",
        notes = "Indoor",
        dailyTargetKcal = 230.5,
        targetSource = "AI_ESTIMATE",
        updatedAt = 10L
    )

    @Test
    fun `there is no profile until one is saved`() = runTest {
        assertNull(dao.get())
        assertNull(dao.observe().first())
    }

    @Test
    fun `saved profile is stored with all fields`() = runTest {
        dao.upsert(profile)

        assertEquals(profile, dao.get())
        assertEquals(profile, dao.observe().first())
    }

    @Test
    fun `saving again replaces the single row and can clear optional fields`() = runTest {
        dao.upsert(profile)
        val cleared = CatProfileEntity(
            name = "Luna",
            birthDate = null,
            weightKg = null,
            neutered = null,
            activityLevel = null,
            notes = null,
            dailyTargetKcal = null,
            targetSource = null,
            updatedAt = 20L
        )

        dao.upsert(cleared)

        assertEquals(cleared, dao.get())
        db.query("SELECT COUNT(*) FROM cat_profile", null).use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
    }

    @Test
    fun `updating the target changes only the target columns and the time`() = runTest {
        dao.upsert(profile)

        val rows = dao.updateTarget(250.0, "AI_ESTIMATE", 20L)

        assertEquals(1, rows)
        assertEquals(profile.copy(dailyTargetKcal = 250.0, targetSource = "AI_ESTIMATE", updatedAt = 20L), dao.get())
    }

    @Test
    fun `updating the target without a profile changes nothing`() = runTest {
        assertEquals(0, dao.updateTarget(250.0, "AI_ESTIMATE", 20L))
        assertNull(dao.get())
    }
}

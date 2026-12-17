package com.mycatpal.app.data

import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.CatProfile
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRepositoryTest {
    private val dao = FakeCatProfileDao()
    private var now = 1_000L
    private val repository = ProfileRepository(dao, clock = { now })

    private val full = CatProfile(
        name = "Mia",
        birthDate = LocalDate.of(2022, 4, 3),
        weightKg = 4.2,
        neutered = Neutered.YES,
        activityLevel = ActivityLevel.NORMAL,
        notes = "Indoor",
        dailyTargetKcal = 230.0,
        targetSource = TargetSource.MANUAL
    )

    @Test
    fun `there is no profile before the first save`() = runTest {
        assertNull(repository.getProfile())
        assertNull(repository.observeProfile().first())
    }

    @Test
    fun `a saved profile reads back with every field`() = runTest {
        repository.saveProfile(full)

        assertEquals(full, repository.getProfile())
        assertEquals(full, repository.observeProfile().first())
        val stored = dao.profile.value!!
        assertEquals("2022-04-03", stored.birthDate)
        assertEquals("YES", stored.neutered)
        assertEquals("NORMAL", stored.activityLevel)
        assertEquals("MANUAL", stored.targetSource)
        assertEquals(1_000L, stored.updatedAt)
    }

    @Test
    fun `text is trimmed and blank notes are stored as null`() = runTest {
        repository.saveProfile(full.copy(name = "  Mia  ", notes = "   "))

        assertEquals("Mia", dao.profile.value!!.name)
        assertNull(dao.profile.value!!.notes)
    }

    @Test
    fun `saving again replaces the single profile`() = runTest {
        repository.saveProfile(full)
        now = 2_000L

        repository.saveProfile(full.copy(name = "Luna", dailyTargetKcal = null, targetSource = null))

        val profile = repository.getProfile()!!
        assertEquals("Luna", profile.name)
        assertNull(profile.dailyTargetKcal)
        assertNull(profile.targetSource)
        assertEquals(2_000L, dao.profile.value!!.updatedAt)
    }

    @Test
    fun `maps every enum value to its storage key and back`() = runTest {
        Neutered.entries.forEach {
            repository.saveProfile(full.copy(neutered = it))
            assertEquals(it, repository.getProfile()!!.neutered)
        }
        ActivityLevel.entries.forEach {
            repository.saveProfile(full.copy(activityLevel = it))
            assertEquals(it, repository.getProfile()!!.activityLevel)
        }
        TargetSource.entries.forEach {
            repository.saveProfile(full.copy(targetSource = it))
            assertEquals(it, repository.getProfile()!!.targetSource)
        }
    }

    @Test
    fun `a profile with only a name keeps every other field empty`() = runTest {
        val minimal = CatProfile("Mia", null, null, null, null, null, null, null)

        repository.saveProfile(minimal)

        assertEquals(minimal, repository.getProfile())
    }

    // Accepting an AI estimate (M11)

    @Test
    fun `setting the target changes only the target and its source`() = runTest {
        repository.saveProfile(full)
        now = 2_000L

        val saved = repository.setTarget(245.5, TargetSource.AI_ESTIMATE)

        assertTrue(saved)
        assertEquals(
            full.copy(dailyTargetKcal = 245.5, targetSource = TargetSource.AI_ESTIMATE),
            repository.getProfile()
        )
        assertEquals(2_000L, dao.profile.value!!.updatedAt)
    }

    @Test
    fun `setting the target keeps empty profile fields empty`() = runTest {
        val sparse = CatProfile("Mia", null, null, null, null, null, null, null)
        repository.saveProfile(sparse)

        repository.setTarget(200.0, TargetSource.AI_ESTIMATE)

        assertEquals(
            sparse.copy(dailyTargetKcal = 200.0, targetSource = TargetSource.AI_ESTIMATE),
            repository.getProfile()
        )
    }

    @Test
    fun `setting the target without a profile saves nothing`() = runTest {
        assertFalse(repository.setTarget(200.0, TargetSource.AI_ESTIMATE))
        assertNull(repository.getProfile())
    }
}

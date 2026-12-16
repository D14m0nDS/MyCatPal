package com.mycatpal.app.data

import com.mycatpal.app.domain.CatProfile
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProfileRepository(private val dao: CatProfileDao, private val clock: () -> Long = System::currentTimeMillis) {
    /** The profile, or null until it is saved for the first time. */
    fun observeProfile(): Flow<CatProfile?> = dao.observe().map { it?.toDomain() }

    suspend fun getProfile(): CatProfile? = dao.get()?.toDomain()

    /** Saves every field as given; text is trimmed and blank notes become null. */
    suspend fun saveProfile(profile: CatProfile) = dao.upsert(
        CatProfileEntity(
            name = profile.name.trim(),
            birthDate = profile.birthDate?.toString(),
            weightKg = profile.weightKg,
            neutered = profile.neutered?.let(ProfileColumns::toColumn),
            activityLevel = profile.activityLevel?.let(ProfileColumns::toColumn),
            notes = profile.notes?.trim()?.ifEmpty { null },
            dailyTargetKcal = profile.dailyTargetKcal,
            targetSource = profile.targetSource?.let(ProfileColumns::toColumn),
            updatedAt = clock()
        )
    )
}

private fun CatProfileEntity.toDomain() = CatProfile(
    name = name,
    birthDate = birthDate?.let(LocalDate::parse),
    weightKg = weightKg,
    neutered = neutered?.let(ProfileColumns::neuteredFromColumn),
    activityLevel = activityLevel?.let(ProfileColumns::activityLevelFromColumn),
    notes = notes,
    dailyTargetKcal = dailyTargetKcal,
    targetSource = targetSource?.let(ProfileColumns::targetSourceFromColumn)
)

package com.mycatpal.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [CatProfileDao] for JVM tests: one optional row, like the real table. */
class FakeCatProfileDao : CatProfileDao {
    val profile = MutableStateFlow<CatProfileEntity?>(null)

    override fun observe(): Flow<CatProfileEntity?> = profile

    override suspend fun get(): CatProfileEntity? = profile.value

    override suspend fun upsert(profile: CatProfileEntity) {
        check(profile.id == CatProfileEntity.SINGLE_ID) { "Only the single profile row exists" }
        this.profile.value = profile
    }

    override suspend fun updateTarget(kcal: Double, source: String, updatedAt: Long): Int {
        val current = profile.value ?: return 0
        profile.value = current.copy(dailyTargetKcal = kcal, targetSource = source, updatedAt = updatedAt)
        return 1
    }
}

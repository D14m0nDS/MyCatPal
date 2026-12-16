package com.mycatpal.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [MealEntryDao] for JVM tests; mirrors the real queries. */
class FakeMealEntryDao : MealEntryDao {
    val entries = MutableStateFlow<List<MealEntryEntity>>(emptyList())
    private var nextId = 1L

    override fun observeByDate(localDate: String): Flow<List<MealEntryEntity>> = entries.map { all ->
        all.filter { it.localDate == localDate }.sortedWith(compareBy(MealEntryEntity::createdAt, MealEntryEntity::id))
    }

    override suspend fun insert(entry: MealEntryEntity): Long {
        val id = nextId++
        entries.update { it + entry.copy(id = id) }
        return id
    }
}

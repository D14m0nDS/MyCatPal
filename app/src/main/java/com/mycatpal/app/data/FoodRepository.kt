package com.mycatpal.app.data

import com.mycatpal.app.domain.Food
import com.mycatpal.app.domain.FoodInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FoodRepository(
    private val dao: FoodDao,
    private val images: ImageStore,
    private val clock: () -> Long = System::currentTimeMillis
) {
    fun observeFoods(includeArchived: Boolean): Flow<List<Food>> =
        dao.observeFoods(includeArchived).map { foods -> foods.map { it.toDomain() } }

    suspend fun getFood(id: Long): Food? = dao.getById(id)?.toDomain()

    /** Stores trimmed text; blank optional text becomes null. Returns the new id. */
    suspend fun addFood(food: FoodInput): Long {
        val now = clock()
        return dao.insert(
            FoodEntity(
                name = food.name.trim(),
                brand = food.brand.trimToNull(),
                unit = FoodUnitColumn.toColumn(food.unit),
                energyKcal = food.energyKcal,
                imagePath = food.imagePath,
                notes = food.notes.trimToNull(),
                archived = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /**
     * Replaces the editable fields as given; a changed unit converts nothing (SPEC §3). A replaced or
     * removed image file is deleted once the food no longer points to it (SPEC §8).
     */
    suspend fun updateFood(id: Long, food: FoodInput) {
        val oldImage = dao.getById(id)?.imagePath
        dao.updateDetails(
            id = id,
            name = food.name.trim(),
            brand = food.brand.trimToNull(),
            unit = FoodUnitColumn.toColumn(food.unit),
            energyKcal = food.energyKcal,
            notes = food.notes.trimToNull(),
            imagePath = food.imagePath,
            updatedAt = clock()
        )
        if (oldImage != food.imagePath) images.delete(oldImage)
    }

    suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived, updatedAt = clock())

    /** Number of meal entries that use the food; a logged food cannot be deleted. */
    suspend fun countEntries(id: Long): Int = dao.countEntries(id)

    /**
     * Deletes the food only if it was never logged (SPEC §3); otherwise nothing changes and the
     * caller should offer archiving. Returns true when the food was deleted.
     */
    suspend fun deleteFood(id: Long): Boolean {
        val image = dao.getById(id)?.imagePath
        val deleted = dao.deleteIfNeverLogged(id) > 0
        if (deleted) images.delete(image)
        return deleted
    }

    /** Deletes an image that was picked but never saved with a food. */
    fun discardImage(path: String) = images.delete(path)

    /**
     * Deletes image files no food points to: left by a cancelled edit, a crash or a backup import
     * (backups carry no images). Only files written before [createdBefore] (epoch ms) are touched.
     * Returns how many were deleted.
     */
    suspend fun deleteUnusedImages(createdBefore: Long = Long.MAX_VALUE): Int =
        images.deleteUnreferenced(dao.imagePaths().toSet(), createdBefore)
}

private fun String?.trimToNull(): String? = this?.trim()?.ifEmpty { null }

private fun FoodEntity.toDomain() = Food(
    id = id,
    name = name,
    brand = brand,
    unit = FoodUnitColumn.fromColumn(unit),
    energyKcal = energyKcal,
    notes = notes,
    archived = archived,
    imagePath = imagePath
)

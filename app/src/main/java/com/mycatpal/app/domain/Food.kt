package com.mycatpal.app.domain

/** A saved food (SPEC §4). [energyKcal] is per 100 g/ml or per 1 piece; null means draft. */
data class Food(
    val id: Long,
    val name: String,
    val brand: String?,
    val unit: FoodUnit,
    val energyKcal: Double?,
    val notes: String?,
    val archived: Boolean,
    /** App-private packaging image (SPEC §8); null when the food has none. */
    val imagePath: String? = null
) {
    val isDraft: Boolean get() = energyKcal == null

    /** Drafts and archived foods cannot be picked for a new meal (SPEC §3). */
    val isLoggable: Boolean get() = !isDraft && !archived
}

/** The user-editable fields of a food; validated by the caller with the `domain` validators. */
data class FoodInput(
    val name: String,
    val brand: String?,
    val unit: FoodUnit,
    val energyKcal: Double?,
    val notes: String?,
    /**
     * App-private packaging image file, already stored by the image importer. Required on purpose: an
     * update with null removes the food's image and deletes its file.
     */
    val imagePath: String?
)

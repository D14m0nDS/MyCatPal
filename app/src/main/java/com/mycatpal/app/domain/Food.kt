package com.mycatpal.app.domain

/** A saved food (SPEC §4). [energyKcal] is per 100 g/ml or per 1 piece; null means draft. */
data class Food(
    val id: Long,
    val name: String,
    val brand: String?,
    val unit: FoodUnit,
    val energyKcal: Double?,
    val notes: String?,
    val archived: Boolean
) {
    val isDraft: Boolean get() = energyKcal == null
}

/** The user-editable fields of a food; validated by the caller with the `domain` validators. */
data class FoodInput(
    val name: String,
    val brand: String?,
    val unit: FoodUnit,
    val energyKcal: Double?,
    val notes: String?
)

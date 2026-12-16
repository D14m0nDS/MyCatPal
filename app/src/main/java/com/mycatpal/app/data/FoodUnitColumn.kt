package com.mycatpal.app.data

import com.mycatpal.app.domain.FoodUnit

/** Explicit, rename-proof mapping between [FoodUnit] and its stored text value. */
object FoodUnitColumn {
    fun toColumn(unit: FoodUnit): String = when (unit) {
        FoodUnit.G -> "G"
        FoodUnit.ML -> "ML"
        FoodUnit.PIECE -> "PIECE"
    }

    fun fromColumn(value: String): FoodUnit = when (value) {
        "G" -> FoodUnit.G
        "ML" -> FoodUnit.ML
        "PIECE" -> FoodUnit.PIECE
        else -> error("Unknown food unit in database: '$value'")
    }
}

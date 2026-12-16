package com.mycatpal.app.domain

/**
 * kcal for [amount] of a food with [energyDensity] (SPEC §5): per 100 for G/ML, per 1 for PIECE.
 * Not rounded; round only for display.
 */
fun kcalFor(unit: FoodUnit, energyDensity: Double, amount: Double): Double = when (unit) {
    FoodUnit.G, FoodUnit.ML -> energyDensity * amount / 100.0
    FoodUnit.PIECE -> energyDensity * amount
}

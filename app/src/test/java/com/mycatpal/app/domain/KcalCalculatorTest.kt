package com.mycatpal.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class KcalCalculatorTest {
    @Test
    fun `grams use density per 100 g`() {
        assertEquals(42.0, kcalFor(FoodUnit.G, energyDensity = 350.0, amount = 12.0), 1e-9)
    }

    @Test
    fun `millilitres use density per 100 ml`() {
        assertEquals(17.5, kcalFor(FoodUnit.ML, energyDensity = 70.0, amount = 25.0), 1e-9)
    }

    @Test
    fun `pieces use density per piece`() {
        assertEquals(9.0, kcalFor(FoodUnit.PIECE, energyDensity = 3.0, amount = 3.0), 1e-9)
    }

    @Test
    fun `fractional pieces are allowed`() {
        assertEquals(7.5, kcalFor(FoodUnit.PIECE, energyDensity = 15.0, amount = 0.5), 1e-9)
    }

    @Test
    fun `no rounding in the calculation`() {
        assertEquals(0.333, kcalFor(FoodUnit.G, energyDensity = 3.33, amount = 10.0), 1e-9)
    }
}

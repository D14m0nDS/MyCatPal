package com.mycatpal.app.domain

import org.junit.Assert.assertTrue
import org.junit.Test

class FoodPromptTest {
    private val prompt = foodFromPackagingPrompt()

    @Test
    fun `the prompt names the current schema and version`() {
        assertTrue(prompt.contains("\"schema\":\"$FOOD_SCHEMA\""))
        assertTrue(prompt.contains("\"version\":$FOOD_VERSION"))
        assertTrue(FOOD_SCHEMA == "mycatpal.food" && FOOD_VERSION == 1)
    }

    @Test
    fun `the prompt shows every key of the food contract`() {
        listOf("name", "brand", "unit", "kcal_per_100", "kcal_per_piece", "notes").forEach { key ->
            assertTrue("missing key $key", prompt.contains("\"$key\":"))
        }
    }

    @Test
    fun `the prompt lists the three units and which energy field goes with each`() {
        assertTrue(prompt.contains("\"g|ml|piece\""))
        assertTrue(prompt.contains("kcal_per_100 for g and ml"))
        assertTrue(prompt.contains("kcal_per_piece for piece"))
    }

    @Test
    fun `the prompt asks for JSON only and null when nothing is known`() {
        assertTrue(prompt.contains("only the JSON object"))
        assertTrue(prompt.contains("use null"))
    }

    @Test
    fun `the prompt prefers the label then official data online for the exact product`() {
        val label = prompt.indexOf("1. The energy printed on the label")
        val online = prompt.indexOf("2. Search online")
        assertTrue(label >= 0 && online > label)
        assertTrue(prompt.contains("manufacturer"))
        assertTrue(prompt.contains("same flavour and package size"))
    }

    @Test
    fun `the prompt falls back to the modified Atwater estimate from the analytical constituents`() {
        val estimate = prompt.indexOf("3. Estimate")
        assertTrue(estimate > prompt.indexOf("2. Search online"))
        assertTrue(prompt.contains("3.5 × protein + 8.5 × fat + 3.5 × carbohydrate"))
        assertTrue(prompt.contains("carbohydrate = 100 − protein − fat − fibre − ash − moisture"))
    }

    @Test
    fun `the prompt asks to name the source of the energy value in notes`() {
        assertTrue(prompt.contains("source:"))
        assertTrue(prompt.contains("estimate"))
    }
}

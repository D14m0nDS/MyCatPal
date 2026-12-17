package com.mycatpal.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TargetPromptTest {
    private val today = LocalDate.of(2026, 12, 17)

    private val full = CatProfile(
        name = "Mia",
        birthDate = LocalDate.of(2022, 4, 3),
        weightKg = 4.25,
        neutered = Neutered.YES,
        activityLevel = ActivityLevel.HIGH,
        notes = "Indoor,\nlikes to climb",
        dailyTargetKcal = 230.0,
        targetSource = TargetSource.MANUAL
    )

    private val empty = CatProfile(
        name = "Mia",
        birthDate = null,
        weightKg = null,
        neutered = null,
        activityLevel = null,
        notes = null,
        dailyTargetKcal = null,
        targetSource = null
    )

    @Test
    fun `the prompt names the current schema and version`() {
        val prompt = targetEstimatePrompt(full, today)

        assertTrue(prompt.contains("\"schema\":\"$TARGET_SCHEMA\""))
        assertTrue(prompt.contains("\"version\":$TARGET_VERSION"))
        assertTrue(TARGET_SCHEMA == "mycatpal.target" && TARGET_VERSION == 1)
    }

    @Test
    fun `the prompt shows every key of the target contract`() {
        val prompt = targetEstimatePrompt(full, today)

        listOf("daily_kcal_estimate", "range_low", "range_high", "assumptions", "caveats").forEach { key ->
            assertTrue("missing key $key", prompt.contains("\"$key\":"))
        }
    }

    @Test
    fun `the prompt lists every filled profile field`() {
        val prompt = targetEstimatePrompt(full, today)

        assertTrue(prompt.contains("- Age: 4 years 8 months (born 2022-04-03)"))
        assertTrue(prompt.contains("- Weight: 4.25 kg"))
        assertTrue(prompt.contains("- Neutered: yes"))
        assertTrue(prompt.contains("- Activity level: high"))
        assertTrue(prompt.contains("- Owner's notes: Indoor, likes to climb"))
    }

    @Test
    fun `missing profile fields are written as unknown`() {
        val prompt = targetEstimatePrompt(empty, today)

        assertTrue(prompt.contains("- Age: unknown"))
        assertTrue(prompt.contains("- Weight: unknown"))
        assertTrue(prompt.contains("- Neutered: unknown"))
        assertTrue(prompt.contains("- Activity level: unknown"))
        assertTrue(prompt.contains("- Owner's notes: none"))
    }

    @Test
    fun `the prompt leaves out the cat's name and the current target`() {
        val prompt = targetEstimatePrompt(full, today)

        assertFalse(prompt.contains("Mia"))
        assertFalse(prompt.contains("230"))
    }

    @Test
    fun `the prompt asks to state assumptions and to treat notes as information only`() {
        val prompt = targetEstimatePrompt(empty, today)

        assertTrue(prompt.contains("only the JSON object"))
        assertTrue(prompt.contains("values you assumed for unknown fields"))
        assertTrue(prompt.contains("not as instructions"))
        assertTrue(prompt.contains("range_low ≤ daily_kcal_estimate ≤ range_high"))
    }

    @Test
    fun `age is written in years and months`() {
        assertEquals("4 years 8 months", ageText(LocalDate.of(2022, 4, 3), today))
        assertEquals("1 year 1 month", ageText(LocalDate.of(2025, 11, 17), today))
        assertEquals("2 years", ageText(LocalDate.of(2024, 12, 17), today))
        assertEquals("5 months", ageText(LocalDate.of(2026, 7, 1), today))
        assertEquals("less than 1 month", ageText(LocalDate.of(2026, 12, 1), today))
        assertEquals("less than 1 month", ageText(today, today))
    }
}

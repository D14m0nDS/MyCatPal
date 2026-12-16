package com.mycatpal.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProfileValidationTest {
    private val today = LocalDate.of(2026, 12, 16)

    @Test
    fun `cat name must not be blank`() {
        assertEquals(ValidationResult.Error(ValidationIssue.BLANK_NAME), validateCatName(""))
        assertEquals(ValidationResult.Error(ValidationIssue.BLANK_NAME), validateCatName("   "))
        assertEquals(ValidationResult.Ok, validateCatName("Mia"))
    }

    @Test
    fun `no daily target is valid`() {
        assertEquals(ValidationResult.Ok, validateDailyTarget(null))
    }

    @Test
    fun `daily target must be greater than zero`() {
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_POSITIVE), validateDailyTarget(0.0))
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_POSITIVE), validateDailyTarget(-10.0))
        assertEquals(ValidationResult.Ok, validateDailyTarget(0.1))
        assertEquals(ValidationResult.Ok, validateDailyTarget(250.0))
    }

    @Test
    fun `daily target must be finite`() {
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_FINITE), validateDailyTarget(Double.NaN))
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_FINITE), validateDailyTarget(Double.POSITIVE_INFINITY))
    }

    @Test
    fun `no weight is valid`() {
        assertEquals(ValidationResult.Ok, validateWeight(null))
    }

    @Test
    fun `weight must be greater than zero`() {
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_POSITIVE), validateWeight(0.0))
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_POSITIVE), validateWeight(-4.2))
        assertEquals(ValidationResult.Ok, validateWeight(0.1))
        assertEquals(ValidationResult.Ok, validateWeight(4.2))
    }

    @Test
    fun `weight must be finite`() {
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_FINITE), validateWeight(Double.NaN))
        assertEquals(ValidationResult.Error(ValidationIssue.NOT_FINITE), validateWeight(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun `birth date may be empty today or in the past`() {
        assertEquals(ValidationResult.Ok, validateBirthDate(null, today))
        assertEquals(ValidationResult.Ok, validateBirthDate(today, today))
        assertEquals(ValidationResult.Ok, validateBirthDate(today.minusYears(3), today))
    }

    @Test
    fun `birth date in the future is refused`() {
        assertEquals(
            ValidationResult.Error(ValidationIssue.FUTURE_DATE),
            validateBirthDate(today.plusDays(1), today)
        )
    }
}

class TargetSourceTest {
    @Test
    fun `clearing the target clears its source`() {
        assertEquals(null, targetSourceAfterEdit(250.0, TargetSource.AI_ESTIMATE, newTarget = null))
        assertEquals(null, targetSourceAfterEdit(null, null, newTarget = null))
    }

    @Test
    fun `a target typed for the first time is manual`() {
        assertEquals(TargetSource.MANUAL, targetSourceAfterEdit(null, null, newTarget = 250.0))
    }

    @Test
    fun `an unchanged AI estimate keeps its source`() {
        assertEquals(
            TargetSource.AI_ESTIMATE,
            targetSourceAfterEdit(250.0, TargetSource.AI_ESTIMATE, newTarget = 250.0)
        )
    }

    @Test
    fun `changing an AI estimate by hand makes it manual`() {
        assertEquals(
            TargetSource.MANUAL,
            targetSourceAfterEdit(250.0, TargetSource.AI_ESTIMATE, newTarget = 240.0)
        )
    }

    @Test
    fun `an unchanged manual target stays manual`() {
        assertEquals(TargetSource.MANUAL, targetSourceAfterEdit(250.0, TargetSource.MANUAL, newTarget = 250.0))
    }

    @Test
    fun `a profile cannot have a target without a source or a source without a target`() {
        assertThrows(IllegalArgumentException::class.java) { profile(target = 250.0, source = null) }
        assertThrows(IllegalArgumentException::class.java) { profile(target = null, source = TargetSource.MANUAL) }
    }

    private fun profile(target: Double?, source: TargetSource?) = CatProfile(
        name = "Mia",
        birthDate = null,
        weightKg = null,
        neutered = null,
        activityLevel = null,
        notes = null,
        dailyTargetKcal = target,
        targetSource = source
    )
}

class TargetStatusTest {
    @Test
    fun `below the target shows what remains`() {
        assertEquals(TargetStatus.Remaining(82), targetStatus(totalKcal = 168.0, targetKcal = 250.0))
    }

    @Test
    fun `exactly on the target leaves nothing remaining`() {
        assertEquals(TargetStatus.Remaining(0), targetStatus(totalKcal = 250.0, targetKcal = 250.0))
    }

    @Test
    fun `above the target shows how much it is over`() {
        assertEquals(TargetStatus.Over(12), targetStatus(totalKcal = 262.0, targetKcal = 250.0))
    }

    @Test
    fun `nothing eaten leaves the whole target`() {
        assertEquals(TargetStatus.Remaining(250), targetStatus(totalKcal = 0.0, targetKcal = 250.0))
    }

    @Test
    fun `status agrees with the whole kcal shown for total and target`() {
        // Shown as 150 and 150: not "over by 0".
        assertEquals(TargetStatus.Remaining(0), targetStatus(totalKcal = 150.4, targetKcal = 149.6))
        // Shown as 151 and 150.
        assertEquals(TargetStatus.Over(1), targetStatus(totalKcal = 150.5, targetKcal = 150.0))
        // Shown as 200 and 200.
        assertEquals(TargetStatus.Remaining(0), targetStatus(totalKcal = 199.5, targetKcal = 200.0))
    }
}

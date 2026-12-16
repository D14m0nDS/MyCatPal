package com.mycatpal.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class Neutered { YES, NO, UNKNOWN }

enum class ActivityLevel { LOW, NORMAL, HIGH }

/** Where the daily target came from (SPEC §4). */
enum class TargetSource { MANUAL, AI_ESTIMATE }

/** The single cat's profile (SPEC §4). A target always has a source, and a source a target. */
data class CatProfile(
    val name: String,
    val birthDate: LocalDate?,
    val weightKg: Double?,
    val neutered: Neutered?,
    val activityLevel: ActivityLevel?,
    val notes: String?,
    val dailyTargetKcal: Double?,
    val targetSource: TargetSource?
) {
    init {
        require((dailyTargetKcal == null) == (targetSource == null)) {
            "Daily target and its source must be set together"
        }
    }
}

/**
 * Source of a target after the user saves the profile form: none without a target, the stored
 * source while the number is unchanged, otherwise manual (the user typed it).
 */
fun targetSourceAfterEdit(storedTarget: Double?, storedSource: TargetSource?, newTarget: Double?): TargetSource? =
    when {
        newTarget == null -> null
        newTarget == storedTarget && storedSource != null -> storedSource
        else -> TargetSource.MANUAL
    }

/** The day's position against the target, in whole kcal. */
sealed interface TargetStatus {
    data class Remaining(val kcal: Long) : TargetStatus

    data class Over(val kcal: Long) : TargetStatus
}

/**
 * Compares the rounded total with the rounded target, so the status always agrees with the whole
 * kcal numbers shown next to it (no "over by 0").
 */
fun targetStatus(totalKcal: Double, targetKcal: Double): TargetStatus {
    val difference = wholeKcal(targetKcal) - wholeKcal(totalKcal)
    return if (difference < 0) TargetStatus.Over(-difference) else TargetStatus.Remaining(difference)
}

/** Same rounding as [formatKcal]: half up on the shortest decimal form. */
private fun wholeKcal(kcal: Double): Long {
    require(kcal.isFinite()) { "Cannot round non-finite kcal $kcal" }
    return BigDecimal.valueOf(kcal).setScale(0, RoundingMode.HALF_UP).toLong()
}

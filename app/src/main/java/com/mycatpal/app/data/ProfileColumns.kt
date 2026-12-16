package com.mycatpal.app.data

import com.mycatpal.app.domain.ActivityLevel
import com.mycatpal.app.domain.Neutered
import com.mycatpal.app.domain.TargetSource

/** Explicit, rename-proof mapping between profile enums and their stored text values. */
object ProfileColumns {
    fun toColumn(value: Neutered): String = when (value) {
        Neutered.YES -> "YES"
        Neutered.NO -> "NO"
        Neutered.UNKNOWN -> "UNKNOWN"
    }

    fun neuteredFromColumn(value: String): Neutered = when (value) {
        "YES" -> Neutered.YES
        "NO" -> Neutered.NO
        "UNKNOWN" -> Neutered.UNKNOWN
        else -> error("Unknown neutered value in database: '$value'")
    }

    fun toColumn(value: ActivityLevel): String = when (value) {
        ActivityLevel.LOW -> "LOW"
        ActivityLevel.NORMAL -> "NORMAL"
        ActivityLevel.HIGH -> "HIGH"
    }

    fun activityLevelFromColumn(value: String): ActivityLevel = when (value) {
        "LOW" -> ActivityLevel.LOW
        "NORMAL" -> ActivityLevel.NORMAL
        "HIGH" -> ActivityLevel.HIGH
        else -> error("Unknown activity level in database: '$value'")
    }

    fun toColumn(value: TargetSource): String = when (value) {
        TargetSource.MANUAL -> "MANUAL"
        TargetSource.AI_ESTIMATE -> "AI_ESTIMATE"
    }

    fun targetSourceFromColumn(value: String): TargetSource = when (value) {
        "MANUAL" -> TargetSource.MANUAL
        "AI_ESTIMATE" -> TargetSource.AI_ESTIMATE
        else -> error("Unknown target source in database: '$value'")
    }
}

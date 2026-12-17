package com.mycatpal.app

import android.app.Application
import kotlinx.coroutines.launch

class MyCatPalApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val startedAt = System.currentTimeMillis()
        container = AppContainer(this)
        // Image files left by a cancelled edit, a crash or a backup import (SPEC §8). Only files from
        // before this start: a Photo Picker result delivered to the restarted process is kept.
        container.appScope.launch { container.foodRepository.deleteUnusedImages(createdBefore = startedAt) }
    }
}

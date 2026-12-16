package com.mycatpal.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppContextSmokeTest {
    @Test
    fun `app context has the expected package name`() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.mycatpal.app", context.packageName)
    }
}

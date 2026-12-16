package com.mycatpal.app.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Proves the JVM test stack (JUnit 4 + coroutines-test) is wired up; replaced by real domain tests in M2. */
class TestInfrastructureTest {
    @Test
    fun `runTest completes suspended work without real waiting`() = runTest {
        val answer = async {
            delay(60_000)
            42
        }
        assertEquals(42, answer.await())
    }
}

package ru.pogosian.kazik.common.infrastructure.resilience

import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RetryTest {
    private val policy = RetryPolicy(maxAttempts = 3, initialDelay = 100.milliseconds, maxDelay = 1.seconds, multiplier = 2.0)

    private class Transient : RuntimeException("temporary")

    private class Permanent : RuntimeException("permanent")

    @Test
    fun succeedsAfterTransientFailures() = runTest {
        val calls = AtomicInteger()
        val result = retrying("test", policy, { it is Transient }) {
            if (calls.incrementAndGet() < 3) throw Transient()
            "ok"
        }
        assertEquals("ok", result)
        assertEquals(3, calls.get())
    }

    @Test
    fun doesNotRetryPermanentErrors() = runTest {
        val calls = AtomicInteger()
        assertThrows<Permanent> {
            retrying("test", policy, { it is Transient }) {
                calls.incrementAndGet()
                throw Permanent()
            }
        }
        assertEquals(1, calls.get())
    }

    @Test
    fun givesUpAfterMaxAttemptsWithTheLastError() = runTest {
        val calls = AtomicInteger()
        assertThrows<Transient> {
            retrying("test", policy, { it is Transient }) {
                calls.incrementAndGet()
                throw Transient()
            }
        }
        assertEquals(3, calls.get())
        assertTrue(currentTime <= 300, "waited $currentTime ms")
    }

    @Test
    fun delayGrowsExponentiallyAndIsCappedWithJitter() {
        val random = Random(42)
        repeat(100) {
            assertTrue(policy.delayBefore(2, random) <= 100.milliseconds)
            assertTrue(policy.delayBefore(3, random) <= 200.milliseconds)
            assertTrue(policy.delayBefore(10, random) <= 1.seconds)
        }
    }

    @Test
    fun blockingVariantRetriesToo() {
        val calls = AtomicInteger()
        val fast = RetryPolicy(maxAttempts = 2, initialDelay = 1.milliseconds, maxDelay = 1.milliseconds, multiplier = 2.0)
        val result = retryingBlocking("test", fast, { it is Transient }) {
            if (calls.incrementAndGet() == 1) throw Transient()
            42
        }
        assertEquals(42, result)
        assertEquals(2, calls.get())
    }
}

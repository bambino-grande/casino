package ru.pogosian.kazik.common.infrastructure.resilience

import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

private val log = LoggerFactory.getLogger("ru.pogosian.kazik.common.infrastructure.resilience.Retry")

data class RetryPolicy(val maxAttempts: Int, val initialDelay: Duration, val maxDelay: Duration, val multiplier: Double) {
    init {
        require(maxAttempts >= 1) { "maxAttempts must be at least 1" }
        require(!initialDelay.isNegative() && initialDelay <= maxDelay) { "delays must satisfy 0 <= initialDelay <= maxDelay" }
        require(multiplier >= 1.0) { "multiplier must be at least 1" }
    }

    fun delayBefore(nextAttempt: Int, random: Random = Random.Default): Duration {
        require(nextAttempt >= 2) { "delay is needed only before a repeated attempt" }
        val ceiling = initialDelay.inWholeMilliseconds * Math.pow(multiplier, (nextAttempt - 2).toDouble())
        val bounded = minOf(ceiling, maxDelay.inWholeMilliseconds.toDouble()).toLong()
        return if (bounded <= 0) Duration.ZERO else random.nextLong(bounded + 1).milliseconds
    }
}

suspend fun <T> retrying(
    operation: String,
    policy: RetryPolicy,
    isRetryable: (Throwable) -> Boolean,
    random: Random = Random.Default,
    block: suspend (attempt: Int) -> T,
): T {
    for (attempt in 1..policy.maxAttempts) {
        try {
            return block(attempt)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            if (attempt == policy.maxAttempts || !isRetryable(exception)) throw exception
            delay(pauseAfter(operation, policy, attempt, exception, random))
        }
    }
    error("unreachable: retry loop always returns or throws")
}

fun <T> retryingBlocking(
    operation: String,
    policy: RetryPolicy,
    isRetryable: (Throwable) -> Boolean,
    random: Random = Random.Default,
    block: (attempt: Int) -> T,
): T {
    for (attempt in 1..policy.maxAttempts) {
        try {
            return block(attempt)
        } catch (exception: Exception) {
            if (attempt == policy.maxAttempts || !isRetryable(exception)) throw exception
            Thread.sleep(pauseAfter(operation, policy, attempt, exception, random).inWholeMilliseconds)
        }
    }
    error("unreachable: retry loop always returns or throws")
}

private fun pauseAfter(operation: String, policy: RetryPolicy, attempt: Int, exception: Exception, random: Random): Duration {
    val pause = policy.delayBefore(attempt + 1, random)
    log.warn("[RETRY] {} attempt {}/{} failed: {}; next attempt in {}", operation, attempt, policy.maxAttempts, exception.toString(), pause)
    return pause
}

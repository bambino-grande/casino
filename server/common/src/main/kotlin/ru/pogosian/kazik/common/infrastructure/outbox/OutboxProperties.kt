package ru.pogosian.kazik.common.infrastructure.outbox

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration
import kotlin.time.toKotlinDuration

@ConfigurationProperties(prefix = "kazik.outbox")
data class OutboxProperties(
    val enabled: Boolean,
    val interval: Duration,
    val batchSize: Int,
    val lease: Duration,
    val sendTimeout: Duration,
    val maxBackoff: Duration,
    val shutdownTimeout: Duration,
) {
    fun toRelayProperties(): OutboxRelayProperties = OutboxRelayProperties(
        enabled = enabled,
        interval = interval.toKotlinDuration(),
        batchSize = batchSize,
        lease = lease.toKotlinDuration(),
        sendTimeout = sendTimeout.toKotlinDuration(),
        maxBackoff = maxBackoff.toKotlinDuration(),
        shutdownTimeout = shutdownTimeout.toKotlinDuration(),
    )
}

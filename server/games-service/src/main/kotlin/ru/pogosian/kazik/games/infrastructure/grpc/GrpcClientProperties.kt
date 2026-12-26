package ru.pogosian.kazik.games.infrastructure.grpc

import org.springframework.boot.context.properties.ConfigurationProperties
import ru.pogosian.kazik.common.infrastructure.resilience.RetryPolicy
import java.time.Duration
import kotlin.time.toKotlinDuration

@ConfigurationProperties(prefix = "kazik.grpc.clients")
data class GrpcClientProperties(val wallet: GrpcClientSettings, val rewards: GrpcClientSettings)

data class GrpcClientSettings(
    val target: String,
    val deadline: Duration,
    val totalTimeout: Duration,
    val retryAttempts: Int,
    val retryInitialDelay: Duration,
    val retryMaxDelay: Duration,
) {
    fun retryPolicy(): RetryPolicy = RetryPolicy(retryAttempts, retryInitialDelay.toKotlinDuration(), retryMaxDelay.toKotlinDuration(), 2.0)
}

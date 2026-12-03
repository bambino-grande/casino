package ru.pogosian.kazik.games.infrastructure.grpc

import io.grpc.StatusException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import ru.pogosian.kazik.common.infrastructure.grpc.isRetryableGrpcFailure
import ru.pogosian.kazik.common.infrastructure.resilience.retrying
import kotlin.time.toKotlinDuration

suspend fun <T> callWithRetries(
    operation: String,
    settings: GrpcClientSettings,
    unavailable: (Throwable) -> Exception,
    onStatus: (StatusException) -> Exception,
    block: suspend () -> T,
): T = try {
    withTimeout(settings.totalTimeout.toKotlinDuration()) {
        retrying(operation, settings.retryPolicy(), ::isRetryableGrpcFailure) { block() }
    }
} catch (exception: TimeoutCancellationException) {
    throw unavailable(exception)
} catch (exception: StatusException) {
    throw if (isRetryableGrpcFailure(exception)) unavailable(exception) else onStatus(exception)
}

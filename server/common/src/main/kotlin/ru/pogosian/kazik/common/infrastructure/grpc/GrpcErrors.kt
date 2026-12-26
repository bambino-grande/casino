package ru.pogosian.kazik.common.infrastructure.grpc

import io.grpc.Status
import io.grpc.StatusException
import org.slf4j.LoggerFactory
import org.springframework.dao.TransientDataAccessException
import ru.pogosian.kazik.common.business.exceptions.BusinessRuleException
import ru.pogosian.kazik.common.business.exceptions.ConflictException
import ru.pogosian.kazik.common.business.exceptions.DomainValidationException
import ru.pogosian.kazik.common.business.exceptions.ExternalServiceUnavailableException
import ru.pogosian.kazik.common.business.exceptions.NotFoundException
import kotlin.coroutines.cancellation.CancellationException

private val log = LoggerFactory.getLogger("ru.pogosian.kazik.common.infrastructure.grpc.GrpcErrors")

suspend fun <T> grpcCall(method: String, block: suspend () -> T): T = try {
    block()
} catch (exception: StatusException) {
    throw exception
} catch (exception: CancellationException) {
    throw exception
} catch (exception: Exception) {
    val status = statusOf(exception)
    if (status.code == Status.Code.INTERNAL) {
        log.error("[GRPC] {} failed", method, exception)
    } else {
        log.info("[GRPC] {} -> {}: {}", method, status.code, exception.message)
    }
    throw StatusException(status)
}

fun statusOf(exception: Exception): Status = when (exception) {
    is DomainValidationException, is IllegalArgumentException -> Status.INVALID_ARGUMENT.withDescription(exception.message)
    is NotFoundException -> Status.NOT_FOUND.withDescription(exception.message)
    is ConflictException -> Status.ALREADY_EXISTS.withDescription(exception.message)
    is BusinessRuleException -> Status.FAILED_PRECONDITION.withDescription(exception.message)
    is ExternalServiceUnavailableException, is TransientDataAccessException -> Status.UNAVAILABLE.withDescription(exception.message)
    else -> Status.INTERNAL.withDescription("internal error")
}

fun isRetryableGrpcFailure(exception: Throwable): Boolean =
    exception is StatusException && exception.status.code in setOf(Status.Code.UNAVAILABLE, Status.Code.DEADLINE_EXCEEDED, Status.Code.RESOURCE_EXHAUSTED)

package ru.pogosian.kazik.common.infrastructure.messaging

import org.apache.kafka.common.TopicPartition
import org.springframework.kafka.core.KafkaOperations
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper
import kotlin.time.Duration

const val EVENT_ID_HEADER = "eventId"
const val EVENT_TYPE_HEADER = "eventType"
const val TRACE_ID_HEADER = "traceId"

private const val DEAD_LETTER_SUFFIX = ".dlt"

fun deadLetterTopic(topic: String): String = topic + DEAD_LETTER_SUFFIX

class InvalidEventException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

fun deadLetterErrorHandler(template: KafkaOperations<*, *>, retries: Int, initialInterval: Duration, maxInterval: Duration): DefaultErrorHandler {
    val recoverer = DeadLetterPublishingRecoverer(template) { record, _ -> TopicPartition(deadLetterTopic(record.topic()), -1) }
    val backOff = ExponentialBackOffWithMaxRetries(retries).apply {
        this.initialInterval = initialInterval.inWholeMilliseconds
        this.multiplier = 2.0
        this.maxInterval = maxInterval.inWholeMilliseconds
    }
    return DefaultErrorHandler(recoverer, backOff).apply {
        addNotRetryableExceptions(InvalidEventException::class.java)
    }
}

fun <T : Any> ObjectMapper.readEvent(payload: String, type: Class<T>): T = try {
    readValue(payload, type)
} catch (exception: JacksonException) {
    throw InvalidEventException("cannot read ${type.simpleName}: ${exception.originalMessage}", exception)
}

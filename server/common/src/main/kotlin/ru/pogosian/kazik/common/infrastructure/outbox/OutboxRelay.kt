package ru.pogosian.kazik.common.infrastructure.outbox

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeout
import org.apache.kafka.clients.producer.ProducerRecord
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import ru.pogosian.kazik.common.infrastructure.messaging.EVENT_ID_HEADER
import ru.pogosian.kazik.common.infrastructure.messaging.EVENT_TYPE_HEADER
import ru.pogosian.kazik.common.infrastructure.messaging.TRACE_ID_HEADER
import ru.pogosian.kazik.common.infrastructure.worker.BackgroundWorker
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.toJavaDuration

data class OutboxRelayProperties(
    val enabled: Boolean,
    val interval: Duration,
    val batchSize: Int,
    val lease: Duration,
    val sendTimeout: Duration,
    val maxBackoff: Duration,
    val shutdownTimeout: Duration,
)

class OutboxRelay(
    private val repository: OutboxRepository,
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val properties: OutboxRelayProperties,
    private val clock: Clock,
) : BackgroundWorker("outbox-relay", properties.interval, properties.shutdownTimeout, properties.enabled) {
    private val log = LoggerFactory.getLogger(javaClass)

    override suspend fun runOnce() {
        val now = clock.instant()
        val batch = repository.claimBatch(properties.batchSize, now, now.plus(properties.lease.toJavaDuration()))
        if (batch.isEmpty()) return
        val published = coroutineScope { batch.map { event -> async { publish(event) } }.awaitAll() }.count { it }
        log.info("[OUTBOX] published {}/{} events", published, batch.size)
    }

    private suspend fun publish(event: OutboxEvent): Boolean = try {
        withTimeout(properties.sendTimeout) {
            kafkaTemplate.send(toRecord(event)).await()
        }
        repository.markPublished(event.id, clock.instant())
        true
    } catch (exception: TimeoutCancellationException) {
        fail(event, "Kafka did not acknowledge in ${properties.sendTimeout}")
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        fail(event, exception.message ?: exception.javaClass.simpleName)
    }

    private fun fail(event: OutboxEvent, error: String): Boolean {
        val backoff = minOf(properties.maxBackoff.inWholeMilliseconds, 1000L shl (event.attempts - 1).coerceIn(0, 20))
        log.warn("[OUTBOX] event {} ({}) attempt {} failed: {}; retry in {} ms", event.id, event.eventType, event.attempts, error, backoff)
        repository.markFailed(event.id, error, clock.instant().plusMillis(backoff))
        return false
    }

    private fun toRecord(event: OutboxEvent): ProducerRecord<String, String> = ProducerRecord(event.topic, event.aggregateId.toString(), event.payload).apply {
        headers().add(EVENT_ID_HEADER, event.id.toString().toByteArray())
        headers().add(EVENT_TYPE_HEADER, event.eventType.toByteArray())
        event.traceId?.let { headers().add(TRACE_ID_HEADER, it.toByteArray()) }
    }
}

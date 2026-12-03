package ru.pogosian.kazik.common.infrastructure.outbox

import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.simple.JdbcClient
import ru.pogosian.kazik.common.infrastructure.repository.toSql
import java.time.Instant
import java.util.UUID

private const val MAX_ERROR_LENGTH = 500

private val outboxMapper = RowMapper { rs, _ ->
    OutboxEvent(
        id = rs.getObject("id", UUID::class.java),
        aggregateId = rs.getObject("aggregate_id", UUID::class.java),
        topic = rs.getString("topic"),
        eventType = rs.getString("event_type"),
        payload = rs.getString("payload"),
        traceId = rs.getString("trace_id"),
        attempts = rs.getInt("attempts"),
    )
}

class OutboxRepository(private val jdbcClient: JdbcClient) {
    fun add(eventId: UUID, aggregateId: UUID, topic: String, eventType: String, payload: String, traceId: String?, now: Instant) {
        jdbcClient.sql(
            """
            INSERT INTO outbox_events (id, aggregate_id, topic, event_type, payload, trace_id, attempts, available_at, created_at)
            VALUES (:id, :aggregateId, :topic, :eventType, :payload, :traceId, 0, :now, :now)
            """,
        )
            .param("id", eventId)
            .param("aggregateId", aggregateId)
            .param("topic", topic)
            .param("eventType", eventType)
            .param("payload", payload)
            .param("traceId", traceId)
            .param("now", now.toSql())
            .update()
    }

    fun claimBatch(limit: Int, now: Instant, leaseUntil: Instant): List<OutboxEvent> = jdbcClient.sql(
        """
            UPDATE outbox_events SET available_at = :leaseUntil, attempts = attempts + 1
            WHERE id IN (
                SELECT id FROM outbox_events
                WHERE published_at IS NULL AND available_at <= :now
                ORDER BY created_at
                LIMIT :limit
                FOR UPDATE SKIP LOCKED
            )
            RETURNING id, aggregate_id, topic, event_type, payload, trace_id, attempts
            """,
    )
        .param("now", now.toSql())
        .param("leaseUntil", leaseUntil.toSql())
        .param("limit", limit)
        .query(outboxMapper)
        .list()

    fun markPublished(id: UUID, now: Instant) {
        jdbcClient.sql("UPDATE outbox_events SET published_at = :now, last_error = NULL WHERE id = :id")
            .param("id", id)
            .param("now", now.toSql())
            .update()
    }

    fun markFailed(id: UUID, error: String, retryAt: Instant) {
        jdbcClient.sql("UPDATE outbox_events SET available_at = :retryAt, last_error = :error WHERE id = :id AND published_at IS NULL")
            .param("id", id)
            .param("retryAt", retryAt.toSql())
            .param("error", error.take(MAX_ERROR_LENGTH))
            .update()
    }

    fun countPending(): Long = jdbcClient.sql("SELECT count(*) FROM outbox_events WHERE published_at IS NULL")
        .query(Long::class.java)
        .single()
}

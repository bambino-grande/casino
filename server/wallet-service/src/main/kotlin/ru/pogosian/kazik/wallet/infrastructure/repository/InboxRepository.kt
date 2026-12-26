package ru.pogosian.kazik.wallet.infrastructure.repository

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import ru.pogosian.kazik.common.infrastructure.repository.toSql
import java.time.Instant
import java.util.UUID

@Repository
class InboxRepository(private val jdbcClient: JdbcClient) {
    fun markProcessed(consumer: String, eventId: UUID, now: Instant): Boolean = jdbcClient.sql(
        """
            INSERT INTO inbox_messages (consumer, event_id, processed_at)
            VALUES (:consumer, :eventId, :now)
            ON CONFLICT (consumer, event_id) DO NOTHING
            """,
    )
        .param("consumer", consumer)
        .param("eventId", eventId)
        .param("now", now.toSql())
        .update() == 1
}

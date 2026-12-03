package ru.pogosian.kazik.common.infrastructure.outbox

import java.util.UUID

data class OutboxEvent(
    val id: UUID,
    val aggregateId: UUID,
    val topic: String,
    val eventType: String,
    val payload: String,
    val traceId: String?,
    val attempts: Int,
)

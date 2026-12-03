package ru.pogosian.kazik.payments.infrastructure.outbox

import org.slf4j.MDC
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRepository
import ru.pogosian.kazik.common.security.TRACE_ID
import ru.pogosian.kazik.contracts.events.PAYMENT_SUCCEEDED_TOPIC
import ru.pogosian.kazik.contracts.events.PaymentSucceededEvent
import ru.pogosian.kazik.payments.business.payments.Payment
import ru.pogosian.kazik.payments.business.providers.PaymentEventPublisher
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.util.UUID

@Component
class OutboxPaymentEventPublisher(private val outboxRepository: OutboxRepository, private val objectMapper: ObjectMapper, private val clock: Clock) :
    PaymentEventPublisher {
    override fun paymentSucceeded(payment: Payment) {
        val event = PaymentSucceededEvent(
            eventId = UUID.randomUUID(),
            paymentId = payment.id,
            userId = payment.userId.value,
            purpose = payment.purpose.name,
            amountKopecks = payment.amount.kopecks,
            succeededAt = requireNotNull(payment.succeededAt) { "succeeded payment ${payment.id} has no succeededAt" },
        )
        outboxRepository.add(
            eventId = event.eventId,
            aggregateId = payment.id,
            topic = PAYMENT_SUCCEEDED_TOPIC,
            eventType = "PaymentSucceeded.v1",
            payload = objectMapper.writeValueAsString(event),
            traceId = MDC.get(TRACE_ID),
            now = clock.instant(),
        )
    }
}

package ru.pogosian.kazik.wallet.infrastructure.kafka

import org.apache.kafka.clients.consumer.ConsumerRecord
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.business.Rub
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.infrastructure.messaging.InvalidEventException
import ru.pogosian.kazik.common.infrastructure.messaging.readEvent
import ru.pogosian.kazik.contracts.events.PAYMENT_SUCCEEDED_TOPIC
import ru.pogosian.kazik.contracts.events.PaymentSucceededEvent
import ru.pogosian.kazik.contracts.events.WALLET_TOP_UP_PURPOSE
import ru.pogosian.kazik.wallet.business.services.TopUpCreditService
import tools.jackson.databind.ObjectMapper

@Component
class PaymentEventsListener(private val topUpCreditService: TopUpCreditService, private val objectMapper: ObjectMapper) {
    private val log = LoggerFactory.getLogger(javaClass)

    @KafkaListener(topics = [PAYMENT_SUCCEEDED_TOPIC], groupId = "\${spring.kafka.consumer.group-id}")
    fun onPaymentSucceeded(record: ConsumerRecord<String, String>) {
        val event = objectMapper.readEvent(record.value(), PaymentSucceededEvent::class.java)
        if (event.purpose != WALLET_TOP_UP_PURPOSE) {
            log.debug("[WALLET] payment {} is {}, nothing to credit", event.paymentId, event.purpose)
            return
        }
        if (event.amountKopecks <= 0) throw InvalidEventException("payment ${event.paymentId} has non-positive amount ${event.amountKopecks}", null)
        topUpCreditService.creditTopUp(event.eventId, event.paymentId, UserId(event.userId), Rub(event.amountKopecks))
    }
}

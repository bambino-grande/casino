package ru.pogosian.kazik.rewards.infrastructure.kafka

import org.apache.kafka.clients.consumer.ConsumerRecord
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.infrastructure.messaging.InvalidEventException
import ru.pogosian.kazik.common.infrastructure.messaging.readEvent
import ru.pogosian.kazik.contracts.events.JACKPOT_WON_TOPIC
import ru.pogosian.kazik.contracts.events.JackpotWonEvent
import ru.pogosian.kazik.rewards.business.exceptions.PrizeOwnerMismatchException
import ru.pogosian.kazik.rewards.business.services.PrizeService
import tools.jackson.databind.ObjectMapper

@Component
class JackpotEventsListener(private val prizeService: PrizeService, private val objectMapper: ObjectMapper) {
    @KafkaListener(topics = [JACKPOT_WON_TOPIC], groupId = "\${spring.kafka.consumer.group-id}")
    fun onJackpotWon(record: ConsumerRecord<String, String>) {
        val event = objectMapper.readEvent(record.value(), JackpotWonEvent::class.java)
        try {
            prizeService.grantJackpotPrize(UserId(event.userId), event.roundId)
        } catch (exception: PrizeOwnerMismatchException) {
            throw InvalidEventException(exception.message ?: "prize owner mismatch", exception)
        }
    }
}

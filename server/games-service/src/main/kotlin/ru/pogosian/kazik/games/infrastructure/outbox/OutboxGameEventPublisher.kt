package ru.pogosian.kazik.games.infrastructure.outbox

import org.slf4j.MDC
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.infrastructure.outbox.OutboxRepository
import ru.pogosian.kazik.common.security.TRACE_ID
import ru.pogosian.kazik.contracts.events.JACKPOT_WON_TOPIC
import ru.pogosian.kazik.contracts.events.JackpotWonEvent
import ru.pogosian.kazik.games.business.providers.GameEventPublisher
import ru.pogosian.kazik.games.business.rounds.Round
import tools.jackson.databind.ObjectMapper
import java.time.Clock
import java.util.UUID

@Component
class OutboxGameEventPublisher(private val outboxRepository: OutboxRepository, private val objectMapper: ObjectMapper, private val clock: Clock) :
    GameEventPublisher {
    override fun jackpotWon(round: Round) {
        val now = clock.instant()
        val event = JackpotWonEvent(UUID.randomUUID(), round.id, round.userId.value, round.jackpotWin.minor, now)
        outboxRepository.add(
            eventId = event.eventId,
            aggregateId = round.id,
            topic = JACKPOT_WON_TOPIC,
            eventType = "JackpotWon.v1",
            payload = objectMapper.writeValueAsString(event),
            traceId = MDC.get(TRACE_ID),
            now = now,
        )
    }
}

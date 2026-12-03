package ru.pogosian.kazik.games.business.services

import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.business.slots.SlotMachine
import java.time.Instant
import java.util.UUID

data class RoundStart(val round: Round, val created: Boolean)

interface RoundStepsService {
    fun startRound(userId: UserId, machine: SlotMachine, bet: NaeBalls, idempotencyKey: IdempotencyKey): RoundStart

    fun placeBet(roundId: UUID): Round

    fun complete(roundId: UUID): Round

    fun reject(roundId: UUID): Round

    fun findStuck(updatedBefore: Instant, limit: Int): List<Round>
}

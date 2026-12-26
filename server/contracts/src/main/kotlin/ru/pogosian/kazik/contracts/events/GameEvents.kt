package ru.pogosian.kazik.contracts.events

import java.time.Instant
import java.util.UUID

const val JACKPOT_WON_TOPIC = "kazik.games.jackpot-won.v1"

data class JackpotWonEvent(val eventId: UUID, val roundId: UUID, val userId: UUID, val amountMinor: Long, val wonAt: Instant)

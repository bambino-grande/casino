package ru.pogosian.kazik.games.business.providers

import ru.pogosian.kazik.games.business.rounds.Round

interface GameEventPublisher {
    fun jackpotWon(round: Round)
}

package ru.pogosian.kazik.games.business.services

interface RoundRecoveryService {
    suspend fun recoverStuckRounds(): Int
}

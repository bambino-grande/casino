package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.games.Lobby
import ru.pogosian.kazik.client.business.games.PendingSpin
import ru.pogosian.kazik.client.business.games.Round
import ru.pogosian.kazik.client.business.games.SpinResult

interface GameService {
    fun pendingSpin(machineCode: String): PendingSpin?

    suspend fun lobby(): Lobby

    suspend fun rounds(page: Int): List<Round>

    suspend fun spin(spin: PendingSpin): SpinResult

    fun forgetPendingSpin(machineCode: String)
}

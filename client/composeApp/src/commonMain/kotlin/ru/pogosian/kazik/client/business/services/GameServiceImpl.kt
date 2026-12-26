package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.games.Lobby
import ru.pogosian.kazik.client.business.games.PendingSpin
import ru.pogosian.kazik.client.business.games.Round
import ru.pogosian.kazik.client.business.games.SpinResult
import ru.pogosian.kazik.client.infrastructure.KazikApi
import ru.pogosian.kazik.client.infrastructure.repository.PendingOperationRepository

class GameServiceImpl(private val api: KazikApi, private val pending: PendingOperationRepository) : GameService {
    override fun pendingSpin(machineCode: String): PendingSpin? = pending.spin(machineCode)

    override suspend fun lobby(): Lobby = api.lobby()

    override suspend fun rounds(page: Int): List<Round> = api.rounds(page)

    override suspend fun spin(spin: PendingSpin): SpinResult {
        pending.save(spin)
        val result = try {
            api.spin(spin.machineCode, spin.bet, spin.key)
        } catch (e: ApiException) {
            if (!e.outcomeUnknown) pending.clearSpin(spin.machineCode)
            throw e
        }
        if (result.finished) pending.clearSpin(spin.machineCode)
        return result
    }

    override fun forgetPendingSpin(machineCode: String) = pending.clearSpin(machineCode)
}

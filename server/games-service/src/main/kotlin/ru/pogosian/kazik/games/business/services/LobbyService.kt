package ru.pogosian.kazik.games.business.services

import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.games.business.jackpot.JackpotPool
import ru.pogosian.kazik.games.business.providers.PrizeSummaryInfo
import ru.pogosian.kazik.games.business.slots.SlotMachine

data class Lobby(val machines: List<SlotMachine>, val jackpot: JackpotPool, val balance: NaeBalls?, val prizes: PrizeSummaryInfo?) {
    val unavailable: List<String> = listOfNotNull("wallet".takeIf { balance == null }, "rewards".takeIf { prizes == null })
}

interface LobbyService {
    suspend fun getLobby(userId: UserId): Lobby
}

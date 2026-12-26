package ru.pogosian.kazik.games.business.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.exceptions.ExternalServiceUnavailableException
import ru.pogosian.kazik.games.business.providers.RewardsGateway
import ru.pogosian.kazik.games.business.providers.WalletGateway
import ru.pogosian.kazik.games.business.slots.SlotMachineCatalog
import ru.pogosian.kazik.games.infrastructure.config.GamesProperties
import kotlin.time.toKotlinDuration

@Service
class LobbyServiceImpl(
    private val catalog: SlotMachineCatalog,
    private val roundService: RoundService,
    private val walletGateway: WalletGateway,
    private val rewardsGateway: RewardsGateway,
    private val properties: GamesProperties,
) : LobbyService {
    private val log = LoggerFactory.getLogger(javaClass)

    override suspend fun getLobby(userId: UserId): Lobby = coroutineScope {
        val balance = async { optional("wallet") { walletGateway.getBalance(userId) } }
        val prizes = async { optional("rewards") { rewardsGateway.getPrizeSummary(userId) } }
        val jackpot = withContext(Dispatchers.IO) { roundService.getJackpot().pool }
        Lobby(catalog.all(), jackpot, balance.await(), prizes.await())
    }

    private suspend fun <T> optional(service: String, block: suspend () -> T): T? = try {
        withTimeout(properties.lobby.timeout.toKotlinDuration()) { block() }
    } catch (exception: TimeoutCancellationException) {
        log.warn("[GAMES] lobby: {} did not answer in {}", service, properties.lobby.timeout)
        null
    } catch (exception: ExternalServiceUnavailableException) {
        log.warn("[GAMES] lobby: {} is unavailable: {}", service, exception.message)
        null
    }
}

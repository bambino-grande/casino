package ru.pogosian.kazik.games.business.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import ru.pogosian.kazik.common.business.exceptions.ExternalServiceUnavailableException
import ru.pogosian.kazik.games.business.exceptions.InsufficientNaeBallsException
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.infrastructure.config.GamesProperties
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException

@Service
class RoundRecoveryServiceImpl(
    private val roundStepsService: RoundStepsService,
    private val spinService: SpinService,
    private val properties: GamesProperties,
    private val clock: Clock,
) : RoundRecoveryService {
    private val log = LoggerFactory.getLogger(javaClass)

    override suspend fun recoverStuckRounds(): Int {
        val recovery = properties.recovery
        val stuck = withContext(Dispatchers.IO) {
            roundStepsService.findStuck(clock.instant().minus(recovery.stuckAfter), recovery.batchSize)
        }
        if (stuck.isEmpty()) return 0
        log.info("[GAMES] recovering {} stuck rounds", stuck.size)
        val semaphore = Semaphore(recovery.parallelism)
        val finished = coroutineScope {
            stuck.map { round -> async { semaphore.withPermit { recover(round) } } }.awaitAll()
        }.count { it }
        log.info("[GAMES] recovered {}/{} rounds", finished, stuck.size)
        return finished
    }

    private suspend fun recover(round: Round): Boolean = try {
        spinService.resume(round)
        true
    } catch (exception: InsufficientNaeBallsException) {
        log.info("[GAMES] stuck round {} rejected: not enough naeballs", round.id)
        true
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: ExternalServiceUnavailableException) {
        log.warn("[GAMES] round {} is still stuck: {}", round.id, exception.message)
        false
    } catch (exception: Exception) {
        log.error("[GAMES] round {} recovery failed", round.id, exception)
        false
    }
}

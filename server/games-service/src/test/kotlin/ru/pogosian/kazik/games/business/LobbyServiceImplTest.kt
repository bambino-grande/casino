package ru.pogosian.kazik.games.business

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.PageQuery
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.games.FakeWallet
import ru.pogosian.kazik.games.business.exceptions.RewardsUnavailableException
import ru.pogosian.kazik.games.business.jackpot.JackpotPool
import ru.pogosian.kazik.games.business.providers.PrizeSummaryInfo
import ru.pogosian.kazik.games.business.providers.RewardsGateway
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.business.services.JackpotInfo
import ru.pogosian.kazik.games.business.services.LobbyServiceImpl
import ru.pogosian.kazik.games.business.services.RoundService
import ru.pogosian.kazik.games.business.slots.SlotMachine
import ru.pogosian.kazik.games.catalog
import ru.pogosian.kazik.games.infrastructure.config.GamesProperties
import ru.pogosian.kazik.games.infrastructure.config.LobbyProperties
import ru.pogosian.kazik.games.infrastructure.config.RecoveryProperties
import java.time.Duration
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class LobbyServiceImplTest {
    private val user = UserId(UUID.randomUUID())
    private val wallet = FakeWallet().apply { fund(user, naeBallsOf(42)) }
    private val pool = JackpotPool(UUID.randomUUID(), "MAIN", naeBallsOf(1000), naeBallsOf(1000))

    private val roundService = object : RoundService {
        override fun getMachines(): List<SlotMachine> = catalog.all()

        override fun getRound(id: UUID): Round = error("not used")

        override fun getUserRounds(userId: UserId, page: PageQuery): List<Round> = emptyList()

        override fun getJackpot(): JackpotInfo = JackpotInfo(pool, emptyList())
    }

    private val properties = GamesProperties(
        jackpotContributionBasisPoints = 200,
        recovery = RecoveryProperties(false, Duration.ofSeconds(10), Duration.ofSeconds(15), 50, 4, Duration.ofSeconds(5)),
        lobby = LobbyProperties(Duration.ofMillis(500)),
    )

    private fun rewards(answer: suspend () -> PrizeSummaryInfo) = object : RewardsGateway {
        override suspend fun getPrizeSummary(userId: UserId): PrizeSummaryInfo = answer()
    }

    @Test
    fun walletAndRewardsAreAskedInParallel() = runBlocking {
        wallet.latency = 300.milliseconds
        val lobby = LobbyServiceImpl(
            catalog,
            roundService,
            wallet,
            rewards {
                delay(300)
                PrizeSummaryInfo(2, "/img")
            },
            properties,
        )

        val elapsed = measureTime {
            val result = lobby.getLobby(user)
            assertEquals(naeBallsOf(42), result.balance)
            assertEquals(2, result.prizes?.total)
            assertEquals(naeBallsOf(1000), result.jackpot.amount)
            assertTrue(result.unavailable.isEmpty())
        }
        assertTrue(elapsed < 550.milliseconds, "lobby took $elapsed")
    }

    @Test
    fun unavailableServiceDegradesOnlyItsPart() = runBlocking {
        wallet.available = false
        val lobby = LobbyServiceImpl(catalog, roundService, wallet, rewards { throw RewardsUnavailableException(null) }, properties)

        val result = lobby.getLobby(user)

        assertNull(result.balance)
        assertNull(result.prizes)
        assertEquals(listOf("wallet", "rewards"), result.unavailable)
        assertEquals(catalog.all().size, result.machines.size)
    }

    @Test
    fun slowServiceIsCutByItsTimeout() = runBlocking {
        val lobby = LobbyServiceImpl(
            catalog,
            roundService,
            wallet,
            rewards {
                delay(10.seconds)
                PrizeSummaryInfo(1, null)
            },
            properties,
        )

        val elapsed = measureTime {
            val result = lobby.getLobby(user)
            assertEquals(NaeBalls(4200), result.balance)
            assertNull(result.prizes)
            assertEquals(listOf("rewards"), result.unavailable)
        }
        assertTrue(elapsed < 2.seconds, "lobby took $elapsed")
    }
}

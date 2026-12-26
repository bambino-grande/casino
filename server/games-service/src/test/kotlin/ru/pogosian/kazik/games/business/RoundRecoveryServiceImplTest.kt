package ru.pogosian.kazik.games.business

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.games.FakeWallet
import ru.pogosian.kazik.games.InMemoryRoundSteps
import ru.pogosian.kazik.games.ScriptedRandom
import ru.pogosian.kazik.games.business.exceptions.WalletUnavailableException
import ru.pogosian.kazik.games.business.rounds.RoundStatus
import ru.pogosian.kazik.games.business.services.RoundRecoveryServiceImpl
import ru.pogosian.kazik.games.business.services.SpinServiceImpl
import ru.pogosian.kazik.games.catalog
import ru.pogosian.kazik.games.infrastructure.config.GamesProperties
import ru.pogosian.kazik.games.infrastructure.config.LobbyProperties
import ru.pogosian.kazik.games.infrastructure.config.RecoveryProperties
import java.time.Clock
import java.time.Duration
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

class RoundRecoveryServiceImplTest {
    private val wallet = FakeWallet()
    private val steps = InMemoryRoundSteps(ScriptedRandom())
    private val spinService = SpinServiceImpl(catalog, steps, wallet)
    private val properties = GamesProperties(
        jackpotContributionBasisPoints = 200,
        recovery = RecoveryProperties(true, Duration.ofSeconds(10), Duration.ZERO, 50, 2, Duration.ofSeconds(5)),
        lobby = LobbyProperties(Duration.ofMillis(500)),
    )
    private val recovery = RoundRecoveryServiceImpl(steps, spinService, properties, Clock.systemUTC())

    @Test
    fun stuckRoundsAreFinishedInParallelButNotMoreThanTheLimit() = runBlocking {
        val users = List(6) { UserId(UUID.randomUUID()) }
        users.forEach { wallet.fund(it, naeBallsOf(100)) }
        wallet.available = false
        users.forEachIndexed { index, user ->
            assertThrows<WalletUnavailableException> {
                runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(10), IdempotencyKey("recover-000$index")) }
            }
        }
        assertEquals(6, steps.findStuck(java.time.Instant.now(), 100).size)

        wallet.available = true
        wallet.latency = 50.milliseconds
        val finished = recovery.recoverStuckRounds()

        assertEquals(6, finished)
        assertTrue(steps.rounds.values.all { it.status == RoundStatus.COMPLETED })
        assertEquals(6, wallet.debits.get())
        assertTrue(wallet.maxInFlight.get() in 2..2, "max parallel wallet calls ${wallet.maxInFlight.get()}")
    }

    @Test
    fun roundsStayStuckWhileWalletIsDown() = runBlocking {
        val user = UserId(UUID.randomUUID())
        wallet.fund(user, naeBallsOf(100))
        wallet.available = false
        assertThrows<WalletUnavailableException> { runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(10), IdempotencyKey("still-down-01")) } }

        assertEquals(0, recovery.recoverStuckRounds())
        assertEquals(RoundStatus.PENDING, steps.rounds.values.single().status)
    }
}

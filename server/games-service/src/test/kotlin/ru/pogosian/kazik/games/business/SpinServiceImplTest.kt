package ru.pogosian.kazik.games.business

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.exceptions.IdempotencyConflictException
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.games.BELL_ROLL
import ru.pogosian.kazik.games.CHERRY_ROLL
import ru.pogosian.kazik.games.FakeWallet
import ru.pogosian.kazik.games.InMemoryRoundSteps
import ru.pogosian.kazik.games.LEMON_ROLL
import ru.pogosian.kazik.games.ScriptedRandom
import ru.pogosian.kazik.games.business.exceptions.InsufficientNaeBallsException
import ru.pogosian.kazik.games.business.exceptions.WalletUnavailableException
import ru.pogosian.kazik.games.business.rounds.RoundStatus
import ru.pogosian.kazik.games.business.services.SpinServiceImpl
import ru.pogosian.kazik.games.catalog
import java.util.UUID

class SpinServiceImplTest {
    private val user = UserId(UUID.randomUUID())
    private val wallet = FakeWallet()

    private fun service(vararg rolls: Int): Pair<SpinServiceImpl, InMemoryRoundSteps> {
        val steps = InMemoryRoundSteps(ScriptedRandom(*rolls))
        return SpinServiceImpl(catalog, steps, wallet) to steps
    }

    @Test
    fun winningSpinDebitsBetAndCreditsWin() = runBlocking {
        val (spinService, _) = service(LEMON_ROLL, LEMON_ROLL, LEMON_ROLL)
        wallet.fund(user, naeBallsOf(100))

        val result = spinService.spin(user, "capy-classic", naeBallsOf(10), IdempotencyKey("spin-win-0001"))

        assertEquals(RoundStatus.COMPLETED, result.round.status)
        assertEquals(naeBallsOf(80), result.round.win)
        assertEquals(naeBallsOf(170), result.balanceAfter)
        assertEquals(naeBallsOf(170), wallet.balanceOf(user))
        assertFalse(result.replayed)
    }

    @Test
    fun repeatWithTheSameKeyReturnsTheSameRoundWithoutSecondDebit() = runBlocking {
        val (spinService, _) = service(CHERRY_ROLL, LEMON_ROLL, BELL_ROLL)
        wallet.fund(user, naeBallsOf(100))
        val key = IdempotencyKey("spin-repeat-01")

        val first = spinService.spin(user, "capy-classic", naeBallsOf(10), key)
        val second = spinService.spin(user, "capy-classic", naeBallsOf(10), key)

        assertEquals(first.round.id, second.round.id)
        assertTrue(second.replayed)
        assertEquals(1, wallet.debits.get())
        assertEquals(naeBallsOf(90), wallet.balanceOf(user))
    }

    @Test
    fun sameKeyWithAnotherBetIsAConflict() = runBlocking {
        val (spinService, _) = service()
        wallet.fund(user, naeBallsOf(100))
        val key = IdempotencyKey("spin-conflict1")
        spinService.spin(user, "capy-classic", naeBallsOf(10), key)

        assertThrows<IdempotencyConflictException> { runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(20), key) } }
        Unit
    }

    @Test
    fun notEnoughNaeBallsRejectsTheRound() = runBlocking {
        val (spinService, steps) = service()
        wallet.fund(user, naeBallsOf(5))
        val key = IdempotencyKey("spin-poor-0001")

        assertThrows<InsufficientNaeBallsException> { runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(10), key) } }
        assertEquals(RoundStatus.REJECTED, steps.rounds.values.single().status)

        wallet.fund(user, naeBallsOf(100))
        assertThrows<InsufficientNaeBallsException> { runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(10), key) } }
        assertEquals(0, wallet.debits.get())
    }

    @Test
    fun walletDownLeavesRoundPendingAndRepeatFinishesItOnce() = runBlocking {
        val (spinService, steps) = service(LEMON_ROLL, LEMON_ROLL, LEMON_ROLL)
        wallet.fund(user, naeBallsOf(100))
        val key = IdempotencyKey("spin-down-0001")
        wallet.available = false

        assertThrows<WalletUnavailableException> { runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(10), key) } }
        assertEquals(RoundStatus.PENDING, steps.rounds.values.single().status)
        assertEquals(naeBallsOf(100), wallet.balanceOf(user))

        wallet.available = true
        val result = spinService.spin(user, "capy-classic", naeBallsOf(10), key)

        assertEquals(RoundStatus.COMPLETED, result.round.status)
        assertEquals(naeBallsOf(170), wallet.balanceOf(user))
        assertEquals(1, wallet.debits.get())
        assertEquals(1, wallet.credits.get())
    }

    @Test
    fun walletDownAfterTheBetKeepsTheWinForLater() = runBlocking {
        val (spinService, steps) = service(LEMON_ROLL, LEMON_ROLL, LEMON_ROLL)
        wallet.fund(user, naeBallsOf(100))
        val key = IdempotencyKey("spin-half-0001")
        wallet.creditAvailable = false

        assertThrows<WalletUnavailableException> { runBlocking { spinService.spin(user, "capy-classic", naeBallsOf(10), key) } }
        val stuck = steps.rounds.values.single()
        assertEquals(RoundStatus.BET_PLACED, stuck.status)
        assertEquals(naeBallsOf(90), wallet.balanceOf(user))

        wallet.creditAvailable = true
        val result = spinService.resume(stuck)

        assertEquals(RoundStatus.COMPLETED, result.round.status)
        assertEquals(naeBallsOf(170), wallet.balanceOf(user))
        assertEquals(1, wallet.debits.get())
    }
}

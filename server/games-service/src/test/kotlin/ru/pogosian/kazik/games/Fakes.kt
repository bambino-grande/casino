package ru.pogosian.kazik.games

import kotlinx.coroutines.delay
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.ZERO_NAE_BALLS
import ru.pogosian.kazik.games.business.exceptions.WalletUnavailableException
import ru.pogosian.kazik.games.business.providers.BetDebitResult
import ru.pogosian.kazik.games.business.providers.RandomSource
import ru.pogosian.kazik.games.business.providers.WalletGateway
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.business.rounds.RoundStatus
import ru.pogosian.kazik.games.business.services.RoundStart
import ru.pogosian.kazik.games.business.services.RoundStepsService
import ru.pogosian.kazik.games.business.slots.SlotMachine
import ru.pogosian.kazik.games.infrastructure.config.GamesConfiguration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration

val catalog = GamesConfiguration().slotMachineCatalog()

const val CHERRY_ROLL = 0
const val LEMON_ROLL = 7
const val BELL_ROLL = 13

class ScriptedRandom(vararg rolls: Int) : RandomSource {
    private val script = ArrayDeque(rolls.toList())

    override fun nextInt(bound: Int): Int = script.removeFirstOrNull() ?: BELL_ROLL
}

class InMemoryRoundSteps(private val random: RandomSource) : RoundStepsService {
    val rounds = ConcurrentHashMap<UUID, Round>()

    override fun startRound(userId: UserId, machine: SlotMachine, bet: NaeBalls, idempotencyKey: IdempotencyKey): RoundStart {
        rounds.values.firstOrNull { it.userId == userId && it.idempotencyKey == idempotencyKey }?.let { return RoundStart(it, false) }
        val reels = machine.spin(random)
        val now = Instant.parse("2026-12-03T10:00:00Z")
        val round = Round(
            UUID.randomUUID(), userId, idempotencyKey, machine.code, machine.paytableVersion, bet, reels,
            bet * machine.evaluate(reels).multiplier, ZERO_NAE_BALLS, RoundStatus.PENDING, now, now,
        )
        rounds[round.id] = round
        return RoundStart(round, true)
    }

    override fun placeBet(roundId: UUID): Round = transition(roundId, RoundStatus.PENDING, RoundStatus.BET_PLACED)

    override fun complete(roundId: UUID): Round = transition(roundId, RoundStatus.BET_PLACED, RoundStatus.COMPLETED)

    override fun reject(roundId: UUID): Round = transition(roundId, RoundStatus.PENDING, RoundStatus.REJECTED)

    override fun findStuck(updatedBefore: Instant, limit: Int): List<Round> =
        rounds.values.filter { it.status == RoundStatus.PENDING || it.status == RoundStatus.BET_PLACED }.take(limit)

    private fun transition(roundId: UUID, from: RoundStatus, to: RoundStatus): Round =
        rounds.compute(roundId) { _, round -> if (round!!.status == from) round.copy(status = to) else round }!!
}

class FakeWallet : WalletGateway {
    private val balances = ConcurrentHashMap<UserId, NaeBalls>()
    private val done = ConcurrentHashMap<String, NaeBalls>()
    val debits = AtomicInteger()
    val credits = AtomicInteger()
    private val inFlight = AtomicInteger()
    val maxInFlight = AtomicInteger()

    @Volatile var available = true

    @Volatile var creditAvailable = true

    @Volatile var latency: Duration = Duration.ZERO

    fun fund(userId: UserId, amount: NaeBalls) {
        balances[userId] = balanceOf(userId) + amount
    }

    fun balanceOf(userId: UserId): NaeBalls = balances[userId] ?: ZERO_NAE_BALLS

    override suspend fun debitBet(userId: UserId, amount: NaeBalls, reference: String): BetDebitResult = call {
        done[reference]?.let { return@call BetDebitResult.Accepted(balanceOf(userId)) }
        if (balanceOf(userId) < amount) return@call BetDebitResult.Rejected
        debits.incrementAndGet()
        balances[userId] = balanceOf(userId) - amount
        done[reference] = amount
        BetDebitResult.Accepted(balanceOf(userId))
    }

    override suspend fun creditWin(userId: UserId, amount: NaeBalls, reference: String): NaeBalls = call {
        if (!creditAvailable) throw WalletUnavailableException(null)
        if (done.putIfAbsent(reference, amount) == null) {
            credits.incrementAndGet()
            balances[userId] = balanceOf(userId) + amount
        }
        balanceOf(userId)
    }

    override suspend fun getBalance(userId: UserId): NaeBalls = call { balanceOf(userId) }

    private suspend fun <T> call(block: () -> T): T {
        if (!available) throw WalletUnavailableException(null)
        maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
        try {
            if (latency > Duration.ZERO) delay(latency)
            return block()
        } finally {
            inFlight.decrementAndGet()
        }
    }
}

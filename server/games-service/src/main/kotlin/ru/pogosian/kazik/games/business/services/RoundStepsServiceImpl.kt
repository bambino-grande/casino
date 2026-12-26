package ru.pogosian.kazik.games.business.services

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.ZERO_NAE_BALLS
import ru.pogosian.kazik.games.business.exceptions.RoundNotFoundException
import ru.pogosian.kazik.games.business.jackpot.JackpotPolicy
import ru.pogosian.kazik.games.business.providers.GameEventPublisher
import ru.pogosian.kazik.games.business.providers.RandomSource
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.business.rounds.RoundStatus
import ru.pogosian.kazik.games.business.slots.SlotMachine
import ru.pogosian.kazik.games.business.slots.SlotMachineCatalog
import ru.pogosian.kazik.games.infrastructure.repository.JackpotPoolRepository
import ru.pogosian.kazik.games.infrastructure.repository.RoundRepository
import java.time.Clock
import java.time.Instant
import java.util.UUID

@Service
class RoundStepsServiceImpl(
    private val catalog: SlotMachineCatalog,
    private val roundRepository: RoundRepository,
    private val jackpotPoolRepository: JackpotPoolRepository,
    private val jackpotPolicy: JackpotPolicy,
    private val gameEventPublisher: GameEventPublisher,
    private val randomSource: RandomSource,
    private val clock: Clock,
) : RoundStepsService {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun startRound(userId: UserId, machine: SlotMachine, bet: NaeBalls, idempotencyKey: IdempotencyKey): RoundStart {
        roundRepository.findByUserAndKey(userId, idempotencyKey)?.let { return RoundStart(it, created = false) }
        val now = clock.instant()
        val reels = machine.spin(randomSource)
        val outcome = machine.evaluate(reels)
        val round = Round(
            id = UUID.randomUUID(),
            userId = userId,
            idempotencyKey = idempotencyKey,
            machineCode = machine.code,
            paytableVersion = machine.paytableVersion,
            bet = bet,
            reels = reels,
            win = bet * outcome.multiplier,
            jackpotWin = ZERO_NAE_BALLS,
            status = RoundStatus.PENDING,
            createdAt = now,
            updatedAt = now,
        )
        roundRepository.insert(round)
        log.info("[GAMES] round {} started user={} bet={} reels={}", round.id, userId, bet, reels)
        return RoundStart(round, created = true)
    }

    @Transactional
    override fun placeBet(roundId: UUID): Round {
        val round = lock(roundId)
        if (round.status != RoundStatus.PENDING) return round
        val outcome = catalog.get(round.machineCode).evaluate(round.reels)
        val pool = jackpotPoolRepository.lockMain().contribute(jackpotPolicy.contributionFrom(round.bet))
        val jackpotWin = if (outcome.jackpot) pool.amount else ZERO_NAE_BALLS
        jackpotPoolRepository.save(if (outcome.jackpot) pool.reset() else pool)

        val placed = round.copy(win = round.win + jackpotWin, jackpotWin = jackpotWin, status = RoundStatus.BET_PLACED, updatedAt = clock.instant())
        roundRepository.update(placed)
        if (jackpotWin.isPositive()) {
            log.info("[GAMES] JACKPOT round={} amount={}", round.id, jackpotWin)
            gameEventPublisher.jackpotWon(placed)
        }
        return placed
    }

    @Transactional
    override fun complete(roundId: UUID): Round = transition(roundId, RoundStatus.BET_PLACED, RoundStatus.COMPLETED)

    @Transactional
    override fun reject(roundId: UUID): Round = transition(roundId, RoundStatus.PENDING, RoundStatus.REJECTED)

    @Transactional(readOnly = true)
    override fun findStuck(updatedBefore: Instant, limit: Int): List<Round> = roundRepository.findStuck(updatedBefore, limit)

    private fun transition(roundId: UUID, from: RoundStatus, to: RoundStatus): Round {
        val round = lock(roundId)
        if (round.status != from) return round
        val updated = round.copy(status = to, updatedAt = clock.instant())
        roundRepository.update(updated)
        log.info("[GAMES] round {} {} -> {}", roundId, from, to)
        return updated
    }

    private fun lock(roundId: UUID): Round = roundRepository.lockById(roundId) ?: throw RoundNotFoundException(roundId)
}

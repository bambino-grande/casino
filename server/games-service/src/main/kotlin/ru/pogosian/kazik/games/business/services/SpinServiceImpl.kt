package ru.pogosian.kazik.games.business.services

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.common.business.exceptions.IdempotencyConflictException
import ru.pogosian.kazik.games.business.exceptions.InsufficientNaeBallsException
import ru.pogosian.kazik.games.business.providers.BetDebitResult
import ru.pogosian.kazik.games.business.providers.WalletGateway
import ru.pogosian.kazik.games.business.rounds.Round
import ru.pogosian.kazik.games.business.rounds.RoundStatus
import ru.pogosian.kazik.games.business.rounds.betReference
import ru.pogosian.kazik.games.business.rounds.winReference
import ru.pogosian.kazik.games.business.slots.SlotMachineCatalog

@Service
class SpinServiceImpl(private val catalog: SlotMachineCatalog, private val roundStepsService: RoundStepsService, private val walletGateway: WalletGateway) :
    SpinService {
    private val log = LoggerFactory.getLogger(javaClass)

    override suspend fun spin(userId: UserId, machineCode: String, bet: NaeBalls, idempotencyKey: IdempotencyKey): SpinResult {
        val machine = catalog.get(machineCode)
        machine.validateBet(bet)
        val start = db { roundStepsService.startRound(userId, machine, bet, idempotencyKey) }
        val round = start.round
        if (!start.created && !round.isSameRequest(machine.code, bet)) throw IdempotencyConflictException(idempotencyKey.value)

        return when (round.status) {
            RoundStatus.COMPLETED -> {
                log.info("[GAMES] replay of round {}", round.id)
                SpinResult(
                    round,
                    null,
                    machine.animationFor(machine.evaluate(round.reels)),
                    replayed = true,
                    winningCells = machine.winningCells(round.reels),
                )
            }

            RoundStatus.REJECTED -> throw InsufficientNaeBallsException()

            RoundStatus.PENDING, RoundStatus.BET_PLACED -> resume(round)
        }
    }

    override suspend fun resume(round: Round): SpinResult {
        val machine = catalog.get(round.machineCode)
        val balanceAfterBet = if (round.status == RoundStatus.PENDING) debitBet(round) else null
        val placed = if (round.status == RoundStatus.PENDING) db { roundStepsService.placeBet(round.id) } else round
        val balanceAfterWin = if (placed.win.isPositive()) walletGateway.creditWin(placed.userId, placed.win, winReference(placed.id)) else null
        val completed = db { roundStepsService.complete(placed.id) }
        log.info("[GAMES] round {} completed user={} bet={} win={}", completed.id, completed.userId, completed.bet, completed.win)
        return SpinResult(
            completed,
            balanceAfterWin ?: balanceAfterBet,
            machine.animationFor(machine.evaluate(completed.reels)),
            replayed = false,
            winningCells = machine.winningCells(completed.reels),
        )
    }

    private suspend fun debitBet(round: Round): NaeBalls = when (val result = walletGateway.debitBet(round.userId, round.bet, betReference(round.id))) {
        is BetDebitResult.Accepted -> result.balance

        BetDebitResult.Rejected -> {
            db { roundStepsService.reject(round.id) }
            throw InsufficientNaeBallsException()
        }
    }

    private suspend fun <T> db(block: () -> T): T = withContext(Dispatchers.IO) { block() }
}

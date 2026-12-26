package ru.pogosian.kazik.games.business.providers

import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId

sealed interface BetDebitResult {
    data class Accepted(val balance: NaeBalls) : BetDebitResult

    data object Rejected : BetDebitResult
}

interface WalletGateway {
    suspend fun debitBet(userId: UserId, amount: NaeBalls, reference: String): BetDebitResult

    suspend fun creditWin(userId: UserId, amount: NaeBalls, reference: String): NaeBalls

    suspend fun getBalance(userId: UserId): NaeBalls
}

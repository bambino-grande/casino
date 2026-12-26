package ru.pogosian.kazik.wallet.business.services

import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId

sealed interface BetDebit {
    data class Accepted(val balance: NaeBalls) : BetDebit

    data object Rejected : BetDebit
}

interface WalletOperationsService {
    fun debitBet(userId: UserId, amount: NaeBalls, reference: String): BetDebit

    fun creditWin(userId: UserId, amount: NaeBalls, reference: String): NaeBalls
}

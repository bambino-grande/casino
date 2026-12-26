package ru.pogosian.kazik.wallet.infrastructure.grpc

import kotlinx.coroutines.Dispatchers
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.userIdOf
import ru.pogosian.kazik.common.infrastructure.grpc.grpcCall
import ru.pogosian.kazik.contracts.wallet.v1.BalanceResponse
import ru.pogosian.kazik.contracts.wallet.v1.BetRejection
import ru.pogosian.kazik.contracts.wallet.v1.CreditWinRequest
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetRequest
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetResponse
import ru.pogosian.kazik.contracts.wallet.v1.GetBalanceRequest
import ru.pogosian.kazik.contracts.wallet.v1.WalletGrpcKt
import ru.pogosian.kazik.contracts.wallet.v1.balanceResponse
import ru.pogosian.kazik.contracts.wallet.v1.debitBetResponse
import ru.pogosian.kazik.wallet.business.services.BetDebit
import ru.pogosian.kazik.wallet.business.services.WalletOperationsService
import ru.pogosian.kazik.wallet.business.services.WalletService

@Component
class WalletGrpcService(private val walletOperationsService: WalletOperationsService, private val walletService: WalletService) :
    WalletGrpcKt.WalletCoroutineImplBase(Dispatchers.IO) {
    override suspend fun debitBet(request: DebitBetRequest): DebitBetResponse = grpcCall("DebitBet") {
        when (val result = walletOperationsService.debitBet(userIdOf(request.userId), NaeBalls(request.amountMinor), request.reference)) {
            is BetDebit.Accepted -> debitBetResponse { balanceMinor = result.balance.minor }
            BetDebit.Rejected -> debitBetResponse { rejected = BetRejection.BET_REJECTION_INSUFFICIENT_FUNDS }
        }
    }

    override suspend fun creditWin(request: CreditWinRequest): BalanceResponse = grpcCall("CreditWin") {
        val balance = walletOperationsService.creditWin(userIdOf(request.userId), NaeBalls(request.amountMinor), request.reference)
        balanceResponse { balanceMinor = balance.minor }
    }

    override suspend fun getBalance(request: GetBalanceRequest): BalanceResponse = grpcCall("GetBalance") {
        balanceResponse { balanceMinor = walletService.getBalance(userIdOf(request.userId)).minor }
    }
}

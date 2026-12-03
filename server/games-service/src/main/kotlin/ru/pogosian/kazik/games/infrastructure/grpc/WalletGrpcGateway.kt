package ru.pogosian.kazik.games.infrastructure.grpc

import io.grpc.Status
import io.grpc.StatusException
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.contracts.wallet.v1.DebitBetResponse
import ru.pogosian.kazik.contracts.wallet.v1.WalletGrpcKt
import ru.pogosian.kazik.contracts.wallet.v1.creditWinRequest
import ru.pogosian.kazik.contracts.wallet.v1.debitBetRequest
import ru.pogosian.kazik.contracts.wallet.v1.getBalanceRequest
import ru.pogosian.kazik.games.business.exceptions.WalletReferenceConflictException
import ru.pogosian.kazik.games.business.exceptions.WalletUnavailableException
import ru.pogosian.kazik.games.business.providers.BetDebitResult
import ru.pogosian.kazik.games.business.providers.WalletGateway
import java.util.concurrent.TimeUnit

@Component
class WalletGrpcGateway(private val walletStub: WalletGrpcKt.WalletCoroutineStub, properties: GrpcClientProperties) : WalletGateway {
    private val settings = properties.wallet

    override suspend fun debitBet(userId: UserId, amount: NaeBalls, reference: String): BetDebitResult {
        val response = call("DebitBet", reference) {
            stub().debitBet(
                debitBetRequest {
                    this.userId = userId.toString()
                    amountMinor = amount.minor
                    this.reference = reference
                },
            )
        }
        return when (response.outcomeCase) {
            DebitBetResponse.OutcomeCase.BALANCE_MINOR -> BetDebitResult.Accepted(NaeBalls(response.balanceMinor))
            DebitBetResponse.OutcomeCase.REJECTED -> BetDebitResult.Rejected
            else -> throw IllegalStateException("wallet returned unknown DebitBet outcome ${response.outcomeCase} for $reference")
        }
    }

    override suspend fun creditWin(userId: UserId, amount: NaeBalls, reference: String): NaeBalls = NaeBalls(
        call("CreditWin", reference) {
            stub().creditWin(
                creditWinRequest {
                    this.userId = userId.toString()
                    amountMinor = amount.minor
                    this.reference = reference
                },
            ).balanceMinor
        },
    )

    override suspend fun getBalance(userId: UserId): NaeBalls =
        NaeBalls(call("GetBalance", userId.toString()) { stub().getBalance(getBalanceRequest { this.userId = userId.toString() }).balanceMinor })

    private fun stub(): WalletGrpcKt.WalletCoroutineStub = walletStub.withDeadlineAfter(settings.deadline.toMillis(), TimeUnit.MILLISECONDS)

    private suspend fun <T> call(method: String, reference: String, block: suspend () -> T): T =
        callWithRetries("wallet.$method", settings, ::WalletUnavailableException, { status -> translate(status, reference) }, block)

    private fun translate(exception: StatusException, reference: String): Exception = when (exception.status.code) {
        Status.Code.ALREADY_EXISTS -> WalletReferenceConflictException(reference)
        Status.Code.INTERNAL, Status.Code.UNKNOWN -> WalletUnavailableException(exception)
        else -> IllegalStateException("wallet rejected $reference with ${exception.status}", exception)
    }
}

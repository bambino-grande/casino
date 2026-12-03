package ru.pogosian.kazik.wallet.business.services

import org.slf4j.LoggerFactory
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.wallet.api.AccountRef
import ru.pogosian.kazik.wallet.api.Leg
import ru.pogosian.kazik.wallet.api.SystemAccount
import ru.pogosian.kazik.wallet.api.TransferCommand
import ru.pogosian.kazik.wallet.api.TransferKind
import ru.pogosian.kazik.wallet.api.TransferResult
import ru.pogosian.kazik.wallet.business.exceptions.InsufficientFundsException
import ru.pogosian.kazik.wallet.business.exceptions.InvalidOperationAmountException

@Service
class WalletOperationsServiceImpl(private val transferService: TransferService) : WalletOperationsService {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun debitBet(userId: UserId, amount: NaeBalls, reference: String): BetDebit {
        requirePositive(amount)
        return try {
            BetDebit.Accepted(transferOnce(houseTransfer(userId, reference, TransferKind.BET, -amount)).balances.getValue(userId))
        } catch (exception: InsufficientFundsException) {
            log.info("[WALLET] bet {} rejected: not enough naeballs", reference)
            BetDebit.Rejected
        }
    }

    override fun creditWin(userId: UserId, amount: NaeBalls, reference: String): NaeBalls {
        requirePositive(amount)
        return transferOnce(houseTransfer(userId, reference, TransferKind.WIN, amount)).balances.getValue(userId)
    }

    private fun transferOnce(command: TransferCommand): TransferResult = try {
        transferService.transfer(command)
    } catch (exception: DuplicateKeyException) {
        log.info("[WALLET] concurrent duplicate of {}, reading the stored result", command.reference)
        transferService.transfer(command)
    }

    private fun houseTransfer(userId: UserId, reference: String, kind: TransferKind, userDelta: NaeBalls) = TransferCommand(
        reference = reference,
        kind = kind,
        legs = listOf(
            Leg(AccountRef.User(userId), userDelta),
            Leg(AccountRef.System(SystemAccount.HOUSE), -userDelta),
        ),
    )

    private fun requirePositive(amount: NaeBalls) {
        if (!amount.isPositive()) throw InvalidOperationAmountException("amount must be positive")
    }
}

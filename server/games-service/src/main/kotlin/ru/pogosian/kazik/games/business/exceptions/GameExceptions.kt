package ru.pogosian.kazik.games.business.exceptions

import ru.pogosian.kazik.common.business.exceptions.BusinessRuleException
import ru.pogosian.kazik.common.business.exceptions.ConflictException
import ru.pogosian.kazik.common.business.exceptions.DomainValidationException
import ru.pogosian.kazik.common.business.exceptions.ExternalServiceUnavailableException
import ru.pogosian.kazik.common.business.exceptions.NotFoundException
import java.util.UUID

class InvalidBetException(message: String) : DomainValidationException(message, "INVALID_BET")

class SlotMachineNotFoundException(code: String) : NotFoundException("Slot machine '$code' does not exist", "SLOT_MACHINE_NOT_FOUND")

class RoundNotFoundException(id: UUID) : NotFoundException("Round $id does not exist", "ROUND_NOT_FOUND")

class InsufficientNaeBallsException : BusinessRuleException("Not enough naeballs for this bet, top up the wallet", "INSUFFICIENT_FUNDS")

class DuplicateRoundException : ConflictException("Round with this Idempotency-Key is being processed, retry later", "ROUND_IN_PROGRESS")

class WalletUnavailableException(cause: Throwable?) :
    ExternalServiceUnavailableException(
        "Wallet is temporarily unavailable; the round will be finished automatically, repeat the request with the same Idempotency-Key to see it",
        "WALLET_UNAVAILABLE",
    ) {
    init {
        cause?.let { initCause(it) }
    }
}

class RewardsUnavailableException(cause: Throwable?) :
    ExternalServiceUnavailableException("Rewards service is temporarily unavailable", "REWARDS_UNAVAILABLE") {
    init {
        cause?.let { initCause(it) }
    }
}

class WalletReferenceConflictException(reference: String) :
    ConflictException("Wallet already has operation $reference with other parameters", "WALLET_REFERENCE_CONFLICT")

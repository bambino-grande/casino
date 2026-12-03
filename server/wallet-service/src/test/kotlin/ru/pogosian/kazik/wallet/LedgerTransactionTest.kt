package ru.pogosian.kazik.wallet

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.common.business.Rub
import ru.pogosian.kazik.wallet.api.TransferKind
import ru.pogosian.kazik.wallet.business.exceptions.UnbalancedTransferException
import ru.pogosian.kazik.wallet.business.ledger.LedgerEntry
import ru.pogosian.kazik.wallet.business.ledger.LedgerTransaction
import ru.pogosian.kazik.wallet.business.rates.TopUpRate
import java.time.Instant
import java.util.UUID

class LedgerTransactionTest {
    private val house = UUID.randomUUID()
    private val user = UUID.randomUUID()

    private fun transaction(vararg entries: Pair<UUID, Long>) = LedgerTransaction(
        id = UUID.randomUUID(),
        reference = "round:1:bet",
        kind = TransferKind.BET,
        entries = entries.map { LedgerEntry(UUID.randomUUID(), it.first, NaeBalls(it.second)) },
        createdAt = Instant.now(),
    )

    @Test
    fun balancedTransferIsAccepted() {
        assertEquals(2, transaction(user to -1000, house to 1000).entries.size)
    }

    @Test
    fun entriesMustSumToZero() {
        assertThrows<UnbalancedTransferException> { transaction(user to -1000, house to 900) }
    }

    @Test
    fun oneAccountCannotAppearTwice() {
        assertThrows<UnbalancedTransferException> { transaction(user to -1000, user to 1000) }
    }

    @Test
    fun zeroAndSingleEntriesAreRejected() {
        assertThrows<UnbalancedTransferException> { transaction(user to 0, house to 0) }
        assertThrows<UnbalancedTransferException> { transaction(user to 0) }
    }

    @Test
    fun topUpRateConvertsKopecksToMinorNaeBalls() {
        assertEquals(NaeBalls(50_000), TopUpRate(1).toNaeBalls(Rub(50_000)))
    }
}

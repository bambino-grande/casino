package ru.pogosian.kazik.payments

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.IdempotencyKey
import ru.pogosian.kazik.common.business.Rub
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.payments.business.exceptions.IllegalPaymentTransitionException
import ru.pogosian.kazik.payments.business.exceptions.InvalidCardException
import ru.pogosian.kazik.payments.business.exceptions.InvalidPaymentAmountException
import ru.pogosian.kazik.payments.business.payments.Card
import ru.pogosian.kazik.payments.business.payments.Payment
import ru.pogosian.kazik.payments.business.payments.PaymentMethod
import ru.pogosian.kazik.payments.business.payments.PaymentPurpose
import ru.pogosian.kazik.payments.business.payments.PaymentRoutingPolicy
import ru.pogosian.kazik.payments.business.payments.PaymentStatus
import ru.pogosian.kazik.payments.business.payments.PurposeRule
import java.time.Duration
import java.time.Instant
import java.util.UUID

class PaymentTest {
    private val now = Instant.parse("2026-12-03T10:00:00Z")

    private val payment = Payment(
        id = UUID.randomUUID(),
        operationId = UUID.randomUUID(),
        userId = UserId(UUID.randomUUID()),
        idempotencyKey = IdempotencyKey("topup-0001"),
        method = PaymentMethod.Z_BANK,
        purpose = PaymentPurpose.WALLET_TOP_UP,
        amount = Rub(50_000),
        status = PaymentStatus.CREATED,
        providerPaymentId = null,
        sbpRequisites = null,
        failureReason = null,
        expiresAt = now.plusSeconds(1800),
        succeededAt = null,
        createdAt = now,
        version = 0,
    )

    @Test
    fun createdPaymentSucceedsOnce() {
        val succeeded = payment.succeed("zb-1", null, now)
        assertEquals(PaymentStatus.SUCCEEDED, succeeded.status)
        assertEquals(now, succeeded.succeededAt)
        assertThrows<IllegalPaymentTransitionException> { succeeded.succeed("zb-2", null, now) }
        assertThrows<IllegalPaymentTransitionException> { succeeded.decline("zb-2", "DECLINED") }
    }

    @Test
    fun expiredPaymentCanStillBePaid() {
        assertEquals(PaymentStatus.SUCCEEDED, payment.copy(status = PaymentStatus.EXPIRED).succeed("zb-1", null, now).status)
    }

    @Test
    fun routingPolicyChecksLimits() {
        val policy = PaymentRoutingPolicy(
            mapOf(
                PaymentPurpose.WALLET_TOP_UP to PurposeRule(PaymentMethod.Z_BANK, Rub(10_000), Rub(5_000_000), Duration.ofMinutes(30)),
                PaymentPurpose.AUTHOR_DONATION to PurposeRule(PaymentMethod.SBP, Rub(5_000), Rub(10_000_000), Duration.ofMinutes(30)),
            ),
        )
        assertThrows<InvalidPaymentAmountException> { policy.validateAmount(PaymentPurpose.WALLET_TOP_UP, Rub(9_999)) }
        policy.validateAmount(PaymentPurpose.WALLET_TOP_UP, Rub(10_000))
        assertEquals(PaymentMethod.SBP, policy.ruleFor(PaymentPurpose.AUTHOR_DONATION).method)
    }

    @Test
    fun cardIsValidatedAndMasked() {
        assertThrows<InvalidCardException> { Card("1234", 10, 2029, "007") }
        assertEquals("Card(**** 0002)", Card("4000000000000002", 10, 2029, "007").toString())
    }
}

package ru.pogosian.kazik.contracts.events

import java.time.Instant
import java.util.UUID

const val PAYMENT_SUCCEEDED_TOPIC = "kazik.payments.payment-succeeded.v1"

const val WALLET_TOP_UP_PURPOSE = "WALLET_TOP_UP"

data class PaymentSucceededEvent(
    val eventId: UUID,
    val paymentId: UUID,
    val userId: UUID,
    val purpose: String,
    val amountKopecks: Long,
    val succeededAt: Instant,
)

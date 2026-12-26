package ru.pogosian.kazik.payments.business.providers

import ru.pogosian.kazik.common.business.Rub
import ru.pogosian.kazik.payments.business.payments.PaymentMethod
import java.time.Instant

interface PaymentStatement {
    val method: PaymentMethod

    fun receivedSince(since: Instant): List<ReceivedPayment>
}

data class ReceivedPayment(val providerPaymentId: String, val amount: Rub, val receivedAt: Instant)

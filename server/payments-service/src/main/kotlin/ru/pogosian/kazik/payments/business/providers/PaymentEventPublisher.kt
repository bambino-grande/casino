package ru.pogosian.kazik.payments.business.providers

import ru.pogosian.kazik.payments.business.payments.Payment

interface PaymentEventPublisher {
    fun paymentSucceeded(payment: Payment)
}

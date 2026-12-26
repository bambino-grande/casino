package ru.pogosian.kazik.payments.business.services

import ru.pogosian.kazik.payments.business.payments.Payment
import ru.pogosian.kazik.payments.business.providers.ProviderPayment
import java.util.UUID

interface PaymentSettlementService {
    fun settle(paymentId: UUID, result: ProviderPayment): Payment
}

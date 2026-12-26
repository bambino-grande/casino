package ru.pogosian.kazik.payments.infrastructure.scheduling

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import ru.pogosian.kazik.payments.business.services.PaymentExpiryService
import ru.pogosian.kazik.payments.business.services.PaymentReconciliationService

@Component
@ConditionalOnProperty(prefix = "kazik.scheduling", name = ["enabled"], havingValue = "true")
class PaymentJobs(private val paymentExpiryService: PaymentExpiryService, private val paymentReconciliationService: PaymentReconciliationService) {
    @Scheduled(fixedDelayString = "\${kazik.payments.expiry.fixed-delay}")
    fun expireOverduePayments() {
        paymentExpiryService.expireOverdue()
    }

    @Scheduled(fixedDelayString = "\${kazik.payments.reconciliation.fixed-delay}")
    fun reconcilePayments() {
        paymentReconciliationService.reconcile()
    }
}

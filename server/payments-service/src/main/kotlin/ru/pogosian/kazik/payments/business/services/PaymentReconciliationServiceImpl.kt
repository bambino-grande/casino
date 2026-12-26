package ru.pogosian.kazik.payments.business.services

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import ru.pogosian.kazik.payments.business.payments.Payment
import ru.pogosian.kazik.payments.business.providers.PaymentStatement
import ru.pogosian.kazik.payments.business.providers.ProviderPayment
import ru.pogosian.kazik.payments.business.providers.ProviderPaymentStatus
import ru.pogosian.kazik.payments.business.providers.ReceivedPayment
import ru.pogosian.kazik.payments.infrastructure.config.ReconciliationProperties
import ru.pogosian.kazik.payments.infrastructure.repository.PaymentRepository
import java.time.Clock
import java.time.Duration

@Service
class PaymentReconciliationServiceImpl(
    private val paymentRepository: PaymentRepository,
    private val paymentStatement: PaymentStatement,
    private val paymentSettlementService: PaymentSettlementService,
    private val properties: ReconciliationProperties,
    private val clock: Clock,
) : PaymentReconciliationService {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun reconcile(): Int {
        val now = clock.instant()
        val unresolved = paymentRepository.findUnresolved(paymentStatement.method, now.minus(properties.lookback))
        val overdue = unresolved.filter { it.createdAt <= now.minus(properties.delay) }
        if (overdue.isEmpty()) return 0

        val orphans = paymentStatement.receivedSince(overdue.minOf { it.createdAt }.minus(properties.window))
            .filterNot { paymentRepository.existsByProviderPaymentId(paymentStatement.method, it.providerPaymentId) }
        return overdue.count { payment -> settleIfFound(payment, unresolved, orphans) }
    }

    private fun settleIfFound(payment: Payment, unresolved: List<Payment>, orphans: List<ReceivedPayment>): Boolean {
        val candidates = orphans.filter { matches(payment, it) }
        if (candidates.isEmpty()) return false
        val received = candidates.first()
        if (candidates.size > 1 || unresolved.count { matches(it, received) } > 1) {
            log.error("[RECONCILIATION] payment {} has ambiguous bank entries {}, resolve it manually", payment.id, candidates.map { it.providerPaymentId })
            return false
        }
        paymentSettlementService.settle(payment.id, ProviderPayment(received.providerPaymentId, ProviderPaymentStatus.SUCCEEDED, null, null))
        log.warn("[RECONCILIATION] payment {} was charged as {} but the answer was lost, finished now", payment.id, received.providerPaymentId)
        return true
    }

    private fun matches(payment: Payment, received: ReceivedPayment): Boolean =
        payment.amount == received.amount && Duration.between(payment.createdAt, received.receivedAt).abs() <= properties.window
}

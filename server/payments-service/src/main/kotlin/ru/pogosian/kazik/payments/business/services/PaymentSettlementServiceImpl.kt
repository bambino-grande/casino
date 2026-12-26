package ru.pogosian.kazik.payments.business.services

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.pogosian.kazik.payments.business.exceptions.PaymentNotFoundException
import ru.pogosian.kazik.payments.business.payments.Payment
import ru.pogosian.kazik.payments.business.payments.PaymentStatus
import ru.pogosian.kazik.payments.business.providers.PaymentEventPublisher
import ru.pogosian.kazik.payments.business.providers.ProviderPayment
import ru.pogosian.kazik.payments.business.providers.ProviderPaymentStatus
import ru.pogosian.kazik.payments.infrastructure.repository.PaymentRepository
import java.time.Clock
import java.util.UUID

@Service
class PaymentSettlementServiceImpl(
    private val paymentRepository: PaymentRepository,
    private val paymentEventPublisher: PaymentEventPublisher,
    private val clock: Clock,
) : PaymentSettlementService {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun settle(paymentId: UUID, result: ProviderPayment): Payment {
        val current = paymentRepository.findById(paymentId) ?: throw PaymentNotFoundException(paymentId)
        if (!current.status.canBeSubmitted()) return current
        val updated = when (result.status) {
            ProviderPaymentStatus.SUCCEEDED -> current.succeed(result.providerPaymentId, result.sbpRequisites, clock.instant())
            ProviderPaymentStatus.DECLINED -> current.decline(result.providerPaymentId, result.declineCode ?: "DECLINED")
        }
        val saved = paymentRepository.update(updated)
        if (saved.status == PaymentStatus.SUCCEEDED) paymentEventPublisher.paymentSucceeded(saved)
        log.info("[PAYMENTS] payment {} {} -> {} via {}", saved.id, current.status, saved.status, saved.method)
        return saved
    }
}

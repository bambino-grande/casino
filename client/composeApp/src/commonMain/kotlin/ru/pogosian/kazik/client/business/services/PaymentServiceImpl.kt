package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.exceptions.ApiException
import ru.pogosian.kazik.client.business.payments.Card
import ru.pogosian.kazik.client.business.payments.Payment
import ru.pogosian.kazik.client.business.payments.PendingDonation
import ru.pogosian.kazik.client.business.payments.PendingTopUp
import ru.pogosian.kazik.client.business.payments.WallEntry
import ru.pogosian.kazik.client.infrastructure.KazikApi
import ru.pogosian.kazik.client.infrastructure.repository.PendingOperationRepository

class PaymentServiceImpl(private val api: KazikApi, private val pending: PendingOperationRepository) : PaymentService {
    override val pendingTopUp: PendingTopUp? get() = pending.topUp

    override val pendingDonation: PendingDonation? get() = pending.donation

    override suspend fun payments(page: Int): List<Payment> = api.payments(page)

    override suspend fun topUp(topUp: PendingTopUp, card: Card): Payment {
        pending.save(topUp)
        val payment = try {
            api.topUp(topUp.amount, card, topUp.key)
        } catch (e: ApiException) {
            if (!e.outcomeUnknown) pending.clearTopUp()
            throw e
        }
        if (payment.status != "CREATED") pending.clearTopUp()
        return payment
    }

    override suspend fun donate(donation: PendingDonation): Payment {
        pending.save(donation)
        val payment = try {
            api.donate(donation)
        } catch (e: ApiException) {
            if (!e.outcomeUnknown) pending.clearDonation()
            throw e
        }
        pending.clearDonation()
        return payment
    }

    override suspend fun donationWall(page: Int): List<WallEntry> = api.donationWall(page)

    override fun forgetPendingTopUp() = pending.clearTopUp()

    override fun forgetPendingDonation() = pending.clearDonation()
}

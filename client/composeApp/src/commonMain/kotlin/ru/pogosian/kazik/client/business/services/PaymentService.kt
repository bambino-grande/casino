package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.payments.Card
import ru.pogosian.kazik.client.business.payments.Payment
import ru.pogosian.kazik.client.business.payments.PendingDonation
import ru.pogosian.kazik.client.business.payments.PendingTopUp
import ru.pogosian.kazik.client.business.payments.WallEntry

interface PaymentService {
    val pendingTopUp: PendingTopUp?

    val pendingDonation: PendingDonation?

    suspend fun payments(page: Int): List<Payment>

    suspend fun topUp(topUp: PendingTopUp, card: Card): Payment

    suspend fun donate(donation: PendingDonation): Payment

    suspend fun donationWall(page: Int): List<WallEntry>

    fun forgetPendingTopUp()

    fun forgetPendingDonation()
}

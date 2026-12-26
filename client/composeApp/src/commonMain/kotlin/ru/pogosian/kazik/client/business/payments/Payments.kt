package ru.pogosian.kazik.client.business.payments

import kotlinx.serialization.Serializable
import ru.pogosian.kazik.client.business.Money

@Serializable
data class SbpTransfer(val phone: String, val bank: String, val recipient: String, val comment: String)

@Serializable
data class Payment(
    val id: String,
    val purpose: String,
    val method: String,
    val amount: Money,
    val status: String,
    val sbpTransfer: SbpTransfer?,
    val failureReason: String?,
    val createdAt: String,
)

@Serializable
data class WallEntry(val paymentId: String, val donorName: String, val message: String?, val amount: Money, val donatedAt: String)

@Serializable
data class Card(val number: String, val expiryMonth: Int, val expiryYear: Int, val cvv: String) {
    override fun toString(): String = "Card(****${number.takeLast(4)})"
}

@Serializable
data class PendingTopUp(val amount: Money, val key: String)

@Serializable
data class PendingDonation(val amount: Money, val donorName: String, val message: String, val showOnWall: Boolean, val key: String)

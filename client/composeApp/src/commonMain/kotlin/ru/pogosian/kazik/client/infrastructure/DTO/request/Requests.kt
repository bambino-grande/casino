package ru.pogosian.kazik.client.infrastructure.DTO.request

import kotlinx.serialization.Serializable
import ru.pogosian.kazik.client.business.Money
import ru.pogosian.kazik.client.business.payments.Card

@Serializable
data class RegisterRequest(val username: String, val email: String, val password: String) {
    override fun toString() = "RegisterRequest($username)"
}

@Serializable
data class SpinRequest(val bet: Money)

@Serializable
data class TopUpRequest(val amount: Money, val card: Card)

@Serializable
data class DonationRequest(val amount: Money, val donorName: String?, val message: String?, val showOnWall: Boolean)

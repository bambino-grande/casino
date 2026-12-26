package ru.pogosian.kazik.client.business.wallet

import kotlinx.serialization.Serializable
import ru.pogosian.kazik.client.business.Money

@Serializable
data class Wallet(val balance: Money, val currency: String)

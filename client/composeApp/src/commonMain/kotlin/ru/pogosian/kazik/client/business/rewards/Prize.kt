package ru.pogosian.kazik.client.business.rewards

import kotlinx.serialization.Serializable

@Serializable
data class Prize(val prizeId: String, val imageUrl: String, val grantedAt: String, val rarity: String)

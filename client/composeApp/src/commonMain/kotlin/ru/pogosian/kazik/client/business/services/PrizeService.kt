package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.rewards.Prize

interface PrizeService {
    suspend fun prizes(page: Int): List<Prize>

    suspend fun image(path: String): ByteArray
}

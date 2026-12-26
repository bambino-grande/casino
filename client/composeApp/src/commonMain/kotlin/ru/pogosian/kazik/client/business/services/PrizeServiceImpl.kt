package ru.pogosian.kazik.client.business.services

import ru.pogosian.kazik.client.business.rewards.Prize
import ru.pogosian.kazik.client.infrastructure.KazikApi

class PrizeServiceImpl(private val api: KazikApi) : PrizeService {
    override suspend fun prizes(page: Int): List<Prize> = api.prizes(page)

    override suspend fun image(path: String): ByteArray = api.prizeImage(path)
}

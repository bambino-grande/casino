package ru.pogosian.kazik.games.business.providers

import ru.pogosian.kazik.common.business.UserId

data class PrizeSummaryInfo(val total: Int, val latestImageUrl: String?)

interface RewardsGateway {
    suspend fun getPrizeSummary(userId: UserId): PrizeSummaryInfo
}

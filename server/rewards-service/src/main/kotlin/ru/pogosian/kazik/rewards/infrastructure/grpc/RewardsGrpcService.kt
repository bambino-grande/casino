package ru.pogosian.kazik.rewards.infrastructure.grpc

import kotlinx.coroutines.Dispatchers
import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.business.userIdOf
import ru.pogosian.kazik.common.infrastructure.grpc.grpcCall
import ru.pogosian.kazik.contracts.rewards.v1.GetPrizeSummaryRequest
import ru.pogosian.kazik.contracts.rewards.v1.PrizeSummary
import ru.pogosian.kazik.contracts.rewards.v1.RewardsGrpcKt
import ru.pogosian.kazik.contracts.rewards.v1.prizeSummary
import ru.pogosian.kazik.rewards.api.prizeImagePath
import ru.pogosian.kazik.rewards.business.services.PrizeService

@Component
class RewardsGrpcService(private val prizeService: PrizeService) : RewardsGrpcKt.RewardsCoroutineImplBase(Dispatchers.IO) {
    override suspend fun getPrizeSummary(request: GetPrizeSummaryRequest): PrizeSummary = grpcCall("GetPrizeSummary") {
        val summary = prizeService.getSummary(userIdOf(request.userId))
        prizeSummary {
            total = summary.total
            summary.latest?.let { latestImageUrl = prizeImagePath(it.id) }
        }
    }
}

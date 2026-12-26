package ru.pogosian.kazik.games.infrastructure.grpc

import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.business.UserId
import ru.pogosian.kazik.contracts.rewards.v1.RewardsGrpcKt
import ru.pogosian.kazik.contracts.rewards.v1.getPrizeSummaryRequest
import ru.pogosian.kazik.games.business.exceptions.RewardsUnavailableException
import ru.pogosian.kazik.games.business.providers.PrizeSummaryInfo
import ru.pogosian.kazik.games.business.providers.RewardsGateway
import java.util.concurrent.TimeUnit

@Component
class RewardsGrpcGateway(private val rewardsStub: RewardsGrpcKt.RewardsCoroutineStub, properties: GrpcClientProperties) : RewardsGateway {
    private val settings = properties.rewards

    override suspend fun getPrizeSummary(userId: UserId): PrizeSummaryInfo {
        val summary = callWithRetries("rewards.GetPrizeSummary", settings, ::RewardsUnavailableException, ::RewardsUnavailableException) {
            rewardsStub.withDeadlineAfter(settings.deadline.toMillis(), TimeUnit.MILLISECONDS)
                .getPrizeSummary(getPrizeSummaryRequest { this.userId = userId.toString() })
        }
        return PrizeSummaryInfo(summary.total, if (summary.hasLatestImageUrl()) summary.latestImageUrl else null)
    }
}

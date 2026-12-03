package ru.pogosian.kazik.games.infrastructure.scheduling

import org.springframework.stereotype.Component
import ru.pogosian.kazik.common.infrastructure.worker.BackgroundWorker
import ru.pogosian.kazik.games.business.services.RoundRecoveryService
import ru.pogosian.kazik.games.infrastructure.config.GamesProperties
import kotlin.time.toKotlinDuration

@Component
class RoundRecoveryWorker(private val roundRecoveryService: RoundRecoveryService, properties: GamesProperties) :
    BackgroundWorker(
        name = "round-recovery",
        interval = properties.recovery.interval.toKotlinDuration(),
        shutdownTimeout = properties.recovery.shutdownTimeout.toKotlinDuration(),
        enabled = properties.recovery.enabled,
    ) {
    override suspend fun runOnce() {
        roundRecoveryService.recoverStuckRounds()
    }
}

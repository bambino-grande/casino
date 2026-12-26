package ru.pogosian.kazik.games.presentation.DTO.response

import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class RoundResponse(
    val roundId: UUID,
    val userId: UUID,
    val machineCode: String,
    val paytableVersion: Int,
    val reels: List<String>,
    val bet: BigDecimal,
    val win: BigDecimal,
    val jackpotWin: BigDecimal,
    @field:Schema(description = "PENDING, BET_PLACED — раунд ещё доводится; COMPLETED; REJECTED — не хватило наеБАЛЛОВ")
    val status: String,
    val createdAt: Instant,
)

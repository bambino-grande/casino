package ru.pogosian.kazik.games.presentation.DTO.response

import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class SpinResponse(
    val roundId: UUID,
    @field:Schema(
        description = "выпавшие символы: 3 барабана, 9 клеток поля по строкам, 5 барабанов или 3+3 (до и после перекрута)",
        example = "[\"CAPY\", \"CAPY\", \"CAPY\"]",
    )
    val reels: List<String>,
    val bet: BigDecimal,
    @field:Schema(description = "выигрыш, включая джекпот")
    val win: BigDecimal,
    @field:Schema(description = "часть выигрыша из пула джекпота")
    val jackpotWin: BigDecimal,
    @field:Schema(description = "баланс после раунда; null, если это повтор запроса с тем же Idempotency-Key")
    val balanceAfter: BigDecimal?,
    @field:Schema(description = "что показать клиенту: NONE, COINS, CAPYBARA_HOT_TUB, CAPYBARA_RAIN (джекпот)")
    val animation: String,
    @field:Schema(description = "true — ответ на повтор запроса с тем же Idempotency-Key")
    val replayed: Boolean,
    @field:Schema(description = "COMPLETED — раунд завершён")
    val status: String,
    @field:Schema(description = "true — выпал джекпот, картинку-приз выдаст rewards-service в течение нескольких секунд: GET /api/v1/rewards/prizes")
    val prizePending: Boolean,
    val createdAt: Instant,
    @field:Schema(description = "номера выигравших клеток (для перекрута — после него)")
    val winningCells: List<Int>,
)

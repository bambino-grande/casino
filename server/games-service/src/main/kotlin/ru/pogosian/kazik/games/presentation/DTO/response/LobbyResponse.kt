package ru.pogosian.kazik.games.presentation.DTO.response

import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal

data class LobbyResponse(
    val machines: List<SlotMachineResponse>,
    @field:Schema(description = "текущий пул джекпота")
    val jackpot: BigDecimal,
    @field:Schema(description = "баланс в наеБАЛЛАХ; null — кошелёк сейчас недоступен")
    val balance: BigDecimal?,
    @field:Schema(description = "сводка призов; null — сервис призов сейчас недоступен")
    val prizes: PrizeSummaryResponse?,
    @field:Schema(description = "какие сервисы не ответили", example = "[\"wallet\"]")
    val unavailable: List<String>,
)

data class PrizeSummaryResponse(
    val total: Int,
    @field:Schema(description = "картинка последнего приза", example = "/api/v1/rewards/prizes/0199.../image")
    val latestImageUrl: String?,
)

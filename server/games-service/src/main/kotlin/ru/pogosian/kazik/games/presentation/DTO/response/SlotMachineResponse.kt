package ru.pogosian.kazik.games.presentation.DTO.response

import io.swagger.v3.oas.annotations.media.Schema
import java.math.BigDecimal

data class SlotMachineResponse(
    val code: String,
    val title: String,
    val paytableVersion: Int,
    val minBet: BigDecimal,
    val maxBet: BigDecimal,
    @field:Schema(description = "вес символа на барабане: вероятность = вес / сумма весов")
    val reelWeights: Map<String, Int>,
    @field:Schema(description = "множитель ставки за три одинаковых символа; джекпот — три CAPY на линии, для FIVE — четыре подряд слева")
    val threeOfKind: Map<String, Long>,
    val twoCherries: Long,
    val twoCapybaras: Long,
    @field:Schema(description = "теоретический возврат игроку без учёта джекпота", example = "0.9298")
    val baseRtp: BigDecimal,
    @field:Schema(description = "правила: LINE, GRID (3×3, пять линий), FIVE (пять барабанов), RESPIN (перекрут при паре)")
    val mechanic: String,
    @field:Schema(description = "FIVE: во сколько раз четыре и пять в ряд дороже трёх")
    val fourFactor: Long,
    val fiveFactor: Long,
)

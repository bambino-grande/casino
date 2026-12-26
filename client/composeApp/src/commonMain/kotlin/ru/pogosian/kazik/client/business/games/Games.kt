package ru.pogosian.kazik.client.business.games

import kotlinx.serialization.Serializable
import ru.pogosian.kazik.client.business.Money

@Serializable
data class SlotMachine(
    val code: String,
    val title: String,
    val minBet: Money,
    val maxBet: Money,
    val threeOfKind: Map<String, Long>,
    val twoCherries: Long,
    val twoCapybaras: Long,
    val mechanic: String,
    val fourFactor: Long,
    val fiveFactor: Long,
)

@Serializable
data class PrizeSummary(val total: Int)

@Serializable
data class Lobby(val machines: List<SlotMachine>, val jackpot: Money, val balance: Money?, val prizes: PrizeSummary?, val unavailable: List<String>)

@Serializable
data class SpinResult(
    val roundId: String,
    val reels: List<String>,
    val bet: Money,
    val win: Money,
    val jackpotWin: Money,
    val balanceAfter: Money?,
    val animation: String,
    val replayed: Boolean,
    val status: String,
    val prizePending: Boolean,
    val winningCells: List<Int>,
) {
    val finished: Boolean get() = status == "COMPLETED" || status == "REJECTED"
}

@Serializable
data class Round(
    val roundId: String,
    val machineCode: String,
    val reels: List<String>,
    val bet: Money,
    val win: Money,
    val status: String,
    val createdAt: String,
)

@Serializable
data class PendingSpin(val machineCode: String, val bet: Money, val key: String)

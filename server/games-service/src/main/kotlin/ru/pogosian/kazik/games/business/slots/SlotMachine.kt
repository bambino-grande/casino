package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.common.business.NaeBalls
import ru.pogosian.kazik.games.business.exceptions.InvalidBetException
import ru.pogosian.kazik.games.business.providers.RandomSource

data class SpinOutcome(val multiplier: Long, val jackpot: Boolean)

data class SlotMachine(
    val code: String,
    val title: String,
    val paytableVersion: Int,
    val minBet: NaeBalls,
    val maxBet: NaeBalls,
    val strip: ReelStrip,
    val rules: SlotRules,
    val bigWinMultiplier: Long,
) {
    private val returnToPlayer by lazy { rules.expectedReturn(strip) }

    init {
        require(code.isNotBlank()) { "machine code must not be blank" }
        require(minBet.isPositive() && minBet <= maxBet) { "invalid bet limits of $code" }
    }

    fun validateBet(bet: NaeBalls) {
        if (bet < minBet || bet > maxBet) throw InvalidBetException("Bet must be between $minBet and $maxBet naeballs on $code")
    }

    fun spin(random: RandomSource): List<Symbol> = rules.spin(strip, random)

    fun evaluate(reels: List<Symbol>): SpinOutcome {
        val wins = rules.wins(reels)
        return SpinOutcome(wins.sumOf { it.multiplier }, wins.any { it.jackpot })
    }

    fun winningCells(reels: List<Symbol>): List<Int> = rules.wins(reels).flatMap { it.cells }.distinct().sorted()

    fun animationFor(outcome: SpinOutcome): Animation = when {
        outcome.jackpot -> Animation.CAPYBARA_RAIN
        outcome.multiplier >= bigWinMultiplier -> Animation.CAPYBARA_HOT_TUB
        outcome.multiplier > 0 -> Animation.COINS
        else -> Animation.NONE
    }

    fun baseRtp(): Double = returnToPlayer
}

package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.games.business.providers.RandomSource

data class RespinRules(override val paytable: Paytable) : SlotRules {
    override val mechanic: Mechanic = Mechanic.RESPIN

    private val line = LineRules(paytable)

    override fun spin(strip: ReelStrip, random: RandomSource): List<Symbol> {
        val first = strip.draw(random, SLOT_REELS)
        val odd = oddReel(first) ?: return first
        return first + replaceReel(first, odd, strip.draw(random, 1).single())
    }

    override fun wins(reels: List<Symbol>): List<LineWin> {
        require(reels.size == SLOT_REELS || reels.size == 2 * SLOT_REELS) { "slot has $SLOT_REELS reels and at most one respin" }
        return line.wins(reels.takeLast(SLOT_REELS))
    }

    override fun expectedReturn(strip: ReelStrip): Double = strip.expectedMultiplier(SLOT_REELS) { first ->
        val odd = oddReel(first)
        if (odd == null) {
            multiplierOf(first)
        } else {
            Symbol.entries.sumOf { next -> multiplierOf(replaceReel(first, odd, next)) * strip.probabilityOf(next) }
        }
    }

    private fun multiplierOf(reels: List<Symbol>): Double = line.wins(reels).sumOf { it.multiplier }.toDouble()

    private fun replaceReel(reels: List<Symbol>, index: Int, symbol: Symbol): List<Symbol> =
        reels.mapIndexed { current, old -> if (current == index) symbol else old }

    private fun oddReel(reels: List<Symbol>): Int? =
        if (reels.distinct().size == 2) reels.indices.first { index -> reels.count { it == reels[index] } == 1 } else null
}

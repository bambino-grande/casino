package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.games.business.providers.RandomSource

data class LineRules(override val paytable: Paytable) : SlotRules {
    override val mechanic: Mechanic = Mechanic.LINE

    override fun spin(strip: ReelStrip, random: RandomSource): List<Symbol> = strip.draw(random, SLOT_REELS)

    override fun wins(reels: List<Symbol>): List<LineWin> {
        require(reels.size == SLOT_REELS) { "slot has $SLOT_REELS reels" }
        return listOfNotNull(lineWin(reels))
    }

    override fun expectedReturn(strip: ReelStrip): Double = strip.expectedMultiplier(SLOT_REELS) { reels -> wins(reels).sumOf { it.multiplier }.toDouble() }

    private fun lineWin(reels: List<Symbol>): LineWin? {
        val cherries = reels.indices.filter { reels[it] == Symbol.CHERRY }
        val capybaras = reels.indices.filter { reels[it] == Symbol.CAPY }
        return when {
            capybaras.size == SLOT_REELS -> LineWin(capybaras, 0, jackpot = true)
            reels.distinct().size == 1 -> LineWin(reels.indices.toList(), paytable.threeOfKind.getValue(reels.first()), jackpot = false)
            cherries.size == 2 -> LineWin(cherries, paytable.twoCherries, jackpot = false)
            capybaras.size == 2 -> LineWin(capybaras, paytable.twoCapybaras, jackpot = false)
            else -> null
        }
    }
}

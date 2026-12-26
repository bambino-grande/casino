package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.games.business.providers.RandomSource

private const val FIVE_REELS = 5
private const val FOUR_IN_ROW = 4

data class FiveReelRules(override val paytable: Paytable) : SlotRules {
    override val mechanic: Mechanic = Mechanic.FIVE

    override fun spin(strip: ReelStrip, random: RandomSource): List<Symbol> = strip.draw(random, FIVE_REELS)

    override fun wins(reels: List<Symbol>): List<LineWin> {
        require(reels.size == FIVE_REELS) { "slot has $FIVE_REELS reels" }
        val first = reels.first()
        val run = reels.takeWhile { it == first }.size
        val cells = (0 until run).toList()
        if (first == Symbol.CAPY && run >= FOUR_IN_ROW) return listOf(LineWin(cells, 0, jackpot = true))
        val multiplier = if (first == Symbol.CAPY) capybaraRun(run) else runOf(first, run)
        return if (multiplier > 0) listOf(LineWin(cells, multiplier, jackpot = false)) else emptyList()
    }

    override fun expectedReturn(strip: ReelStrip): Double = strip.expectedMultiplier(FIVE_REELS) { reels -> wins(reels).sumOf { it.multiplier }.toDouble() }

    private fun capybaraRun(run: Int): Long = when (run) {
        SLOT_REELS -> paytable.twoCapybaras * paytable.fourFactor
        2 -> paytable.twoCapybaras
        else -> 0
    }

    private fun runOf(symbol: Symbol, run: Int): Long = when {
        run == FIVE_REELS -> paytable.threeOfKind.getValue(symbol) * paytable.fiveFactor
        run == FOUR_IN_ROW -> paytable.threeOfKind.getValue(symbol) * paytable.fourFactor
        run == SLOT_REELS -> paytable.threeOfKind.getValue(symbol)
        run == 2 && symbol == Symbol.CHERRY -> paytable.twoCherries
        else -> 0
    }
}

package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.games.business.providers.RandomSource

private const val GRID_CELLS = SLOT_REELS * SLOT_REELS

private val GRID_LINES = listOf(listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8), listOf(0, 4, 8), listOf(6, 4, 2))

data class GridRules(override val paytable: Paytable) : SlotRules {
    override val mechanic: Mechanic = Mechanic.GRID

    override fun spin(strip: ReelStrip, random: RandomSource): List<Symbol> = strip.draw(random, GRID_CELLS)

    override fun wins(reels: List<Symbol>): List<LineWin> {
        require(reels.size == GRID_CELLS) { "grid has $GRID_CELLS cells" }
        return GRID_LINES.filter { cells -> cells.map { reels[it] }.distinct().size == 1 }.map { cells -> lineOf(reels[cells.first()], cells) }
    }

    override fun expectedReturn(strip: ReelStrip): Double = GRID_LINES.size *
        paytable.threeOfKind.entries.sumOf { (symbol, multiplier) -> multiplier * Math.pow(strip.probabilityOf(symbol), SLOT_REELS.toDouble()) }

    private fun lineOf(symbol: Symbol, cells: List<Int>): LineWin =
        if (symbol == Symbol.CAPY) LineWin(cells, 0, jackpot = true) else LineWin(cells, paytable.threeOfKind.getValue(symbol), jackpot = false)
}

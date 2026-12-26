package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.games.business.providers.RandomSource

const val SLOT_REELS = 3

data class LineWin(val cells: List<Int>, val multiplier: Long, val jackpot: Boolean)

interface SlotRules {
    val mechanic: Mechanic
    val paytable: Paytable

    fun spin(strip: ReelStrip, random: RandomSource): List<Symbol>

    fun wins(reels: List<Symbol>): List<LineWin>

    fun expectedReturn(strip: ReelStrip): Double
}

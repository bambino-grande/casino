package ru.pogosian.kazik.games.business.slots

import ru.pogosian.kazik.games.business.providers.RandomSource

data class ReelStrip(val weights: Map<Symbol, Int>) {
    private val totalWeight = weights.values.sum()
    private val cumulativeWeights = Symbol.entries.runningFold(0) { acc, symbol -> acc + weights.getOrDefault(symbol, 0) }.drop(1)

    init {
        require(weights.keys == Symbol.entries.toSet()) { "every symbol needs a weight" }
        require(weights.values.all { it > 0 }) { "weights must be positive" }
    }

    fun draw(random: RandomSource, count: Int): List<Symbol> = List(count) { pickSymbol(random.nextInt(totalWeight)) }

    fun probabilityOf(symbol: Symbol): Double = weights.getValue(symbol).toDouble() / totalWeight

    fun expectedMultiplier(reels: Int, multiplierOf: (List<Symbol>) -> Double): Double =
        combinations(reels).sumOf { line -> multiplierOf(line) * line.fold(1.0) { acc, symbol -> acc * probabilityOf(symbol) } }

    private fun combinations(reels: Int): List<List<Symbol>> =
        (1..reels).fold(listOf(emptyList())) { done, _ -> done.flatMap { start -> Symbol.entries.map { start + it } } }

    private fun pickSymbol(roll: Int): Symbol = Symbol.entries[cumulativeWeights.indexOfFirst { roll < it }]
}

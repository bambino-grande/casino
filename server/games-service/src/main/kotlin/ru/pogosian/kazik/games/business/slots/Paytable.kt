package ru.pogosian.kazik.games.business.slots

data class Paytable(val threeOfKind: Map<Symbol, Long>, val twoCherries: Long, val twoCapybaras: Long, val fourFactor: Long, val fiveFactor: Long) {
    init {
        require(threeOfKind.keys == Symbol.entries.toSet() - Symbol.CAPY) { "every symbol except the capybara needs a multiplier" }
    }
}

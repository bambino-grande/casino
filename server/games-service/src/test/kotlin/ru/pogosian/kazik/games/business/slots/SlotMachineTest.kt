package ru.pogosian.kazik.games.business.slots

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.games.business.exceptions.InvalidBetException
import ru.pogosian.kazik.games.business.providers.RandomSource
import ru.pogosian.kazik.games.catalog

class SlotMachineTest {
    private val machine = catalog.get("capy-classic")

    @Test
    fun threeCapybarasAreTheJackpot() {
        assertEquals(SpinOutcome(0, true), machine.evaluate(listOf(Symbol.CAPY, Symbol.CAPY, Symbol.CAPY)))
        assertEquals(Animation.CAPYBARA_RAIN, machine.animationFor(SpinOutcome(0, true)))
    }

    @Test
    fun paytableIsApplied() {
        assertEquals(8, machine.evaluate(listOf(Symbol.LEMON, Symbol.LEMON, Symbol.LEMON)).multiplier)
        assertEquals(2, machine.evaluate(listOf(Symbol.CHERRY, Symbol.BELL, Symbol.CHERRY)).multiplier)
        assertEquals(10, machine.evaluate(listOf(Symbol.CAPY, Symbol.BELL, Symbol.CAPY)).multiplier)
        assertEquals(0, machine.evaluate(listOf(Symbol.LEMON, Symbol.BELL, Symbol.SEVEN)).multiplier)
    }

    @Test
    fun betLimitsAreChecked() {
        assertThrows<InvalidBetException> { machine.validateBet(naeBallsOf(0)) }
        assertThrows<InvalidBetException> { machine.validateBet(naeBallsOf(501)) }
        machine.validateBet(naeBallsOf(10))
    }

    @Test
    fun theoreticalReturnIsBelowOne() {
        catalog.all().forEach { assertTrue(it.baseRtp() in 0.5..1.0, "rtp of ${it.code} is ${it.baseRtp()}") }
    }

    @Test
    fun gridPaysEveryMatchedLine() {
        val grid = catalog.get("fruit-party")
        val cells = listOf(
            Symbol.LEMON, Symbol.LEMON, Symbol.LEMON,
            Symbol.CHERRY, Symbol.BELL, Symbol.CHERRY,
            Symbol.BELL, Symbol.SEVEN, Symbol.DIAMOND,
        )
        assertEquals(4, grid.evaluate(cells).multiplier)
        assertEquals(listOf(0, 1, 2), grid.winningCells(cells))
        assertEquals(SpinOutcome(20, false), grid.evaluate(List(9) { Symbol.LEMON }))
    }

    @Test
    fun fiveReelsCountTheRunFromTheLeft() {
        val five = catalog.get("diamond-bath")
        val bell = Symbol.BELL
        assertEquals(12, five.evaluate(listOf(bell, bell, bell, Symbol.LEMON, bell)).multiplier)
        assertEquals(48, five.evaluate(listOf(bell, bell, bell, bell, Symbol.LEMON)).multiplier)
        assertEquals(180, five.evaluate(List(5) { bell }).multiplier)
        assertEquals(0, five.evaluate(listOf(Symbol.LEMON, bell, bell, bell, bell)).multiplier)
        assertEquals(SpinOutcome(0, true), five.evaluate(List(4) { Symbol.CAPY } + bell))
    }

    @Test
    fun pairIsHeldAndTheThirdReelSpinsAgain() {
        val respin = catalog.get("lucky-seven")
        val rolls = ArrayDeque(listOf(18, 18, 0, 18))
        val reels = respin.spin(object : RandomSource {
            override fun nextInt(bound: Int): Int = rolls.removeFirst()
        })
        assertEquals(listOf(Symbol.SEVEN, Symbol.SEVEN, Symbol.CHERRY, Symbol.SEVEN, Symbol.SEVEN, Symbol.SEVEN), reels)
        assertEquals(20, respin.evaluate(reels).multiplier)
        assertEquals(listOf(0, 1, 2), respin.winningCells(reels))
    }
}

package ru.pogosian.kazik.games.business.slots

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.naeBallsOf
import ru.pogosian.kazik.games.business.exceptions.InvalidBetException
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
        assertTrue(machine.baseRtp() in 0.5..1.0, "rtp ${machine.baseRtp()}")
    }
}

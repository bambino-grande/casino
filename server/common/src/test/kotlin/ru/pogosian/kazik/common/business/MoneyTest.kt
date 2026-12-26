package ru.pogosian.kazik.common.business

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import ru.pogosian.kazik.common.business.exceptions.DomainValidationException
import ru.pogosian.kazik.common.business.exceptions.InvalidAmountException
import java.math.BigDecimal

class MoneyTest {
    @Test
    fun naeBallsAreStoredInMinorUnits() {
        assertEquals(NaeBalls(1050), naeBallsOf(BigDecimal("10.5")))
        assertEquals(NaeBalls(200), naeBallsOf(2))
        assertEquals("10.50", NaeBalls(1050).toString())
    }

    @Test
    fun moreThanTwoDecimalPlacesAreRejected() {
        assertThrows<InvalidAmountException> { naeBallsOf(BigDecimal("0.001")) }
        assertThrows<InvalidAmountException> { naeBallsOf(BigDecimal("1e30")) }
        assertThrows<InvalidAmountException> { rubOf(BigDecimal("1.234")) }
        assertThrows<InvalidAmountException> { rubOf(BigDecimal("-1")) }
    }

    @Test
    fun shareIsTakenInBasisPoints() {
        assertEquals(NaeBalls(20), NaeBalls(1000).share(200))
    }

    @Test
    fun idempotencyKeyFormatIsChecked() {
        assertThrows<DomainValidationException> { IdempotencyKey("short") }
        assertEquals("spin-0001-a1b2", IdempotencyKey("spin-0001-a1b2").value)
    }
}

package ru.pogosian.kazik.common.business

import ru.pogosian.kazik.common.business.exceptions.InvalidAmountException
import java.math.BigDecimal

private const val RUB_SCALE = 2

@JvmInline
value class Rub(val kopecks: Long) : Comparable<Rub> {
    init {
        if (kopecks < 0) throw InvalidAmountException("amount must not be negative")
    }

    fun toDecimal(): BigDecimal = BigDecimal.valueOf(kopecks, RUB_SCALE)

    override fun compareTo(other: Rub): Int = kopecks.compareTo(other.kopecks)

    override fun toString(): String = toDecimal().toPlainString()
}

fun rubOf(value: BigDecimal): Rub = Rub(minorUnitsOf(value, RUB_SCALE))

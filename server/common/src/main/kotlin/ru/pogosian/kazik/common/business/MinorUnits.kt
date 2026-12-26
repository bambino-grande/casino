package ru.pogosian.kazik.common.business

import ru.pogosian.kazik.common.business.exceptions.InvalidAmountException
import java.math.BigDecimal
import java.math.RoundingMode

private const val MAX_AMOUNT_DIGITS = 15

fun minorUnitsOf(value: BigDecimal, scale: Int): Long {
    if (value.stripTrailingZeros().scale() > scale) throw InvalidAmountException("amount must have at most $scale decimal places")
    if (value.precision() - value.scale() > MAX_AMOUNT_DIGITS) throw InvalidAmountException("amount is too large")
    return value.setScale(scale, RoundingMode.UNNECESSARY).unscaledValue().longValueExact()
}

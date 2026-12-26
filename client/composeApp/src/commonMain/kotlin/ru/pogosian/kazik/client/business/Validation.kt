package ru.pogosian.kazik.client.business

import ru.pogosian.kazik.client.business.tr

object Validation {
    private val USERNAME = Regex("[a-z0-9_.-]{3,32}")
    private val EMAIL = Regex("[^@\\s]{1,64}@[^@\\s]{1,255}\\.[^@\\s]{2,}")

    val TOP_UP_MIN = moneyOf(100)
    val TOP_UP_MAX = moneyOf(50_000)
    val DONATION_MIN = moneyOf(50)
    val DONATION_MAX = moneyOf(100_000)
    const val DONOR_NAME_MAX = 64
    const val MESSAGE_MAX = 500

    fun required(value: String, what: String): String? = if (value.isBlank()) tr("Введите $what", "Enter $what") else null

    fun username(value: String): String? = if (USERNAME.matches(
            value.trim().lowercase(),
        )
    ) {
        null
    } else {
        tr("От 3 до 32 символов: латиница, цифры, _ . -", "3 to 32 characters: Latin letters, digits, _ . -")
    }

    fun email(value: String): String? =
        if (EMAIL.matches(value.trim().lowercase())) null else tr("Введите email в виде name@example.com", "Enter an email like name@example.com")

    fun password(value: String): String? = if (value.length in 8..128) null else tr("Пароль — от 8 до 128 символов", "Password must be 8 to 128 characters")

    fun amount(text: String, min: Money, max: Money): String? {
        val amount = parseMoney(text) ?: return tr("Введите сумму числом, например 500", "Enter the amount as a number, e.g. 500")
        return if (amount < min || amount > max) tr("Сумма от $min до $max", "Amount from $min to $max") else null
    }

    fun cardNumber(value: String): String? = if (value.length == 16 &&
        value.all(Char::isDigit)
    ) {
        null
    } else {
        tr("Номер карты — 16 цифр", "Card number is 16 digits")
    }

    fun expiryMonth(value: String): String? = if (value.toIntOrNull() in 1..12) null else tr("Месяц от 1 до 12", "Month from 1 to 12")

    fun expiryYear(value: String): String? = if (value.length == 4 && value.toIntOrNull() in 2000..9999) null else tr("Год — 4 цифры", "Year is 4 digits")

    fun cvv(value: String): String? = if (value.length == 3 && value.all(Char::isDigit)) null else tr("CVV — 3 цифры", "CVV is 3 digits")

    fun maxLength(value: String, max: Int): String? = if (value.length <= max) null else tr("Не больше $max символов", "No more than $max characters")
}

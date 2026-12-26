package ru.pogosian.kazik.client.business

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs

private val MONEY_FORMAT = Regex("-?\\d{1,12}([.,]\\d{1,2})?")

@Serializable(with = MoneySerializer::class)
data class Money(val cents: Long) : Comparable<Money> {
    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)

    fun toPlainString(): String {
        val sign = if (cents < 0) "-" else ""
        val value = abs(cents)
        return "$sign${value / 100}.${(value % 100).toString().padStart(2, '0')}"
    }

    override fun toString(): String {
        val plain = toPlainString()
        val negative = plain.startsWith("-")
        val (whole, fraction) = plain.removePrefix("-").split(".")
        val grouped = whole.reversed().chunked(3).joinToString(" ").reversed()
        return (if (negative) "-" else "") + grouped + if (fraction == "00") "" else ",$fraction"
    }
}

fun moneyOf(whole: Long): Money = Money(whole * 100)

fun parseMoney(text: String): Money? {
    val value = text.trim()
    if (!MONEY_FORMAT.matches(value)) return null
    val parts = value.removePrefix("-").split('.', ',')
    val cents = parts[0].toLong() * 100 + (parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0)
    return Money(if (value.startsWith("-")) -cents else cents)
}

object MoneySerializer : KSerializer<Money> {
    override val descriptor = PrimitiveSerialDescriptor("Money", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Money {
        val raw = (decoder as JsonDecoder).decodeJsonElement().jsonPrimitive.content
        return parseMoney(raw) ?: error("Not a money value: $raw")
    }

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Money) {
        (encoder as JsonEncoder).encodeJsonElement(JsonUnquotedLiteral(value.toPlainString()))
    }
}

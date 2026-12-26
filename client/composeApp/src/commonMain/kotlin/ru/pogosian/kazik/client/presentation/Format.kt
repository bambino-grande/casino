package ru.pogosian.kazik.client.presentation

import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

fun formatDate(iso: String): String = runCatching {
    val time = Instant.parse(iso).toLocalDateTime(TimeZone.currentSystemDefault())
    fun Int.two() = toString().padStart(2, '0')
    "${time.day.two()}.${time.month.number.two()}.${time.year} ${time.hour.two()}:${time.minute.two()}"
}.getOrDefault(iso)

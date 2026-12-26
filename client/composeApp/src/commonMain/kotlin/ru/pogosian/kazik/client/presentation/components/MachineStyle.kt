package ru.pogosian.kazik.client.presentation.components

import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.DrawableResource
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.capy_ball
import ru.pogosian.kazik.client.resources.capy_cool
import ru.pogosian.kazik.client.resources.capy_leaf
import ru.pogosian.kazik.client.resources.capy_love

data class MachineStyle(val symbols: List<String>, val color: Color, val picture: DrawableResource)

private val DEFAULT_STYLE = MachineStyle(listOf("SEVEN", "CAPY", "CHERRY"), Color(0xFFFF5C9D), Res.drawable.capy_cool)

private val STYLES = mapOf(
    "capy-classic" to DEFAULT_STYLE,
    "fruit-party" to MachineStyle(listOf("CHERRY", "LEMON", "CHERRY"), Color(0xFF3FD68A), Res.drawable.capy_ball),
    "diamond-bath" to MachineStyle(listOf("DIAMOND", "CAPY", "DIAMOND"), Color(0xFF4FC3F7), Res.drawable.capy_leaf),
    "lucky-seven" to MachineStyle(listOf("SEVEN", "BELL", "SEVEN"), Color(0xFFB388FF), Res.drawable.capy_love),
)

fun machineStyle(code: String): MachineStyle = STYLES[code] ?: DEFAULT_STYLE

fun mechanicName(mechanic: String): String = when (mechanic) {
    "GRID" -> tr("Поле 3×3 · 5 линий", "3×3 field · 5 lines")
    "FIVE" -> tr("5 барабанов · в ряд слева", "5 reels · in a row")
    "RESPIN" -> tr("Перекрут при паре", "Respin on a pair")
    else -> tr("3 барабана · 1 линия", "3 reels · 1 line")
}

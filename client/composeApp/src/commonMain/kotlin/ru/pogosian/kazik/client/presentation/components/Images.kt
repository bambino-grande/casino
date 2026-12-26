package ru.pogosian.kazik.client.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.resources.Res
import ru.pogosian.kazik.client.resources.symbol_bell
import ru.pogosian.kazik.client.resources.symbol_capy
import ru.pogosian.kazik.client.resources.symbol_cherry
import ru.pogosian.kazik.client.resources.symbol_diamond
import ru.pogosian.kazik.client.resources.symbol_lemon
import ru.pogosian.kazik.client.resources.symbol_seven

val SYMBOLS: Map<String, Pair<DrawableResource, String>>
    get() =
        mapOf(
            "CHERRY" to (Res.drawable.symbol_cherry to tr("вишня", "cherry")),
            "LEMON" to (Res.drawable.symbol_lemon to tr("лимон", "lemon")),
            "BELL" to (Res.drawable.symbol_bell to tr("колокольчик", "bell")),
            "DIAMOND" to (Res.drawable.symbol_diamond to tr("алмаз", "diamond")),
            "SEVEN" to (Res.drawable.symbol_seven to tr("семёрка", "seven")),
            "CAPY" to (Res.drawable.symbol_capy to tr("капибара", "capybara")),
        )

@Composable
fun Picture(image: ImageVector, size: Dp, description: String? = null, modifier: Modifier = Modifier) = Image(image, description, modifier.size(size))

@Composable
fun SymbolImage(code: String, size: Dp, modifier: Modifier = Modifier) {
    val symbol = SYMBOLS[code]
    if (symbol == null) {
        Picture(Art.Question, size, tr("неизвестно", "unknown"), modifier)
    } else {
        Image(painterResource(symbol.first), symbol.second, modifier.size(size))
    }
}

@Composable
fun Capybara(size: Dp) = SymbolImage("CAPY", size)

@Composable
fun SymbolRow(codes: List<String>, size: Dp = 32.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { codes.forEach { SymbolImage(it, size) } }
}

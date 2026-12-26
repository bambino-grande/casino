package ru.pogosian.kazik.client.presentation.spin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.pogosian.kazik.client.business.tr
import ru.pogosian.kazik.client.presentation.components.Art
import ru.pogosian.kazik.client.presentation.components.Capybara
import ru.pogosian.kazik.client.presentation.components.SymbolImage
import ru.pogosian.kazik.client.presentation.sound.Sound
import ru.pogosian.kazik.client.presentation.sound.SoundPlayer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

private val STRIP = listOf("CHERRY", "LEMON", "BELL", "DIAMOND", "SEVEN", "CAPY")
private val ROW = 82.dp
private val SYMBOL = 70.dp
private const val TURN_MS = 300
private const val BLUR_SPEED = 9f
private val WIND_UP = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)
private val SPEED_UP = CubicBezierEasing(0.5f, 0f, 0.8f, 0.6f)
private val SLOW_DOWN = CubicBezierEasing(0.25f, 0.5f, 0.4f, 1f)

private class Layout(val mechanic: String) {
    val count = if (mechanic == "FIVE") 5 else 3
    val grid = mechanic == "GRID"
    val row = if (count == 5) 66.dp else ROW
    val symbol = if (count == 5) 50.dp else SYMBOL
    val gap = if (count == 5) 5.dp else 8.dp

    fun accepts(reels: List<String>): Boolean {
        val sizes = when (mechanic) {
            "GRID" -> listOf(9)
            "FIVE" -> listOf(5)
            "RESPIN" -> listOf(3, 6)
            else -> listOf(3)
        }
        return reels.size in sizes && reels.all { it in STRIP }
    }

    fun column(reels: List<String>, reel: Int): List<String> = if (grid) listOf(reels[reel], reels[3 + reel], reels[6 + reel]) else listOf(reels[reel])

    fun litRows(winningCells: List<Int>, reel: Int): Set<Int> = if (grid) {
        winningCells.filter { it % 3 == reel }.map { it / 3 }.toSet()
    } else {
        if (reel in winningCells) setOf(1) else emptySet()
    }
}

private fun MutableList<String>.put(stop: Int, column: List<String>) {
    if (column.size == 1) {
        this[stop.mod(size)] = column[0]
    } else {
        column.forEachIndexed { row, code -> this[(stop + 1 - row).mod(size)] = code }
    }
}

private suspend fun Animatable<Float, *>.stopAt(strip: MutableList<String>, column: List<String>, sounds: SoundPlayer, last: Boolean) {
    val middle = column[column.size / 2]
    val stop = (ceil(value / STRIP.size).toInt() + 1) * STRIP.size + STRIP.indexOf(middle)
    strip.put(stop, column)
    animateTo(stop + 0.3f, tween(750, easing = SLOW_DOWN))
    if (last) sounds.stop(Sound.SPIN)
    sounds.play(Sound.STOP)
    animateTo(stop.toFloat(), spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
}

@Composable
fun Reels(
    color: Color,
    mechanic: String,
    spinning: Boolean,
    roundId: String?,
    result: List<String>?,
    winningCells: List<Int>,
    win: Boolean,
    sounds: SoundPlayer,
    onSettled: () -> Unit,
) {
    val layout = remember(mechanic) { Layout(mechanic) }
    val target = result?.takeIf(layout::accepts)
    val strips = remember { List(layout.count) { STRIP.toMutableStateList() } }
    val positions = remember {
        List(layout.count) { reel ->
            val column = target?.let { layout.column(it.takeLast(if (layout.mechanic == "RESPIN") 3 else it.size), reel) }
            val start = column?.let { STRIP.indexOf(it[it.size / 2]) } ?: (reel * 2)
            column?.let { strips[reel].put(start, it) }
            Animatable(start.toFloat())
        }
    }
    val rolled = remember { mutableStateOf(false) }
    val stopped = remember { mutableStateOf(true) }
    val respinning = remember { mutableStateOf<Int?>(null) }
    val settled by rememberUpdatedState(onSettled)
    val won by rememberUpdatedState(win)

    DisposableEffect(Unit) { onDispose { sounds.stop(Sound.SPIN) } }

    LaunchedEffect(spinning, target, roundId) {
        respinning.value = null
        if (spinning) {
            rolled.value = true
            stopped.value = false
            sounds.play(Sound.LEVER)
            sounds.play(Sound.SPIN, loop = true)
            coroutineScope {
                positions.forEach { position ->
                    launch {
                        position.animateTo(position.value - 0.45f, tween(170, easing = WIND_UP))
                        position.animateTo(position.value + STRIP.size, tween(TURN_MS * 2, easing = SPEED_UP))
                        while (true) position.turn()
                    }
                }
            }
        } else {
            if (target != null && rolled.value) {
                val first = if (layout.mechanic == "RESPIN") target.take(3) else target
                val suspense = if (!layout.grid && first[0] == first[1]) 4 else 0
                coroutineScope {
                    positions.forEachIndexed { index, position ->
                        launch {
                            val last = index == layout.count - 1
                            repeat(index * 2 + if (last) suspense else 0) { position.turn() }
                            position.stopAt(strips[index], layout.column(first, index), sounds, last)
                        }
                    }
                }
                if (target.size == 6 && layout.mechanic == "RESPIN") {
                    val again = target.take(3)
                    val odd = again.indices.first { index -> again.count { it == again[index] } == 1 }
                    respinning.value = odd
                    delay(900)
                    sounds.play(Sound.SPIN, loop = true)
                    repeat(5) { positions[odd].turn() }
                    positions[odd].stopAt(strips[odd], listOf(target[3 + odd]), sounds, last = true)
                    respinning.value = null
                }
                if (won) sounds.play(Sound.WIN)
            } else if (target != null) {
                positions.forEachIndexed { index, position ->
                    val column = layout.column(target.takeLast(if (layout.mechanic == "RESPIN") 3 else target.size), index)
                    val stop = STRIP.indexOf(column[column.size / 2])
                    strips[index].put(stop, column)
                    position.snapTo(stop.toFloat())
                }
            }
            sounds.stop(Sound.SPIN)
            stopped.value = true
            settled()
        }
    }

    val celebrate = win && stopped.value && target != null
    Box {
        Column(
            Modifier.padding(top = 48.dp, end = 6.dp).fillMaxWidth().sticker(color, 30.dp, 8.dp).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Lights(running = !stopped.value, celebrate = celebrate)
            Box {
                Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(layout.gap)) {
                    positions.forEachIndexed { index, position ->
                        Reel(
                            position = position.value,
                            strip = strips[index],
                            layout = layout,
                            fast = abs(position.velocity) > BLUR_SPEED,
                            dimmed = stopped.value && target == null && rolled.value,
                            celebrate = celebrate,
                            lit = layout.litRows(winningCells, index),
                            held = respinning.value != null && respinning.value != index,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (!layout.grid) Payline(celebrate, layout.row, Modifier.matchParentSize())
            }
            Ticker(ticker(mechanic, celebrate, respinning.value != null))
        }
        Box(Modifier.align(Alignment.TopCenter).graphicsLayer { rotationZ = if (stopped.value) -6f else 6f }) {
            Capybara(76.dp)
        }
        if (celebrate) CoinRain(Modifier.matchParentSize())
    }
}

private fun ticker(mechanic: String, celebrate: Boolean, respinning: Boolean): String = when {
    respinning -> tr("★ ПАРА! ДЕРЖИМ ЕЁ И КРУТИМ ЕЩЁ РАЗ ★ ", "★ A PAIR! HOLDING IT AND SPINNING AGAIN ★ ")
    celebrate -> tr("★ ЕСТЬ ВЫИГРЫШ ★ КАПИБАРА ДОВОЛЬНА ", "★ YOU WIN ★ THE CAPYBARA IS HAPPY ")
    mechanic == "GRID" -> tr("ПЯТЬ ЛИНИЙ ★ ТРИ СТРОКИ И ДВЕ ДИАГОНАЛИ ★ ", "FIVE LINES ★ THREE ROWS AND TWO DIAGONALS ★ ")
    mechanic == "FIVE" -> tr("СЧИТАЕМ ПОДРЯД СЛЕВА ★ ЧЕТЫРЕ КАПИБАРЫ = ДЖЕКПОТ ★ ", "COUNTING FROM THE LEFT ★ FOUR CAPYBARAS = JACKPOT ★ ")
    mechanic == "RESPIN" -> tr("ПАРА = БЕСПЛАТНЫЙ ПЕРЕКРУТ ★ ", "A PAIR = A FREE RESPIN ★ ")
    else -> tr("ТРИ КАПИБАРЫ = ДЖЕКПОТ ★ КРУТИ, НЕ СТЕСНЯЙСЯ ★ ", "THREE CAPYBARAS = JACKPOT ★ SPIN AWAY ★ ")
}

@Composable
private fun Ticker(text: String) {
    Text(
        text.repeat(4),
        color = LIME,
        fontWeight = FontWeight.Black,
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.fillMaxWidth()
            .background(INK, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .padding(vertical = 6.dp)
            .basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 0),
    )
}

private suspend fun Animatable<Float, *>.turn() {
    snapTo(value % STRIP.size)
    animateTo(value + STRIP.size, tween(TURN_MS, easing = LinearEasing))
}

@Composable
private fun Reel(
    position: Float,
    strip: List<String>,
    layout: Layout,
    fast: Boolean,
    dimmed: Boolean,
    celebrate: Boolean,
    lit: Set<Int>,
    held: Boolean,
    modifier: Modifier,
) {
    val pulse by rememberInfiniteTransition().animateFloat(1f, 1.18f, infiniteRepeatable(tween(350), RepeatMode.Reverse))
    Box(
        modifier.height(layout.row * 3).background(if (held) LIME else Color.White, RoundedCornerShape(16.dp))
            .border(if (held) 5.dp else 3.dp, INK, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val first = floor(position).toInt()
        val shift = position - first
        for (step in -2..2) {
            val code = strip[(first + step).mod(strip.size)]
            val ghosts = if (fast) listOf(-0.3f to 0.25f, 0f to 0.6f, 0.3f to 0.25f) else listOf(0f to 1f)
            val win = celebrate && (1 - step) in lit
            val faded = dimmed || (celebrate && !win)
            ghosts.forEach { (offset, opacity) ->
                val angle = ((shift - step + offset) * 0.62f).coerceIn(-1.5f, 1.5f)
                SymbolImage(
                    code,
                    layout.symbol,
                    Modifier.graphicsLayer {
                        translationY = if (layout.grid) (shift - step + offset) * layout.row.toPx() else sin(angle) * layout.row.toPx() * 1.6f
                        alpha = if (faded) opacity * 0.35f else opacity
                        val pop = if (win) pulse else 1f
                        val squeeze = if (layout.grid) 1f else cos(angle)
                        scaleX = pop
                        scaleY = pop * squeeze * if (fast) 1.3f else 1f
                    },
                )
            }
        }
    }
}

@Composable
private fun Payline(celebrate: Boolean, rowHeight: Dp, modifier: Modifier) {
    val blink by rememberInfiniteTransition().animateFloat(0.25f, 1f, infiniteRepeatable(tween(250), RepeatMode.Reverse))
    Canvas(modifier) {
        val row = rowHeight.toPx()
        val middle = row * 1.5f
        val arrow = 14.dp.toPx()
        if (celebrate) drawRect(LIME.copy(alpha = blink * 0.3f), Offset(0f, row), Size(size.width, row))
        listOf(0f to 1f, size.width to -1f).forEach { (x, direction) ->
            val pointer = Path().apply {
                moveTo(x, middle - arrow)
                lineTo(x + arrow * 1.2f * direction, middle)
                lineTo(x, middle + arrow)
                close()
            }
            drawPath(pointer, if (celebrate) LIME else TANGERINE)
            drawPath(pointer, INK, style = Stroke(3.dp.toPx()))
        }
    }
}

@Composable
private fun Lights(running: Boolean, celebrate: Boolean) {
    val time by rememberInfiniteTransition().animateFloat(0f, 6f, infiniteRepeatable(tween(900, easing = LinearEasing)))
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        val count = 11
        repeat(count) { i ->
            val on = when {
                celebrate -> time.toInt() % 2 == 0
                running -> (i + 3 - time.toInt() % 3) % 3 == 0
                else -> i % 2 == 0
            }
            val center = Offset(size.width * (i + 0.5f) / count, size.height / 2)
            drawCircle(if (on) LIME else PAPER, 6.dp.toPx(), center)
            drawCircle(INK, 6.dp.toPx(), center, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun CoinRain(modifier: Modifier) {
    val coin = rememberVectorPainter(Art.Coin)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(2_600, easing = LinearEasing)) }
    Canvas(modifier.clipToBounds()) {
        if (progress.value >= 1f) return@Canvas
        repeat(28) { i ->
            val x = (i * 0.618f % 1f) * size.width
            val delay = (i * 0.414f % 1f) * 0.45f
            val fall = ((progress.value - delay) / 0.55f).takeIf { it in 0f..1f } ?: return@repeat
            val side = (20 + i % 4 * 5).dp.toPx()
            translate(x - side / 2 + sin(fall * 6f + i) * 10.dp.toPx(), fall * fall * (size.height + side) - side) {
                with(coin) { draw(Size(side, side)) }
            }
        }
    }
}

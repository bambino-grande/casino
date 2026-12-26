package ru.pogosian.kazik.client.presentation.spin

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.pogosian.kazik.client.presentation.components.LocalDarkTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

val INK = Color(0xFF15102B)
val COBALT = Color(0xFF3B2BD9)
val PAPER = Color(0xFFFFFFFF)
val LIME = Color(0xFFCDF545)
val TANGERINE = Color(0xFFFF7A2F)
val SUNNY = Color(0xFFFFD84D)

@Composable
fun arcadeBackground(): Color = if (LocalDarkTheme.current) COBALT else SUNNY

private val Colors = lightColorScheme(
    primary = INK,
    onPrimary = PAPER,
    surface = PAPER,
    onSurface = INK,
    onSurfaceVariant = INK,
    surfaceContainerHigh = PAPER,
    surfaceContainerHighest = PAPER,
    outline = INK,
    errorContainer = Color(0xFFFFD9D2),
    onErrorContainer = INK,
    error = Color(0xFFB3261E),
)

@Composable
fun ArcadeTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = Colors, content = content)

fun Modifier.sticker(color: Color, radius: Dp = 18.dp, shadow: Dp = 6.dp): Modifier = this
    .drawBehind {
        drawRoundRect(INK, Offset(shadow.toPx(), shadow.toPx()), size, CornerRadius(radius.toPx()))
    }
    .background(color, RoundedCornerShape(radius))
    .border(3.dp, INK, RoundedCornerShape(radius))

@Composable
fun Sunburst(fast: Boolean, modifier: Modifier) {
    val turn by rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)))
    val shine = if (LocalDarkTheme.current) Color(0x17FFFFFF) else Color(0x59FFFFFF)
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height * 0.34f)
        val radius = hypot(size.width, size.height)
        rotate(if (fast) turn * 12 else turn, center) {
            repeat(18) { i ->
                val from = i * 2 * PI / 18
                val to = from + PI / 18
                val ray = Path().apply {
                    moveTo(center.x, center.y)
                    lineTo(center.x + radius * cos(from).toFloat(), center.y + radius * sin(from).toFloat())
                    lineTo(center.x + radius * cos(to).toFloat(), center.y + radius * sin(to).toFloat())
                    close()
                }
                drawPath(ray, shine)
            }
        }
    }
}

@Composable
fun PosterText(text: String, size: Int, color: Color = PAPER, shade: Color = INK, modifier: Modifier = Modifier) {
    val style = TextStyle(fontSize = size.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
    Box(modifier) {
        Text(text, style = style, color = shade, maxLines = 1, modifier = Modifier.offset(4.dp, 4.dp))
        Text(text, style = style, color = color, maxLines = 1)
    }
}

@Composable
fun ArcadeButton(
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    radius: Dp = 18.dp,
    label: String? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed || !enabled) 5.dp else 0.dp, tween(60))
    Box(
        Modifier.offset(sink, sink).then(modifier)
            .sticker(color, radius, 6.dp - sink)
            .clickable(interaction, indication = null, enabled = enabled, onClickLabel = label, onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

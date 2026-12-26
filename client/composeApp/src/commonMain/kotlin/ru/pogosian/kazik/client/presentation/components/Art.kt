package ru.pogosian.kazik.client.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object Art {
    val Question: ImageVector by lazy {
        art("Question")
            .fill("M8,32 a24,24 0 1,0 48,0 a24,24 0 1,0 -48,0 Z", 0xFF3A3546)
            .line("M24,25 C24,19 28,17 32,17 C37,17 40,20 40,25 C40,31 32,31 32,38", 0xFFFFCC33, 5f)
            .fill("M28.5,47 a3.5,3.5 0 1,0 7.0,0 a3.5,3.5 0 1,0 -7.0,0 Z", 0xFFFFCC33)
            .build()
    }

    val Coin: ImageVector by lazy {
        art("Coin")
            .fill("M6,32 a26,26 0 1,0 52,0 a26,26 0 1,0 -52,0 Z", 0xFFD9982B)
            .fill("M12,32 a20,20 0 1,0 40,0 a20,20 0 1,0 -40,0 Z", 0xFFF2B844)
            .line("M27,45 L27,20 L35,20 C45,20 45,34 35,34 L22,34 M22,40 L37,40", 0xFF8A5A12, 4f)
            .build()
    }

    private fun art(name: String) = ImageVector.Builder(name, 64.dp, 64.dp, 64f, 64f)

    private fun ImageVector.Builder.fill(data: String, color: Long) = addPath(addPathNodes(data), fill = SolidColor(Color(color)))

    private fun ImageVector.Builder.line(data: String, color: Long, width: Float) = addPath(
        addPathNodes(data),
        stroke = SolidColor(Color(color)),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}

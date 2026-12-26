package ru.pogosian.kazik.client.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val Colors = darkColorScheme(
    primary = Color(0xFFCDF545),
    onPrimary = Color(0xFF15102B),
    primaryContainer = Color(0xFFCDF545),
    onPrimaryContainer = Color(0xFF15102B),
    secondaryContainer = Color(0xFFCDF545),
    onSecondaryContainer = Color(0xFF15102B),
    background = Color(0xFF241A6E),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF241A6E),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFD9D4FF),
    surfaceContainerLowest = Color(0xFF241A6E),
    surfaceContainerLow = Color(0xFF33288C),
    surfaceContainer = Color(0xFF33288C),
    surfaceContainerHigh = Color(0xFF3D31A0),
    surfaceContainerHighest = Color(0xFF33288C),
    outline = Color(0xFFD9D4FF),
    outlineVariant = Color(0xFF6B5FC4),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF7A1F2B),
    onErrorContainer = Color(0xFFFFFFFF),
)

private val PaymentColors = darkColorScheme(
    primary = Color(0xFFC6F24E),
    onPrimary = Color(0xFF141B00),
    primaryContainer = Color(0xFF33401A),
    onPrimaryContainer = Color(0xFFE6FFAB),
    secondaryContainer = Color(0xFF33401A),
    onSecondaryContainer = Color(0xFFE6FFAB),
    background = Color(0xFF0C0E18),
    onBackground = Color(0xFFF4F1EA),
    surface = Color(0xFF0C0E18),
    onSurface = Color(0xFFF4F1EA),
    onSurfaceVariant = Color(0xFFABA6B8),
    surfaceContainerLowest = Color(0xFF0E0C12),
    surfaceContainerLow = Color(0xFF161927),
    surfaceContainer = Color(0xFF17151D),
    surfaceContainerHigh = Color(0xFF242838),
    surfaceContainerHighest = Color(0xFF1A1D2B),
    outline = Color(0xFF6E687C),
    outlineVariant = Color(0xFF3A3546),
    error = Color(0xFFFF7A70),
    errorContainer = Color(0xFF3D1518),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3B2BD9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD84D),
    onPrimaryContainer = Color(0xFF261A00),
    secondaryContainer = Color(0xFFFFD84D),
    onSecondaryContainer = Color(0xFF261A00),
    background = Color(0xFFFFD84D),
    onBackground = Color(0xFF1C1830),
    surface = Color(0xFFFFD84D),
    onSurface = Color(0xFF1C1830),
    onSurfaceVariant = Color(0xFF5B556E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    outline = Color(0xFF15102B),
    outlineVariant = Color(0xFF15102B),
    error = Color(0xFFB3261E),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410E0B),
)

private val LightPaymentColors = LightColors.copy(
    primary = Color(0xFF486800),
    primaryContainer = Color(0xFFD6F77A),
    onPrimaryContainer = Color(0xFF131F00),
    secondaryContainer = Color(0xFFD6F77A),
    onSecondaryContainer = Color(0xFF131F00),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F5FC),
    surfaceContainer = Color(0xFFF1EFFA),
    surfaceContainerHigh = Color(0xFFECEAF7),
    surfaceContainerHighest = Color(0xFFF1EFFA),
)

val LocalDarkTheme = staticCompositionLocalOf { true }

@Composable
fun KazikTheme(dark: Boolean, content: @Composable () -> Unit) = CompositionLocalProvider(LocalDarkTheme provides dark) {
    MaterialTheme(colorScheme = if (dark) Colors else LightColors, content = content)
}

@Composable
fun PaymentTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (LocalDarkTheme.current) PaymentColors else LightPaymentColors, content = content)

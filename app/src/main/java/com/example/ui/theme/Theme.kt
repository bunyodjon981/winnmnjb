package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val WinDeskColorScheme = darkColorScheme(
    primary = WinCyan,
    onPrimary = WinNavyDeep,
    primaryContainer = WinBlue,
    onPrimaryContainer = WinTextPrimary,
    secondary = WinEmerald,
    onSecondary = WinNavyDeep,
    tertiary = WinAmber,
    background = WinNavyDeep,
    onBackground = WinTextPrimary,
    surface = WinSlateSurface,
    onSurface = WinTextPrimary,
    surfaceVariant = WinMicaCard,
    onSurfaceVariant = WinTextSecondary,
    outline = WinBorderSubtle,
    error = WinCrimson
)

private val WinDeskShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun WinDeskTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WinDeskColorScheme,
        typography = WinDeskTypography,
        shapes = WinDeskShapes,
        content = content
    )
}

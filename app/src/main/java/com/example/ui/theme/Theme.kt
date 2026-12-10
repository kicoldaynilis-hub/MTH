package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val CineCutDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF041418),
    primaryContainer = Color(0xFF003B46),
    onPrimaryContainer = ElectricCyan,
    secondary = CoralMagenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF4D1024),
    onSecondaryContainer = Color(0xFFFFB2C5),
    tertiary = VioletGlow,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF2B1C4D),
    onTertiaryContainer = Color(0xFFE3D7FF),
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioCardBorder,
    outlineVariant = Color(0xFF202739),
    error = Color(0xFFFF5252),
    onError = Color.White
)

@Composable
fun CineCutTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CineCutDarkColorScheme,
        typography = CineCutTypography,
        content = content
    )
}

package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorOnNeonYellow = Color(0xFF1A1400)

private val NexusDarkColorScheme = darkColorScheme(
    primary = NeonYellow,
    onPrimary = ColorOnNeonYellow,
    primaryContainer = NeonYellowGlow,
    onPrimaryContainer = NeonYellow,
    secondary = NeonBlue,
    onSecondary = SpaceVoid,
    secondaryContainer = NeonBlueGlow,
    onSecondaryContainer = NeonBlue,
    tertiary = NeonGreen,
    onTertiary = SpaceVoid,
    tertiaryContainer = NeonGreenGlow,
    onTertiaryContainer = NeonGreen,
    background = SpaceDark,
    onBackground = TextPrimary,
    surface = SpaceSurface,
    onSurface = TextPrimary,
    surfaceVariant = GlassTint,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SpaceVoid,
    surfaceContainerLow = SpaceDark,
    surfaceContainer = GlassTint,
    surfaceContainerHigh = GlassTintHigh,
    outline = GlassStroke,
    outlineVariant = GlassStrokeDim,
    error = NeonCrimson,
    onError = TextPrimary,
    errorContainer = NeonCrimsonGlow,
    onErrorContainer = NeonCrimson
)

val OjanthaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NexusDarkColorScheme,
        typography = OjanthaTypography,
        shapes = OjanthaShapes,
        content = content
    )
}

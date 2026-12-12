package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorOnGold = androidx.compose.ui.graphics.Color(0xFF1E1400)
private val ColorBorderMuted = androidx.compose.ui.graphics.Color(0xFF1A243C)

private val OjanthaDarkColorScheme = darkColorScheme(
    primary = CyberGold,
    onPrimary = ColorOnGold,
    primaryContainer = CyberGoldContainer,
    onPrimaryContainer = CyberGold,
    secondary = RoyalViolet,
    onSecondary = ObsidianVoid,
    secondaryContainer = RoyalVioletContainer,
    onSecondaryContainer = RoyalViolet,
    tertiary = EmeraldLive,
    onTertiary = ObsidianVoid,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldLive,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianCard,
    surfaceContainerHigh = ObsidianCardHigh,
    outline = ObsidianBorder,
    outlineVariant = ColorBorderMuted,
    error = CrimsonError,
    onError = TextPrimary,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonError
)

val OjanthaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OjanthaDarkColorScheme,
        typography = OjanthaTypography,
        shapes = OjanthaShapes,
        content = content
    )
}

package com.rezkamodern.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RezkaDarkColorScheme = darkColorScheme(
    primary = RezkaColors.AccentRed,
    onPrimary = Color.White,
    primaryContainer = RezkaColors.AccentRedDark,
    onPrimaryContainer = RezkaColors.TextPrimary,
    secondary = RezkaColors.Gold,
    onSecondary = Color(0xFF1A1400),
    secondaryContainer = RezkaColors.SurfaceElevated,
    onSecondaryContainer = RezkaColors.TextPrimary,
    tertiary = RezkaColors.TextSecondary,
    onTertiary = RezkaColors.Background,
    background = RezkaColors.Background,
    onBackground = RezkaColors.TextPrimary,
    surface = RezkaColors.Surface,
    onSurface = RezkaColors.TextPrimary,
    surfaceVariant = RezkaColors.SurfaceElevated,
    onSurfaceVariant = RezkaColors.TextSecondary,
    surfaceContainerLowest = RezkaColors.Background,
    surfaceContainerLow = Color(0xFF12151C),
    surfaceContainer = RezkaColors.Surface,
    surfaceContainerHigh = Color(0xFF1B1F28),
    surfaceContainerHighest = RezkaColors.SurfaceElevated,
    outline = RezkaColors.Border,
    outlineVariant = Color(0xFF222733),
    error = Color(0xFFFF5252),
    onError = Color.White
)

val RezkaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RezkaFlowTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = RezkaDarkColorScheme,
        typography = RezkaTypography,
        shapes = RezkaShapes,
        content = content
    )
}

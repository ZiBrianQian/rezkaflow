package com.rezkamodern.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rezkamodern.domain.model.AccentColorPreset

val RezkaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RezkaFlowTheme(
    amoledBlack: Boolean = false,
    accentColorKey: String = "red",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val accentColor = remember(accentColorKey, context) {
        if (accentColorKey.equals(AccentColorPreset.DYNAMIC.key, ignoreCase = true) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        ) {
            dynamicDarkColorScheme(context).primary
        } else {
            Color(AccentColorPreset.fromKey(accentColorKey).colorHex)
        }
    }

    val accentDark = remember(accentColor) {
        Color(
            red = (accentColor.red * 0.72f).coerceIn(0f, 1f),
            green = (accentColor.green * 0.72f).coerceIn(0f, 1f),
            blue = (accentColor.blue * 0.72f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    val background = if (amoledBlack) Color(0xFF000000) else Color(0xFF0E1015)
    val surface = if (amoledBlack) Color(0xFF0B0D11) else Color(0xFF171A21)
    val elevated = if (amoledBlack) Color(0xFF14171F) else Color(0xFF202530)
    val border = if (amoledBlack) Color(0xFF202531) else Color(0xFF2A303D)
    val pillBackground = if (amoledBlack) Color(0xCC000000) else Color(0xB80E1015)
    val shimmerBase = if (amoledBlack) Color(0xFF11131A) else Color(0xFF1A1E27)
    val shimmerHighlight = if (amoledBlack) Color(0xFF1E222E) else Color(0xFF2A3140)
    val surfaceLow = if (amoledBlack) Color(0xFF06070A) else Color(0xFF12151C)
    val surfaceHigh = if (amoledBlack) Color(0xFF101319) else Color(0xFF1B1F28)
    val outlineVariant = if (amoledBlack) Color(0xFF181C26) else Color(0xFF222733)

    // Update reactive palette synchronously so the first frame reflects persisted theme prefs.
    if (RezkaColors.Background != background) RezkaColors.Background = background
    if (RezkaColors.Surface != surface) RezkaColors.Surface = surface
    if (RezkaColors.SurfaceElevated != elevated) RezkaColors.SurfaceElevated = elevated
    if (RezkaColors.Border != border) RezkaColors.Border = border
    if (RezkaColors.AccentRed != accentColor) RezkaColors.AccentRed = accentColor
    if (RezkaColors.AccentRedDark != accentDark) RezkaColors.AccentRedDark = accentDark
    if (RezkaColors.PillBackground != pillBackground) RezkaColors.PillBackground = pillBackground
    if (RezkaColors.ShimmerBase != shimmerBase) RezkaColors.ShimmerBase = shimmerBase
    if (RezkaColors.ShimmerHighlight != shimmerHighlight) RezkaColors.ShimmerHighlight = shimmerHighlight

    val onPrimary = if (accentColor.luminance() > 0.48f) Color(0xFF121212) else Color.White

    val colorScheme = remember(
        background,
        surface,
        elevated,
        border,
        surfaceLow,
        surfaceHigh,
        outlineVariant,
        accentColor,
        accentDark,
        onPrimary
    ) {
        darkColorScheme(
            primary = accentColor,
            onPrimary = onPrimary,
            primaryContainer = accentDark,
            onPrimaryContainer = RezkaColors.TextPrimary,
            secondary = RezkaColors.Gold,
            onSecondary = Color(0xFF1A1400),
            secondaryContainer = elevated,
            onSecondaryContainer = RezkaColors.TextPrimary,
            tertiary = RezkaColors.TextSecondary,
            onTertiary = background,
            background = background,
            onBackground = RezkaColors.TextPrimary,
            surface = surface,
            onSurface = RezkaColors.TextPrimary,
            surfaceVariant = elevated,
            onSurfaceVariant = RezkaColors.TextSecondary,
            surfaceContainerLowest = background,
            surfaceContainerLow = surfaceLow,
            surfaceContainer = surface,
            surfaceContainerHigh = surfaceHigh,
            surfaceContainerHighest = elevated,
            outline = border,
            outlineVariant = outlineVariant,
            error = Color(0xFFFF5252),
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RezkaTypography,
        shapes = RezkaShapes,
        content = content
    )
}

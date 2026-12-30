package com.rezkamodern.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rezkamodern.domain.model.AccentColorPreset
import com.rezkamodern.domain.model.ThemeMode

val RezkaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RezkaFlowTheme(
    themeMode: String = ThemeMode.DARK.key,
    accentColorKey: String = AccentColorPreset.REZKA.key,
    forceDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val requestedMode = ThemeMode.fromKey(themeMode)

    val isLight = if (forceDark) {
        false
    } else {
        when (requestedMode) {
            ThemeMode.LIGHT -> true
            ThemeMode.SYSTEM -> !systemDark
            ThemeMode.DARK, ThemeMode.AMOLED -> false
        }
    }

    val isAmoled = !isLight && requestedMode == ThemeMode.AMOLED

    val preset = AccentColorPreset.fromKey(accentColorKey)
    val accentColor = remember(preset, isLight, context) {
        when {
            preset == AccentColorPreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (isLight) {
                    dynamicLightColorScheme(context).primary
                } else {
                    dynamicDarkColorScheme(context).primary
                }
            }
            isLight && preset == AccentColorPreset.REZKA -> Color(0xFF0082B3)
            isLight && preset == AccentColorPreset.GOLD -> Color(0xFFC27803)
            else -> Color(preset.colorHex)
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

    val onAccent = remember(accentColor) {
        if (accentColor.luminance() > 0.45f) Color(0xFF0B1220) else Color.White
    }

    val palette = remember(isLight, isAmoled, accentColor, accentDark, onAccent) {
        val base = when {
            isLight -> LightRezkaPalette
            isAmoled -> AmoledRezkaPalette
            else -> DarkRezkaPalette
        }
        base.copy(
            accent = accentColor,
            accentDark = accentDark,
            onAccent = onAccent
        )
    }

    val colorScheme = remember(palette, isAmoled) {
        if (palette.isLight) {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accent.copy(alpha = 0.14f),
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.gold,
                onSecondary = Color.White,
                secondaryContainer = palette.surfaceElevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.textSecondary,
                onTertiary = palette.surface,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFFF8FAFC),
                surfaceContainer = palette.surface,
                surfaceContainerHigh = Color(0xFFF1F5F9),
                surfaceContainerHighest = palette.surfaceElevated,
                outline = palette.border,
                outlineVariant = Color(0xFFE5EAF2),
                error = palette.error,
                onError = Color.White
            )
        } else {
            val surfaceLow = if (isAmoled) Color(0xFF06070A) else Color(0xFF11151D)
            val surfaceHigh = if (isAmoled) Color(0xFF10131A) else Color(0xFF1B212C)
            val outlineVariant = if (isAmoled) Color(0xFF181C26) else Color(0xFF232B38)
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentDark,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.gold,
                onSecondary = Color(0xFF1A1400),
                secondaryContainer = palette.surfaceElevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.textSecondary,
                onTertiary = palette.background,
                background = palette.background,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                surfaceContainerLowest = palette.background,
                surfaceContainerLow = surfaceLow,
                surfaceContainer = palette.surface,
                surfaceContainerHigh = surfaceHigh,
                surfaceContainerHighest = palette.surfaceElevated,
                outline = palette.border,
                outlineVariant = outlineVariant,
                error = palette.error,
                onError = Color.White
            )
        }
    }

    CompositionLocalProvider(LocalRezkaPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RezkaTypography,
            shapes = RezkaShapes,
            content = content
        )
    }
}

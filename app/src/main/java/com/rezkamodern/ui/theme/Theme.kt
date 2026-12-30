package com.rezkamodern.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rezkamodern.domain.model.AccentColorPreset
import com.rezkamodern.domain.model.ThemeMode

private val ThemeMorphSpec = tween<Color>(durationMillis = 360, easing = FastOutSlowInEasing)

val RezkaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
private fun resolveThemeColor(
    target: Color,
    animate: Boolean,
    label: String
): Color = if (animate) {
    animateColorAsState(
        targetValue = target,
        animationSpec = ThemeMorphSpec,
        label = label
    ).value
} else {
    target
}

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
                runCatching {
                    if (isLight) {
                        dynamicLightColorScheme(context).primary
                    } else {
                        dynamicDarkColorScheme(context).primary
                    }
                }.getOrElse { Color(preset.colorHex) }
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

    val targetPalette = remember(isLight, isAmoled, accentColor, accentDark, onAccent) {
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

    val shouldAnimate = !forceDark
    val palette = RezkaPalette(
        isLight = targetPalette.isLight,
        background = resolveThemeColor(targetPalette.background, shouldAnimate, "theme_bg"),
        surface = resolveThemeColor(targetPalette.surface, shouldAnimate, "theme_surface"),
        surfaceElevated = resolveThemeColor(targetPalette.surfaceElevated, shouldAnimate, "theme_elevated"),
        border = resolveThemeColor(targetPalette.border, shouldAnimate, "theme_border"),
        accent = resolveThemeColor(targetPalette.accent, shouldAnimate, "theme_accent"),
        accentDark = resolveThemeColor(targetPalette.accentDark, shouldAnimate, "theme_accent_dark"),
        onAccent = resolveThemeColor(targetPalette.onAccent, shouldAnimate, "theme_on_accent"),
        textPrimary = resolveThemeColor(targetPalette.textPrimary, shouldAnimate, "theme_text_primary"),
        textSecondary = resolveThemeColor(targetPalette.textSecondary, shouldAnimate, "theme_text_secondary"),
        gold = resolveThemeColor(targetPalette.gold, shouldAnimate, "theme_gold"),
        success = resolveThemeColor(targetPalette.success, shouldAnimate, "theme_success"),
        warning = resolveThemeColor(targetPalette.warning, shouldAnimate, "theme_warning"),
        error = resolveThemeColor(targetPalette.error, shouldAnimate, "theme_error"),
        overlayDark = targetPalette.overlayDark,
        pillBackground = targetPalette.pillBackground,
        dockBackground = resolveThemeColor(targetPalette.dockBackground, shouldAnimate, "theme_dock_bg"),
        shimmerBase = resolveThemeColor(targetPalette.shimmerBase, shouldAnimate, "theme_shimmer_base"),
        shimmerHighlight = resolveThemeColor(targetPalette.shimmerHighlight, shouldAnimate, "theme_shimmer_hi")
    )

    val colorScheme = remember(palette) {
        val surfaceLow = lerp(palette.background, palette.surface, 0.5f)
        val surfaceHigh = lerp(palette.surface, palette.surfaceElevated, 0.5f)
        val outlineVariant = lerp(palette.surface, palette.border, 0.65f)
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
                surfaceContainerLowest = palette.surface,
                surfaceContainerLow = surfaceLow,
                surfaceContainer = palette.surface,
                surfaceContainerHigh = surfaceHigh,
                surfaceContainerHighest = palette.surfaceElevated,
                outline = palette.border,
                outlineVariant = outlineVariant,
                error = palette.error,
                onError = Color.White
            )
        } else {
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

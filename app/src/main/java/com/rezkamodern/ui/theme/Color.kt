package com.rezkamodern.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.rezkamodern.domain.model.FilmType

@Immutable
data class RezkaPalette(
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val accent: Color,
    val accentDark: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gold: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val overlayDark: Color,
    val pillBackground: Color,
    val dockBackground: Color,
    val shimmerBase: Color,
    val shimmerHighlight: Color
)

val DarkRezkaPalette = RezkaPalette(
    isLight = false,
    background = Color(0xFF0D1117),
    surface = Color(0xFF161B24),
    surfaceElevated = Color(0xFF1F2633),
    border = Color(0xFF2A3342),
    accent = Color(0xFF2CB5E8),
    accentDark = Color(0xFF2082A7),
    onAccent = Color.White,
    textPrimary = Color(0xFFF3F6FC),
    textSecondary = Color(0xFF93A0B4),
    gold = Color(0xFFF5B400),
    success = Color(0xFF2EBD6B),
    warning = Color(0xFFF59E0B),
    error = Color(0xFFFF5C5C),
    overlayDark = Color(0xCC0A0C10),
    pillBackground = Color(0xB80D1117),
    dockBackground = Color(0xEB151B25),
    shimmerBase = Color(0xFF181E29),
    shimmerHighlight = Color(0xFF273142)
)

val AmoledRezkaPalette = DarkRezkaPalette.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0B0E14),
    surfaceElevated = Color(0xFF141923),
    border = Color(0xFF202736),
    pillBackground = Color(0xCC000000),
    dockBackground = Color(0xEB0A0D12),
    shimmerBase = Color(0xFF11141C),
    shimmerHighlight = Color(0xFF1E2432)
)

val LightRezkaPalette = RezkaPalette(
    isLight = true,
    background = Color(0xFFF4F6FA),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFEEF2F8),
    border = Color(0xFFDCE3EE),
    accent = Color(0xFF0082B3),
    accentDark = Color(0xFF005E81),
    onAccent = Color.White,
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF5A677D),
    gold = Color(0xFFD97706),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    error = Color(0xFFDC2626),
    overlayDark = Color(0x99000000),
    pillBackground = Color(0xCC0F172A),
    dockBackground = Color(0xF5FFFFFF),
    shimmerBase = Color(0xFFE5EAF2),
    shimmerHighlight = Color(0xFFF5F7FB)
)

val LocalRezkaPalette = compositionLocalOf { DarkRezkaPalette }

object RezkaColors {
    val IsLight: Boolean
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.isLight
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.background
    val Surface: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.surface
    val SurfaceElevated: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.surfaceElevated
    val Border: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.border
    val AccentRed: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.accent
    val AccentRedDark: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.accentDark
    val OnAccent: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.onAccent
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.textPrimary
    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.textSecondary
    val Gold: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.gold
    val Success: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.success
    val Warning: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.warning
    val Error: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.error
    val OverlayDark: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.overlayDark
    val PillBackground: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.pillBackground
    val DockBackground: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.dockBackground
    val ShimmerBase: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.shimmerBase
    val ShimmerHighlight: Color
        @Composable @ReadOnlyComposable get() = LocalRezkaPalette.current.shimmerHighlight

    // HDRezka signature category ribbon colors
    val BadgeFilm = Color(0xFF00A0B0)
    val BadgeSeries = Color(0xFFDF565A)
    val BadgeCartoon = Color(0xFF21A054)
    val BadgeAnime = Color(0xFF6E5CE6)
    val BadgeShow = Color(0xFFD97706)

    fun filmTypeBadgeColor(type: FilmType): Color = when (type) {
        FilmType.FILM -> BadgeFilm
        FilmType.SERIES -> BadgeSeries
        FilmType.CARTOON -> BadgeCartoon
        FilmType.ANIME -> BadgeAnime
        FilmType.SHOW -> BadgeShow
        FilmType.ALL -> Color(0xFF475569)
    }
}

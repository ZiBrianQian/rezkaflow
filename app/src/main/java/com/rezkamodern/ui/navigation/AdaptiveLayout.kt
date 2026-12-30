package com.rezkamodern.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rezkamodern.domain.model.FilmItem

enum class WindowTier { COMPACT, FOLD_EXPANDED, LARGE_TABLET }

@Immutable
data class AdaptiveSpec(
    val tier: WindowTier,
    val isExpanded: Boolean,
    val widthDp: Int,
    val heightDp: Int,
    val horizontalPadding: Dp,
    val detailLeftPaneWidth: Dp,
    val gridColumns: Int,
    val largeGridColumns: Int,
    val listColumns: Int,
    val discoveryColumns: Int
)

fun computeAdaptiveSpec(widthDp: Int, heightDp: Int): AdaptiveSpec = when {
    widthDp >= 900 -> AdaptiveSpec(
        tier = WindowTier.LARGE_TABLET,
        isExpanded = true,
        widthDp = widthDp,
        heightDp = heightDp,
        horizontalPadding = 24.dp,
        detailLeftPaneWidth = 348.dp,
        gridColumns = 5,
        largeGridColumns = 4,
        listColumns = 2,
        discoveryColumns = 4
    )
    widthDp >= 600 -> AdaptiveSpec(
        tier = WindowTier.FOLD_EXPANDED,
        isExpanded = true,
        widthDp = widthDp,
        heightDp = heightDp,
        horizontalPadding = 20.dp,
        detailLeftPaneWidth = 304.dp,
        gridColumns = 4,
        largeGridColumns = 3,
        listColumns = 2,
        discoveryColumns = 4
    )
    else -> AdaptiveSpec(
        tier = WindowTier.COMPACT,
        isExpanded = false,
        widthDp = widthDp,
        heightDp = heightDp,
        horizontalPadding = 12.dp,
        detailLeftPaneWidth = 0.dp,
        gridColumns = 3,
        largeGridColumns = 2,
        listColumns = 1,
        discoveryColumns = 2
    )
}

val LocalAdaptiveSpec = compositionLocalOf { computeAdaptiveSpec(390, 844) }

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

val LocalNavigateToFilm = compositionLocalOf<(film: FilmItem?, url: String, sharedKey: String) -> Unit> {
    { _, _, _ -> }
}

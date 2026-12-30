package com.rezkamodern.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rezkamodern.ui.navigation.LocalAnimatedVisibilityScope
import com.rezkamodern.ui.navigation.LocalSharedTransitionScope
import com.rezkamodern.ui.theme.RezkaColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.rezkaSharedPoster(
    sharedKey: String?,
    cornerRadius: Dp = 12.dp
): Modifier {
    val sharedScope = LocalSharedTransitionScope.current
    val animScope = LocalAnimatedVisibilityScope.current
    if (sharedScope == null || animScope == null || sharedKey.isNullOrBlank()) {
        return this
    }
    return with(sharedScope) {
        this@rezkaSharedPoster.sharedElement(
            state = rememberSharedContentState(key = "poster_$sharedKey"),
            animatedVisibilityScope = animScope,
            boundsTransform = { _, _ ->
                spring(dampingRatio = 0.82f, stiffness = 380f)
            },
            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(cornerRadius))
        )
    }
}

@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    scaleDown: Float = 0.95f,
    hapticEnabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bounce_click_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                if (hapticEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

@Composable
fun StaggeredEntrance(
    index: Int,
    maxStaggerItems: Int = 10,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (index >= maxStaggerItems) {
        Box(modifier = modifier) { content() }
        return
    }
    val safeIndex = index.coerceAtLeast(0)
    val density = LocalDensity.current
    val risePx = with(density) { 20.dp.toPx() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(safeIndex) {
        if (progress.value < 1f) {
            delay(safeIndex * 26L)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = 360f
                )
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val t = progress.value
            val clamped = t.coerceIn(0f, 1f)
            translationY = (1f - t) * risePx
            val scale = 0.95f + 0.05f * t
            scaleX = scale
            scaleY = scale
            alpha = clamped
        }
    ) {
        content()
    }
}

@Composable
fun AmbientAuroraBackground(
    accentColor: Color,
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val animatedAccent by animateColorAsState(
        targetValue = accentColor,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "aurora_accent"
    )
    val isLight = RezkaColors.IsLight
    val isAmoledLike = !isLight && RezkaColors.Background.luminance() < 0.002f
    val baseAlpha = when {
        isLight -> 0.13f
        isAmoledLike -> 0.15f
        else -> 0.22f
    } * intensity.coerceAtLeast(0f)

    val transition = rememberInfiniteTransition(label = "ambient_aurora")
    val phaseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase_a"
    )
    val phaseB by transition.animateFloat(
        initialValue = PI.toFloat(),
        targetValue = (3.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 11400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase_b"
    )

    val secondaryColor = remember(animatedAccent, isLight) {
        lerp(
            animatedAccent,
            if (isLight) Color(0xFF7C3AED) else Color(0xFF6E5CE6),
            0.38f
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f || baseAlpha <= 0.001f) return@Canvas
        val minDim = size.minDimension

        val centerA = Offset(
            x = size.width * (0.28f + 0.14f * cos(phaseA)),
            y = size.height * (0.16f + 0.08f * sin(phaseA * 1.15f))
        )
        val radiusA = minDim * 0.78f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animatedAccent.copy(alpha = baseAlpha),
                    animatedAccent.copy(alpha = baseAlpha * 0.3f),
                    Color.Transparent
                ),
                center = centerA,
                radius = radiusA
            ),
            radius = radiusA,
            center = centerA
        )

        val centerB = Offset(
            x = size.width * (0.76f + 0.12f * sin(phaseB)),
            y = size.height * (0.28f + 0.10f * cos(phaseB * 0.85f))
        )
        val radiusB = minDim * 0.68f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = baseAlpha * 0.72f),
                    secondaryColor.copy(alpha = baseAlpha * 0.22f),
                    Color.Transparent
                ),
                center = centerB,
                radius = radiusB
            ),
            radius = radiusB,
            center = centerB
        )
    }
}

@Composable
fun BookmarkSparkleOverlay(
    trigger: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    if (p <= 0.001f || p >= 0.999f) return

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = (size.minDimension * 0.95f).coerceAtLeast(18.dp.toPx())
        val alpha = (1f - p).coerceIn(0f, 1f)

        val ringRadius = maxRadius * (0.22f + 0.62f * p)
        drawCircle(
            color = color.copy(alpha = alpha * 0.45f),
            radius = ringRadius,
            center = center,
            style = Stroke(width = (2.5.dp.toPx() * (1f - p)).coerceAtLeast(0.5f))
        )

        val particleCount = 6
        for (i in 0 until particleCount) {
            val angleRad = (i * (360f / particleCount) - 90f) * (PI / 180.0)
            val dist = maxRadius * (0.2f + 0.8f * p)
            val px = center.x + (cos(angleRad) * dist).toFloat()
            val py = center.y + (sin(angleRad) * dist).toFloat()
            val dotRadius = (3.4.dp.toPx() * (1f - p * 0.72f)).coerceAtLeast(1f)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = dotRadius,
                center = Offset(px, py)
            )
        }
    }
}

@Composable
fun AnimatedThemeToggleIcon(
    isLight: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (isLight) 0f else -90f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 340f
        ),
        label = "theme_toggle_rotation"
    )
    AnimatedContent(
        targetState = isLight,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.62f)) togetherWith
                (fadeOut(tween(170)) + scaleOut(tween(170), targetScale = 0.62f))
        },
        modifier = modifier,
        label = "theme_toggle_icon"
    ) { lightActive ->
        Icon(
            imageVector = if (lightActive) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            contentDescription = if (lightActive) "Светлая тема" else "Тёмная тема",
            tint = tint,
            modifier = Modifier.graphicsLayer {
                rotationZ = rotation + if (lightActive) 0f else 90f
            }
        )
    }
}

@Composable
fun ShimmerSheenOverlay(
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "cta_shimmer_sheen")
    val rawProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cta_sheen_progress"
    )

    Canvas(modifier = modifier.fillMaxSize().clipToBounds()) {
        val activeFraction = 0.24f
        if (rawProgress > activeFraction || size.width <= 0f || size.height <= 0f) return@Canvas
        val sweep = rawProgress / activeFraction
        val bandWidth = size.width * 0.34f
        val startX = -bandWidth + (size.width + bandWidth * 2f) * sweep
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.24f),
                    Color.Transparent
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + bandWidth, size.height)
            )
        )
    }
}

@Composable
fun RezkaSegmentedTabs(
    tabs: List<String>,
    pageOffset: Float,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (tabs.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val trackShape = RoundedCornerShape(16.dp)
    val capsuleShape = RoundedCornerShape(12.dp)
    val maxIndex = (tabs.size - 1).coerceAtLeast(0).toFloat()
    val clampedOffset = pageOffset.coerceIn(0f, maxIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(trackShape)
            .background(RezkaColors.SurfaceElevated)
            .border(1.dp, RezkaColors.Border, trackShape)
            .padding(4.dp)
    ) {
        val tabCount = tabs.size
        val slotWidth = maxWidth / tabCount
        val slotWidthPx = constraints.maxWidth.toFloat() / tabCount

        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = slotWidthPx * clampedOffset
                }
                .width(slotWidth)
                .fillMaxHeight()
                .clip(capsuleShape)
                .background(RezkaColors.AccentRed)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, label ->
                val proximity = (1f - abs(clampedOffset - index)).coerceIn(0f, 1f)
                val labelColor = lerp(RezkaColors.TextSecondary, RezkaColors.OnAccent, proximity)
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(capsuleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelect(index)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = labelColor,
                        fontWeight = if (proximity > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
    }
}

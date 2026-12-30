package com.rezkamodern.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.theme.RezkaColors
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

fun computeRouletteTargetIndex(
    currentIndex: Int,
    itemCount: Int,
    velocityBoost: Int,
    randomStep: Int
): Int {
    if (itemCount <= 0) return 0
    if (itemCount == 1) return 0
    val countLong = itemCount.toLong()
    val safeCurrent = (((currentIndex.toLong() % countLong) + countLong) % countLong).toInt()
    val safeBoost = velocityBoost.coerceAtLeast(0).toLong()
    val safeRandom = randomStep.coerceAtLeast(1).toLong()
    val step = ((safeBoost % countLong) + (safeRandom % countLong)) % countLong
    var raw = ((safeCurrent.toLong() + step) % countLong).toInt()
    if (raw == safeCurrent) {
        raw = (raw + 1) % itemCount
    }
    return raw
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CinemaRouletteSheet(
    films: List<FilmItem>,
    bookmarkedUrls: Set<String>,
    onWatch: (FilmItem) -> Unit,
    onOpenDetail: (FilmItem) -> Unit,
    onToggleBookmark: (FilmItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isExpanded = LocalAdaptiveSpec.current.isExpanded
    val reducedMotion = LocalMotionPreferences.current.reducedMotion
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val surfaceColor = RezkaColors.Surface
    val textPrimary = RezkaColors.TextPrimary
    val textSecondary = RezkaColors.TextSecondary
    val accent = RezkaColors.AccentRed
    val gold = RezkaColors.Gold
    val border = RezkaColors.Border

    val wheelPos = remember(films.size) { Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var hasSpunOnce by remember { mutableStateOf(false) }
    var winnerSparkleTrigger by remember { mutableIntStateOf(0) }
    var bookmarkSparkleTrigger by remember { mutableIntStateOf(0) }
    var lastTickSlot by remember { mutableIntStateOf(0) }

    val deviceTilt by rememberDeviceTiltState(enabled = !isSpinning && films.isNotEmpty())

    LaunchedEffect(wheelPos.value, films.size) {
        if (films.isEmpty()) return@LaunchedEffect
        val rounded = wheelPos.value.roundToInt()
        if (rounded != lastTickSlot) {
            lastTickSlot = rounded
            if (isSpinning) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val safeIndex = if (films.isNotEmpty()) {
        val raw = wheelPos.value.roundToInt()
        ((raw % films.size) + films.size) % films.size
    } else {
        0
    }
    val activeFilm = films.getOrNull(safeIndex)
    val isBookmarked = activeFilm != null && activeFilm.url in bookmarkedUrls

    val triggerSpin: (Int) -> Unit = { velocityBoost ->
        if (!isSpinning && films.isNotEmpty()) {
            scope.launch {
                isSpinning = true
                try {
                    val count = films.size
                    val startSlot = wheelPos.value.roundToInt()
                    val currentMod = ((startSlot % count) + count) % count
                    val randomStep = if (count > 1) Random.nextInt(1, count) else 1
                    val targetMod = computeRouletteTargetIndex(
                        currentIndex = currentMod,
                        itemCount = count,
                        velocityBoost = velocityBoost,
                        randomStep = randomStep
                    )

                    if (reducedMotion || count == 1) {
                        wheelPos.snapTo(targetMod.toFloat())
                    } else {
                        val forwardDelta = ((targetMod - currentMod) + count) % count
                        val minTravel = 16 + velocityBoost.coerceIn(0, 12)
                        val fullLoops = ((minTravel - forwardDelta + count - 1) / count)
                            .coerceAtLeast(1)
                        val finalSlot = startSlot + forwardDelta + fullLoops * count
                        val durationMs = (1550 + velocityBoost.coerceIn(0, 14) * 65)
                            .coerceIn(1450, 2400)
                        wheelPos.animateTo(
                            targetValue = finalSlot.toFloat(),
                            animationSpec = tween(
                                durationMillis = durationMs,
                                easing = CubicBezierEasing(0.12f, 0.86f, 0.20f, 1.0f)
                            )
                        )
                        // Keep float offset bounded for numerical precision on repeated spins
                        wheelPos.snapTo(targetMod.toFloat())
                        lastTickSlot = targetMod
                    }
                    hasSpunOnce = true
                    winnerSparkleTrigger++
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                } finally {
                    isSpinning = false
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 680.dp,
        containerColor = surfaceColor,
        contentColor = textPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = textSecondary.copy(alpha = 0.45f))
        }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Casino,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Кино-рулетка",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            if (films.isNotEmpty()) {
                                Text(
                                    text = "${films.size} фильмов в барабане",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textSecondary
                                )
                            }
                        }
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = textSecondary
                        )
                    }
                }

                if (films.isEmpty() || activeFilm == null) {
                    RouletteEmptyState(onDismiss = onDismiss)
                } else if (isExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(0.47f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TheaterPosterWheel(
                                films = films,
                                wheelPos = wheelPos,
                                isSpinning = isSpinning,
                                winnerSparkleTrigger = winnerSparkleTrigger,
                                wheelHeight = 326.dp,
                                onDragSpin = triggerSpin,
                                onDragDelta = { delta ->
                                    scope.launch { wheelPos.snapTo(wheelPos.value + delta) }
                                },
                                onSettleNearest = {
                                    scope.launch {
                                        wheelPos.animateTo(
                                            targetValue = wheelPos.value.roundToInt().toFloat(),
                                            animationSpec = spring(
                                                dampingRatio = 0.72f,
                                                stiffness = 320f
                                            )
                                        )
                                    }
                                }
                            )
                            RouletteHintLine(isSpinning = isSpinning)
                            RouletteSpinButton(
                                isSpinning = isSpinning,
                                hasSpunOnce = hasSpunOnce,
                                onClick = { triggerSpin(7) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Column(
                            modifier = Modifier.weight(0.53f),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(156.dp)
                                    .aspectRatio(2f / 3f),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(210.dp)) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                accent.copy(alpha = 0.28f),
                                                gold.copy(alpha = 0.12f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .gyroPosterTilt(tilt = deviceTilt, maxDegrees = 8f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(RezkaColors.SurfaceElevated)
                                        .border(1.dp, border, RoundedCornerShape(16.dp))
                                ) {
                                    RoulettePosterImage(
                                        film = activeFilm,
                                        crossfade = true
                                    )
                                    GyroGlossGlareOverlay(
                                        tilt = deviceTilt,
                                        cornerRadius = 16.dp
                                    )
                                }
                                BookmarkSparkleOverlay(
                                    trigger = winnerSparkleTrigger,
                                    color = gold,
                                    modifier = Modifier.matchParentSize()
                                )
                            }

                            RouletteWinnerMeta(
                                film = activeFilm,
                                centered = true
                            )

                            RouletteActionsRow(
                                isBookmarked = isBookmarked,
                                bookmarkSparkleTrigger = bookmarkSparkleTrigger,
                                onWatch = { onWatch(activeFilm) },
                                onOpenDetail = { onOpenDetail(activeFilm) },
                                onToggleBookmark = {
                                    if (!isBookmarked) bookmarkSparkleTrigger++
                                    onToggleBookmark(activeFilm)
                                }
                            )
                        }
                    }
                } else {
                    TheaterPosterWheel(
                        films = films,
                        wheelPos = wheelPos,
                        isSpinning = isSpinning,
                        winnerSparkleTrigger = winnerSparkleTrigger,
                        wheelHeight = 248.dp,
                        onDragSpin = triggerSpin,
                        onDragDelta = { delta ->
                            scope.launch { wheelPos.snapTo(wheelPos.value + delta) }
                        },
                        onSettleNearest = {
                            scope.launch {
                                wheelPos.animateTo(
                                    targetValue = wheelPos.value.roundToInt().toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.72f,
                                        stiffness = 320f
                                    )
                                )
                            }
                        }
                    )

                    RouletteHintLine(
                        isSpinning = isSpinning,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )

                    RouletteWinnerMeta(
                        film = activeFilm,
                        centered = true
                    )

                    RouletteActionsRow(
                        isBookmarked = isBookmarked,
                        bookmarkSparkleTrigger = bookmarkSparkleTrigger,
                        onWatch = { onWatch(activeFilm) },
                        onOpenDetail = { onOpenDetail(activeFilm) },
                        onToggleBookmark = {
                            if (!isBookmarked) bookmarkSparkleTrigger++
                            onToggleBookmark(activeFilm)
                        }
                    )

                    RouletteSpinButton(
                        isSpinning = isSpinning,
                        hasSpunOnce = hasSpunOnce,
                        onClick = { triggerSpin(7) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun TheaterPosterWheel(
    films: List<FilmItem>,
    wheelPos: Animatable<Float, *>,
    isSpinning: Boolean,
    winnerSparkleTrigger: Int,
    wheelHeight: Dp,
    onDragSpin: (velocityBoost: Int) -> Unit,
    onDragDelta: (deltaSlots: Float) -> Unit,
    onSettleNearest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val slotStepPx = with(density) { 86.dp.toPx() }
    val slotCardHeight = 136.dp
    val slotCardWidth = 92.dp
    val surfaceColor = RezkaColors.Surface
    val accent = RezkaColors.AccentRed
    val gold = RezkaColors.Gold
    val border = RezkaColors.Border
    val pos = wheelPos.value
    val centerSlot = floor(pos).toInt()
    val orderedOffsets = remember {
        (-2..2).sortedByDescending { abs(it) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(wheelHeight)
            .clip(RoundedCornerShape(22.dp))
            .background(RezkaColors.SurfaceElevated.copy(alpha = 0.6f))
            .border(1.dp, border, RoundedCornerShape(22.dp))
            .clipToBounds()
            .pointerInput(films.size, isSpinning, slotStepPx) {
                if (films.isEmpty() || isSpinning) return@pointerInput
                val tracker = VelocityTracker()
                var totalDragY = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        totalDragY = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        totalDragY += dragAmount
                        onDragDelta(-dragAmount / slotStepPx)
                    },
                    onDragCancel = {
                        onSettleNearest()
                    },
                    onDragEnd = {
                        val vy = tracker.calculateVelocity().y
                        val strongSwipeUp = vy < -260f || totalDragY < -(slotStepPx * 0.45f)
                        val strongSwipeDown = vy > 520f
                        if (strongSwipeUp || strongSwipeDown) {
                            val boost = (abs(vy) / 480f).toInt().coerceIn(3, 14)
                            onDragSpin(boost)
                        } else {
                            onSettleNearest()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Radial theater spotlight behind the winning slot
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.minDimension <= 0f) return@Canvas
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension * 0.72f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isSpinning) 0.16f else 0.28f),
                        gold.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        // Poster slots sorted back-to-front so center slot sits above neighbors
        val renderOrder = orderedOffsets.sortedByDescending { offset ->
            abs((centerSlot + offset) - pos)
        }
        renderOrder.forEach { offset ->
            val slotIndex = centerSlot + offset
            key(slotIndex) {
                val delta = slotIndex - pos
                val absDelta = abs(delta)
                val filmIdx = ((slotIndex % films.size) + films.size) % films.size
                val film = films[filmIdx]
                val isCenter = absDelta < 0.42f
                val slotScale = (1f - absDelta * 0.18f).coerceIn(0.60f, 1.0f)
                val slotAlpha = (1f - absDelta * 0.38f).coerceIn(0.16f, 1.0f)
                val corner = RoundedCornerShape(14.dp)

                Box(
                    modifier = Modifier
                        .size(width = slotCardWidth * 1.15f, height = slotCardHeight * 1.15f)
                        .graphicsLayer {
                            translationY = delta * slotStepPx
                            scaleX = slotScale
                            scaleY = slotScale
                            alpha = slotAlpha
                            rotationX = (-delta * 18f).coerceIn(-38f, 38f)
                            cameraDistance = 12f * density.density
                        }
                        .clip(corner)
                        .background(RezkaColors.Surface)
                        .border(
                            width = if (isCenter && !isSpinning) 2.dp else 1.dp,
                            color = if (isCenter && !isSpinning) accent else border,
                            shape = corner
                        )
                ) {
                    RoulettePosterImage(film = film, crossfade = false)
                }
            }
        }

        // Side theater pointer ticks framing the center winner line
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.85f))
            )
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.85f))
            )
        }

        // Top and bottom vignette fade for theater drum depth
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to surfaceColor.copy(alpha = 0.86f),
                        0.20f to Color.Transparent,
                        0.80f to Color.Transparent,
                        1.0f to surfaceColor.copy(alpha = 0.86f)
                    )
                )
        )

        BookmarkSparkleOverlay(
            trigger = winnerSparkleTrigger,
            color = gold,
            modifier = Modifier.size(180.dp)
        )
    }
}

@Composable
private fun RoulettePosterImage(
    film: FilmItem,
    crossfade: Boolean
) {
    val context = LocalContext.current
    var imageError by remember(film.posterUrl) { mutableStateOf(false) }

    if (film.posterUrl.isBlank() || imageError) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = RezkaColors.TextSecondary.copy(alpha = 0.45f),
                modifier = Modifier.size(30.dp)
            )
        }
    } else {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(film.posterUrl)
                .crossfade(crossfade)
                .build(),
            contentDescription = film.title,
            contentScale = ContentScale.Crop,
            onError = { imageError = true },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun RouletteHintLine(
    isSpinning: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (!isSpinning) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = RezkaColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = if (isSpinning) "Выбираем фильм..." else "Смахните вверх, чтобы крутить",
            style = MaterialTheme.typography.labelSmall,
            color = RezkaColors.TextSecondary
        )
    }
}

@Composable
private fun RouletteWinnerMeta(
    film: FilmItem,
    centered: Boolean
) {
    val metaLine = remember(film.year, film.country, film.genre) {
        listOf(film.year, film.country, film.genre)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = film.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = RezkaColors.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (film.type != FilmType.ALL) {
                FilmTypeRibbon(type = film.type)
            }
            if (film.ratingKp.isNotBlank()) {
                RatingBadge(
                    label = "КП",
                    rating = film.ratingKp,
                    onPoster = false
                )
            }
        }
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = RezkaColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start
            )
        }
    }
}

@Composable
private fun RouletteActionsRow(
    isBookmarked: Boolean,
    bookmarkSparkleTrigger: Int,
    onWatch: () -> Unit,
    onOpenDetail: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val accent = RezkaColors.AccentRed
    val onAccent = RezkaColors.OnAccent
    val border = RezkaColors.Border
    val gold = RezkaColors.Gold
    val bookmarkTint = if (isBookmarked) accent else RezkaColors.TextPrimary
    val bookmarkContainer = if (isBookmarked) {
        accent.copy(alpha = 0.16f)
    } else {
        RezkaColors.SurfaceElevated
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onWatch()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = onAccent
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Смотреть",
                            style = MaterialTheme.typography.labelLarge,
                            color = onAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    ShimmerSheenOverlay(modifier = Modifier.matchParentSize())
                }
            }

            Box {
                FilledTonalButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleBookmark()
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isBookmarked) accent.copy(alpha = 0.5f) else border
                    ),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = bookmarkContainer,
                        contentColor = bookmarkTint
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassPulse(
                            selected = isBookmarked,
                            accentColor = accent,
                            cornerRadius = 14.dp
                        )
                ) {
                    MorphingWatchlistIcon(
                        isSaved = isBookmarked,
                        tint = bookmarkTint,
                        size = 20.dp
                    )
                }
                BookmarkSparkleOverlay(
                    trigger = bookmarkSparkleTrigger,
                    color = gold,
                    modifier = Modifier.matchParentSize()
                )
            }
        }

        OutlinedButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenDetail()
            },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, border),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = RezkaColors.TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Подробнее",
                style = MaterialTheme.typography.labelLarge,
                color = RezkaColors.TextPrimary
            )
        }
    }
}

@Composable
private fun RouletteSpinButton(
    isSpinning: Boolean,
    hasSpunOnce: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accent = RezkaColors.AccentRed
    FilledTonalButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = !isSpinning,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = accent.copy(alpha = 0.14f),
            contentColor = accent
        ),
        modifier = modifier.height(46.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Casino,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = when {
                isSpinning -> "Крутится..."
                hasSpunOnce -> "Крутить ещё"
                else -> "Крутить рулетку"
            },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RouletteEmptyState(
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(RezkaColors.SurfaceElevated)
                .border(1.dp, RezkaColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Casino,
                contentDescription = null,
                tint = RezkaColors.TextSecondary,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "Недостаточно фильмов для рулетки",
            style = MaterialTheme.typography.titleMedium,
            color = RezkaColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Подождите загрузки каталога или обновите ленту",
            style = MaterialTheme.typography.bodySmall,
            color = RezkaColors.TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, RezkaColors.Border)
        ) {
            Text(
                text = "Закрыть",
                style = MaterialTheme.typography.labelLarge,
                color = RezkaColors.TextPrimary
            )
        }
    }
}

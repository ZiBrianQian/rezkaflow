package com.rezkamodern.player

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.rezkamodern.domain.model.SubtitleStyleSettings
import com.rezkamodern.ui.theme.RezkaColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private const val AUTO_HIDE_DELAY_MS = 4_000L
private const val UNLOCK_AUTO_HIDE_MS = 3_000L
private const val SKIP_OPENING_MS = 85_000L
internal const val DOUBLE_TAP_ACCUMULATE_WINDOW_MS = 850L
internal const val HORIZONTAL_SEEK_FULL_WIDTH_MS = 120_000L
private const val PINCH_ZOOM_IN_THRESHOLD = 1.15f
private const val PINCH_ZOOM_OUT_THRESHOLD = 0.87f
private const val MIN_PINCH_INITIAL_SPAN_PX = 20f

private enum class GestureSide { LEFT, RIGHT }

private enum class ActiveTouchGesture {
    NONE,
    HORIZONTAL_SEEK,
    VERTICAL_LEFT_BRIGHTNESS,
    VERTICAL_RIGHT_VOLUME,
    PINCH
}

private data class SeekBadgeState(
    val isForward: Boolean,
    val totalSeconds: Int,
    val lastTapAtMs: Long,
    val tapXFraction: Float,
    val tapYFraction: Float,
    val token: Int
)

private data class LevelGaugeState(
    val side: GestureSide,
    val fraction: Float,
    val percent: Int,
    val isMuted: Boolean = false
)

private data class HorizontalSeekPreviewState(
    val targetMs: Long,
    val deltaMs: Long,
    val durationMs: Long
)

private data class ZoomPillState(
    val label: String,
    val token: Int
)

/**
 * Accumulates double-tap seek seconds (YouTube / MX style).
 * Tapping the same side within [windowMs] adds [stepSeconds]; otherwise resets to [stepSeconds].
 */
internal fun accumulateDoubleTapSeconds(
    currentIsForward: Boolean?,
    currentTotalSeconds: Int,
    lastTapAtMs: Long,
    nowMs: Long,
    newIsForward: Boolean,
    stepSeconds: Int,
    windowMs: Long = DOUBLE_TAP_ACCUMULATE_WINDOW_MS
): Int {
    val safeStep = stepSeconds.coerceAtLeast(1)
    val withinWindow = (nowMs - lastTapAtMs) in 0L..windowMs
    return if (currentIsForward == newIsForward && withinWindow && currentTotalSeconds > 0) {
        currentTotalSeconds + safeStep
    } else {
        safeStep
    }
}

/**
 * Maps a horizontal drag distance [dragDeltaPx] across [containerWidthPx]
 * to a target playback position clamped to `[0, durationMs]`.
 * A full-width swipe covers [fullWidthSeekMs] (120 seconds by default).
 */
internal fun computeHorizontalSeekTargetMs(
    startPositionMs: Long,
    dragDeltaPx: Float,
    containerWidthPx: Float,
    durationMs: Long,
    fullWidthSeekMs: Long = HORIZONTAL_SEEK_FULL_WIDTH_MS
): Long {
    if (durationMs <= 0L) return startPositionMs.coerceAtLeast(0L)
    val safeWidth = containerWidthPx.coerceAtLeast(1f)
    val deltaMs = ((dragDeltaPx / safeWidth) * fullWidthSeekMs.toFloat()).roundToLong()
    return (startPositionMs + deltaMs).coerceIn(0L, durationMs)
}

/**
 * Formats a signed seek delta in milliseconds as `+0:42`, `-0:18`, `+1:05:00`, or `+0:00`.
 */
internal fun formatSignedDeltaSec(deltaMs: Long): String {
    val totalSeconds = abs(deltaMs) / 1_000L
    val sign = if (deltaMs < 0L && totalSeconds > 0L) "-" else "+"
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%s%d:%02d:%02d", sign, hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%s%d:%02d", sign, minutes, seconds)
    }
}

internal const val HOLD_BOOST_MIN_SPEED = 1.25f
internal const val HOLD_BOOST_MAX_SPEED = 3.0f
internal const val HOLD_BOOST_STEP_SPEED = 0.25f

/**
 * Maps horizontal drag distance [dragDxPx] from the hold-boost anchor in 0.25× steps
 * starting at [anchorSpeed], clamped to [HOLD_BOOST_MIN_SPEED]..[HOLD_BOOST_MAX_SPEED].
 */
internal fun computeHoldSlideSpeed(
    anchorSpeed: Float,
    dragDxPx: Float,
    pxPerStep: Float
): Float {
    val safeAnchor = if (anchorSpeed.isFinite()) anchorSpeed else 2.0f
    val baseSteps = (safeAnchor / HOLD_BOOST_STEP_SPEED).roundToInt()
    if (!pxPerStep.isFinite() || pxPerStep <= 0f || !dragDxPx.isFinite()) {
        return (baseSteps * HOLD_BOOST_STEP_SPEED)
            .coerceIn(HOLD_BOOST_MIN_SPEED, HOLD_BOOST_MAX_SPEED)
    }
    val deltaSteps = (dragDxPx / pxPerStep).roundToInt()
    val snapped = (baseSteps + deltaSteps) * HOLD_BOOST_STEP_SPEED
    return snapped.coerceIn(HOLD_BOOST_MIN_SPEED, HOLD_BOOST_MAX_SPEED)
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isInPip: Boolean,
    supportsPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleOrientation: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = LocalHapticFeedback.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val density = LocalDensity.current
    val edgeExclusionPx = with(density) { 28.dp.toPx() }
    val boostStepPx = with(density) { 44.dp.toPx() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by viewModel.player.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var unlockButtonVisible by remember { mutableStateOf(false) }
    var unlockTick by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var isGestureSeeking by remember { mutableStateOf(false) }
    var activeSheetTab by remember { mutableStateOf<TrackSheetTab?>(null) }
    var interactionTick by remember { mutableIntStateOf(0) }

    var seekBadge by remember { mutableStateOf<SeekBadgeState?>(null) }
    var seekBadgeSeq by remember { mutableIntStateOf(0) }
    var isSpeedBoostVisible by remember { mutableStateOf(false) }
    var levelGauge by remember { mutableStateOf<LevelGaugeState?>(null) }
    var isDraggingLevel by remember { mutableStateOf(false) }
    var horizontalSeekPreview by remember { mutableStateOf<HorizontalSeekPreviewState?>(null) }
    var zoomPill by remember { mutableStateOf<ZoomPillState?>(null) }
    var zoomPillSeq by remember { mutableIntStateOf(0) }

    var currentBrightness by remember {
        mutableFloatStateOf(readInitialBrightness(activity, context))
    }
    var volumeAccumulator by remember {
        mutableFloatStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        )
    }

    val currentUiState by rememberUpdatedState(uiState)
    val currentControlsVisible by rememberUpdatedState(controlsVisible)
    val currentIsLocked by rememberUpdatedState(isLocked)
    val currentUnlockVisible by rememberUpdatedState(unlockButtonVisible)
    val currentIsSpeedBoostVisible by rememberUpdatedState(isSpeedBoostVisible)
    val currentSeekBadge by rememberUpdatedState(seekBadge)
    val currentHaptic by rememberUpdatedState(haptic)

    val playerViewHolder = remember { arrayOfNulls<PlayerView>(1) }
    val lastAppliedSubtitleStyle = remember { arrayOfNulls<SubtitleStyleSettings>(1) }
    val speedBoostActiveRef = remember { booleanArrayOf(false) }
    val holdBoostClaimed = remember { booleanArrayOf(false) }

    // Capture theme colors inside @Composable scope before entering Canvas / pointerInput lambdas
    val accent = RezkaColors.AccentRed
    val surfaceColor = RezkaColors.Surface
    val borderColor = RezkaColors.Border
    val textPrimaryColor = RezkaColors.TextPrimary
    val textSecondaryColor = RezkaColors.TextSecondary

    DisposableEffect(Unit) {
        onDispose {
            playerViewHolder[0]?.player = null
            playerViewHolder[0] = null
            lastAppliedSubtitleStyle[0] = null
        }
    }

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(
        controlsVisible,
        isLocked,
        uiState.isPlaying,
        uiState.isBuffering,
        uiState.errorMessage,
        isScrubbing,
        isGestureSeeking,
        activeSheetTab,
        isInPip,
        interactionTick
    ) {
        if (
            controlsVisible &&
            !isLocked &&
            !isInPip &&
            uiState.isPlaying &&
            !uiState.isBuffering &&
            uiState.errorMessage == null &&
            !isScrubbing &&
            !isGestureSeeking &&
            activeSheetTab == null
        ) {
            delay(AUTO_HIDE_DELAY_MS)
            controlsVisible = false
        }
    }

    // Auto-hide unlock pill when locked
    LaunchedEffect(isLocked, unlockButtonVisible, unlockTick) {
        if (isLocked && unlockButtonVisible) {
            delay(UNLOCK_AUTO_HIDE_MS)
            unlockButtonVisible = false
        }
    }

    // Hide cumulative double-tap seek ripple shortly after the accumulation window ends
    LaunchedEffect(seekBadge?.token) {
        val currentToken = seekBadge?.token ?: return@LaunchedEffect
        delay(DOUBLE_TAP_ACCUMULATE_WINDOW_MS)
        if (seekBadge?.token == currentToken) {
            seekBadge = null
        }
    }

    // Hide brightness/volume vertical gauge shortly after drag ends
    LaunchedEffect(isDraggingLevel, levelGauge) {
        if (!isDraggingLevel && levelGauge != null) {
            delay(850L)
            levelGauge = null
        }
    }

    // Hide pinch zoom feedback pill shortly after gesture
    LaunchedEffect(zoomPill?.token) {
        val currentToken = zoomPill?.token ?: return@LaunchedEffect
        delay(1_400L)
        if (zoomPill?.token == currentToken) {
            zoomPill = null
        }
    }

    fun triggerSeekAccumulation(isForward: Boolean, offsetX: Float, offsetY: Float, width: Float, height: Float) {
        val stepSec = currentUiState.seekStepSeconds.coerceIn(5, 30)
        val stepMs = stepSec * 1_000L
        val nowMs = SystemClock.elapsedRealtime()
        val prev = currentSeekBadge
        val totalSeconds = accumulateDoubleTapSeconds(
            currentIsForward = prev?.isForward,
            currentTotalSeconds = prev?.totalSeconds ?: 0,
            lastTapAtMs = prev?.lastTapAtMs ?: 0L,
            nowMs = nowMs,
            newIsForward = isForward,
            stepSeconds = stepSec
        )
        viewModel.seekBy(if (isForward) stepMs else -stepMs)
        currentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        seekBadgeSeq++
        seekBadge = SeekBadgeState(
            isForward = isForward,
            totalSeconds = totalSeconds,
            lastTapAtMs = nowMs,
            tapXFraction = (offsetX / width.coerceAtLeast(1f)).coerceIn(0f, 1f),
            tapYFraction = (offsetY / height.coerceAtLeast(1f)).coerceIn(0.15f, 0.85f),
            token = seekBadgeSeq
        )
        interactionTick++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = false
                    setShutterBackgroundColor(AndroidColor.BLACK)
                    applySubtitleStyle(subtitleView, uiState.subtitleStyle)
                    lastAppliedSubtitleStyle[0] = uiState.subtitleStyle
                    player = exoPlayer
                    playerViewHolder[0] = this
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                val targetResize = when (uiState.resizeMode) {
                    PlayerResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    PlayerResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    PlayerResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
                if (view.resizeMode != targetResize) {
                    view.resizeMode = targetResize
                }
                if (lastAppliedSubtitleStyle[0] != uiState.subtitleStyle) {
                    applySubtitleStyle(view.subtitleView, uiState.subtitleStyle)
                    lastAppliedSubtitleStyle[0] = uiState.subtitleStyle
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // All touch handlers & overlays are hidden while in PiP
        if (!isInPip) {
            // Unified gesture layer below controls overlay:
            // 1) awaitEachGesture handles 2+ finger pinch, horizontal seek, and left/right vertical gauges
            // 2) detectTapGestures handles single-tap, cumulative double-tap seek, and hold-to-boost 2x
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (currentIsLocked || currentUiState.errorMessage != null) {
                                return@awaitEachGesture
                            }

                            val touchSlop = viewConfiguration.touchSlop
                            var mode = ActiveTouchGesture.NONE
                            var lockX = down.position.x
                            var lastY = down.position.y

                            var seekStartPositionMs = 0L
                            var seekDurationMs = 0L
                            var seekTargetMs = 0L
                            var seekCanceled = false

                            var pinchInitialSpan = 0f
                            var pinchPointerId1 = down.id
                            var pinchPointerId2 = down.id
                            var pinchCommitted = false

                            var maxVol = 1
                            var lastAppliedVol = -1

                            var boostAnchorX: Float? = null
                            var lastBoostSpeed = 2.0f
                            var holdBoostCaptured = false

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val pressed = event.changes.filter { it.pressed }
                                    if (pressed.isEmpty()) break

                                    // Multi-touch pinch takes priority immediately when 2+ fingers are down
                                    if (pressed.size >= 2) {
                                        if (mode != ActiveTouchGesture.PINCH) {
                                            // Cancel any in-progress single-finger drag or hold-boost cleanly
                                            if (holdBoostCaptured) {
                                                boostAnchorX = null
                                                holdBoostCaptured = false
                                                holdBoostClaimed[0] = false
                                                speedBoostActiveRef[0] = false
                                                isSpeedBoostVisible = false
                                                viewModel.endSpeedBoost()
                                            }
                                            if (mode == ActiveTouchGesture.HORIZONTAL_SEEK) {
                                                seekCanceled = true
                                                horizontalSeekPreview = null
                                                isGestureSeeking = false
                                            } else if (
                                                mode == ActiveTouchGesture.VERTICAL_LEFT_BRIGHTNESS ||
                                                mode == ActiveTouchGesture.VERTICAL_RIGHT_VOLUME
                                            ) {
                                                isDraggingLevel = false
                                            }
                                            mode = ActiveTouchGesture.PINCH
                                            pinchPointerId1 = pressed[0].id
                                            pinchPointerId2 = pressed[1].id
                                            pinchInitialSpan = (pressed[0].position - pressed[1].position).getDistance()
                                            pinchCommitted = false
                                        } else {
                                            val p1 = pressed.firstOrNull { it.id == pinchPointerId1 }
                                            val p2 = pressed.firstOrNull { it.id == pinchPointerId2 }
                                            if (p1 != null && p2 != null) {
                                                val currentSpan = (p1.position - p2.position).getDistance()
                                                if (pinchInitialSpan < MIN_PINCH_INITIAL_SPAN_PX) {
                                                    pinchInitialSpan = currentSpan
                                                } else if (!pinchCommitted) {
                                                    val zoomRatio = currentSpan / pinchInitialSpan
                                                    if (zoomRatio > PINCH_ZOOM_IN_THRESHOLD) {
                                                        setPlayerResizeMode(viewModel, PlayerResizeMode.ZOOM)
                                                        currentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        zoomPillSeq++
                                                        zoomPill = ZoomPillState(
                                                            label = "Масштаб: ${PlayerResizeMode.ZOOM.label}",
                                                            token = zoomPillSeq
                                                        )
                                                        pinchCommitted = true
                                                        interactionTick++
                                                    } else if (zoomRatio < PINCH_ZOOM_OUT_THRESHOLD) {
                                                        setPlayerResizeMode(viewModel, PlayerResizeMode.FIT)
                                                        currentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        zoomPillSeq++
                                                        zoomPill = ZoomPillState(
                                                            label = "Масштаб: ${PlayerResizeMode.FIT.label}",
                                                            token = zoomPillSeq
                                                        )
                                                        pinchCommitted = true
                                                        interactionTick++
                                                    }
                                                }
                                            } else {
                                                // Re-anchor span when one of the tracked fingers changes
                                                pinchPointerId1 = pressed[0].id
                                                pinchPointerId2 = pressed[1].id
                                                pinchInitialSpan = (pressed[0].position - pressed[1].position).getDistance()
                                            }
                                        }
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }

                                    // Stay consumed after a pinch until the last finger lifts
                                    if (mode == ActiveTouchGesture.PINCH) {
                                        event.changes.forEach { it.consume() }
                                        continue
                                    }

                                    val primary = pressed.firstOrNull { it.id == down.id } ?: pressed[0]

                                    // Telegram hold-slide: when hold-to-boost is active, slide horizontally to adjust speed
                                    if ((currentIsSpeedBoostVisible || speedBoostActiveRef[0]) && mode == ActiveTouchGesture.NONE) {
                                        val anchor = boostAnchorX ?: primary.position.x.also {
                                            boostAnchorX = it
                                            lastBoostSpeed = 2.0f
                                            holdBoostCaptured = true
                                            holdBoostClaimed[0] = true
                                        }
                                        val targetSpeed = computeHoldSlideSpeed(
                                            anchorSpeed = 2.0f,
                                            dragDxPx = primary.position.x - anchor,
                                            pxPerStep = boostStepPx
                                        )
                                        if (abs(targetSpeed - lastBoostSpeed) >= 0.01f) {
                                            lastBoostSpeed = targetSpeed
                                            viewModel.updateSpeedBoost(targetSpeed)
                                            currentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            primary.consume()
                                        }
                                        continue
                                    } else if (holdBoostCaptured) {
                                        // Hold-boost was canceled externally (e.g., screen lock); finish cleanly
                                        boostAnchorX = null
                                        holdBoostCaptured = false
                                        holdBoostClaimed[0] = false
                                        break
                                    }
                                    if (mode == ActiveTouchGesture.NONE) {
                                        val totalDx = primary.position.x - down.position.x
                                        val totalDy = primary.position.y - down.position.y
                                        if (hypot(totalDx, totalDy) > touchSlop) {
                                            val absDx = abs(totalDx)
                                            val absDy = abs(totalDy)
                                            if (absDx > absDy * 1.15f) {
                                                val duration = currentUiState.durationMs
                                                if (duration > 0L) {
                                                    mode = ActiveTouchGesture.HORIZONTAL_SEEK
                                                    lockX = primary.position.x
                                                    seekStartPositionMs = viewModel.player.value
                                                        ?.currentPosition
                                                        ?.coerceIn(0L, duration)
                                                        ?: currentUiState.positionMs.coerceIn(0L, duration)
                                                    seekDurationMs = duration
                                                    seekTargetMs = seekStartPositionMs
                                                    seekCanceled = false
                                                    isGestureSeeking = true
                                                    viewModel.ensureThumbnailsLoaded()
                                                    horizontalSeekPreview = HorizontalSeekPreviewState(
                                                        targetMs = seekTargetMs,
                                                        deltaMs = 0L,
                                                        durationMs = seekDurationMs
                                                    )
                                                    primary.consume()
                                                } else {
                                                    // Cannot scrub without known duration; let gesture finish
                                                    return@awaitEachGesture
                                                }
                                            } else {
                                                val h = size.height.toFloat()
                                                if (down.position.y < edgeExclusionPx || down.position.y > h - edgeExclusionPx) {
                                                    return@awaitEachGesture
                                                }
                                                lastY = primary.position.y
                                                if (down.position.x < size.width / 2f) {
                                                    mode = ActiveTouchGesture.VERTICAL_LEFT_BRIGHTNESS
                                                    currentBrightness = readCurrentWindowBrightness(activity, context)
                                                    val percent = (currentBrightness * 100f).roundToInt().coerceIn(1, 100)
                                                    levelGauge = LevelGaugeState(
                                                        side = GestureSide.LEFT,
                                                        fraction = currentBrightness,
                                                        percent = percent
                                                    )
                                                } else {
                                                    mode = ActiveTouchGesture.VERTICAL_RIGHT_VOLUME
                                                    maxVol = audioManager
                                                        .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                                        .coerceAtLeast(1)
                                                    val initialVol = audioManager
                                                        .getStreamVolume(AudioManager.STREAM_MUSIC)
                                                    volumeAccumulator = initialVol.toFloat()
                                                    lastAppliedVol = initialVol
                                                    val percent = ((initialVol.toFloat() / maxVol) * 100f)
                                                        .roundToInt()
                                                        .coerceIn(0, 100)
                                                    levelGauge = LevelGaugeState(
                                                        side = GestureSide.RIGHT,
                                                        fraction = (initialVol.toFloat() / maxVol).coerceIn(0f, 1f),
                                                        percent = percent,
                                                        isMuted = initialVol == 0
                                                    )
                                                }
                                                isDraggingLevel = true
                                                primary.consume()
                                            }
                                        }
                                    } else {
                                        when (mode) {
                                            ActiveTouchGesture.HORIZONTAL_SEEK -> {
                                                primary.consume()
                                                seekTargetMs = computeHorizontalSeekTargetMs(
                                                    startPositionMs = seekStartPositionMs,
                                                    dragDeltaPx = primary.position.x - lockX,
                                                    containerWidthPx = size.width.toFloat(),
                                                    durationMs = seekDurationMs
                                                )
                                                horizontalSeekPreview = HorizontalSeekPreviewState(
                                                    targetMs = seekTargetMs,
                                                    deltaMs = seekTargetMs - seekStartPositionMs,
                                                    durationMs = seekDurationMs
                                                )
                                                interactionTick++
                                            }
                                            ActiveTouchGesture.VERTICAL_LEFT_BRIGHTNESS -> {
                                                primary.consume()
                                                val dy = primary.position.y - lastY
                                                lastY = primary.position.y
                                                val height = size.height.toFloat().coerceAtLeast(1f)
                                                val deltaFraction = -dy / (height * 0.65f)
                                                currentBrightness = (currentBrightness + deltaFraction)
                                                    .coerceIn(0.01f, 1.0f)
                                                applyWindowBrightness(activity, currentBrightness)
                                                val percent = (currentBrightness * 100f).roundToInt().coerceIn(1, 100)
                                                levelGauge = LevelGaugeState(
                                                    side = GestureSide.LEFT,
                                                    fraction = currentBrightness,
                                                    percent = percent
                                                )
                                            }
                                            ActiveTouchGesture.VERTICAL_RIGHT_VOLUME -> {
                                                primary.consume()
                                                val dy = primary.position.y - lastY
                                                lastY = primary.position.y
                                                val height = size.height.toFloat().coerceAtLeast(1f)
                                                val deltaFraction = -dy / (height * 0.65f)
                                                volumeAccumulator = (volumeAccumulator + deltaFraction * maxVol)
                                                    .coerceIn(0f, maxVol.toFloat())
                                                val targetVol = volumeAccumulator.roundToInt().coerceIn(0, maxVol)
                                                if (targetVol != lastAppliedVol) {
                                                    audioManager.setStreamVolume(
                                                        AudioManager.STREAM_MUSIC,
                                                        targetVol,
                                                        0
                                                    )
                                                    lastAppliedVol = targetVol
                                                }
                                                val percent = ((targetVol.toFloat() / maxVol) * 100f)
                                                    .roundToInt()
                                                    .coerceIn(0, 100)
                                                levelGauge = LevelGaugeState(
                                                    side = GestureSide.RIGHT,
                                                    fraction = (volumeAccumulator / maxVol.toFloat()).coerceIn(0f, 1f),
                                                    percent = percent,
                                                    isMuted = targetVol == 0
                                                )
                                            }
                                            else -> Unit
                                        }
                                    }
                                }

                                if (mode == ActiveTouchGesture.HORIZONTAL_SEEK && !seekCanceled) {
                                    viewModel.seekTo(seekTargetMs)
                                    interactionTick++
                                }
                            } finally {
                                boostAnchorX = null
                                if (holdBoostCaptured) {
                                    holdBoostCaptured = false
                                    holdBoostClaimed[0] = false
                                    speedBoostActiveRef[0] = false
                                    isSpeedBoostVisible = false
                                    viewModel.endSpeedBoost()
                                }
                                if (mode == ActiveTouchGesture.HORIZONTAL_SEEK) {
                                    horizontalSeekPreview = null
                                    isGestureSeeking = false
                                }
                                if (
                                    mode == ActiveTouchGesture.VERTICAL_LEFT_BRIGHTNESS ||
                                    mode == ActiveTouchGesture.VERTICAL_RIGHT_VOLUME
                                ) {
                                    isDraggingLevel = false
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        var speedBoostActive = false
                        detectTapGestures(
                            onTap = { offset ->
                                if (currentUiState.errorMessage != null) return@detectTapGestures
                                if (currentIsLocked) {
                                    unlockButtonVisible = !currentUnlockVisible
                                    unlockTick++
                                    return@detectTapGestures
                                }
                                // Continue YouTube/MX-style cumulative seeking on single taps within window
                                val activeBadge = currentSeekBadge
                                val nowMs = SystemClock.elapsedRealtime()
                                val third = size.width / 3f
                                val tappedForward = when {
                                    offset.x < third -> false
                                    offset.x > third * 2f -> true
                                    else -> null
                                }
                                if (
                                    activeBadge != null &&
                                    tappedForward != null &&
                                    tappedForward == activeBadge.isForward &&
                                    (nowMs - activeBadge.lastTapAtMs) in 0L..DOUBLE_TAP_ACCUMULATE_WINDOW_MS
                                ) {
                                    triggerSeekAccumulation(
                                        isForward = tappedForward,
                                        offsetX = offset.x,
                                        offsetY = offset.y,
                                        width = size.width.toFloat(),
                                        height = size.height.toFloat()
                                    )
                                } else {
                                    controlsVisible = !currentControlsVisible
                                    interactionTick++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (currentIsLocked || currentUiState.errorMessage != null) {
                                    return@detectTapGestures
                                }
                                val third = size.width / 3f
                                when {
                                    offset.x < third -> {
                                        triggerSeekAccumulation(
                                            isForward = false,
                                            offsetX = offset.x,
                                            offsetY = offset.y,
                                            width = size.width.toFloat(),
                                            height = size.height.toFloat()
                                        )
                                    }
                                    offset.x > third * 2f -> {
                                        triggerSeekAccumulation(
                                            isForward = true,
                                            offsetX = offset.x,
                                            offsetY = offset.y,
                                            width = size.width.toFloat(),
                                            height = size.height.toFloat()
                                        )
                                    }
                                    else -> {
                                        viewModel.togglePlayPause()
                                        interactionTick++
                                    }
                                }
                            },
                            onLongPress = {
                                if (
                                    !currentIsLocked &&
                                    currentUiState.isPlaying &&
                                    currentUiState.errorMessage == null
                                ) {
                                    speedBoostActive = true
                                    speedBoostActiveRef[0] = true
                                    holdBoostClaimed[0] = false
                                    isSpeedBoostVisible = true
                                    viewModel.startSpeedBoost()
                                }
                            },
                            onPress = {
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    if (speedBoostActive) {
                                        speedBoostActive = false
                                        if (!holdBoostClaimed[0]) {
                                            speedBoostActiveRef[0] = false
                                            isSpeedBoostVisible = false
                                            viewModel.endSpeedBoost()
                                        }
                                    }
                                }
                            }
                        )
                    }
            )

            // Subtle buffering spinner when overlay is hidden
            if (
                (uiState.isBuffering || uiState.isSwitchingSource) &&
                (!controlsVisible || isLocked) &&
                uiState.errorMessage == null &&
                !uiState.isLoadingNext &&
                horizontalSeekPreview == null
            ) {
                CircularProgressIndicator(
                    color = accent,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(42.dp)
                        .align(Alignment.Center)
                )
            }

            // Cumulative YouTube/MX-style double-tap radial ripple arc overlay + animated chevrons
            val activeSeekBadge = seekBadge
            if (activeSeekBadge != null) {
                DoubleTapSeekRippleOverlay(
                    state = activeSeekBadge,
                    accent = accent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Centered horizontal drag scrub preview card
            val seekPreview = horizontalSeekPreview
            AnimatedVisibility(
                visible = seekPreview != null,
                enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.92f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.95f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                if (seekPreview != null) {
                    val spriteVersion = uiState.thumbnailSpriteVersion
                    val previewFrame = remember(
                        seekPreview.targetMs / 500L,
                        spriteVersion,
                        uiState.hasThumbnails
                    ) {
                        viewModel.findThumbnailPreview(seekPreview.targetMs)
                    }
                    HorizontalSeekPreviewCard(
                        preview = seekPreview,
                        thumbnailFrame = previewFrame,
                        accent = accent,
                        surfaceColor = surfaceColor,
                        borderColor = borderColor,
                        textPrimaryColor = textPrimaryColor,
                        textSecondaryColor = textSecondaryColor
                    )
                }
            }

            // Left edge vertical brightness gauge bar
            AnimatedVisibility(
                visible = levelGauge?.side == GestureSide.LEFT,
                enter = fadeIn(tween(120)) + slideInHorizontally(tween(160)) { -it / 2 },
                exit = fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 2 },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .displayCutoutPadding()
                    .padding(start = 24.dp)
            ) {
                val gauge = levelGauge
                if (gauge != null && gauge.side == GestureSide.LEFT) {
                    VerticalLevelGauge(
                        icon = Icons.Rounded.BrightnessMedium,
                        fraction = gauge.fraction,
                        percent = gauge.percent,
                        accent = accent,
                        surfaceColor = surfaceColor,
                        borderColor = borderColor,
                        textPrimaryColor = textPrimaryColor
                    )
                }
            }

            // Right edge vertical volume gauge bar
            AnimatedVisibility(
                visible = levelGauge?.side == GestureSide.RIGHT,
                enter = fadeIn(tween(120)) + slideInHorizontally(tween(160)) { it / 2 },
                exit = fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { it / 2 },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .displayCutoutPadding()
                    .padding(end = 24.dp)
            ) {
                val gauge = levelGauge
                if (gauge != null && gauge.side == GestureSide.RIGHT) {
                    VerticalLevelGauge(
                        icon = if (gauge.isMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        fraction = gauge.fraction,
                        percent = gauge.percent,
                        accent = accent,
                        surfaceColor = surfaceColor,
                        borderColor = borderColor,
                        textPrimaryColor = textPrimaryColor
                    )
                }
            }

            // Hold-to-boost 2× speed pill
            AnimatedVisibility(
                visible = isSpeedBoostVisible,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
            ) {
                HoldBoostSpeedPill(
                    speed = uiState.playbackSpeed,
                    accent = accent,
                    surfaceColor = surfaceColor,
                    borderColor = borderColor,
                    textColor = textPrimaryColor,
                    textSecondaryColor = textSecondaryColor
                )
            }

            // Pinch-to-zoom feedback pill
            val activeZoomPill = zoomPill
            AnimatedVisibility(
                visible = activeZoomPill != null && !isSpeedBoostVisible,
                enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.9f),
                exit = fadeOut(tween(180)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 56.dp)
            ) {
                activeZoomPill?.let { pill ->
                    FloatingPill(
                        icon = Icons.Rounded.AspectRatio,
                        text = pill.label,
                        iconTint = accent,
                        surfaceColor = surfaceColor,
                        borderColor = borderColor,
                        textColor = textPrimaryColor
                    )
                }
            }

            // Transient status pill (voice switch, sleep timer, orientation toggle, non-fatal error)
            AnimatedVisibility(
                visible = uiState.statusMessage != null && !isSpeedBoostVisible && activeZoomPill == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = if (isLocked && unlockButtonVisible) 72.dp else 58.dp)
            ) {
                uiState.statusMessage?.let { message ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(surfaceColor.copy(alpha = 0.88f))
                            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = message,
                            color = textPrimaryColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Screen lock Unlock pill button
            AnimatedVisibility(
                visible = isLocked && unlockButtonVisible && uiState.errorMessage == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(surfaceColor.copy(alpha = 0.92f))
                        .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(28.dp))
                        .clickable {
                            isLocked = false
                            unlockButtonVisible = false
                            controlsVisible = true
                            interactionTick++
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Разблокировать",
                        color = textPrimaryColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Main player controls overlay
            PlayerControlsOverlay(
                visible = controlsVisible && !isLocked && uiState.errorMessage == null,
                uiState = uiState,
                supportsPip = supportsPip,
                onBack = onBack,
                onEnterPip = onEnterPip,
                onToggleLock = {
                    isLocked = true
                    controlsVisible = false
                    activeSheetTab = null
                    isScrubbing = false
                    isGestureSeeking = false
                    horizontalSeekPreview = null
                    unlockButtonVisible = true
                    unlockTick++
                    speedBoostActiveRef[0] = false
                    holdBoostClaimed[0] = false
                    viewModel.endSpeedBoost()
                    isSpeedBoostVisible = false
                },
                onToggleOrientation = onToggleOrientation,
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSeekBackward = {
                    viewModel.seekBy(-(uiState.seekStepSeconds.coerceIn(5, 30) * 1_000L))
                },
                onSeekForward = {
                    viewModel.seekBy(uiState.seekStepSeconds.coerceIn(5, 30) * 1_000L)
                },
                onSkipOpening = { viewModel.seekBy(SKIP_OPENING_MS) },
                onSeekTo = { target -> viewModel.seekTo(target) },
                onScrubStart = { viewModel.ensureThumbnailsLoaded() },
                onScrubbingChange = { scrubbing -> isScrubbing = scrubbing },
                onThumbnailLookup = { posMs -> viewModel.findThumbnailPreview(posMs) },
                onOpenQualitySheet = { activeSheetTab = TrackSheetTab.QUALITY },
                onOpenVoicesSheet = { activeSheetTab = TrackSheetTab.VOICES },
                onOpenEpisodesSheet = { activeSheetTab = TrackSheetTab.EPISODES },
                onOpenSubtitlesSheet = { activeSheetTab = TrackSheetTab.SUBTITLES },
                onOpenSpeedSheet = { activeSheetTab = TrackSheetTab.SPEED },
                onOpenSleepSheet = { activeSheetTab = TrackSheetTab.SLEEP },
                onCycleResizeMode = { viewModel.cycleResizeMode() },
                onPlayNext = { viewModel.playNextEpisode() },
                onInteraction = { interactionTick++ }
            )

            // Next episode countdown card
            val countdown = uiState.nextCountdownSec
            if (countdown != null && uiState.errorMessage == null) {
                NextEpisodeCountdownCard(
                    secondsRemaining = countdown,
                    onCancel = { viewModel.cancelNextEpisodeCountdown() },
                    onPlayNow = { viewModel.playNextEpisode() },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(
                            end = 20.dp,
                            bottom = if (controlsVisible && !isLocked) 114.dp else 24.dp
                        )
                )
            }

            // Loading next episode indicator
            if (uiState.isLoadingNext) {
                LoadingNextBanner(
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Error overlay with Retry button
            val errorMessage = uiState.errorMessage
            if (errorMessage != null) {
                PlayerErrorOverlay(
                    message = errorMessage,
                    onRetry = { viewModel.retry() },
                    onBack = onBack
                )
            }

            // Track / Quality / Voice / Episodes / Subtitles / Speed / Sleep bottom sheet
            val sheetTab = activeSheetTab
            if (sheetTab != null) {
                PlaybackTrackSheet(
                    selectedTab = sheetTab,
                    onSelectTab = { activeSheetTab = it },
                    qualities = uiState.qualities,
                    currentQuality = uiState.currentQuality,
                    onSelectQuality = { viewModel.switchQuality(it) },
                    voices = uiState.voices,
                    currentVoiceId = uiState.currentVoiceId,
                    currentVoiceCamrip = uiState.currentVoiceCamrip,
                    currentVoiceAds = uiState.currentVoiceAds,
                    currentVoiceDirector = uiState.currentVoiceDirector,
                    onSelectVoice = { viewModel.switchVoice(it) },
                    seasons = uiState.seasons,
                    currentSeason = uiState.currentSeason,
                    currentEpisode = uiState.currentEpisode,
                    onSelectOnlineEpisode = { sId, epId ->
                        viewModel.selectOnlineEpisode(sId, epId)
                    },
                    isLocalFile = uiState.isLocalFile,
                    offlinePlaylist = uiState.offlinePlaylist,
                    currentOfflineTaskId = uiState.currentOfflineTaskId,
                    onSelectOfflineEpisode = { ref ->
                        viewModel.selectOfflineEpisode(ref)
                    },
                    subtitles = uiState.subtitles,
                    selectedSubtitleUrl = uiState.selectedSubtitleUrl,
                    onSelectSubtitle = { viewModel.selectSubtitle(it) },
                    subtitleStyle = uiState.subtitleStyle,
                    onUpdateSubtitleStyle = { scale, opacity ->
                        viewModel.updateSubtitleStyle(textScale = scale, bgOpacity = opacity)
                    },
                    playbackSpeed = uiState.playbackSpeed,
                    onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
                    sleepTimerMode = uiState.sleepTimerMode,
                    sleepTimerRemainingSec = uiState.sleepTimerRemainingSec,
                    onSelectSleepTimer = { viewModel.setSleepTimer(it) },
                    onDismiss = {
                        activeSheetTab = null
                        interactionTick++
                    }
                )
            }
        }
    }
}

@Composable
private fun DoubleTapSeekRippleOverlay(
    state: SeekBadgeState,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val rippleProgress = remember { Animatable(0f) }
    LaunchedEffect(state.token) {
        rippleProgress.snapTo(0f)
        rippleProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "doubleTapChevrons")
    val chevronPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chevronPhase"
    )

    val isForward = state.isForward
    val label = if (isForward) "+${state.totalSeconds} с" else "-${state.totalSeconds} с"

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.46f)
                .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val p = rippleProgress.value
                val arcAlpha = (1f - p * 0.45f).coerceIn(0f, 1f)

                // Soft parabolic half-pill overlay anchored to screen edge
                val arcPath = Path().apply {
                    if (isForward) {
                        moveTo(w, 0f)
                        lineTo(w * 0.36f, 0f)
                        quadraticTo(-w * 0.08f, h * 0.5f, w * 0.36f, h)
                        lineTo(w, h)
                        close()
                    } else {
                        moveTo(0f, 0f)
                        lineTo(w * 0.64f, 0f)
                        quadraticTo(w * 1.08f, h * 0.5f, w * 0.64f, h)
                        lineTo(0f, h)
                        close()
                    }
                }
                drawPath(
                    path = arcPath,
                    brush = Brush.horizontalGradient(
                        colors = if (isForward) {
                            listOf(
                                Color.White.copy(alpha = 0.06f * arcAlpha),
                                Color.White.copy(alpha = 0.16f * arcAlpha)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.16f * arcAlpha),
                                Color.White.copy(alpha = 0.06f * arcAlpha)
                            )
                        }
                    )
                )

                // Expanding radial ripple circle centered near tap point
                val rippleCenterX = if (isForward) {
                    w * 0.62f
                } else {
                    w * 0.38f
                }
                val rippleCenterY = (h * state.tapYFraction).coerceIn(h * 0.2f, h * 0.8f)
                val maxRadius = hypot(w, h) * 0.65f
                val circleAlpha = (1f - p).coerceIn(0f, 1f)
                drawCircle(
                    color = accent.copy(alpha = 0.18f * circleAlpha),
                    radius = maxRadius * (0.18f + 0.82f * p),
                    center = Offset(rippleCenterX, rippleCenterY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f * circleAlpha),
                    radius = maxRadius * (0.12f + 0.68f * p),
                    center = Offset(rippleCenterX, rippleCenterY)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-4).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val chevronOrder = if (isForward) listOf(0, 1, 2) else listOf(2, 1, 0)
                    chevronOrder.forEach { orderIdx ->
                        val distance = abs(chevronPhase * 3f - orderIdx).coerceAtMost(
                            3f - abs(chevronPhase * 3f - orderIdx)
                        )
                        val alpha = (1f - (distance / 1.4f)).coerceIn(0.22f, 1f)
                        Canvas(modifier = Modifier.size(width = 18.dp, height = 22.dp)) {
                            val strokeW = 2.8.dp.toPx()
                            val path = Path().apply {
                                if (isForward) {
                                    moveTo(size.width * 0.25f, size.height * 0.15f)
                                    lineTo(size.width * 0.78f, size.height * 0.5f)
                                    lineTo(size.width * 0.25f, size.height * 0.85f)
                                } else {
                                    moveTo(size.width * 0.75f, size.height * 0.15f)
                                    lineTo(size.width * 0.22f, size.height * 0.5f)
                                    lineTo(size.width * 0.75f, size.height * 0.85f)
                                }
                            }
                            drawPath(
                                path = path,
                                color = Color.White.copy(alpha = alpha),
                                style = Stroke(
                                    width = strokeW,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }
                }
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VerticalLevelGauge(
    icon: ImageVector,
    fraction: Float,
    percent: Int,
    accent: Color,
    surfaceColor: Color,
    borderColor: Color,
    textPrimaryColor: Color
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "verticalLevelGauge"
    )
    Column(
        modifier = Modifier
            .width(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(surfaceColor.copy(alpha = 0.88f))
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "$percent%",
            color = textPrimaryColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(126.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.2f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedFraction)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accent)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (animatedFraction > 0.01f) accent else textPrimaryColor.copy(alpha = 0.7f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun HorizontalSeekPreviewCard(
    preview: HorizontalSeekPreviewState,
    thumbnailFrame: ThumbnailPreviewFrame?,
    accent: Color,
    surfaceColor: Color,
    borderColor: Color,
    textPrimaryColor: Color,
    textSecondaryColor: Color
) {
    val progress = if (preview.durationMs > 0L) {
        (preview.targetMs.toFloat() / preview.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val deltaText = formatSignedDeltaSec(preview.deltaMs)
    val deltaColor = if (preview.deltaMs == 0L) textSecondaryColor else accent

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceColor.copy(alpha = 0.92f))
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(if (thumbnailFrame != null) 8.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (thumbnailFrame != null) {
            val imageBitmap = remember(thumbnailFrame.bitmap) { thumbnailFrame.bitmap.asImageBitmap() }
            val aspect = if (thumbnailFrame.sourceRect.height() > 0 && thumbnailFrame.sourceRect.width() > 0) {
                (thumbnailFrame.sourceRect.width().toFloat() / thumbnailFrame.sourceRect.height().toFloat())
                    .coerceIn(1.2f, 2.2f)
            } else {
                16f / 9f
            }
            val thumbWidth = 176.dp
            val thumbHeight = (thumbWidth / aspect).coerceIn(80.dp, 118.dp)
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset(thumbnailFrame.sourceRect.left, thumbnailFrame.sourceRect.top),
                        srcSize = IntSize(
                            thumbnailFrame.sourceRect.width().coerceAtLeast(1),
                            thumbnailFrame.sourceRect.height().coerceAtLeast(1)
                        ),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(
                            size.width.roundToInt().coerceAtLeast(1),
                            size.height.roundToInt().coerceAtLeast(1)
                        )
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = formatTimeMs(preview.targetMs),
                color = textPrimaryColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = deltaText,
                color = deltaColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        // Compact seek position indicator bar
        Box(
            modifier = Modifier
                .width(if (thumbnailFrame != null) 176.dp else 132.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun FloatingPill(
    icon: ImageVector,
    text: String,
    iconTint: Color,
    surfaceColor: Color,
    borderColor: Color,
    textColor: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(surfaceColor.copy(alpha = 0.88f))
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun HoldBoostSpeedPill(
    speed: Float,
    accent: Color,
    surfaceColor: Color,
    borderColor: Color,
    textColor: Color,
    textSecondaryColor: Color
) {
    val clampedSpeed = speed.coerceIn(HOLD_BOOST_MIN_SPEED, HOLD_BOOST_MAX_SPEED)
    val rawProgress = (clampedSpeed - HOLD_BOOST_MIN_SPEED) /
        (HOLD_BOOST_MAX_SPEED - HOLD_BOOST_MIN_SPEED)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "holdBoostScaleProgress"
    )
    val isShiftedFromDefault = abs(clampedSpeed - 2.0f) >= 0.05f
    val pillBorder = if (isShiftedFromDefault) accent.copy(alpha = 0.55f) else borderColor

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(surfaceColor.copy(alpha = 0.90f))
            .border(1.dp, pillBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "◀ ${formatPlaybackSpeed(clampedSpeed)} ▶",
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "1.25×",
                color = textSecondaryColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
            Canvas(
                modifier = Modifier
                    .width(96.dp)
                    .height(10.dp)
            ) {
                val trackY = size.height / 2f
                val trackStart = 4.dp.toPx()
                val trackEnd = size.width - 4.dp.toPx()
                val trackWidth = (trackEnd - trackStart).coerceAtLeast(1f)
                val stepCount = 7 // 1.25..3.0 in 0.25 increments -> 8 ticks, 7 intervals

                drawLine(
                    color = Color.White.copy(alpha = 0.2f),
                    start = Offset(trackStart, trackY),
                    end = Offset(trackEnd, trackY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val thumbX = trackStart + trackWidth * animatedProgress
                drawLine(
                    color = accent,
                    start = Offset(trackStart, trackY),
                    end = Offset(thumbX, trackY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                for (i in 0..stepCount) {
                    val tickX = trackStart + (trackWidth * i / stepCount)
                    val isAnchor = i == 3 // 2.0×
                    val reached = tickX <= thumbX + 0.5f
                    drawCircle(
                        color = when {
                            isAnchor && !reached -> Color.White.copy(alpha = 0.65f)
                            reached -> Color.White.copy(alpha = 0.85f)
                            else -> Color.White.copy(alpha = 0.28f)
                        },
                        radius = if (isAnchor) 2.dp.toPx() else 1.2.dp.toPx(),
                        center = Offset(tickX, trackY)
                    )
                }

                drawCircle(
                    color = accent.copy(alpha = 0.35f),
                    radius = 5.dp.toPx(),
                    center = Offset(thumbX, trackY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 3.2.dp.toPx(),
                    center = Offset(thumbX, trackY)
                )
            }
            Text(
                text = "3×",
                color = textSecondaryColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1
            )
        }
    }
}

private fun setPlayerResizeMode(
    viewModel: PlayerViewModel,
    target: PlayerResizeMode
) {
    var steps = 0
    while (viewModel.uiState.value.resizeMode != target && steps < PlayerResizeMode.entries.size) {
        viewModel.cycleResizeMode()
        steps++
    }
}

@OptIn(UnstableApi::class)
private fun applySubtitleStyle(subtitleView: SubtitleView?, style: SubtitleStyleSettings) {
    subtitleView ?: return
    val opacity = style.bgOpacity.coerceIn(0f, 1f)
    val bgAlpha = (opacity * 255f).roundToInt().coerceIn(0, 255)
    val bgColor = if (bgAlpha == 0) {
        AndroidColor.TRANSPARENT
    } else {
        AndroidColor.argb(bgAlpha, 14, 16, 21)
    }
    val edgeType = if (bgAlpha == 0) {
        CaptionStyleCompat.EDGE_TYPE_OUTLINE
    } else {
        CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
    }
    subtitleView.setStyle(
        CaptionStyleCompat(
            AndroidColor.WHITE,
            bgColor,
            AndroidColor.TRANSPARENT,
            edgeType,
            AndroidColor.argb(210, 0, 0, 0),
            null
        )
    )
    subtitleView.setApplyEmbeddedStyles(false)
    subtitleView.setApplyEmbeddedFontSizes(false)
    subtitleView.setFractionalTextSize(
        SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * style.textScale.coerceIn(0.7f, 1.6f)
    )
    subtitleView.setBottomPaddingFraction(style.bottomPaddingFraction)
}

private fun readInitialBrightness(activity: Activity?, context: Context): Float {
    val windowValue = activity?.window?.attributes?.screenBrightness ?: -1f
    if (windowValue in 0.01f..1.0f) return windowValue
    return runCatching {
        val sys = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        (sys / 255f).coerceIn(0.01f, 1.0f)
    }.getOrDefault(0.5f)
}

private fun readCurrentWindowBrightness(activity: Activity?, context: Context): Float {
    return readInitialBrightness(activity, context)
}

private fun applyWindowBrightness(activity: Activity?, brightness: Float) {
    val window = activity?.window ?: return
    val lp = window.attributes
    lp.screenBrightness = brightness.coerceIn(0.01f, 1.0f)
    window.attributes = lp
}

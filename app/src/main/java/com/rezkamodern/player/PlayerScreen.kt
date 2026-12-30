package com.rezkamodern.player

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.provider.Settings
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val AUTO_HIDE_DELAY_MS = 4_000L
private const val SEEK_DOUBLE_TAP_MS = 10_000L
private val IndicatorBackground = Color(0xCC171A21)
private val IndicatorBorder = Color(0xFF2A303D)
private val TextPrimary = Color(0xFFF5F6FA)
private val AccentRed = Color(0xFFE53935)

private enum class GestureSide { LEFT, RIGHT }

private data class SeekBadgeState(
    val isForward: Boolean,
    val token: Int
)

private data class LevelPillState(
    val icon: ImageVector,
    val text: String
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    isInPip: Boolean,
    supportsPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val density = LocalDensity.current
    val edgeExclusionPx = with(density) { 28.dp.toPx() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val exoPlayer by viewModel.player.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var isScrubbing by remember { mutableStateOf(false) }
    var activeSheetTab by remember { mutableStateOf<TrackSheetTab?>(null) }
    var interactionTick by remember { mutableIntStateOf(0) }

    var seekBadge by remember { mutableStateOf<SeekBadgeState?>(null) }
    var isSpeedBoostVisible by remember { mutableStateOf(false) }
    var levelPill by remember { mutableStateOf<LevelPillState?>(null) }
    var isDraggingLevel by remember { mutableStateOf(false) }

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

    val playerViewHolder = remember { arrayOfNulls<PlayerView>(1) }

    DisposableEffect(Unit) {
        onDispose {
            playerViewHolder[0]?.player = null
            playerViewHolder[0] = null
        }
    }

    // Auto-hide controls after 4 seconds while playing
    LaunchedEffect(
        controlsVisible,
        uiState.isPlaying,
        uiState.isBuffering,
        uiState.errorMessage,
        isScrubbing,
        activeSheetTab,
        isInPip,
        interactionTick
    ) {
        if (
            controlsVisible &&
            !isInPip &&
            uiState.isPlaying &&
            !uiState.isBuffering &&
            uiState.errorMessage == null &&
            !isScrubbing &&
            activeSheetTab == null
        ) {
            delay(AUTO_HIDE_DELAY_MS)
            controlsVisible = false
        }
    }

    // Hide seek feedback pill shortly after double-tap
    LaunchedEffect(seekBadge?.token) {
        if (seekBadge != null) {
            delay(750L)
            seekBadge = null
        }
    }

    // Hide brightness/volume pill shortly after drag ends
    LaunchedEffect(isDraggingLevel, levelPill) {
        if (!isDraggingLevel && levelPill != null) {
            delay(850L)
            levelPill = null
        }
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
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                AndroidColor.WHITE,
                                AndroidColor.argb(175, 14, 16, 21),
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.argb(180, 0, 0, 0),
                                null
                            )
                        )
                        setApplyEmbeddedStyles(false)
                        setApplyEmbeddedFontSizes(false)
                        setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * 1.05f)
                        setBottomPaddingFraction(0.08f)
                    }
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
            },
            modifier = Modifier.fillMaxSize()
        )

        // All touch handlers & overlays are hidden while in PiP
        if (!isInPip) {
            // Gesture layer below controls overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var activeDragSide: GestureSide? = null
                        detectVerticalDragGestures(
                            onDragStart = { startOffset ->
                                val h = size.height.toFloat()
                                if (startOffset.y < edgeExclusionPx || startOffset.y > h - edgeExclusionPx) {
                                    activeDragSide = null
                                    return@detectVerticalDragGestures
                                }
                                activeDragSide = if (startOffset.x < size.width / 2f) {
                                    currentBrightness = readCurrentWindowBrightness(activity, context)
                                    GestureSide.LEFT
                                } else {
                                    volumeAccumulator = audioManager
                                        .getStreamVolume(AudioManager.STREAM_MUSIC)
                                        .toFloat()
                                    GestureSide.RIGHT
                                }
                                isDraggingLevel = true
                            },
                            onDragEnd = {
                                activeDragSide = null
                                isDraggingLevel = false
                            },
                            onDragCancel = {
                                activeDragSide = null
                                isDraggingLevel = false
                            },
                            onVerticalDrag = { change, dragAmount ->
                                val side = activeDragSide ?: return@detectVerticalDragGestures
                                change.consume()
                                val height = size.height.toFloat().coerceAtLeast(1f)
                                val deltaFraction = -dragAmount / (height * 0.7f)

                                when (side) {
                                    GestureSide.LEFT -> {
                                        currentBrightness = (currentBrightness + deltaFraction)
                                            .coerceIn(0.01f, 1.0f)
                                        applyWindowBrightness(activity, currentBrightness)
                                        val percent = (currentBrightness * 100f).roundToInt().coerceIn(1, 100)
                                        levelPill = LevelPillState(
                                            icon = Icons.Rounded.BrightnessMedium,
                                            text = "Яркость $percent%"
                                        )
                                    }
                                    GestureSide.RIGHT -> {
                                        val maxVol = audioManager
                                            .getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                            .coerceAtLeast(1)
                                        volumeAccumulator = (volumeAccumulator + deltaFraction * maxVol)
                                            .coerceIn(0f, maxVol.toFloat())
                                        val targetVol = volumeAccumulator.roundToInt().coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(
                                            AudioManager.STREAM_MUSIC,
                                            targetVol,
                                            0
                                        )
                                        val percent = ((targetVol.toFloat() / maxVol) * 100f)
                                            .roundToInt()
                                            .coerceIn(0, 100)
                                        levelPill = LevelPillState(
                                            icon = if (targetVol == 0) {
                                                Icons.AutoMirrored.Rounded.VolumeOff
                                            } else {
                                                Icons.AutoMirrored.Rounded.VolumeUp
                                            },
                                            text = "Громкость $percent%"
                                        )
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        var speedBoostActive = false
                        var badgeSeq = 0
                        detectTapGestures(
                            onTap = {
                                if (currentUiState.errorMessage == null) {
                                    controlsVisible = !currentControlsVisible
                                    interactionTick++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (currentUiState.errorMessage != null) return@detectTapGestures
                                val third = size.width / 3f
                                when {
                                    offset.x < third -> {
                                        viewModel.seekBy(-SEEK_DOUBLE_TAP_MS)
                                        badgeSeq++
                                        seekBadge = SeekBadgeState(isForward = false, token = badgeSeq)
                                        interactionTick++
                                    }
                                    offset.x > third * 2f -> {
                                        viewModel.seekBy(SEEK_DOUBLE_TAP_MS)
                                        badgeSeq++
                                        seekBadge = SeekBadgeState(isForward = true, token = badgeSeq)
                                        interactionTick++
                                    }
                                    else -> {
                                        viewModel.togglePlayPause()
                                        interactionTick++
                                    }
                                }
                            },
                            onLongPress = {
                                if (currentUiState.isPlaying && currentUiState.errorMessage == null) {
                                    speedBoostActive = true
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
                                        isSpeedBoostVisible = false
                                        viewModel.endSpeedBoost()
                                    }
                                }
                            }
                        )
                    }
            )

            // Subtle buffering spinner when overlay is hidden
            if (uiState.isBuffering && !controlsVisible && uiState.errorMessage == null && !uiState.isLoadingNext) {
                CircularProgressIndicator(
                    color = AccentRed,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(42.dp)
                        .align(Alignment.Center)
                )
            }

            // Double-tap seek feedback pills
            AnimatedVisibility(
                visible = seekBadge?.isForward == false,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 52.dp)
            ) {
                FloatingPill(
                    icon = Icons.Rounded.Replay10,
                    text = "-10с"
                )
            }
            AnimatedVisibility(
                visible = seekBadge?.isForward == true,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 52.dp)
            ) {
                FloatingPill(
                    icon = Icons.Rounded.Forward10,
                    text = "+10с"
                )
            }

            // Hold-to-boost 2× speed pill
            AnimatedVisibility(
                visible = isSpeedBoostVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
            ) {
                FloatingPill(
                    icon = Icons.Rounded.FastForward,
                    text = "2× скорость",
                    iconTint = AccentRed
                )
            }

            // Brightness / Volume vertical drag pill
            AnimatedVisibility(
                visible = levelPill != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 56.dp)
            ) {
                levelPill?.let { pill ->
                    FloatingPill(
                        icon = pill.icon,
                        text = pill.text
                    )
                }
            }

            // Main player controls overlay
            PlayerControlsOverlay(
                visible = controlsVisible && uiState.errorMessage == null,
                uiState = uiState,
                supportsPip = supportsPip,
                onBack = onBack,
                onEnterPip = onEnterPip,
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSeekBackward = { viewModel.seekBy(-SEEK_DOUBLE_TAP_MS) },
                onSeekForward = { viewModel.seekBy(SEEK_DOUBLE_TAP_MS) },
                onSeekTo = { target -> viewModel.seekTo(target) },
                onScrubbingChange = { scrubbing -> isScrubbing = scrubbing },
                onOpenQualitySheet = { activeSheetTab = TrackSheetTab.QUALITY },
                onOpenSubtitlesSheet = { activeSheetTab = TrackSheetTab.SUBTITLES },
                onOpenSpeedSheet = { activeSheetTab = TrackSheetTab.SPEED },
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
                        .padding(end = 20.dp, bottom = if (controlsVisible) 104.dp else 24.dp)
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

            // Track / Quality / Speed bottom sheet
            val sheetTab = activeSheetTab
            if (sheetTab != null) {
                PlaybackTrackSheet(
                    selectedTab = sheetTab,
                    onSelectTab = { activeSheetTab = it },
                    qualities = uiState.qualities,
                    currentQuality = uiState.currentQuality,
                    onSelectQuality = { viewModel.switchQuality(it) },
                    subtitles = uiState.subtitles,
                    selectedSubtitleUrl = uiState.selectedSubtitleUrl,
                    onSelectSubtitle = { viewModel.selectSubtitle(it) },
                    playbackSpeed = uiState.playbackSpeed,
                    onSelectSpeed = { viewModel.setPlaybackSpeed(it) },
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
private fun FloatingPill(
    icon: ImageVector,
    text: String,
    iconTint: Color = TextPrimary
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(IndicatorBackground)
            .border(1.dp, IndicatorBorder, RoundedCornerShape(24.dp))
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
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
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

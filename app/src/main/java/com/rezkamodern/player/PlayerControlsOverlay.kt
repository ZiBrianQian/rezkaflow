package com.rezkamodern.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.ScreenLockLandscape
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rezkamodern.ui.theme.RezkaColors
import kotlin.math.abs
import kotlin.math.roundToInt

fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1_000L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

fun seekIconForStep(stepSeconds: Int, forward: Boolean): ImageVector? {
    return if (forward) {
        when (stepSeconds) {
            5 -> Icons.Rounded.Forward5
            10 -> Icons.Rounded.Forward10
            30 -> Icons.Rounded.Forward30
            else -> null
        }
    } else {
        when (stepSeconds) {
            5 -> Icons.Rounded.Replay5
            10 -> Icons.Rounded.Replay10
            30 -> Icons.Rounded.Replay30
            else -> null
        }
    }
}

@Composable
fun PlayerControlsOverlay(
    visible: Boolean,
    uiState: PlayerUiState,
    supportsPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleLock: () -> Unit,
    onToggleOrientation: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekForward: () -> Unit,
    onSkipOpening: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrubbingChange: (Boolean) -> Unit,
    onThumbnailLookup: (Long) -> ThumbnailPreviewFrame?,
    onOpenQualitySheet: () -> Unit,
    onOpenVoicesSheet: () -> Unit,
    onOpenEpisodesSheet: () -> Unit,
    onOpenSubtitlesSheet: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenSleepSheet: () -> Unit,
    onCycleResizeMode: () -> Unit,
    onPlayNext: () -> Unit,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val accent = RezkaColors.AccentRed
    val textPrimary = RezkaColors.TextPrimary
    val textSecondary = RezkaColors.TextSecondary
    val borderDark = RezkaColors.Border
    val seekStepSec = uiState.seekStepSeconds.coerceIn(5, 30)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(180)),
        exit = fadeOut(animationSpec = tween(220)),
        modifier = modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Top dark scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.80f),
                                Color.Transparent
                            )
                        )
                    )
            )
            // Bottom dark scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.86f)
                            )
                        )
                    )
            )

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        onInteraction()
                        onBack()
                    }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = textPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = uiState.title,
                        color = textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.subtitleHeader.isNotBlank()) {
                        Text(
                            text = uiState.subtitleHeader,
                            color = textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (uiState.sleepTimerMode != SleepTimerMode.OFF) {
                    val sleepBadgeText = when {
                        uiState.sleepTimerMode == SleepTimerMode.END_OF_EPISODE -> "Конец серии"
                        uiState.sleepTimerRemainingSec != null ->
                            formatTimeMs(uiState.sleepTimerRemainingSec * 1_000L)
                        else -> uiState.sleepTimerMode.label
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .clickable {
                                onInteraction()
                                onOpenSleepSheet()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Таймер сна",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = sleepBadgeText,
                            color = textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (uiState.isLocalFile) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .border(1.dp, borderDark, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OfflinePin,
                            contentDescription = null,
                            tint = RezkaColors.Success,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Офлайн",
                            color = textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onToggleOrientation()
                    }
                ) {
                    val orientationIcon = when (uiState.orientationMode) {
                        OrientationMode.LANDSCAPE -> Icons.Rounded.ScreenLockLandscape
                        OrientationMode.PORTRAIT -> Icons.Rounded.ScreenLockPortrait
                        OrientationMode.SENSOR -> Icons.Rounded.ScreenRotation
                    }
                    Icon(
                        imageVector = orientationIcon,
                        contentDescription = "Ориентация: ${uiState.orientationMode.label}",
                        tint = textPrimary
                    )
                }

                IconButton(
                    onClick = {
                        onInteraction()
                        onToggleLock()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = "Заблокировать экран",
                        tint = textPrimary
                    )
                }

                if (supportsPip) {
                    IconButton(
                        onClick = {
                            onInteraction()
                            onEnterPip()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Картинка в картинке",
                            tint = textPrimary
                        )
                    }
                }
            }

            // Center transport controls
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(36.dp)
            ) {
                SeekTransportButton(
                    stepSeconds = seekStepSec,
                    forward = false,
                    onClick = {
                        onInteraction()
                        onSeekBackward()
                    }
                )

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.52f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        .clickable {
                            onInteraction()
                            onTogglePlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (uiState.isBuffering || uiState.isSwitchingSource) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(36.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Пауза" else "Воспроизвести",
                            tint = textPrimary,
                            modifier = Modifier.size(42.dp)
                        )
                    }
                }

                SeekTransportButton(
                    stepSeconds = seekStepSec,
                    forward = true,
                    onClick = {
                        onInteraction()
                        onSeekForward()
                    }
                )
            }

            // Bottom bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val duration = uiState.durationMs.coerceAtLeast(0L)
                val playFraction = if (duration > 0L) {
                    (uiState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val bufferedFraction = if (duration > 0L) {
                    (uiState.bufferedMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val displayFraction = if (isScrubbing) scrubFraction else playFraction
                val displayPositionMs = if (isScrubbing && duration > 0L) {
                    (scrubFraction * duration).toLong()
                } else {
                    uiState.positionMs
                }

                // Trigger recomposition when an async sprite finishes loading
                val spriteVersion = uiState.thumbnailSpriteVersion
                val previewFrame = if (isScrubbing && duration > 0L) {
                    remember(displayPositionMs / 500L, spriteVersion, uiState.hasThumbnails) {
                        onThumbnailLookup(displayPositionMs)
                    }
                } else {
                    null
                }

                // Floating thumbnail preview card (or timestamp pill) above the seekbar while scrubbing
                if (isScrubbing && duration > 0L) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        val hasFrame = previewFrame != null
                        val cardWidth = if (hasFrame) 160.dp else 72.dp
                        val maxOffsetDp = (maxWidth - cardWidth).coerceAtLeast(0.dp)
                        val offsetX = maxOffsetDp * displayFraction

                        Box(modifier = Modifier.offset(x = offsetX)) {
                            if (previewFrame != null) {
                                ThumbnailPreviewCard(
                                    frame = previewFrame,
                                    timestampMs = displayPositionMs,
                                    cardWidth = cardWidth
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .width(cardWidth)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(RezkaColors.Surface.copy(alpha = 0.94f))
                                        .border(1.dp, borderDark, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatTimeMs(displayPositionMs),
                                        color = textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else if (uiState.nextCountdownSec == null && duration > 0L) {
                    // Dedicated +85 с Skip Opening pill positioned above the seekbar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        QuickActionPill(
                            icon = Icons.Rounded.FastForward,
                            label = "+85 с",
                            active = false,
                            onClick = {
                                onInteraction()
                                onSkipOpening()
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTimeMs(displayPositionMs),
                        color = textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = formatTimeMs(duration),
                        color = textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Buffered track + Material 3 Slider overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Track background + buffered progress bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.22f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(bufferedFraction)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.45f))
                        )
                    }

                    Slider(
                        value = displayFraction,
                        onValueChange = { value ->
                            onInteraction()
                            if (!isScrubbing) {
                                isScrubbing = true
                                onScrubStart()
                                onScrubbingChange(true)
                            }
                            scrubFraction = value
                        },
                        onValueChangeFinished = {
                            if (duration > 0L) {
                                onSeekTo((scrubFraction * duration).toLong())
                            }
                            isScrubbing = false
                            onScrubbingChange(false)
                        },
                        enabled = duration > 0L,
                        colors = SliderDefaults.colors(
                            thumbColor = accent,
                            activeTrackColor = accent,
                            inactiveTrackColor = Color.Transparent,
                            disabledThumbColor = Color.White.copy(alpha = 0.4f),
                            disabledActiveTrackColor = Color.Transparent,
                            disabledInactiveTrackColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Quick action buttons
                val showVoicesPill = !uiState.isLocalFile && uiState.voices.isNotEmpty()
                val showEpisodesPill = (!uiState.isLocalFile && uiState.seasons.isNotEmpty()) ||
                    (uiState.isLocalFile && uiState.offlinePlaylist.size >= 2)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showEpisodesPill) {
                        QuickActionPill(
                            icon = Icons.Rounded.VideoLibrary,
                            label = if (!uiState.currentEpisode.isNullOrBlank()) {
                                "Серия ${uiState.currentEpisode}"
                            } else {
                                "Серии"
                            },
                            active = false,
                            onClick = {
                                onInteraction()
                                onOpenEpisodesSheet()
                            }
                        )
                    }

                    if (showVoicesPill) {
                        QuickActionPill(
                            icon = Icons.Rounded.RecordVoiceOver,
                            label = uiState.currentVoiceName.ifBlank { "Озвучка" },
                            active = false,
                            onClick = {
                                onInteraction()
                                onOpenVoicesSheet()
                            }
                        )
                    }

                    QuickActionPill(
                        icon = Icons.Rounded.HighQuality,
                        label = uiState.currentQuality.ifBlank { "Качество" },
                        active = false,
                        onClick = {
                            onInteraction()
                            onOpenQualitySheet()
                        }
                    )

                    val activeSubLabel = uiState.selectedSubtitleUrl?.let { url ->
                        uiState.subtitles.firstOrNull { it.url == url }?.lang?.ifBlank { "Вкл" } ?: "Вкл"
                    }
                    QuickActionPill(
                        icon = Icons.Rounded.Subtitles,
                        label = activeSubLabel ?: "Субтитры",
                        active = activeSubLabel != null,
                        onClick = {
                            onInteraction()
                            onOpenSubtitlesSheet()
                        }
                    )

                    QuickActionPill(
                        icon = Icons.Rounded.Speed,
                        label = formatPlaybackSpeed(uiState.playbackSpeed),
                        active = abs(uiState.playbackSpeed - 1.0f) > 0.01f,
                        onClick = {
                            onInteraction()
                            onOpenSpeedSheet()
                        }
                    )

                    QuickActionPill(
                        icon = Icons.Rounded.Bedtime,
                        label = if (uiState.sleepTimerMode == SleepTimerMode.OFF) {
                            "Сон"
                        } else if (uiState.sleepTimerRemainingSec != null) {
                            formatTimeMs(uiState.sleepTimerRemainingSec * 1_000L)
                        } else {
                            "Конец серии"
                        },
                        active = uiState.sleepTimerMode != SleepTimerMode.OFF,
                        onClick = {
                            onInteraction()
                            onOpenSleepSheet()
                        }
                    )

                    QuickActionPill(
                        icon = Icons.Rounded.AspectRatio,
                        label = uiState.resizeMode.label,
                        active = uiState.resizeMode != PlayerResizeMode.FIT,
                        onClick = {
                            onInteraction()
                            onCycleResizeMode()
                        }
                    )

                    if (uiState.hasNextEpisode) {
                        QuickActionPill(
                            icon = Icons.Rounded.SkipNext,
                            label = "Следующая серия",
                            active = true,
                            onClick = {
                                onInteraction()
                                onPlayNext()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekTransportButton(
    stepSeconds: Int,
    forward: Boolean,
    onClick: () -> Unit
) {
    val icon = seekIconForStep(stepSeconds, forward)
    val contentDesc = if (forward) {
        "Вперёд на $stepSeconds секунд"
    } else {
        "Назад на $stepSeconds секунд"
    }
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.40f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = RezkaColors.TextPrimary,
                modifier = Modifier.size(30.dp)
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (forward) Icons.Rounded.FastForward else Icons.Rounded.Replay,
                    contentDescription = contentDesc,
                    tint = RezkaColors.TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = if (forward) "+${stepSeconds}с" else "-${stepSeconds}с",
                    color = RezkaColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ThumbnailPreviewCard(
    frame: ThumbnailPreviewFrame,
    timestampMs: Long,
    cardWidth: androidx.compose.ui.unit.Dp
) {
    val imageBitmap = remember(frame.bitmap) { frame.bitmap.asImageBitmap() }
    val aspect = if (frame.sourceRect.height() > 0 && frame.sourceRect.width() > 0) {
        (frame.sourceRect.width().toFloat() / frame.sourceRect.height().toFloat()).coerceIn(1.2f, 2.2f)
    } else {
        16f / 9f
    }
    val cardHeight = (cardWidth / aspect).coerceIn(72.dp, 108.dp)

    Box(
        modifier = Modifier
            .width(cardWidth)
            .height(cardHeight)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black)
            .border(1.5.dp, RezkaColors.Border, RoundedCornerShape(10.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(
                image = imageBitmap,
                srcOffset = IntOffset(frame.sourceRect.left, frame.sourceRect.top),
                srcSize = IntSize(frame.sourceRect.width().coerceAtLeast(1), frame.sourceRect.height().coerceAtLeast(1)),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = formatTimeMs(timestampMs),
                color = RezkaColors.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val accent = RezkaColors.AccentRed
    val background = if (active) {
        accent.copy(alpha = 0.24f)
    } else {
        Color.Black.copy(alpha = 0.45f)
    }
    val borderColor = if (active) {
        accent.copy(alpha = 0.75f)
    } else {
        Color.White.copy(alpha = 0.16f)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) accent else RezkaColors.TextPrimary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            color = RezkaColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp)
        )
    }
}

@Composable
fun NextEpisodeCountdownCard(
    secondsRemaining: Int,
    onCancel: () -> Unit,
    onPlayNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .widthIn(min = 240.dp, max = 300.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaColors.Surface.copy(alpha = 0.94f))
            .border(1.dp, RezkaColors.Border, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Следующая серия через $secondsRemaining с",
            color = RezkaColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RezkaColors.Border),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Отмена",
                    color = RezkaColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }
            Button(
                onClick = onPlayNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaColors.AccentRed,
                    contentColor = RezkaColors.TextPrimary
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Смотреть",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun LoadingNextBanner(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaColors.Surface.copy(alpha = 0.90f))
            .border(1.dp, RezkaColors.Border, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircularProgressIndicator(
            color = RezkaColors.AccentRed,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Загрузка следующей серии...",
            color = RezkaColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun PlayerErrorOverlay(
    message: String,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RezkaColors.Surface)
                .border(1.dp, RezkaColors.Border, RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = RezkaColors.AccentRed,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Ошибка воспроизведения",
                color = RezkaColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                color = RezkaColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RezkaColors.Border),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Назад",
                        color = RezkaColors.TextPrimary,
                        fontSize = 14.sp
                    )
                }
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RezkaColors.AccentRed,
                        contentColor = RezkaColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Повторить",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

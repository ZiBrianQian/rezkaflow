package com.rezkamodern.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream

enum class TrackSheetTab(val title: String) {
    QUALITY("Качество"),
    SUBTITLES("Субтитры"),
    SPEED("Скорость")
}

private val SheetBackground = Color(0xFF171A21)
private val SheetElevated = Color(0xFF202530)
private val SheetBorder = Color(0xFF2A303D)
private val AccentRed = Color(0xFFE53935)
private val GoldPremium = Color(0xFFF5B400)
private val TextPrimary = Color(0xFFF5F6FA)
private val TextSecondary = Color(0xFF9CA3B4)

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

fun formatPlaybackSpeed(speed: Float): String {
    return when {
        speed == 0.5f -> "0.5×"
        speed == 0.75f -> "0.75×"
        speed == 1.0f -> "1×"
        speed == 1.25f -> "1.25×"
        speed == 1.5f -> "1.5×"
        speed == 2.0f -> "2×"
        speed % 1f == 0f -> "${speed.toInt()}×"
        else -> "${"%.2f".format(speed).trimEnd('0').trimEnd('.')}×"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackTrackSheet(
    selectedTab: TrackSheetTab,
    onSelectTab: (TrackSheetTab) -> Unit,
    qualities: List<VideoStream>,
    currentQuality: String,
    onSelectQuality: (VideoStream) -> Unit,
    subtitles: List<SubtitleTrack>,
    selectedSubtitleUrl: String?,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    playbackSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SheetBackground,
        contentColor = TextPrimary,
        scrimColor = Color.Black.copy(alpha = 0.6f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = SheetBackground,
                contentColor = TextPrimary,
                divider = { HorizontalDivider(color = SheetBorder, thickness = 1.dp) },
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
                        height = 2.5.dp,
                        color = AccentRed
                    )
                }
            ) {
                TrackSheetTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    Tab(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = tab.title,
                                color = if (selected) TextPrimary else TextSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (selectedTab) {
                    TrackSheetTab.QUALITY -> {
                        if (qualities.isEmpty()) {
                            SheetOptionRow(
                                label = currentQuality.ifBlank { "Исходное качество" },
                                badge = "Текущее",
                                selected = true,
                                enabled = true,
                                onClick = onDismiss
                            )
                        } else {
                            qualities.forEach { stream ->
                                val playable = !stream.bestPlayUrl.isNullOrBlank()
                                val badge = when {
                                    stream.isPremiumLocked -> "Premium"
                                    stream.hlsUrl != null && stream.mp4Url != null -> "HLS / MP4"
                                    stream.hlsUrl != null -> "HLS"
                                    stream.mp4Url != null -> "MP4"
                                    else -> null
                                }
                                SheetOptionRow(
                                    label = stream.quality,
                                    badge = badge,
                                    badgeColor = if (stream.isPremiumLocked) GoldPremium else TextSecondary,
                                    locked = stream.isPremiumLocked && !playable,
                                    selected = stream.quality.equals(currentQuality, ignoreCase = true),
                                    enabled = playable,
                                    onClick = {
                                        onSelectQuality(stream)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    TrackSheetTab.SUBTITLES -> {
                        SheetOptionRow(
                            label = "Выкл",
                            badge = null,
                            selected = selectedSubtitleUrl.isNullOrBlank(),
                            enabled = true,
                            onClick = {
                                onSelectSubtitle(null)
                                onDismiss()
                            }
                        )
                        if (subtitles.isEmpty()) {
                            Text(
                                text = "Субтитры для этого потока недоступны",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        } else {
                            subtitles.forEach { track ->
                                SheetOptionRow(
                                    label = track.lang.ifBlank { "Субтитры" },
                                    badge = if (track.url.substringBefore('?').endsWith(".srt", ignoreCase = true)) {
                                        "SRT"
                                    } else {
                                        "VTT"
                                    },
                                    selected = track.url == selectedSubtitleUrl,
                                    enabled = true,
                                    onClick = {
                                        onSelectSubtitle(track)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }

                    TrackSheetTab.SPEED -> {
                        SPEED_OPTIONS.forEach { option ->
                            val isSelected = kotlin.math.abs(playbackSpeed - option) < 0.01f
                            SheetOptionRow(
                                label = formatPlaybackSpeed(option),
                                badge = if (option == 1.0f) "Обычная" else null,
                                selected = isSelected,
                                enabled = true,
                                onClick = {
                                    onSelectSpeed(option)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SheetOptionRow(
    label: String,
    badge: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    badgeColor: Color = TextSecondary,
    locked: Boolean = false
) {
    val bgColor = if (selected) AccentRed.copy(alpha = 0.16f) else SheetElevated
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) TextPrimary else TextPrimary.copy(alpha = 0.9f),
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (!badge.isNullOrBlank()) {
            Text(
                text = badge,
                color = badgeColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        if (locked) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Недоступно",
                tint = GoldPremium,
                modifier = Modifier.size(18.dp)
            )
        } else if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Выбрано",
                tint = AccentRed,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

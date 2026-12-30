package com.rezkamodern.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.SubtitleStyleSettings
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.ui.theme.RezkaColors
import kotlin.math.abs

enum class TrackSheetTab(val title: String) {
    QUALITY("Качество"),
    VOICES("Озвучка"),
    EPISODES("Серии"),
    SUBTITLES("Субтитры"),
    SPEED("Скорость"),
    SLEEP("Сон")
}

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val SUBTITLE_SCALE_OPTIONS = listOf(
    0.8f to "80%",
    1.0f to "100%",
    1.2f to "120%",
    1.4f to "140%"
)
private val SUBTITLE_BG_OPACITY_OPTIONS = listOf(
    0.0f to "0%",
    0.5f to "50%",
    0.7f to "70%",
    0.95f to "95%"
)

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
    voices: List<VoiceItem>,
    currentVoiceId: String,
    currentVoiceCamrip: String,
    currentVoiceAds: String,
    currentVoiceDirector: String,
    onSelectVoice: (VoiceItem) -> Unit,
    seasons: List<SeasonItem>,
    currentSeason: String?,
    currentEpisode: String?,
    onSelectOnlineEpisode: (seasonId: String, episodeId: String) -> Unit,
    isLocalFile: Boolean,
    offlinePlaylist: List<OfflineEpisodeRef>,
    currentOfflineTaskId: String?,
    onSelectOfflineEpisode: (OfflineEpisodeRef) -> Unit,
    subtitles: List<SubtitleTrack>,
    selectedSubtitleUrl: String?,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    subtitleStyle: SubtitleStyleSettings,
    onUpdateSubtitleStyle: (textScale: Float, bgOpacity: Float) -> Unit,
    playbackSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    sleepTimerMode: SleepTimerMode,
    sleepTimerRemainingSec: Int?,
    onSelectSleepTimer: (SleepTimerMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val showVoices = !isLocalFile && voices.isNotEmpty()
    val showEpisodes = (!isLocalFile && seasons.isNotEmpty()) ||
        (isLocalFile && offlinePlaylist.size >= 2)

    val availableTabs = remember(showVoices, showEpisodes) {
        buildList {
            add(TrackSheetTab.QUALITY)
            if (showVoices) add(TrackSheetTab.VOICES)
            if (showEpisodes) add(TrackSheetTab.EPISODES)
            add(TrackSheetTab.SUBTITLES)
            add(TrackSheetTab.SPEED)
            add(TrackSheetTab.SLEEP)
        }
    }

    val safeIndex = availableTabs.indexOf(selectedTab).coerceAtLeast(0)
    val activeTab = availableTabs[safeIndex]

    var selectedSeasonId by remember(seasons, currentSeason) {
        mutableStateOf(
            seasons.firstOrNull { it.seasonId == currentSeason }?.seasonId
                ?: seasons.firstOrNull()?.seasonId
        )
    }

    val sheetBg = RezkaColors.Surface
    val sheetBorder = RezkaColors.Border
    val accent = RezkaColors.AccentRed
    val gold = RezkaColors.Gold
    val textPrimary = RezkaColors.TextPrimary
    val textSecondary = RezkaColors.TextSecondary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = textSecondary.copy(alpha = 0.45f))
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            ScrollableTabRow(
                selectedTabIndex = safeIndex,
                containerColor = sheetBg,
                contentColor = textPrimary,
                edgePadding = 12.dp,
                divider = { HorizontalDivider(color = sheetBorder, thickness = 1.dp) },
                indicator = { tabPositions ->
                    if (safeIndex in tabPositions.indices) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[safeIndex]),
                            height = 2.5.dp,
                            color = accent
                        )
                    }
                }
            ) {
                availableTabs.forEach { tab ->
                    val selected = tab == activeTab
                    Tab(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Text(
                                text = tab.title,
                                color = if (selected) textPrimary else textSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when (activeTab) {
                    TrackSheetTab.QUALITY -> {
                        if (qualities.isEmpty()) {
                            SheetOptionRow(
                                label = currentQuality.ifBlank { "Исходное качество" },
                                badge = if (isLocalFile) "Офлайн" else "Текущее",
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
                                    badgeColor = if (stream.isPremiumLocked) gold else textSecondary,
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

                    TrackSheetTab.VOICES -> {
                        voices.forEach { voice ->
                            val isSelected = voice.id == currentVoiceId &&
                                voice.isCamrip == currentVoiceCamrip &&
                                voice.isAds == currentVoiceAds &&
                                voice.isDirector == currentVoiceDirector
                            val badge = when {
                                voice.isPremium -> "Premium"
                                voice.isDirector == "1" -> "Режисс."
                                voice.isAds == "1" -> "ADS"
                                voice.isCamrip == "1" -> "CAM"
                                else -> null
                            }
                            SheetOptionRow(
                                label = voice.name.ifBlank { "Озвучка #${voice.id}" },
                                badge = badge,
                                badgeColor = if (voice.isPremium) gold else textSecondary,
                                selected = isSelected,
                                enabled = true,
                                onClick = {
                                    onSelectVoice(voice)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    TrackSheetTab.EPISODES -> {
                        if (isLocalFile) {
                            offlinePlaylist.forEachIndexed { index, ref ->
                                val label = when {
                                    !ref.season.isNullOrBlank() && !ref.episode.isNullOrBlank() ->
                                        "Сезон ${ref.season} • Серия ${ref.episode}"
                                    !ref.episode.isNullOrBlank() ->
                                        "Серия ${ref.episode}"
                                    else ->
                                        "Файл ${index + 1}"
                                }
                                val isSelected = if (!currentOfflineTaskId.isNullOrBlank()) {
                                    ref.taskId == currentOfflineTaskId
                                } else {
                                    ref.season == currentSeason && ref.episode == currentEpisode
                                }
                                SheetOptionRow(
                                    label = label,
                                    badge = ref.quality.ifBlank { "Офлайн" },
                                    selected = isSelected,
                                    enabled = true,
                                    onClick = {
                                        onSelectOfflineEpisode(ref)
                                        onDismiss()
                                    }
                                )
                            }
                        } else {
                            if (seasons.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    seasons.forEach { season ->
                                        val isCurrentChip = season.seasonId == selectedSeasonId
                                        SelectableChip(
                                            label = season.title.ifBlank { "Сезон ${season.seasonId}" },
                                            selected = isCurrentChip,
                                            onClick = { selectedSeasonId = season.seasonId }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                            val activeSeason = seasons.firstOrNull { it.seasonId == selectedSeasonId }
                                ?: seasons.firstOrNull()
                            activeSeason?.episodes?.forEach { ep ->
                                val isSelected = ep.seasonId == currentSeason && ep.episodeId == currentEpisode
                                val label = ep.title.ifBlank { "Серия ${ep.episodeId}" }
                                val badge = if (isSelected) "Сейчас" else null
                                SheetOptionRow(
                                    label = label,
                                    badge = badge,
                                    badgeColor = accent,
                                    selected = isSelected,
                                    enabled = true,
                                    onClick = {
                                        onSelectOnlineEpisode(ep.seasonId, ep.episodeId)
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
                                color = textSecondary,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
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

                        HorizontalDivider(
                            color = sheetBorder,
                            thickness = 1.dp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )

                        Text(
                            text = "Размер шрифта",
                            color = textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SUBTITLE_SCALE_OPTIONS.forEach { (scale, label) ->
                                SelectableChip(
                                    label = label,
                                    selected = abs(subtitleStyle.textScale - scale) < 0.05f,
                                    onClick = {
                                        onUpdateSubtitleStyle(scale, subtitleStyle.bgOpacity)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Прозрачность фона",
                            color = textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SUBTITLE_BG_OPACITY_OPTIONS.forEach { (opacity, label) ->
                                SelectableChip(
                                    label = label,
                                    selected = abs(subtitleStyle.bgOpacity - opacity) < 0.05f,
                                    onClick = {
                                        onUpdateSubtitleStyle(subtitleStyle.textScale, opacity)
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, sheetBorder, RoundedCornerShape(10.dp))
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Пример субтитров",
                                color = Color.White,
                                fontSize = (14f * subtitleStyle.textScale.coerceIn(0.7f, 1.6f)).sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        Color(
                                            red = 14f / 255f,
                                            green = 16f / 255f,
                                            blue = 21f / 255f,
                                            alpha = subtitleStyle.bgOpacity.coerceIn(0f, 1f)
                                        )
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    TrackSheetTab.SPEED -> {
                        SPEED_OPTIONS.forEach { option ->
                            val isSelected = abs(playbackSpeed - option) < 0.01f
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

                    TrackSheetTab.SLEEP -> {
                        SleepTimerMode.entries.forEach { mode ->
                            val isSelected = mode == sleepTimerMode
                            val badge = if (isSelected && sleepTimerRemainingSec != null) {
                                formatTimeMs(sleepTimerRemainingSec * 1_000L)
                            } else if (isSelected && mode == SleepTimerMode.END_OF_EPISODE) {
                                "Активен"
                            } else {
                                null
                            }
                            SheetOptionRow(
                                label = mode.label,
                                badge = badge,
                                badgeColor = accent,
                                selected = isSelected,
                                enabled = true,
                                onClick = {
                                    onSelectSleepTimer(mode)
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
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = RezkaColors.AccentRed
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val surfaceElevated = RezkaColors.SurfaceElevated
    val borderColor = RezkaColors.Border
    val textSecondary = RezkaColors.TextSecondary
    val bg = if (selected) accent else surfaceElevated
    val border = if (selected) accent else borderColor
    val textColor = if (selected) onAccent else textSecondary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(BorderStroke(1.dp, border), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun SheetOptionRow(
    label: String,
    badge: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    badgeColor: Color = RezkaColors.TextSecondary,
    locked: Boolean = false
) {
    val accent = RezkaColors.AccentRed
    val surfaceElevated = RezkaColors.SurfaceElevated
    val textPrimary = RezkaColors.TextPrimary
    val gold = RezkaColors.Gold
    val bgColor = if (selected) accent.copy(alpha = 0.16f) else surfaceElevated
    val borderColor = if (selected) accent.copy(alpha = 0.5f) else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) textPrimary else textPrimary.copy(alpha = 0.9f),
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
                tint = gold,
                modifier = Modifier.size(18.dp)
            )
        } else if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Выбрано",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

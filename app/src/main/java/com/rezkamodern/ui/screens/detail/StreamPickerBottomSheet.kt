package com.rezkamodern.ui.screens.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.ui.components.LocalMotionPreferences
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.liquidGlassPulse
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.formatDownloadStatusSummary

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StreamPickerBottomSheet(
    mode: StreamPickerMode,
    state: FilmDetailUiState,
    onSelectVoice: (VoiceItem) -> Unit,
    onSelectSeason: (String) -> Unit,
    onSelectEpisode: (String, String) -> Unit,
    onSelectQuality: (String) -> Unit,
    onSelectSubtitle: (SubtitleTrack?) -> Unit,
    onPrimaryAction: () -> Unit,
    onExternalPlayer: () -> Unit,
    onExternalDownloader: () -> Unit,
    onCopyLink: (String) -> Unit,
    onDownloadSeason: () -> Unit,
    onDownloadSelectedEpisodes: (Set<String>) -> Unit = {},
    onRetryStreams: () -> Unit,
    onOpenDownloads: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onRetryDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onPlayOffline: (DownloadTaskInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val details = state.details ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    val haptics = LocalHapticFeedback.current
    var voiceQuery by remember { mutableStateOf("") }
    var isMultiSelectMode by remember(mode) { mutableStateOf(false) }
    var selectedEpisodeIds by remember(mode, state.selectedSeasonId) { mutableStateOf(emptySet<String>()) }

    val filteredVoices = remember(details.voices, voiceQuery) {
        if (voiceQuery.isBlank()) details.voices
        else details.voices.filter { it.name.contains(voiceQuery.trim(), ignoreCase = true) }
    }

    val selectedSeason = state.seasons.firstOrNull { it.seasonId == state.selectedSeasonId }
    val selectedStream: VideoStream? = state.selectedQuality?.let { q ->
        state.streams.firstOrNull { it.quality == q }
    } ?: state.streams.firstOrNull { !it.isPremiumLocked } ?: state.streams.firstOrNull()

    val actionUrl = if (mode == StreamPickerMode.WATCH) {
        selectedStream?.bestPlayUrl
    } else {
        selectedStream?.bestDownloadUrl
    }

    val activeFilmDownloadCount = state.filmDownloads.count {
        it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
    }

    val selectedSeasonFilter = if (details.isSeries) state.selectedSeasonId else null
    val selectedEpisodeFilter = if (details.isSeries) state.selectedEpisodeId else null
    val selectedQualityFilter = selectedStream?.quality ?: state.selectedQuality

    val matchingEpisodeDownloads = state.filmDownloads.filter { dl ->
        dl.season == selectedSeasonFilter &&
            dl.episode == selectedEpisodeFilter &&
            (state.selectedVoice == null || dl.voiceId == state.selectedVoice.id)
    }.ifEmpty {
        state.filmDownloads.filter { dl ->
            dl.season == selectedSeasonFilter && dl.episode == selectedEpisodeFilter
        }
    }

    val exactQualityDownload: DownloadTaskInfo? = selectedQualityFilter?.let { q ->
        matchingEpisodeDownloads.firstOrNull { it.quality.equals(q, ignoreCase = true) }
    }

    val selectedTaskDownload: DownloadTaskInfo? = exactQualityDownload
        ?: matchingEpisodeDownloads.firstOrNull {
            it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.PAUSED ||
                it.status == DownloadStatus.FAILED
        }
        ?: matchingEpisodeDownloads.firstOrNull()

    val cardDownload: DownloadTaskInfo? = selectedTaskDownload ?: if (mode == StreamPickerMode.DOWNLOAD) {
        state.filmDownloads.firstOrNull {
            it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.FAILED ||
                it.status == DownloadStatus.PAUSED
        }
    } else null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 580.dp,
        containerColor = RezkaUiPalette.Elevated,
        contentColor = RezkaUiPalette.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .heightIn(max = maxHeight)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (mode == StreamPickerMode.WATCH) "Смотреть" else "Скачать",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = RezkaUiPalette.TextPrimary
                    )
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = RezkaUiPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .bounceClick(onClick = onOpenDownloads)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (activeFilmDownloadCount > 0) {
                                    RezkaUiPalette.Accent.copy(alpha = 0.2f)
                                } else {
                                    RezkaUiPalette.Surface
                                }
                            )
                            .border(
                                1.dp,
                                if (activeFilmDownloadCount > 0) {
                                    RezkaUiPalette.Accent.copy(alpha = 0.65f)
                                } else {
                                    RezkaUiPalette.Border
                                },
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (activeFilmDownloadCount > 0) {
                            CircularProgressIndicator(
                                color = RezkaUiPalette.Accent,
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = RezkaUiPalette.TextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (activeFilmDownloadCount > 0) {
                                "Загрузки ($activeFilmDownloadCount)"
                            } else {
                                "Загрузки"
                            },
                            color = RezkaUiPalette.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = RezkaUiPalette.TextSecondary
                        )
                    }
                }
            }

            HorizontalDivider(color = RezkaUiPalette.Border)

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Voices section
                if (details.voices.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Озвучка (${details.voices.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RezkaUiPalette.TextPrimary
                        )

                        if (details.voices.size > 4) {
                            OutlinedTextField(
                                value = voiceQuery,
                                onValueChange = { voiceQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        text = "Поиск озвучки...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = RezkaUiPalette.TextSecondary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = RezkaUiPalette.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (voiceQuery.isNotEmpty()) {
                                        IconButton(onClick = { voiceQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Очистить",
                                                tint = RezkaUiPalette.TextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = RezkaUiPalette.Surface,
                                    unfocusedContainerColor = RezkaUiPalette.Surface,
                                    focusedBorderColor = RezkaUiPalette.Accent,
                                    unfocusedBorderColor = RezkaUiPalette.Border,
                                    focusedTextColor = RezkaUiPalette.TextPrimary,
                                    unfocusedTextColor = RezkaUiPalette.TextPrimary,
                                    cursorColor = RezkaUiPalette.Accent
                                )
                            )
                        }

                        val chipAccent = RezkaUiPalette.Accent
                        val chipGold = RezkaUiPalette.Gold
                        val chipOnAccent = RezkaUiPalette.OnAccent
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredVoices.forEach { voice ->
                                val isSelected = state.selectedVoice?.id == voice.id
                                val isLastUsed = details.lastVoiceId == voice.id ||
                                    state.latestProgress?.voiceId == voice.id
                                PickerGlassChip(
                                    selected = isSelected,
                                    emphasizedBorder = isLastUsed,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectVoice(voice)
                                    }
                                ) { contentColor ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = voice.name,
                                            color = contentColor,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (voice.isPremium) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = "Премиум",
                                                tint = if (isSelected) chipOnAccent else chipGold,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        if (isLastUsed && !isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(chipAccent)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Seasons & Episodes section for series
                if (details.isSeries) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Сезоны и серии",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RezkaUiPalette.TextPrimary
                                )
                                if (mode != StreamPickerMode.DOWNLOAD && selectedSeason != null && selectedSeason.episodes.isNotEmpty()) {
                                    TextButton(
                                        onClick = onDownloadSeason,
                                        enabled = !state.isBatchDownloading
                                    ) {
                                        if (state.isBatchDownloading) {
                                            CircularProgressIndicator(
                                                color = RezkaUiPalette.Accent,
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = state.batchDownloadProgress ?: "Подготовка...",
                                                color = RezkaUiPalette.Accent,
                                                fontSize = 12.sp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = null,
                                                tint = RezkaUiPalette.Accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Скачать сезон",
                                                color = RezkaUiPalette.Accent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            if (mode == StreamPickerMode.DOWNLOAD && selectedSeason != null && selectedSeason.episodes.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilterChip(
                                        selected = isMultiSelectMode,
                                        enabled = !state.isBatchDownloading,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            isMultiSelectMode = !isMultiSelectMode
                                            if (!isMultiSelectMode) {
                                                selectedEpisodeIds = emptySet()
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = "Выбрать серии",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = RezkaUiPalette.Surface,
                                            labelColor = RezkaUiPalette.TextSecondary,
                                            selectedContainerColor = RezkaUiPalette.Accent,
                                            selectedLabelColor = RezkaUiPalette.OnAccent
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isMultiSelectMode) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                        )
                                    )
                                    TextButton(
                                        onClick = onDownloadSeason,
                                        enabled = !state.isBatchDownloading
                                    ) {
                                        if (state.isBatchDownloading) {
                                            CircularProgressIndicator(
                                                color = RezkaUiPalette.Accent,
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = state.batchDownloadProgress ?: "Подготовка...",
                                                color = RezkaUiPalette.Accent,
                                                fontSize = 12.sp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = null,
                                                tint = RezkaUiPalette.Accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Скачать сезон",
                                                color = RezkaUiPalette.Accent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    if (isMultiSelectMode) {
                                        FilterChip(
                                            selected = false,
                                            enabled = !state.isBatchDownloading,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedEpisodeIds = selectedSeason.episodes.map { it.episodeId }.toSet()
                                            },
                                            label = { Text("Все", style = MaterialTheme.typography.labelMedium) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = RezkaUiPalette.Surface,
                                                labelColor = RezkaUiPalette.TextPrimary
                                            ),
                                            border = BorderStroke(1.dp, RezkaUiPalette.Border)
                                        )
                                        FilterChip(
                                            selected = false,
                                            enabled = !state.isBatchDownloading && selectedEpisodeIds.isNotEmpty(),
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                selectedEpisodeIds = emptySet()
                                            },
                                            label = { Text("Снять", style = MaterialTheme.typography.labelMedium) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = RezkaUiPalette.Surface,
                                                labelColor = RezkaUiPalette.TextSecondary
                                            ),
                                            border = BorderStroke(1.dp, RezkaUiPalette.Border)
                                        )
                                    }
                                }
                            }
                        }

                        if (state.isSeasonsLoading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = RezkaUiPalette.Accent,
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp
                                )
                            }
                        } else if (state.seasons.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(state.seasons, key = { it.seasonId }) { season ->
                                    val isSelected = season.seasonId == state.selectedSeasonId
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectSeason(season.seasonId) },
                                        label = {
                                            Text(
                                                text = season.title.ifBlank { "Сезон ${season.seasonId}" },
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = RezkaUiPalette.Surface,
                                            labelColor = RezkaUiPalette.TextSecondary,
                                            selectedContainerColor = RezkaUiPalette.Accent,
                                            selectedLabelColor = RezkaUiPalette.OnAccent
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                        )
                                    )
                                }
                            }

                            if (selectedSeason != null) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    selectedSeason.episodes.forEach { ep ->
                                        val isSelected = state.selectedSeasonId == ep.seasonId &&
                                            state.selectedEpisodeId == ep.episodeId
                                        val isChecked = ep.episodeId in selectedEpisodeIds
                                        val dlInfo: DownloadTaskInfo? = state.filmDownloads.firstOrNull { dl ->
                                            dl.season == ep.seasonId &&
                                                dl.episode == ep.episodeId &&
                                                dl.voiceId == state.selectedVoice?.id
                                        } ?: state.filmDownloads.firstOrNull { dl ->
                                            dl.season == ep.seasonId && dl.episode == ep.episodeId
                                        }
                                        val epProgress = state.episodeProgressMap["${ep.seasonId}_${ep.episodeId}"]
                                        val watchFraction = if (epProgress != null && epProgress.durationMs > 0L) {
                                            (epProgress.positionMs.toFloat() / epProgress.durationMs.toFloat()).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }

                                        EpisodePill(
                                            label = ep.episodeId,
                                            selected = isSelected,
                                            multiSelectMode = mode == StreamPickerMode.DOWNLOAD && isMultiSelectMode,
                                            checked = isChecked,
                                            downloadStatus = dlInfo?.status,
                                            watchProgressFraction = watchFraction,
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (mode == StreamPickerMode.DOWNLOAD && isMultiSelectMode) {
                                                    selectedEpisodeIds = if (isChecked) {
                                                        selectedEpisodeIds - ep.episodeId
                                                    } else {
                                                        selectedEpisodeIds + ep.episodeId
                                                    }
                                                } else {
                                                    onSelectEpisode(ep.seasonId, ep.episodeId)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quality chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Качество",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = RezkaUiPalette.TextPrimary
                    )

                    when {
                        state.isStreamsLoading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = RezkaUiPalette.Accent,
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Загрузка ссылок...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RezkaUiPalette.TextSecondary
                                )
                            }
                        }

                        state.streamError != null -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RezkaUiPalette.Surface)
                                    .border(1.dp, RezkaUiPalette.Error.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.streamError,
                                    color = RezkaUiPalette.Error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onRetryStreams) {
                                    Text(text = "Повторить", color = RezkaUiPalette.Accent)
                                }
                            }
                        }

                        state.streams.isNotEmpty() -> {
                            val chipGold = RezkaUiPalette.Gold
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.streams.forEach { stream ->
                                    val isSelected = selectedStream?.quality == stream.quality
                                    val formatTag = when {
                                        stream.mp4Url != null && stream.hlsUrl != null -> ""
                                        stream.hlsUrl != null -> " HLS"
                                        else -> ""
                                    }
                                    PickerGlassChip(
                                        selected = isSelected,
                                        enabled = !stream.isPremiumLocked,
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectQuality(stream.quality)
                                        }
                                    ) { contentColor ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "${stream.quality}$formatTag",
                                                color = contentColor,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (stream.isPremiumLocked) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = "Премиум",
                                                    tint = chipGold,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Subtitles chips
                if (state.subtitles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Субтитры",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = RezkaUiPalette.TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val noneSelected = state.selectedSubtitle == null
                            PickerGlassChip(
                                selected = noneSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectSubtitle(null)
                                }
                            ) { contentColor ->
                                Text(
                                    text = "Без субтитров",
                                    color = contentColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (noneSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                            state.subtitles.forEach { track ->
                                val isSelected = state.selectedSubtitle?.url == track.url
                                PickerGlassChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectSubtitle(track)
                                    }
                                ) { contentColor ->
                                    Text(
                                        text = track.lang,
                                        color = contentColor,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = RezkaUiPalette.Border)

            // Action Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RezkaUiPalette.Surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (cardDownload != null) {
                    PickerDownloadStatusCard(
                        task = cardDownload,
                        onPause = { onPauseDownload(cardDownload.id) },
                        onResume = { onResumeDownload(cardDownload.id) },
                        onRetry = { onRetryDownload(cardDownload.id) },
                        onCancel = { onCancelDownload(cardDownload.id) },
                        onOpenDownloads = onOpenDownloads
                    )
                }

                val isSeriesMultiSelect = mode == StreamPickerMode.DOWNLOAD && details.isSeries && isMultiSelectMode
                val smartTask = if (mode == StreamPickerMode.DOWNLOAD && !isSeriesMultiSelect) exactQualityDownload else null
                val primaryLabel: String
                val primaryIcon: androidx.compose.ui.graphics.vector.ImageVector
                val primaryEnabled: Boolean
                val primaryClick: () -> Unit

                when {
                    isSeriesMultiSelect -> {
                        primaryLabel = if (state.isBatchDownloading) {
                            state.batchDownloadProgress ?: "Подготовка..."
                        } else {
                            "Скачать выбранные (${selectedEpisodeIds.size})"
                        }
                        primaryIcon = Icons.Rounded.Download
                        primaryEnabled = selectedEpisodeIds.isNotEmpty() && !state.isBatchDownloading
                        primaryClick = { onDownloadSelectedEpisodes(selectedEpisodeIds) }
                    }

                    smartTask != null && (smartTask.status == DownloadStatus.DOWNLOADING || smartTask.status == DownloadStatus.QUEUED) -> {
                        val pctText = if (smartTask.status == DownloadStatus.DOWNLOADING && smartTask.totalBytes > 0L) {
                            val pct = ((smartTask.downloadedBytes * 100L) / smartTask.totalBytes).toInt().coerceIn(0, 100)
                            " $pct%"
                        } else ""
                        primaryLabel = if (smartTask.status == DownloadStatus.DOWNLOADING) {
                            "Скачивается$pctText • Открыть загрузки"
                        } else {
                            "В очереди • Открыть загрузки"
                        }
                        primaryIcon = Icons.Rounded.Download
                        primaryEnabled = true
                        primaryClick = onOpenDownloads
                    }

                    smartTask != null && smartTask.status == DownloadStatus.PAUSED -> {
                        primaryLabel = "Продолжить загрузку"
                        primaryIcon = Icons.Rounded.PlayArrow
                        primaryEnabled = true
                        primaryClick = { onResumeDownload(smartTask.id) }
                    }

                    smartTask != null && smartTask.status == DownloadStatus.FAILED -> {
                        primaryLabel = "Повторить загрузку"
                        primaryIcon = Icons.Rounded.Refresh
                        primaryEnabled = true
                        primaryClick = { onRetryDownload(smartTask.id) }
                    }

                    smartTask != null && smartTask.status == DownloadStatus.COMPLETED -> {
                        primaryLabel = "Скачано • Смотреть офлайн"
                        primaryIcon = Icons.Rounded.PlayArrow
                        primaryEnabled = true
                        primaryClick = { onPlayOffline(smartTask) }
                    }

                    else -> {
                        primaryLabel = buildString {
                            append(if (mode == StreamPickerMode.WATCH) "Смотреть" else "Скачать")
                            if (selectedStream != null) append(" • ${selectedStream.quality}")
                        }
                        primaryIcon = if (mode == StreamPickerMode.WATCH) Icons.Rounded.PlayArrow else Icons.Rounded.Download
                        primaryEnabled = !state.isStreamsLoading && !actionUrl.isNullOrBlank() && !state.isBatchDownloading
                        primaryClick = onPrimaryAction
                    }
                }

                val primaryContainerColor = when {
                    !primaryEnabled -> RezkaUiPalette.Border
                    smartTask?.status == DownloadStatus.COMPLETED -> RezkaUiPalette.Success
                    else -> RezkaUiPalette.Accent
                }
                val primaryContentColor = when {
                    !primaryEnabled -> RezkaUiPalette.TextSecondary
                    smartTask?.status == DownloadStatus.COMPLETED -> Color.White
                    else -> RezkaUiPalette.OnAccent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .bounceClick(
                            enabled = primaryEnabled,
                            scaleDown = 0.96f,
                            onClick = primaryClick
                        )
                        .clip(RoundedCornerShape(12.dp))
                        .background(primaryContainerColor)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = primaryIcon,
                        contentDescription = null,
                        tint = primaryContentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = primaryLabel,
                        color = primaryContentColor,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val secondaryEnabled = !actionUrl.isNullOrBlank()
                val secondaryTint = if (secondaryEnabled) {
                    RezkaUiPalette.TextPrimary
                } else {
                    RezkaUiPalette.TextSecondary.copy(alpha = 0.5f)
                }
                val secondaryBorder = if (secondaryEnabled) {
                    RezkaUiPalette.Border
                } else {
                    RezkaUiPalette.Border.copy(alpha = 0.5f)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .bounceClick(
                                enabled = secondaryEnabled,
                                scaleDown = 0.96f,
                                onClick = {
                                    if (mode == StreamPickerMode.WATCH) onExternalPlayer() else onExternalDownloader()
                                }
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, secondaryBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = secondaryTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mode == StreamPickerMode.WATCH) "Внешний плеер" else "1DM / ADM",
                            color = secondaryTint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .bounceClick(
                                enabled = secondaryEnabled,
                                scaleDown = 0.96f,
                                onClick = { actionUrl?.let(onCopyLink) }
                            )
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, secondaryBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = secondaryTint,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Копировать ссылку",
                            color = secondaryTint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerDownloadStatusCard(
    task: DownloadTaskInfo,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val progress = if (task.totalBytes > 0L) {
        (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else null
    val statusColor = when (task.status) {
        DownloadStatus.DOWNLOADING -> RezkaUiPalette.Accent
        DownloadStatus.COMPLETED -> RezkaUiPalette.Success
        DownloadStatus.FAILED -> RezkaUiPalette.Error
        DownloadStatus.PAUSED -> RezkaUiPalette.Gold
        else -> RezkaUiPalette.TextSecondary
    }
    val epLabel = buildString {
        if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
            append("S${task.season} E${task.episode} • ")
        }
        append(task.voiceName.ifBlank { "Оригинал" })
        append(" • ${task.quality}")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(RezkaUiPalette.Elevated)
            .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = epLabel,
                    color = RezkaUiPalette.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatDownloadStatusSummary(task),
                    color = statusColor,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (task.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onPause, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Пауза",
                                tint = RezkaUiPalette.TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Продолжить",
                                tint = RezkaUiPalette.Accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DownloadStatus.FAILED -> {
                        IconButton(onClick = onRetry, modifier = Modifier.size(30.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Повторить",
                                tint = RezkaUiPalette.Accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    else -> Unit
                }
                if (task.status != DownloadStatus.COMPLETED) {
                    IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Отменить",
                            tint = RezkaUiPalette.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.PAUSED) {
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = statusColor,
                    trackColor = RezkaUiPalette.Background
                )
            } else if (task.status != DownloadStatus.PAUSED) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = statusColor,
                    trackColor = RezkaUiPalette.Background
                )
            }
        }

        if (!task.errorMessage.isNullOrBlank()) {
            Text(
                text = task.errorMessage,
                color = if (task.status == DownloadStatus.FAILED) RezkaUiPalette.Error else RezkaUiPalette.TextSecondary,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDownloads)
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Открыть загрузки",
                color = RezkaUiPalette.Accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = RezkaUiPalette.Accent,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun PickerGlassChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasizedBorder: Boolean = false,
    label: @Composable (contentColor: Color) -> Unit
) {
    val reducedMotion = LocalMotionPreferences.current.reducedMotion
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val surface = RezkaUiPalette.Surface
    val border = RezkaUiPalette.Border
    val textSecondary = RezkaUiPalette.TextSecondary
    val shape = RoundedCornerShape(10.dp)

    val containerColor = when {
        !enabled -> surface.copy(alpha = 0.5f)
        selected -> accent
        else -> surface
    }
    val contentColor = when {
        !enabled -> textSecondary.copy(alpha = 0.5f)
        selected -> onAccent
        else -> textSecondary
    }
    val borderColor = when {
        !enabled -> border
        selected -> accent
        emphasizedBorder -> accent.copy(alpha = 0.6f)
        else -> border
    }

    Row(
        modifier = modifier
            .heightIn(min = 36.dp)
            .bounceClick(
                enabled = enabled,
                scaleDown = 0.94f,
                hapticEnabled = false,
                onClick = onClick
            )
            .liquidGlassPulse(
                selected = selected,
                accentColor = accent,
                cornerRadius = 10.dp
            )
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = if (reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(tween(140)) +
                    scaleIn(
                        initialScale = 0.35f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 460f)
                    ) +
                    expandHorizontally(
                        expandFrom = Alignment.Start,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                    )
            },
            exit = if (reducedMotion) {
                ExitTransition.None
            } else {
                fadeOut(tween(100)) +
                    scaleOut(targetScale = 0.35f, animationSpec = tween(100)) +
                    shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(120))
            }
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .size(14.dp)
            )
        }
        label(contentColor)
    }
}

@Composable
private fun EpisodePill(
    label: String,
    selected: Boolean,
    downloadStatus: DownloadStatus?,
    onClick: () -> Unit,
    multiSelectMode: Boolean = false,
    checked: Boolean = false,
    watchProgressFraction: Float = 0f
) {
    val reducedMotion = LocalMotionPreferences.current.reducedMotion
    val isHighlighted = if (multiSelectMode) checked else selected
    val isWatched = watchProgressFraction >= 0.85f
    val isInProgress = watchProgressFraction >= 0.03f && !isWatched
    val onAccent = RezkaUiPalette.OnAccent
    val accent = RezkaUiPalette.Accent
    val surface = RezkaUiPalette.Surface
    val success = RezkaUiPalette.Success
    val error = RezkaUiPalette.Error
    val gold = RezkaUiPalette.Gold
    val border = RezkaUiPalette.Border
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary

    Box(
        modifier = Modifier
            .height(40.dp)
            .bounceClick(
                scaleDown = 0.93f,
                hapticEnabled = false,
                onClick = onClick
            )
            .liquidGlassPulse(
                selected = isHighlighted,
                accentColor = accent,
                cornerRadius = 10.dp
            )
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isHighlighted) accent else surface
            )
            .border(
                width = 1.dp,
                color = when {
                    isHighlighted -> accent
                    downloadStatus == DownloadStatus.COMPLETED -> success
                    downloadStatus == DownloadStatus.FAILED -> error
                    downloadStatus == DownloadStatus.PAUSED -> gold
                    downloadStatus == DownloadStatus.DOWNLOADING || downloadStatus == DownloadStatus.QUEUED ->
                        accent.copy(alpha = 0.7f)
                    else -> border
                },
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (multiSelectMode) {
                AnimatedContent(
                    targetState = checked,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(120)) + scaleIn(
                                initialScale = 0.55f,
                                animationSpec = spring(dampingRatio = 0.54f, stiffness = 460f)
                            )) togetherWith (fadeOut(tween(90)) + scaleOut(
                                targetScale = 0.65f,
                                animationSpec = tween(90)
                            ))
                        }
                    },
                    label = "episode_checkbox_pop"
                ) { isChecked ->
                    Icon(
                        imageVector = if (isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = null,
                        tint = if (isChecked) onAccent else textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = isHighlighted || isWatched,
                    enter = if (reducedMotion) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(140)) +
                            scaleIn(
                                initialScale = 0.35f,
                                animationSpec = spring(dampingRatio = 0.55f, stiffness = 460f)
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.Start,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                            )
                    },
                    exit = if (reducedMotion) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(100)) +
                            scaleOut(targetScale = 0.35f, animationSpec = tween(100)) +
                            shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(120))
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = if (isWatched && !isHighlighted) "Просмотрено" else null,
                        tint = if (isHighlighted) onAccent else success,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = "Сер. $label",
                color = if (isHighlighted) onAccent else textPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
            )
            when (downloadStatus) {
                DownloadStatus.COMPLETED -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Скачано",
                        tint = if (isHighlighted) onAccent else success,
                        modifier = Modifier.size(14.dp)
                    )
                }

                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    CircularProgressIndicator(
                        color = if (isHighlighted) onAccent else accent,
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp
                    )
                }

                else -> Unit
            }
        }

        if (isInProgress) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        if (isHighlighted) {
                            onAccent.copy(alpha = 0.28f)
                        } else {
                            border.copy(alpha = 0.7f)
                        }
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(watchProgressFraction.coerceIn(0.03f, 0.85f))
                        .height(3.dp)
                        .background(if (isHighlighted) onAccent else accent)
                )
            }
        }
    }
}

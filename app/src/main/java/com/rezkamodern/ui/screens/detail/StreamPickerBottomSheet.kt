package com.rezkamodern.ui.screens.detail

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.ui.navigation.RezkaUiPalette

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
    onRetryStreams: () -> Unit,
    onDismiss: () -> Unit
) {
    val details = state.details ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.86f).dp
    var voiceQuery by remember { mutableStateOf("") }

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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = RezkaUiPalette.Elevated,
        contentColor = RezkaUiPalette.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = RezkaUiPalette.TextSecondary
                    )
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

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            filteredVoices.forEach { voice ->
                                val isSelected = state.selectedVoice?.id == voice.id
                                val isLastUsed = details.lastVoiceId == voice.id ||
                                    state.latestProgress?.voiceId == voice.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectVoice(voice) },
                                    label = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = voice.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (voice.isPremium) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Star,
                                                    contentDescription = "Премиум",
                                                    tint = RezkaUiPalette.Gold,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            if (isLastUsed && !isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(RezkaUiPalette.Accent)
                                                )
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = RezkaUiPalette.Surface,
                                        labelColor = RezkaUiPalette.TextSecondary,
                                        selectedContainerColor = RezkaUiPalette.Accent,
                                        selectedLabelColor = Color.White
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        when {
                                            isSelected -> RezkaUiPalette.Accent
                                            isLastUsed -> RezkaUiPalette.Accent.copy(alpha = 0.6f)
                                            else -> RezkaUiPalette.Border
                                        }
                                    )
                                )
                            }
                        }
                    }
                }

                // Seasons & Episodes section for series
                if (details.isSeries) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            if (selectedSeason != null && selectedSeason.episodes.isNotEmpty()) {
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
                                            selectedLabelColor = Color.White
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
                                        val dlInfo: DownloadTaskInfo? = state.filmDownloads.firstOrNull { dl ->
                                            dl.season == ep.seasonId &&
                                                dl.episode == ep.episodeId &&
                                                dl.voiceId == state.selectedVoice?.id
                                        } ?: state.filmDownloads.firstOrNull { dl ->
                                            dl.season == ep.seasonId && dl.episode == ep.episodeId
                                        }

                                        EpisodePill(
                                            label = ep.episodeId,
                                            selected = isSelected,
                                            downloadStatus = dlInfo?.status,
                                            onClick = { onSelectEpisode(ep.seasonId, ep.episodeId) }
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
                                    .border(1.dp, RezkaUiPalette.Accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.streamError,
                                    color = RezkaUiPalette.TextSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onRetryStreams) {
                                    Text(text = "Повторить", color = RezkaUiPalette.Accent)
                                }
                            }
                        }

                        state.streams.isNotEmpty() -> {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                state.streams.forEach { stream ->
                                    val isSelected = selectedStream?.quality == stream.quality
                                    val formatTag = when {
                                        stream.mp4Url != null && stream.hlsUrl != null -> ""
                                        stream.hlsUrl != null -> " HLS"
                                        else -> ""
                                    }
                                    FilterChip(
                                        selected = isSelected,
                                        enabled = !stream.isPremiumLocked,
                                        onClick = { onSelectQuality(stream.quality) },
                                        label = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "${stream.quality}$formatTag",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                                if (stream.isPremiumLocked) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = "Премиум",
                                                        tint = RezkaUiPalette.Gold,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = RezkaUiPalette.Surface,
                                            labelColor = RezkaUiPalette.TextSecondary,
                                            selectedContainerColor = RezkaUiPalette.Accent,
                                            selectedLabelColor = Color.White,
                                            disabledContainerColor = RezkaUiPalette.Surface.copy(alpha = 0.5f),
                                            disabledLabelColor = RezkaUiPalette.TextSecondary.copy(alpha = 0.5f)
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                        )
                                    )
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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = state.selectedSubtitle == null,
                                onClick = { onSelectSubtitle(null) },
                                label = { Text("Без субтитров", style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = RezkaUiPalette.Surface,
                                    labelColor = RezkaUiPalette.TextSecondary,
                                    selectedContainerColor = RezkaUiPalette.Accent,
                                    selectedLabelColor = Color.White
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (state.selectedSubtitle == null) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                )
                            )
                            state.subtitles.forEach { track ->
                                val isSelected = state.selectedSubtitle?.url == track.url
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectSubtitle(track) },
                                    label = { Text(track.lang, style = MaterialTheme.typography.labelMedium) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = RezkaUiPalette.Surface,
                                        labelColor = RezkaUiPalette.TextSecondary,
                                        selectedContainerColor = RezkaUiPalette.Accent,
                                        selectedLabelColor = Color.White
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                    )
                                )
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
                Button(
                    onClick = onPrimaryAction,
                    enabled = !state.isStreamsLoading && !actionUrl.isNullOrBlank() && !state.isBatchDownloading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RezkaUiPalette.Accent,
                        contentColor = Color.White,
                        disabledContainerColor = RezkaUiPalette.Border
                    )
                ) {
                    Icon(
                        imageVector = if (mode == StreamPickerMode.WATCH) Icons.Rounded.PlayArrow else Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = buildString {
                            append(if (mode == StreamPickerMode.WATCH) "Смотреть" else "Скачать")
                            if (selectedStream != null) append(" • ${selectedStream.quality}")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (mode == StreamPickerMode.WATCH) onExternalPlayer() else onExternalDownloader()
                        },
                        enabled = !actionUrl.isNullOrBlank(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RezkaUiPalette.Border)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = RezkaUiPalette.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mode == StreamPickerMode.WATCH) "Внешний плеер" else "1DM / ADM",
                            color = RezkaUiPalette.TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { actionUrl?.let(onCopyLink) },
                        enabled = !actionUrl.isNullOrBlank(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, RezkaUiPalette.Border)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = RezkaUiPalette.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Копировать ссылку",
                            color = RezkaUiPalette.TextPrimary,
                            fontSize = 12.sp,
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
private fun EpisodePill(
    label: String,
    selected: Boolean,
    downloadStatus: DownloadStatus?,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Surface
            )
            .border(
                width = 1.dp,
                color = when {
                    selected -> RezkaUiPalette.Accent
                    downloadStatus == DownloadStatus.COMPLETED -> RezkaUiPalette.Success
                    else -> RezkaUiPalette.Border
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "Сер. $label",
                color = if (selected) Color.White else RezkaUiPalette.TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            when (downloadStatus) {
                DownloadStatus.COMPLETED -> {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Скачано",
                        tint = if (selected) Color.White else RezkaUiPalette.Success,
                        modifier = Modifier.size(14.dp)
                    )
                }

                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    CircularProgressIndicator(
                        color = if (selected) Color.White else RezkaUiPalette.Accent,
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp
                    )
                }

                else -> Unit
            }
        }
    }
}

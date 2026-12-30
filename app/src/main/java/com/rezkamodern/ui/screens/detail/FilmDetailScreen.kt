package com.rezkamodern.ui.screens.detail

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.data.download.ExternalDownloadHelper
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.CollectionItem
import com.rezkamodern.domain.model.CommentItem
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmDetails
import com.rezkamodern.domain.model.PersonItem
import com.rezkamodern.domain.model.ScheduleGroup
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.RatingBadge
import com.rezkamodern.ui.components.ShimmerBox
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.formatDownloadStatusSummary
import com.rezkamodern.ui.navigation.formatDurationMs
import com.rezkamodern.ui.navigation.singleViewModelFactory
import com.rezkamodern.ui.theme.PosterColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilmDetailScreen(
    filmUrl: String,
    container: AppContainer,
    onBack: () -> Unit,
    onFilmClick: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBrowse: (String, String) -> Unit = { _, _ -> }
) {
    val viewModel: FilmDetailViewModel = viewModel(
        key = "detail_$filmUrl",
        factory = singleViewModelFactory {
            FilmDetailViewModel(
                filmUrl = filmUrl,
                repository = container.repository,
                appSettings = container.appSettings,
                downloadFacade = container.downloadFacade
            )
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val maybeRequestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var expandDescription by rememberSaveable { mutableStateOf(false) }
    var expandSchedule by rememberSaveable { mutableStateOf(false) }
    var expandCollection by rememberSaveable { mutableStateOf(false) }
    var showBookmarksDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DetailEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is DetailEvent.DownloadEnqueued -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Загрузки",
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onOpenDownloads()
                    }
                }
                is DetailEvent.OpenPlayer -> {
                    context.startActivity(PlayerActivity.createIntent(context, event.args))
                }
                is DetailEvent.OpenExternalPlayer -> {
                    val ok = ExternalDownloadHelper.openInExternalPlayer(
                        context,
                        event.title,
                        event.url,
                        event.subtitleUrl
                    )
                    if (!ok) {
                        snackbarHostState.showSnackbar("Не найден внешний видеоплеер")
                    }
                }
                is DetailEvent.OpenExternalDownloader -> {
                    val ok = ExternalDownloadHelper.openInExternalDownloader(
                        context,
                        event.title,
                        event.url
                    )
                    if (!ok) {
                        snackbarHostState.showSnackbar("Не найден менеджер загрузок (1DM / ADM)")
                    }
                }
                is DetailEvent.OpenTrailerUrl -> {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(event.url))
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        snackbarHostState.showSnackbar("Не удалось открыть трейлер")
                    }
                }
                DetailEvent.ShowLoginPrompt -> {
                    snackbarHostState.showSnackbar("Войдите в аккаунт в настройках, чтобы сохранять закладки")
                }
            }
        }
    }

    Scaffold(
        containerColor = RezkaUiPalette.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.isLoading -> {
                    DetailLoadingSkeleton(onBack = onBack)
                }

                state.errorMessage != null || state.details == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = RezkaUiPalette.TextPrimary
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ErrorState(
                                message = state.errorMessage ?: "Ошибка загрузки",
                                onRetry = { viewModel.loadDetails(forceRefresh = true) },
                                secondaryActionLabel = if (state.isSwitchingMirror) {
                                    "Подбор зеркала..."
                                } else {
                                    "Подобрать зеркало"
                                },
                                onSecondaryAction = { viewModel.autoSwitchMirror() },
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextButton(onClick = onOpenSettings) {
                                Text(
                                    text = "Выбрать зеркало вручную",
                                    color = RezkaUiPalette.TextSecondary
                                )
                            }
                        }
                    }
                }

                else -> {
                    val details = state.details!!
                    val hasAnyBookmark = state.bookmarks.any { it.isChecked }
                    val offlineCompletedCount = state.filmDownloads.count {
                        it.status == DownloadStatus.COMPLETED
                    }
                    val nonCompletedDownloads = state.filmDownloads.filter {
                        it.status == DownloadStatus.QUEUED ||
                            it.status == DownloadStatus.DOWNLOADING ||
                            it.status == DownloadStatus.PAUSED ||
                            it.status == DownloadStatus.FAILED
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 36.dp)
                    ) {
                        // Hero Backdrop + Title + First-fold CTAs
                        item(key = "hero") {
                            HeroSection(
                                details = details,
                                state = state,
                                offlineCompletedCount = offlineCompletedCount,
                                activeFilmDownloads = nonCompletedDownloads,
                                hasAnyBookmark = hasAnyBookmark,
                                onBack = onBack,
                                onOpenDownloads = onOpenDownloads,
                                onWatchClick = viewModel::resumePrimary,
                                onDownloadClick = { viewModel.openStreamPicker(StreamPickerMode.DOWNLOAD) },
                                onBookmarkClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (!state.userSettings.isLoggedIn) {
                                        onOpenSettings()
                                    } else {
                                        showBookmarksDialog = true
                                    }
                                },
                                onTrailerClick = viewModel::loadTrailer,
                                onShareClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, details.title)
                                        putExtra(Intent.EXTRA_TEXT, "${details.title}\n${details.url}")
                                    }
                                    try {
                                        context.startActivity(Intent.createChooser(shareIntent, "Поделиться"))
                                    } catch (_: ActivityNotFoundException) {
                                    }
                                }
                            )
                        }

                        if (nonCompletedDownloads.isNotEmpty()) {
                            item(key = "film_downloads_inline") {
                                FilmDownloadsInlineCard(
                                    tasks = nonCompletedDownloads,
                                    onPause = viewModel::pauseDownload,
                                    onResume = viewModel::resumeDownload,
                                    onRetry = viewModel::retryDownload,
                                    onCancel = viewModel::cancelDownload,
                                    onOpenDownloads = onOpenDownloads,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }

                        // Genres chips
                        if (details.genres.isNotEmpty()) {
                            item(key = "genres") {
                                val genreLinkMap = remember(details.genreLinks) {
                                    details.genreLinks.associateBy { it.name.trim().lowercase() }
                                }
                                FlowRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    details.genres.forEach { genre ->
                                        val link = genreLinkMap[genre.trim().lowercase()]
                                        val clickable = link != null && link.url.isNotBlank()
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(RezkaUiPalette.Surface)
                                                .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(8.dp))
                                                .then(
                                                    if (clickable) {
                                                        Modifier.clickable {
                                                            onOpenBrowse(link!!.name, link.url)
                                                        }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = genre,
                                                color = if (clickable) {
                                                    RezkaUiPalette.TextPrimary.copy(alpha = 0.88f)
                                                } else {
                                                    RezkaUiPalette.TextSecondary
                                                },
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Expandable description
                        if (details.description.isNotBlank()) {
                            item(key = "description") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = details.description,
                                        color = RezkaUiPalette.TextPrimary.copy(alpha = 0.9f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 21.sp,
                                        maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (expandDescription) "Свернуть" else "Развернуть",
                                        color = RezkaUiPalette.Accent,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .clickable { expandDescription = !expandDescription }
                                    )
                                }
                            }
                        }

                        // Quick voice/episode trigger pill
                        if (details.voices.isNotEmpty()) {
                            item(key = "voice_selector_preview") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(RezkaUiPalette.Surface)
                                        .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
                                        .clickable { viewModel.openStreamPicker(StreamPickerMode.WATCH) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Озвучка и выбор серии",
                                            color = RezkaUiPalette.TextSecondary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        val selectedLabel = buildString {
                                            append(state.selectedVoice?.name ?: details.voices.first().name)
                                            if (details.isSeries && !state.selectedSeasonId.isNullOrBlank() && !state.selectedEpisodeId.isNullOrBlank()) {
                                                append(" • S${state.selectedSeasonId} E${state.selectedEpisodeId}")
                                            }
                                            if (!state.selectedQuality.isNullOrBlank()) {
                                                append(" • ${state.selectedQuality}")
                                            }
                                        }
                                        Text(
                                            text = selectedLabel,
                                            color = RezkaUiPalette.TextPrimary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Изменить",
                                        color = RezkaUiPalette.Accent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        // Cast & Directors
                        val castList = (details.directors + details.actors).distinctBy { "${it.id}_${it.name}" }
                        if (castList.isNotEmpty()) {
                            item(key = "cast_header") {
                                SectionHeader("В ролях и создатели")
                            }
                            item(key = "cast_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        items = castList,
                                        key = { "${it.id}_${it.name}_${it.role}" }
                                    ) { person ->
                                        CastCard(
                                            person = person,
                                            onClick = if (person.url.isNotBlank()) {
                                                { onOpenBrowse(person.name, person.url) }
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Collapsible Schedule
                        if (details.schedule.isNotEmpty()) {
                            item(key = "schedule_section") {
                                CollapsibleSectionHeader(
                                    title = "Расписание серий",
                                    expanded = expandSchedule,
                                    onClick = { expandSchedule = !expandSchedule }
                                )
                                if (expandSchedule) {
                                    ScheduleSectionContent(groups = details.schedule)
                                }
                            }
                        }

                        // Collapsible Collection
                        if (details.collection.isNotEmpty()) {
                            item(key = "collection_section") {
                                CollapsibleSectionHeader(
                                    title = "Из этой серии (${details.collection.size})",
                                    expanded = expandCollection,
                                    onClick = { expandCollection = !expandCollection }
                                )
                                if (expandCollection) {
                                    CollectionSectionContent(
                                        items = details.collection,
                                        onItemClick = onFilmClick
                                    )
                                }
                            }
                        }

                        // Related films
                        if (details.related.isNotEmpty()) {
                            item(key = "related_header") {
                                SectionHeader("Похожие")
                            }
                            item(key = "related_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(details.related, key = { it.url }) { film ->
                                        FilmCard(
                                            film = film,
                                            onClick = { onFilmClick(film.url) },
                                            modifier = Modifier.width(122.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Comments
                        item(key = "comments_header") {
                            SectionHeader("Комментарии")
                        }
                        if (!state.commentsLoadedOnce && !state.isCommentsLoading) {
                            item(key = "comments_load_btn") {
                                OutlinedButton(
                                    onClick = viewModel::loadMoreComments,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, RezkaUiPalette.Border)
                                ) {
                                    Text(
                                        text = "Загрузить комментарии",
                                        color = RezkaUiPalette.TextPrimary
                                    )
                                }
                            }
                        } else {
                            items(
                                items = state.comments,
                                key = { "cmt_${it.id}" }
                            ) { comment ->
                                CommentCard(comment = comment)
                            }
                            if (state.isCommentsLoading) {
                                item(key = "comments_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = RezkaUiPalette.Accent,
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                            } else if (state.commentsError != null) {
                                item(key = "comments_error") {
                                    TextButton(
                                        onClick = viewModel::loadMoreComments,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Text(
                                            text = "${state.commentsError}. Повторить",
                                            color = RezkaUiPalette.Accent
                                        )
                                    }
                                }
                            } else if (state.comments.isEmpty() && state.commentsLoadedOnce) {
                                item(key = "comments_empty") {
                                    Text(
                                        text = "Комментариев пока нет",
                                        color = RezkaUiPalette.TextSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                    )
                                }
                            } else if (state.hasMoreComments) {
                                item(key = "comments_more") {
                                    TextButton(
                                        onClick = viewModel::loadMoreComments,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Text(
                                            text = "Показать ещё комментарии",
                                            color = RezkaUiPalette.Accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Unified StreamPickerBottomSheet
                    val pickerMode = state.pickerMode
                    if (pickerMode != null) {
                        StreamPickerBottomSheet(
                            mode = pickerMode,
                            state = state,
                            onSelectVoice = viewModel::selectVoice,
                            onSelectSeason = viewModel::selectSeason,
                            onSelectEpisode = viewModel::selectEpisode,
                            onSelectQuality = viewModel::selectQuality,
                            onSelectSubtitle = viewModel::selectSubtitle,
                            onPrimaryAction = {
                                if (pickerMode == StreamPickerMode.WATCH) {
                                    viewModel.playSelected(forceExternal = false)
                                } else {
                                    maybeRequestNotificationPermission()
                                    viewModel.downloadSelected(useExternalDownloaderOverride = false)
                                }
                            },
                            onExternalPlayer = { viewModel.playSelected(forceExternal = true) },
                            onExternalDownloader = { viewModel.downloadSelected(useExternalDownloaderOverride = true) },
                            onCopyLink = { url ->
                                ExternalDownloadHelper.copyLinkToClipboard(context, details.title, url)
                                viewModel.dismissStreamPicker()
                            },
                            onDownloadSeason = {
                                maybeRequestNotificationPermission()
                                viewModel.downloadSelectedSeason()
                            },
                            onDownloadSelectedEpisodes = { episodeIds ->
                                maybeRequestNotificationPermission()
                                viewModel.downloadSelectedEpisodes(episodeIds)
                            },
                            onRetryStreams = viewModel::retryStreams,
                            onOpenDownloads = {
                                viewModel.dismissStreamPicker()
                                onOpenDownloads()
                            },
                            onPauseDownload = viewModel::pauseDownload,
                            onResumeDownload = { taskId ->
                                maybeRequestNotificationPermission()
                                viewModel.resumeDownload(taskId)
                            },
                            onRetryDownload = { taskId ->
                                maybeRequestNotificationPermission()
                                viewModel.retryDownload(taskId)
                            },
                            onCancelDownload = viewModel::cancelDownload,
                            onPlayOffline = viewModel::playOfflineDownload,
                            onDismiss = viewModel::dismissStreamPicker
                        )
                    }

                    // Bookmarks Dialog
                    if (showBookmarksDialog) {
                        AlertDialog(
                            onDismissRequest = { showBookmarksDialog = false },
                            containerColor = RezkaUiPalette.Elevated,
                            titleContentColor = RezkaUiPalette.TextPrimary,
                            textContentColor = RezkaUiPalette.TextPrimary,
                            title = { Text("Закладки", fontWeight = FontWeight.Bold) },
                            text = {
                                if (state.bookmarks.isEmpty()) {
                                    Text(
                                        text = "Категории закладок не найдены. Создайте список в разделе «Библиотека».",
                                        color = RezkaUiPalette.TextSecondary
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        state.bookmarks.forEach { cat ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable(enabled = !state.isUpdatingBookmark) {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        viewModel.toggleBookmark(cat.id)
                                                    }
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = cat.isChecked,
                                                    onCheckedChange = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        viewModel.toggleBookmark(cat.id)
                                                    },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = RezkaUiPalette.Accent,
                                                        uncheckedColor = RezkaUiPalette.TextSecondary
                                                    )
                                                )
                                                Text(
                                                    text = cat.name,
                                                    color = RezkaUiPalette.TextPrimary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = cat.count.toString(),
                                                    color = RezkaUiPalette.TextSecondary,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showBookmarksDialog = false }) {
                                    Text("Готово", color = RezkaUiPalette.Accent)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmDownloadsInlineCard(
    tasks: List<DownloadTaskInfo>,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCancel: (String) -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Загрузки этого тайтла (${tasks.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = RezkaUiPalette.TextPrimary
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenDownloads)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Все загрузки",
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

        tasks.take(3).forEach { task ->
            val progress = if (task.totalBytes > 0L) {
                (task.downloadedBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
            } else null
            val statusColor = when (task.status) {
                DownloadStatus.DOWNLOADING -> RezkaUiPalette.Accent
                DownloadStatus.FAILED -> Color(0xFFFF6B6B)
                DownloadStatus.PAUSED -> RezkaUiPalette.Gold
                else -> RezkaUiPalette.TextSecondary
            }
            val label = buildString {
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
                            text = label,
                            color = RezkaUiPalette.TextPrimary,
                            fontSize = 12.sp,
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
                                IconButton(
                                    onClick = { onPause(task.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Pause,
                                        contentDescription = "Пауза",
                                        tint = RezkaUiPalette.TextPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DownloadStatus.PAUSED -> {
                                IconButton(
                                    onClick = { onResume(task.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Продолжить",
                                        tint = RezkaUiPalette.Accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DownloadStatus.FAILED -> {
                                IconButton(
                                    onClick = { onRetry(task.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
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
                        IconButton(
                            onClick = { onCancel(task.id) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Отменить",
                                tint = RezkaUiPalette.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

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
                } else if (task.status == DownloadStatus.DOWNLOADING || task.status == DownloadStatus.QUEUED) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = statusColor,
                        trackColor = RezkaUiPalette.Background
                    )
                }

                if (!task.errorMessage.isNullOrBlank()) {
                    Text(
                        text = task.errorMessage,
                        color = if (task.status == DownloadStatus.FAILED) Color(0xFFFF8A80) else RezkaUiPalette.TextSecondary,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (tasks.size > 3) {
            Text(
                text = "И ещё ${tasks.size - 3} в очереди — нажмите «Все загрузки»",
                color = RezkaUiPalette.TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier.clickable(onClick = onOpenDownloads)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroSection(
    details: FilmDetails,
    state: FilmDetailUiState,
    offlineCompletedCount: Int,
    activeFilmDownloads: List<DownloadTaskInfo>,
    hasAnyBookmark: Boolean,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    onWatchClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onTrailerClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val progress = state.latestProgress
    val primaryLabel = when {
        progress != null && !progress.season.isNullOrBlank() && !progress.episode.isNullOrBlank() ->
            "Продолжить S${progress.season} E${progress.episode} • ${formatDurationMs(progress.positionMs)}"
        progress != null && progress.positionMs > 0L ->
            "Продолжить • ${formatDurationMs(progress.positionMs)}"
        else -> "Смотреть"
    }

    val posterUrl = details.posterUrl.ifBlank { details.fullPosterUrl }
    val fallbackAccent = RezkaUiPalette.Accent
    var extractedPosterAccent by remember(posterUrl) { mutableStateOf(fallbackAccent) }
    var extractedForUrl by remember(posterUrl) { mutableStateOf<String?>(null) }
    var pendingBitmap by remember(posterUrl) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(posterUrl, pendingBitmap) {
        val bitmap = pendingBitmap ?: return@LaunchedEffect
        if (extractedForUrl == posterUrl) {
            pendingBitmap = null
            return@LaunchedEffect
        }
        val accent = withContext(Dispatchers.Default) {
            PosterColorExtractor.extractAccentColor(bitmap, fallbackAccent)
        }
        extractedPosterAccent = accent
        extractedForUrl = posterUrl
        pendingBitmap = null
    }

    val animatedGlowColor by animateColorAsState(
        targetValue = extractedPosterAccent,
        animationSpec = tween(durationMillis = 650),
        label = "heroPosterAccentGlow"
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        // Blurred hero backdrop
        AsyncImage(
            model = details.fullPosterUrl.ifBlank { details.posterUrl },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .blur(20.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        0f to RezkaUiPalette.Background.copy(alpha = 0.45f),
                        0.45f to RezkaUiPalette.Background.copy(alpha = 0.72f),
                        1f to RezkaUiPalette.Background
                    )
                )
        )
        // Soft ambient glow derived from the poster's dominant accent color
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to animatedGlowColor.copy(alpha = 0.28f),
                            0.55f to animatedGlowColor.copy(alpha = 0.14f),
                            1f to Color.Transparent
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedGlowColor.copy(alpha = 0.30f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.24f, size.height * 0.48f),
                            radius = size.width * 0.85f
                        )
                    )
                }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp)
        ) {
            // Back bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        tint = Color.White
                    )
                }

                val liveDownloading = activeFilmDownloads.firstOrNull {
                    it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
                }
                when {
                    liveDownloading != null -> {
                        val pctText = if (liveDownloading.totalBytes > 0L) {
                            val pct = ((liveDownloading.downloadedBytes * 100L) / liveDownloading.totalBytes)
                                .toInt().coerceIn(0, 100)
                            " $pct%"
                        } else ""
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(RezkaUiPalette.Accent.copy(alpha = 0.25f))
                                .border(1.dp, RezkaUiPalette.Accent.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                                .clickable(onClick = onOpenDownloads)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                color = RezkaUiPalette.Accent,
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp
                            )
                            Text(
                                text = "Загрузки (${activeFilmDownloads.size})$pctText",
                                color = RezkaUiPalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    offlineCompletedCount > 0 -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(RezkaUiPalette.Success.copy(alpha = 0.22f))
                                .border(1.dp, RezkaUiPalette.Success.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .clickable(onClick = onOpenDownloads)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = RezkaUiPalette.Success,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Офлайн ($offlineCompletedCount)",
                                color = RezkaUiPalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Poster + Title block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = details.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { success ->
                        if (extractedForUrl != posterUrl) {
                            val bmp = (success.result.drawable as? BitmapDrawable)?.bitmap
                            if (bmp != null) {
                                pendingBitmap = bmp
                            }
                        }
                    },
                    modifier = Modifier
                        .width(114.dp)
                        .height(170.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RezkaUiPalette.Surface)
                        .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = RezkaUiPalette.TextPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (details.originalTitle.isNotBlank()) {
                        Text(
                            text = details.originalTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = RezkaUiPalette.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Compact meta chips
                    val metaParts = listOfNotNull(
                        details.year.takeIf { it.isNotBlank() },
                        details.countries.firstOrNull()?.takeIf { it.isNotBlank() },
                        details.runtime.takeIf { it.isNotBlank() }
                    )
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = RezkaUiPalette.TextSecondary
                        )
                    }

                    // Ratings
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (details.ratingImdb.isNotBlank()) {
                            RatingBadge(label = "IMDb", rating = details.ratingImdb)
                        }
                        if (details.ratingKp.isNotBlank()) {
                            RatingBadge(label = "КП", rating = details.ratingKp)
                        }
                        if (details.ratingHr.isNotBlank()) {
                            RatingBadge(label = "HR", rating = details.ratingHr)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Watch CTA
            Button(
                onClick = onWatchClick,
                enabled = !details.isPendingRelease,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RezkaUiPalette.Accent,
                    contentColor = Color.White,
                    disabledContainerColor = RezkaUiPalette.Border
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (details.isPendingRelease) "Скоро в доступе" else primaryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Icon Action Row (Download is ALWAYS visible for everyone!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ActionIconButton(
                    icon = Icons.Rounded.Download,
                    label = "Скачать",
                    tint = RezkaUiPalette.TextPrimary,
                    onClick = onDownloadClick
                )
                ActionIconButton(
                    icon = if (hasAnyBookmark) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = "Закладки",
                    tint = if (hasAnyBookmark) RezkaUiPalette.Accent else RezkaUiPalette.TextPrimary,
                    onClick = onBookmarkClick
                )
                ActionIconButton(
                    icon = Icons.Rounded.Movie,
                    label = if (state.isLoadingTrailer) "Загрузка..." else "Трейлер",
                    tint = RezkaUiPalette.TextPrimary,
                    enabled = !state.isLoadingTrailer,
                    onClick = onTrailerClick
                )
                ActionIconButton(
                    icon = Icons.Rounded.Share,
                    label = "Поделиться",
                    tint = RezkaUiPalette.TextPrimary,
                    onClick = onShareClick
                )
            }
        }
    }
}

@Composable
private fun ActionIconButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else RezkaUiPalette.TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = RezkaUiPalette.TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = RezkaUiPalette.TextPrimary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
    )
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = RezkaUiPalette.TextPrimary
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = if (expanded) "Свернуть" else "Развернуть",
            tint = RezkaUiPalette.TextSecondary
        )
    }
}

@Composable
private fun CastCard(
    person: PersonItem,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .width(82.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(RezkaUiPalette.Surface)
                .border(1.dp, RezkaUiPalette.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (person.photoUrl.isNotBlank()) {
                AsyncImage(
                    model = person.photoUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = person.name,
            style = MaterialTheme.typography.labelSmall,
            color = RezkaUiPalette.TextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        if (person.role.isNotBlank()) {
            Text(
                text = person.role,
                fontSize = 10.sp,
                color = RezkaUiPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ScheduleSectionContent(groups: List<ScheduleGroup>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        groups.forEach { group ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RezkaUiPalette.Surface)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = RezkaUiPalette.TextPrimary
                )
                group.items.forEach { entry ->
                    HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listOfNotNull(
                                    entry.episodeLabel.takeIf { it.isNotBlank() },
                                    entry.name.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = RezkaUiPalette.TextPrimary
                            )
                            if (entry.date.isNotBlank()) {
                                Text(
                                    text = entry.date,
                                    fontSize = 11.sp,
                                    color = RezkaUiPalette.TextSecondary
                                )
                            }
                        }
                        if (entry.statusText.isNotBlank()) {
                            Text(
                                text = entry.statusText,
                                fontSize = 11.sp,
                                color = if (entry.isReleased) RezkaUiPalette.Success else RezkaUiPalette.Gold,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollectionSectionContent(
    items: List<CollectionItem>,
    onItemClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(RezkaUiPalette.Surface)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(10.dp))
                    .clickable(enabled = !item.url.isNullOrBlank()) {
                        item.url?.let(onItemClick)
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${item.index}",
                    color = RezkaUiPalette.TextSecondary,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.width(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        color = RezkaUiPalette.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.year.isNotBlank()) {
                        Text(
                            text = item.year,
                            color = RezkaUiPalette.TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (item.rating.isNotBlank()) {
                    RatingBadge(label = "", rating = item.rating)
                }
            }
        }
    }
}

@Composable
private fun CommentCard(comment: CommentItem) {
    val startPadding = (16 + (comment.indent.coerceIn(0, 4) * 14)).dp
    val containsSpoiler = remember(comment.text) {
        comment.text.contains("спойлер", ignoreCase = true)
    }
    var spoilerRevealed by rememberSaveable(comment.id) { mutableStateOf(!containsSpoiler) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = 16.dp, top = 4.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(RezkaUiPalette.Elevated),
                contentAlignment = Alignment.Center
            ) {
                if (comment.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = comment.avatarUrl,
                        contentDescription = comment.author,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = RezkaUiPalette.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = comment.author,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = RezkaUiPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (comment.date.isNotBlank()) {
                    Text(
                        text = comment.date,
                        fontSize = 10.sp,
                        color = RezkaUiPalette.TextSecondary
                    )
                }
            }
            if (comment.likes > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbUp,
                        contentDescription = null,
                        tint = if (comment.isLiked) RezkaUiPalette.Accent else RezkaUiPalette.TextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = comment.likes.toString(),
                        fontSize = 11.sp,
                        color = RezkaUiPalette.TextSecondary
                    )
                }
            }
        }

        if (spoilerRevealed) {
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall,
                color = RezkaUiPalette.TextPrimary.copy(alpha = 0.9f),
                lineHeight = 18.sp
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(RezkaUiPalette.Elevated)
                    .clickable { spoilerRevealed = true }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Возможен спойлер — нажмите, чтобы показать",
                    color = RezkaUiPalette.Gold,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun DetailLoadingSkeleton(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RezkaUiPalette.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Назад",
                tint = RezkaUiPalette.TextPrimary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ShimmerBox(
                modifier = Modifier
                    .width(114.dp)
                    .height(170.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.9f).height(26.dp).clip(RoundedCornerShape(6.dp)))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f).height(16.dp).clip(RoundedCornerShape(6.dp)))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.75f).height(16.dp).clip(RoundedCornerShape(6.dp)))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(24.dp).clip(RoundedCornerShape(6.dp)))
            }
        }
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp)))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(10.dp)))
    }
}

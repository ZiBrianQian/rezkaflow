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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.rezkamodern.domain.model.EpisodeItem
import com.rezkamodern.domain.model.FilmDetails
import com.rezkamodern.domain.model.PersonItem
import com.rezkamodern.domain.model.ScheduleGroup
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchProgressInfo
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
import kotlinx.coroutines.delay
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
    var showPosterLightbox by rememberSaveable { mutableStateOf(false) }
    var bookmarkPopTrigger by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val showStickyTopBar by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280
        }
    }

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
                    val hasAnyCloudBookmark = state.bookmarks.any { it.isChecked }
                    val isBookmarkedAny = state.isLocallyBookmarked || hasAnyCloudBookmark
                    val offlineCompletedCount = state.filmDownloads.count {
                        it.status == DownloadStatus.COMPLETED
                    }
                    val nonCompletedDownloads = state.filmDownloads.filter {
                        it.status == DownloadStatus.QUEUED ||
                            it.status == DownloadStatus.DOWNLOADING ||
                            it.status == DownloadStatus.PAUSED ||
                            it.status == DownloadStatus.FAILED
                    }

                    val onBookmarkAction: () -> Unit = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        bookmarkPopTrigger++
                        if (!state.userSettings.isLoggedIn) {
                            viewModel.toggleLocalBookmark()
                        } else {
                            showBookmarksDialog = true
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 36.dp)
                    ) {
                        // Hero Backdrop + Title + First-fold CTAs
                        item(key = "hero") {
                            HeroSection(
                                details = details,
                                state = state,
                                heroScrollOffsetProvider = {
                                    if (listState.firstVisibleItemIndex == 0) {
                                        listState.firstVisibleItemScrollOffset
                                    } else {
                                        0
                                    }
                                },
                                offlineCompletedCount = offlineCompletedCount,
                                activeFilmDownloads = nonCompletedDownloads,
                                isBookmarkedAny = isBookmarkedAny,
                                bookmarkPopTrigger = bookmarkPopTrigger,
                                onBack = onBack,
                                onOpenDownloads = onOpenDownloads,
                                onPosterClick = { showPosterLightbox = true },
                                onWatchClick = viewModel::resumePrimary,
                                onDownloadClick = { viewModel.openStreamPicker(StreamPickerMode.DOWNLOAD) },
                                onBookmarkClick = onBookmarkAction,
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
                                        .animateContentSize()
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

                        // Inline Voice + Season + Episode strip directly on page
                        if (details.voices.isNotEmpty() || (details.isSeries && (state.seasons.isNotEmpty() || state.isSeasonsLoading))) {
                            item(key = "inline_media_selector") {
                                InlineVoiceEpisodeStrip(
                                    details = details,
                                    state = state,
                                    onSelectVoice = { voice ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectVoice(voice)
                                    },
                                    onSelectSeason = { seasonId ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.selectSeason(seasonId)
                                    },
                                    onPlayEpisode = { seasonId, episodeId ->
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.playInlineEpisode(seasonId, episodeId)
                                    },
                                    onRetryStreams = viewModel::retryStreams,
                                    onOpenDownloadPicker = {
                                        viewModel.openStreamPicker(StreamPickerMode.DOWNLOAD)
                                    }
                                )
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
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize()
                                ) {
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
                        }

                        // Collapsible Collection
                        if (details.collection.isNotEmpty()) {
                            item(key = "collection_section") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize()
                                ) {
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
                                            color = RezkaUiPalette.Error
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

                    // Scroll-driven collapsing sticky top bar
                    AnimatedVisibility(
                        visible = showStickyTopBar,
                        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { -it / 3 },
                        exit = fadeOut(tween(150)) + slideOutVertically(tween(160)) { -it / 3 },
                        modifier = Modifier.align(Alignment.TopCenter)
                    ) {
                        CollapsingDetailTopBar(
                            title = details.title,
                            isBookmarked = isBookmarkedAny,
                            isPendingRelease = details.isPendingRelease,
                            onBack = onBack,
                            onBookmarkClick = onBookmarkAction,
                            onWatchClick = viewModel::resumePrimary
                        )
                    }

                    // Fullscreen zoomable poster lightbox
                    if (showPosterLightbox) {
                        PosterLightboxDialog(
                            imageUrl = details.fullPosterUrl.ifBlank { details.posterUrl },
                            title = details.title,
                            onDismiss = { showPosterLightbox = false }
                        )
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

                    // Bookmarks Dialog (local offline favorite + HDRezka cloud categories)
                    if (showBookmarksDialog) {
                        AlertDialog(
                            onDismissRequest = { showBookmarksDialog = false },
                            containerColor = RezkaUiPalette.Elevated,
                            titleContentColor = RezkaUiPalette.TextPrimary,
                            textContentColor = RezkaUiPalette.TextPrimary,
                            title = { Text("Закладки", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(RezkaUiPalette.Surface)
                                            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(10.dp))
                                            .clickable {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleLocalBookmark()
                                            }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = state.isLocallyBookmarked,
                                            onCheckedChange = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.toggleLocalBookmark()
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = RezkaUiPalette.Accent,
                                                checkmarkColor = RezkaUiPalette.OnAccent,
                                                uncheckedColor = RezkaUiPalette.TextSecondary
                                            )
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Локальное избранное (офлайн)",
                                                color = RezkaUiPalette.TextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "Хранится на устройстве",
                                                color = RezkaUiPalette.TextSecondary,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = RezkaUiPalette.Border)
                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "Категории HDRezka",
                                        color = RezkaUiPalette.TextSecondary,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )

                                    if (state.bookmarks.isEmpty()) {
                                        Text(
                                            text = "Категории закладок не найдены. Создайте список в разделе «Библиотека».",
                                            color = RezkaUiPalette.TextSecondary,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    } else {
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
                                                        checkmarkColor = RezkaUiPalette.OnAccent,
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
                DownloadStatus.FAILED -> RezkaUiPalette.Error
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
                        color = if (task.status == DownloadStatus.FAILED) RezkaUiPalette.Error else RezkaUiPalette.TextSecondary,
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

@Composable
private fun CollapsingDetailTopBar(
    title: String,
    isBookmarked: Boolean,
    isPendingRelease: Boolean,
    onBack: () -> Unit,
    onBookmarkClick: () -> Unit,
    onWatchClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(RezkaUiPalette.Surface.copy(alpha = 0.96f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    tint = RezkaUiPalette.TextPrimary
                )
            }
            Text(
                text = title,
                color = RezkaUiPalette.TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onBookmarkClick,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (isBookmarked) "В избранном" else "Избранное",
                    tint = if (isBookmarked) RezkaUiPalette.Accent else RezkaUiPalette.TextPrimary
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isPendingRelease) RezkaUiPalette.Border else RezkaUiPalette.Accent
                    )
                    .clickable(enabled = !isPendingRelease, onClick = onWatchClick)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isPendingRelease) RezkaUiPalette.TextSecondary else RezkaUiPalette.OnAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Смотреть",
                    color = if (isPendingRelease) RezkaUiPalette.TextSecondary else RezkaUiPalette.OnAccent,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(color = RezkaUiPalette.Border, thickness = 0.5.dp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroSection(
    details: FilmDetails,
    state: FilmDetailUiState,
    heroScrollOffsetProvider: () -> Int,
    offlineCompletedCount: Int,
    activeFilmDownloads: List<DownloadTaskInfo>,
    isBookmarkedAny: Boolean,
    bookmarkPopTrigger: Int,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    onPosterClick: () -> Unit,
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
    val isLight = RezkaUiPalette.IsLight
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

    var bookmarkPopped by remember { mutableStateOf(false) }
    LaunchedEffect(bookmarkPopTrigger) {
        if (bookmarkPopTrigger > 0) {
            bookmarkPopped = true
            delay(120)
            bookmarkPopped = false
        }
    }
    val bookmarkScale by animateFloatAsState(
        targetValue = if (bookmarkPopped) 1.28f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bookmarkBounce"
    )

    Box(modifier = Modifier.fillMaxWidth()) {
        // Blurred hero backdrop with gentle scroll parallax
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(350.dp)
                .clipToBounds()
        ) {
            AsyncImage(
                model = details.fullPosterUrl.ifBlank { details.posterUrl },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(390.dp)
                    .graphicsLayer {
                        val maxShiftPx = 64.dp.toPx()
                        scaleX = 1.08f
                        scaleY = 1.32f
                        translationY = (heroScrollOffsetProvider() * 0.32f).coerceIn(0f, maxShiftPx)
                    }
                    .blur(20.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isLight) {
                            Brush.verticalGradient(
                                0f to RezkaUiPalette.Background.copy(alpha = 0.25f),
                                0.38f to RezkaUiPalette.Background.copy(alpha = 0.72f),
                                0.70f to RezkaUiPalette.Background.copy(alpha = 0.94f),
                                1f to RezkaUiPalette.Background
                            )
                        } else {
                            Brush.verticalGradient(
                                0f to RezkaUiPalette.Background.copy(alpha = 0.45f),
                                0.45f to RezkaUiPalette.Background.copy(alpha = 0.72f),
                                1f to RezkaUiPalette.Background
                            )
                        }
                    )
            )
        }
        // Soft ambient glow derived from the poster's dominant accent color
        val topGlowAlpha = if (isLight) 0.16f else 0.28f
        val midGlowAlpha = if (isLight) 0.07f else 0.14f
        val radialGlowAlpha = if (isLight) 0.16f else 0.30f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to animatedGlowColor.copy(alpha = topGlowAlpha),
                            0.55f to animatedGlowColor.copy(alpha = midGlowAlpha),
                            1f to Color.Transparent
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedGlowColor.copy(alpha = radialGlowAlpha),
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
            // Back bar (dark-scrim pill stays legible over any poster in both Light & Dark themes)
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
                                .background(Color.Black.copy(alpha = 0.58f))
                                .border(1.dp, RezkaUiPalette.Accent.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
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
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    offlineCompletedCount > 0 -> {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.58f))
                                .border(1.dp, RezkaUiPalette.Success.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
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
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Poster (tappable for zoomable fullscreen lightbox) + Title block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = "${details.title} — открыть постер",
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
                        .clickable(onClick = onPosterClick)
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

                    // Ratings on background surface (crisp contrast in Light & Dark modes)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (details.ratingImdb.isNotBlank()) {
                            RatingBadge(label = "IMDb", rating = details.ratingImdb, onPoster = false)
                        }
                        if (details.ratingKp.isNotBlank()) {
                            RatingBadge(label = "КП", rating = details.ratingKp, onPoster = false)
                        }
                        if (details.ratingHr.isNotBlank()) {
                            RatingBadge(label = "HR", rating = details.ratingHr, onPoster = false)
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
                    contentColor = RezkaUiPalette.OnAccent,
                    disabledContainerColor = RezkaUiPalette.Border,
                    disabledContentColor = RezkaUiPalette.TextSecondary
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

            // Icon Action Row (Download & Local Favorite work without login!)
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
                    icon = if (isBookmarkedAny) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isBookmarkedAny) "В избранном" else "Избранное",
                    tint = if (isBookmarkedAny) RezkaUiPalette.Accent else RezkaUiPalette.TextPrimary,
                    iconModifier = Modifier.scale(bookmarkScale),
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
private fun InlineVoiceEpisodeStrip(
    details: FilmDetails,
    state: FilmDetailUiState,
    onSelectVoice: (VoiceItem) -> Unit,
    onSelectSeason: (String) -> Unit,
    onPlayEpisode: (String, String) -> Unit,
    onRetryStreams: () -> Unit,
    onOpenDownloadPicker: () -> Unit
) {
    val selectedSeason: SeasonItem? = state.seasons.firstOrNull { it.seasonId == state.selectedSeasonId }
        ?: state.seasons.firstOrNull()
    val voiceListState = rememberLazyListState()
    val episodeListState = rememberLazyListState()

    LaunchedEffect(details.id, state.selectedVoice?.id) {
        val idx = details.voices.indexOfFirst { it.id == state.selectedVoice?.id }
        if (idx > 2) {
            runCatching { voiceListState.animateScrollToItem((idx - 1).coerceAtLeast(0)) }
        }
    }

    LaunchedEffect(selectedSeason?.seasonId, selectedSeason?.episodes?.size) {
        val episodes = selectedSeason?.episodes.orEmpty()
        val idx = episodes.indexOfFirst { it.episodeId == state.selectedEpisodeId }
        if (idx > 3) {
            runCatching { episodeListState.animateScrollToItem((idx - 1).coerceAtLeast(0)) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
            .animateContentSize()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + compact «Все / Скачать» chip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (details.isSeries) "Озвучка и серии" else "Озвучка",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = RezkaUiPalette.TextPrimary
                )
                if (!state.selectedQuality.isNullOrBlank() && !details.isSeries) {
                    Text(
                        text = "Качество: ${state.selectedQuality}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RezkaUiPalette.TextSecondary
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(RezkaUiPalette.Elevated)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenDownloadPicker)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Все / Скачать",
                    color = RezkaUiPalette.TextPrimary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        // Voice chips
        if (details.voices.isNotEmpty()) {
            LazyRow(
                state = voiceListState,
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(details.voices, key = { it.id }) { voice ->
                    val isSelected = state.selectedVoice?.id == voice.id
                    val isLastUsed = details.lastVoiceId == voice.id ||
                        state.latestProgress?.voiceId == voice.id
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.Elevated
                            )
                            .border(
                                width = 1.dp,
                                color = when {
                                    isSelected -> RezkaUiPalette.Accent
                                    isLastUsed -> RezkaUiPalette.Accent.copy(alpha = 0.6f)
                                    else -> RezkaUiPalette.Border
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectVoice(voice) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = voice.name,
                            color = if (isSelected) RezkaUiPalette.OnAccent else RezkaUiPalette.TextPrimary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (voice.isPremium) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Премиум",
                                tint = if (isSelected) RezkaUiPalette.OnAccent else RezkaUiPalette.Gold,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (isLastUsed && !isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(RezkaUiPalette.Accent)
                            )
                        }
                    }
                }
            }
        }

        // Seasons + 1-tap Episodes for series
        if (details.isSeries) {
            when {
                state.isSeasonsLoading -> {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = RezkaUiPalette.Accent,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Загрузка сезонов и серий...",
                            style = MaterialTheme.typography.bodySmall,
                            color = RezkaUiPalette.TextSecondary
                        )
                    }
                }

                state.seasons.isNotEmpty() -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.seasons, key = { it.seasonId }) { season ->
                            val isSelected = season.seasonId == (selectedSeason?.seasonId ?: state.selectedSeasonId)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isSelected) {
                                            RezkaUiPalette.Accent.copy(alpha = if (RezkaUiPalette.IsLight) 0.14f else 0.2f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.Border,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                                    .clickable { onSelectSeason(season.seasonId) }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = season.title.ifBlank { "Сезон ${season.seasonId}" },
                                    color = if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.TextSecondary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (selectedSeason != null && selectedSeason.episodes.isNotEmpty()) {
                        LazyRow(
                            state = episodeListState,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(
                                items = selectedSeason.episodes,
                                key = { "${it.seasonId}_${it.episodeId}" }
                            ) { ep ->
                                val epKey = "${ep.seasonId}_${ep.episodeId}"
                                val epProgress: WatchProgressInfo? = state.episodeProgressMap[epKey]
                                val progressFraction = if (epProgress != null && epProgress.durationMs > 0L) {
                                    (epProgress.positionMs.toFloat() / epProgress.durationMs.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val dlInfo = state.filmDownloads.firstOrNull { dl ->
                                    dl.season == ep.seasonId &&
                                        dl.episode == ep.episodeId &&
                                        dl.voiceId == state.selectedVoice?.id
                                } ?: state.filmDownloads.firstOrNull { dl ->
                                    dl.season == ep.seasonId && dl.episode == ep.episodeId
                                }
                                InlineEpisodePill(
                                    episode = ep,
                                    isSelected = state.selectedSeasonId == ep.seasonId &&
                                        state.selectedEpisodeId == ep.episodeId,
                                    progressFraction = progressFraction,
                                    downloadStatus = dlInfo?.status,
                                    isLaunching = state.launchingInlineEpisodeKey == epKey,
                                    onClick = { onPlayEpisode(ep.seasonId, ep.episodeId) }
                                )
                            }
                            item(key = "inline_download_all_chip") {
                                Row(
                                    modifier = Modifier
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(RezkaUiPalette.Elevated)
                                        .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(11.dp))
                                        .clickable(onClick = onOpenDownloadPicker)
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = RezkaUiPalette.Accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Скачать",
                                        color = RezkaUiPalette.TextPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                state.streamError != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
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
                            Text("Повторить", color = RezkaUiPalette.Accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineEpisodePill(
    episode: EpisodeItem,
    isSelected: Boolean,
    progressFraction: Float,
    downloadStatus: DownloadStatus?,
    isLaunching: Boolean,
    onClick: () -> Unit
) {
    val isWatched = progressFraction >= 0.85f
    val isInProgress = progressFraction >= 0.03f && !isWatched
    val isOffline = downloadStatus == DownloadStatus.COMPLETED
    val isDownloading = downloadStatus == DownloadStatus.DOWNLOADING || downloadStatus == DownloadStatus.QUEUED

    val containerBg = if (isSelected) {
        RezkaUiPalette.Accent.copy(alpha = if (RezkaUiPalette.IsLight) 0.14f else 0.2f)
    } else {
        RezkaUiPalette.Elevated
    }
    val borderColor = when {
        isSelected -> RezkaUiPalette.Accent
        isOffline -> RezkaUiPalette.Success.copy(alpha = 0.7f)
        downloadStatus == DownloadStatus.FAILED -> RezkaUiPalette.Error.copy(alpha = 0.7f)
        else -> RezkaUiPalette.Border
    }

    Box(
        modifier = Modifier
            .widthIn(min = 72.dp)
            .height(46.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(containerBg)
            .border(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(11.dp))
            .clickable(enabled = !isLaunching, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            when {
                isLaunching -> {
                    CircularProgressIndicator(
                        color = RezkaUiPalette.Accent,
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 2.dp
                    )
                }
                isWatched -> {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Просмотрено",
                        tint = RezkaUiPalette.Success,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = "Сер. ${episode.episodeId}",
                color = if (isSelected) RezkaUiPalette.Accent else RezkaUiPalette.TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
            when {
                isOffline -> {
                    Icon(
                        imageVector = Icons.Rounded.OfflinePin,
                        contentDescription = "Скачано офлайн",
                        tint = RezkaUiPalette.Success,
                        modifier = Modifier.size(14.dp)
                    )
                }
                isDownloading -> {
                    CircularProgressIndicator(
                        color = RezkaUiPalette.Accent,
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.6.dp
                    )
                }
            }
        }

        if (isInProgress) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(RezkaUiPalette.Border.copy(alpha = 0.7f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction.coerceIn(0.03f, 0.85f))
                        .height(3.dp)
                        .background(RezkaUiPalette.Accent)
                )
            }
        }
    }
}

@Composable
private fun PosterLightboxDialog(
    imageUrl: String,
    title: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .onSizeChanged { containerSize = it }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.05f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        if (nextScale <= 1.01f) {
                            offset = Offset.Zero
                        } else {
                            val maxX = (containerSize.width * (nextScale - 1f)) / 2f
                            val maxY = (containerSize.height * (nextScale - 1f)) / 2f
                            offset = Offset(
                                x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        }
                    }
                }
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = Color.White
                    )
                }
            }

            if (title.isNotBlank()) {
                Text(
                    text = title,
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 28.dp)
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
    iconModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) tint else RezkaUiPalette.TextSecondary,
            modifier = iconModifier.size(22.dp)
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
                    RatingBadge(label = "", rating = item.rating, onPoster = false)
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

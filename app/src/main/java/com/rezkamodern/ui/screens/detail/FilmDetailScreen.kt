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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.PersonItem
import com.rezkamodern.domain.model.ScheduleGroup
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.ui.components.AmbientAuroraBackground
import com.rezkamodern.ui.components.BookmarkSparkleOverlay
import com.rezkamodern.ui.components.DeviceTilt
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.GyroGlossGlareOverlay
import com.rezkamodern.ui.components.LocalDockAmbientColor
import com.rezkamodern.ui.components.MorphingWatchlistIcon
import com.rezkamodern.ui.components.PullDownToDismissContainer
import com.rezkamodern.ui.components.RatingBadge
import com.rezkamodern.ui.components.ShimmerBox
import com.rezkamodern.ui.components.ShimmerSheenOverlay
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.gyroBackdropParallax
import com.rezkamodern.ui.components.gyroPosterTilt
import com.rezkamodern.ui.components.rememberDeviceTiltState
import com.rezkamodern.ui.components.rezkaSharedPoster
import com.rezkamodern.ui.navigation.AdaptiveSpec
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.navigation.LocalNavigateToFilm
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
    onOpenBrowse: (String, String) -> Unit = { _, _ -> },
    sharedPosterKey: String = ""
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
    val previewFilm = remember(filmUrl) { container.previewCache.get(filmUrl) }
    val adaptive = LocalAdaptiveSpec.current
    val navigateToFilm = LocalNavigateToFilm.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    val activePosterUrl = when {
        state.details != null -> state.details!!.posterUrl
            .ifBlank { state.details!!.fullPosterUrl }
            .ifBlank { previewFilm?.posterUrl.orEmpty() }
        previewFilm != null -> previewFilm.posterUrl
        else -> ""
    }
    val activeBackdropUrl = when {
        state.details != null -> state.details!!.fullPosterUrl
            .ifBlank { state.details!!.posterUrl }
            .ifBlank { previewFilm?.posterUrl.orEmpty() }
        previewFilm != null -> previewFilm.posterUrl
        else -> ""
    }
    val posterGlow = rememberPosterAccentGlow(activePosterUrl)
    val animatedGlowColor = posterGlow.color
    val dockAmbient = LocalDockAmbientColor.current
    LaunchedEffect(animatedGlowColor, dockAmbient) {
        dockAmbient?.value = animatedGlowColor
    }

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
    val tilt by rememberDeviceTiltState(enabled = !showPosterLightbox)
    var bookmarkPopTrigger by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val showStickyTopBar by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 280
        }
    }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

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
            val isPreviewState = state.isLoading && previewFilm != null
            val isLoadedState = !state.isLoading && state.errorMessage == null && state.details != null
            when {
                isPreviewState || isLoadedState -> {
                    val details = if (isLoadedState) state.details else null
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
                    val onShareAction: () -> Unit = {
                        if (details != null) {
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
                    }
                    val onDownloadAction: () -> Unit = {
                        viewModel.openStreamPicker(StreamPickerMode.DOWNLOAD)
                    }

                    PullDownToDismissContainer(
                        enabled = !showPosterLightbox && state.pickerMode == null,
                        onDismiss = onBack,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (isPreviewState) {
                                if (adaptive.isExpanded) {
                                    FoldPreviewMasterDetail(
                                        previewFilm = previewFilm,
                                        adaptive = adaptive,
                                        glowColor = animatedGlowColor,
                                        tilt = tilt,
                                        sharedPosterKey = sharedPosterKey,
                                        statusBarTop = statusBarTop,
                                        onPosterBitmap = posterGlow.onBitmap,
                                        onBack = onBack
                                    )
                                } else {
                                    PhonePreviewDetail(
                                        previewFilm = previewFilm,
                                        glowColor = animatedGlowColor,
                                        tilt = tilt,
                                        sharedPosterKey = sharedPosterKey,
                                        onPosterBitmap = posterGlow.onBitmap,
                                        onBack = onBack
                                    )
                                }
                            } else if (details != null) {
                                if (adaptive.isExpanded) {
                                    // True Two-Pane Cinema Master-Detail on Unfolded Fold / Tablet
                                    DetailFullBleedBackdrop(
                                        backdropUrl = activeBackdropUrl,
                                        glowColor = animatedGlowColor,
                                        tilt = tilt
                                    )
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        FoldDetailLeftPane(
                                            details = details,
                                            posterUrl = activePosterUrl,
                                            state = state,
                                            adaptive = adaptive,
                                            glowColor = animatedGlowColor,
                                            tilt = tilt,
                                            sharedPosterKey = sharedPosterKey,
                                            offlineCompletedCount = offlineCompletedCount,
                                            activeFilmDownloads = nonCompletedDownloads,
                                            isBookmarkedAny = isBookmarkedAny,
                                            bookmarkPopTrigger = bookmarkPopTrigger,
                                            onPosterBitmap = posterGlow.onBitmap,
                                            onBack = onBack,
                                            onOpenDownloads = onOpenDownloads,
                                            onPosterClick = { showPosterLightbox = true },
                                            onWatchClick = viewModel::resumePrimary,
                                            onDownloadClick = onDownloadAction,
                                            onBookmarkClick = onBookmarkAction,
                                            onTrailerClick = viewModel::loadTrailer,
                                            onShareClick = onShareAction
                                        )

                                        LazyColumn(
                                            state = listState,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                            contentPadding = PaddingValues(
                                                top = statusBarTop + 16.dp,
                                                bottom = 36.dp,
                                                start = 8.dp,
                                                end = 20.dp
                                            )
                                        ) {
                                            detailBodyItems(
                                                details = details,
                                                state = state,
                                                nonCompletedDownloads = nonCompletedDownloads,
                                                expandDescription = expandDescription,
                                                expandSchedule = expandSchedule,
                                                expandCollection = expandCollection,
                                                horizontalPadding = 0.dp,
                                                relatedCardWidth = 128.dp,
                                                onToggleDescription = { expandDescription = !expandDescription },
                                                onToggleSchedule = { expandSchedule = !expandSchedule },
                                                onToggleCollection = { expandCollection = !expandCollection },
                                                onOpenDownloads = onOpenDownloads,
                                                onPauseDownload = viewModel::pauseDownload,
                                                onResumeDownload = viewModel::resumeDownload,
                                                onRetryDownload = viewModel::retryDownload,
                                                onCancelDownload = viewModel::cancelDownload,
                                                onOpenBrowse = onOpenBrowse,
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
                                                onOpenDownloadPicker = onDownloadAction,
                                                onFilmClick = onFilmClick,
                                                onRelatedFilmClick = { film, key ->
                                                    navigateToFilm(film, film.url, key)
                                                },
                                                onLoadMoreComments = viewModel::loadMoreComments
                                            )
                                        }
                                    }
                                } else {
                                    // Upgraded Phone Vertical Cinema Layout
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 36.dp)
                                    ) {
                                        item(key = "hero") {
                                            HeroSection(
                                                details = details,
                                                posterUrl = activePosterUrl,
                                                backdropUrl = activeBackdropUrl,
                                                state = state,
                                                glowColor = animatedGlowColor,
                                                tilt = tilt,
                                                sharedPosterKey = sharedPosterKey,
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
                                                onPosterBitmap = posterGlow.onBitmap,
                                                onBack = onBack,
                                                onOpenDownloads = onOpenDownloads,
                                                onPosterClick = { showPosterLightbox = true },
                                                onWatchClick = viewModel::resumePrimary,
                                                onDownloadClick = onDownloadAction,
                                                onBookmarkClick = onBookmarkAction,
                                                onTrailerClick = viewModel::loadTrailer,
                                                onShareClick = onShareAction
                                            )
                                        }

                                        detailBodyItems(
                                            details = details,
                                            state = state,
                                            nonCompletedDownloads = nonCompletedDownloads,
                                            expandDescription = expandDescription,
                                            expandSchedule = expandSchedule,
                                            expandCollection = expandCollection,
                                            horizontalPadding = 16.dp,
                                            relatedCardWidth = 122.dp,
                                            onToggleDescription = { expandDescription = !expandDescription },
                                            onToggleSchedule = { expandSchedule = !expandSchedule },
                                            onToggleCollection = { expandCollection = !expandCollection },
                                            onOpenDownloads = onOpenDownloads,
                                            onPauseDownload = viewModel::pauseDownload,
                                            onResumeDownload = viewModel::resumeDownload,
                                            onRetryDownload = viewModel::retryDownload,
                                            onCancelDownload = viewModel::cancelDownload,
                                            onOpenBrowse = onOpenBrowse,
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
                                            onOpenDownloadPicker = onDownloadAction,
                                            onFilmClick = onFilmClick,
                                            onRelatedFilmClick = { film, key ->
                                                navigateToFilm(film, film.url, key)
                                            },
                                            onLoadMoreComments = viewModel::loadMoreComments
                                        )
                                    }

                                    // Scroll-driven collapsing sticky top bar (Phone only)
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
                                }
                            }
                        }
                    }

                    if (isLoadedState && details != null) {
                        // Fullscreen zoomable poster lightbox (must NOT use rezkaSharedPoster)
                    if (showPosterLightbox) {
                        PosterLightboxDialog(
                            imageUrl = activeBackdropUrl,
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

                state.isLoading -> {
                    DetailLoadingSkeleton(onBack = onBack)
                }

                else -> {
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
                                modifier = Modifier
                                    .widthIn(max = 520.dp)
                                    .fillMaxWidth()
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
            }
        }
    }
}

@Stable
private class PosterAccentGlowState(
    val color: Color,
    val onBitmap: (String, Bitmap) -> Unit
)

@Composable
private fun rememberPosterAccentGlow(posterUrl: String): PosterAccentGlowState {
    val fallbackAccent = RezkaUiPalette.Accent
    var extractedColor by remember { mutableStateOf<Color?>(null) }
    var extractedForUrl by remember { mutableStateOf<String?>(null) }
    var pendingRequest by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    LaunchedEffect(pendingRequest, fallbackAccent) {
        val (reqUrl, bitmap) = pendingRequest ?: return@LaunchedEffect
        if (reqUrl.isBlank() || extractedForUrl == reqUrl) {
            pendingRequest = null
            return@LaunchedEffect
        }
        val accent = withContext(Dispatchers.Default) {
            PosterColorExtractor.extractAccentColor(bitmap, fallbackAccent)
        }
        extractedColor = accent
        extractedForUrl = reqUrl
        pendingRequest = null
    }

    val targetColor = if (posterUrl.isBlank()) fallbackAccent else (extractedColor ?: fallbackAccent)
    val animatedGlowColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 650),
        label = "poster_accent_glow"
    )

    val onBitmap = remember {
        { url: String, bitmap: Bitmap ->
            if (url.isNotBlank() && extractedForUrl != url) {
                pendingRequest = url to bitmap
            }
        }
    }
    return remember(animatedGlowColor, onBitmap) {
        PosterAccentGlowState(
            color = animatedGlowColor,
            onBitmap = onBitmap
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.detailBodyItems(
    details: FilmDetails,
    state: FilmDetailUiState,
    nonCompletedDownloads: List<DownloadTaskInfo>,
    expandDescription: Boolean,
    expandSchedule: Boolean,
    expandCollection: Boolean,
    horizontalPadding: Dp,
    relatedCardWidth: Dp,
    onToggleDescription: () -> Unit,
    onToggleSchedule: () -> Unit,
    onToggleCollection: () -> Unit,
    onOpenDownloads: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (String) -> Unit,
    onRetryDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onOpenBrowse: (String, String) -> Unit,
    onSelectVoice: (VoiceItem) -> Unit,
    onSelectSeason: (String) -> Unit,
    onPlayEpisode: (String, String) -> Unit,
    onRetryStreams: () -> Unit,
    onOpenDownloadPicker: () -> Unit,
    onFilmClick: (String) -> Unit,
    onRelatedFilmClick: (FilmItem, String) -> Unit,
    onLoadMoreComments: () -> Unit
) {
    if (nonCompletedDownloads.isNotEmpty()) {
        item(key = "film_downloads_inline") {
            FilmDownloadsInlineCard(
                tasks = nonCompletedDownloads,
                onPause = onPauseDownload,
                onResume = onResumeDownload,
                onRetry = onRetryDownload,
                onCancel = onCancelDownload,
                onOpenDownloads = onOpenDownloads,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 8.dp)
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
                    .padding(horizontal = horizontalPadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                details.genres.forEach { genre ->
                    val link = genreLinkMap[genre.trim().lowercase()]
                    val isClickable = link != null && link.url.isNotBlank()
                    Box(
                        modifier = Modifier
                            .then(
                                if (isClickable) {
                                    Modifier.bounceClick(scaleDown = 0.94f) {
                                        onOpenBrowse(link!!.name, link.url)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .clip(RoundedCornerShape(8.dp))
                            .background(RezkaUiPalette.Surface)
                            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = genre,
                            color = if (isClickable) {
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
                    .padding(horizontal = horizontalPadding, vertical = 10.dp)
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
                        .clickable(onClick = onToggleDescription)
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
                horizontalPadding = horizontalPadding,
                onSelectVoice = onSelectVoice,
                onSelectSeason = onSelectSeason,
                onPlayEpisode = onPlayEpisode,
                onRetryStreams = onRetryStreams,
                onOpenDownloadPicker = onOpenDownloadPicker
            )
        }
    }

    // Cast & Directors
    val castList = (details.directors + details.actors).distinctBy { "${it.id}_${it.name}" }
    if (castList.isNotEmpty()) {
        item(key = "cast_header") {
            SectionHeader("В ролях и создатели", horizontalPadding = horizontalPadding)
        }
        item(key = "cast_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = castList,
                    key = { "${it.id}_${it.name}_${it.role}" }
                ) { person ->
                    CastCard(
                        person = person,
                        modifier = Modifier.animateItem(),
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
                    horizontalPadding = horizontalPadding,
                    onClick = onToggleSchedule
                )
                if (expandSchedule) {
                    ScheduleSectionContent(
                        groups = details.schedule,
                        horizontalPadding = horizontalPadding
                    )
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
                    horizontalPadding = horizontalPadding,
                    onClick = onToggleCollection
                )
                if (expandCollection) {
                    CollectionSectionContent(
                        items = details.collection,
                        horizontalPadding = horizontalPadding,
                        onItemClick = onFilmClick
                    )
                }
            }
        }
    }

    // Related films (Shared Element navigation)
    if (details.related.isNotEmpty()) {
        item(key = "related_header") {
            SectionHeader("Похожие", horizontalPadding = horizontalPadding)
        }
        item(key = "related_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(details.related, key = { it.url }) { film ->
                    val relKey = "rel_${details.id}_${film.url}"
                    FilmCard(
                        film = film,
                        onClick = { onRelatedFilmClick(film, relKey) },
                        sharedPosterKey = relKey,
                        modifier = Modifier
                            .width(relatedCardWidth)
                            .animateItem()
                    )
                }
            }
        }
    }

    // Comments
    item(key = "comments_header") {
        SectionHeader("Комментарии", horizontalPadding = horizontalPadding)
    }
    if (!state.commentsLoadedOnce && !state.isCommentsLoading) {
        item(key = "comments_load_btn") {
            OutlinedButton(
                onClick = onLoadMoreComments,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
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
            CommentCard(
                comment = comment,
                horizontalPadding = horizontalPadding,
                modifier = Modifier.animateItem()
            )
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
                    onClick = onLoadMoreComments,
                    modifier = Modifier.padding(horizontal = horizontalPadding)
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
                    modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp)
                )
            }
        } else if (state.hasMoreComments) {
            item(key = "comments_more") {
                TextButton(
                    onClick = onLoadMoreComments,
                    modifier = Modifier.padding(horizontal = horizontalPadding)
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
    val bgColor = RezkaUiPalette.Surface
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val border = RezkaUiPalette.Border
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    var localSparkleTrigger by remember { mutableIntStateOf(0) }
    val bookmarkLabel = if (isBookmarked) "В избранном" else "Избранное"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor.copy(alpha = 0.96f))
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
                    tint = textPrimary
                )
            }
            Text(
                text = title,
                color = textPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    localSparkleTrigger++
                    onBookmarkClick()
                },
                modifier = Modifier.size(40.dp)
            ) {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BookmarkSparkleOverlay(
                        trigger = localSparkleTrigger,
                        color = accent,
                        modifier = Modifier.size(42.dp)
                    )
                    MorphingWatchlistIcon(
                        isSaved = isBookmarked,
                        tint = if (isBookmarked) accent else textPrimary,
                        size = 22.dp,
                        modifier = Modifier.semantics {
                            contentDescription = bookmarkLabel
                        }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .bounceClick(
                        enabled = !isPendingRelease,
                        scaleDown = 0.94f,
                        onClick = onWatchClick
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isPendingRelease) border else accent)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isPendingRelease) textSecondary else onAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Смотреть",
                    color = if (isPendingRelease) textSecondary else onAccent,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(color = border, thickness = 0.5.dp)
    }
}

@Composable
private fun DetailFullBleedBackdrop(
    backdropUrl: String,
    glowColor: Color,
    tilt: DeviceTilt = DeviceTilt.Zero
) {
    val bgColor = RezkaUiPalette.Background
    val isLight = RezkaUiPalette.IsLight

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        if (backdropUrl.isNotBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .gyroBackdropParallax(tilt = tilt, maxShiftDp = 14.dp)
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                    }
                    .blur(26.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isLight) {
                        Brush.verticalGradient(
                            0f to bgColor.copy(alpha = 0.64f),
                            0.45f to bgColor.copy(alpha = 0.84f),
                            1f to bgColor.copy(alpha = 0.96f)
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to bgColor.copy(alpha = 0.54f),
                            0.45f to bgColor.copy(alpha = 0.78f),
                            1f to bgColor.copy(alpha = 0.94f)
                        )
                    }
                )
        )
        AmbientAuroraBackground(
            accentColor = glowColor,
            intensity = if (isLight) 0.85f else 1.05f
        )
    }
}

@Composable
private fun DetailHeroBackdrop(
    backdropUrl: String,
    glowColor: Color,
    tilt: DeviceTilt = DeviceTilt.Zero,
    heroScrollOffsetProvider: () -> Int = { 0 }
) {
    val bgColor = RezkaUiPalette.Background
    val isLight = RezkaUiPalette.IsLight

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(380.dp)
            .clipToBounds()
    ) {
        if (backdropUrl.isNotBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .gyroBackdropParallax(tilt = tilt, maxShiftDp = 14.dp)
                    .graphicsLayer {
                        val maxShiftPx = 64.dp.toPx()
                        scaleX = 1.08f
                        scaleY = 1.28f
                        translationY = (heroScrollOffsetProvider() * 0.32f).coerceIn(0f, maxShiftPx)
                    }
                    .blur(20.dp)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (isLight) {
                        Brush.verticalGradient(
                            0f to bgColor.copy(alpha = 0.28f),
                            0.40f to bgColor.copy(alpha = 0.72f),
                            0.74f to bgColor.copy(alpha = 0.94f),
                            1f to bgColor
                        )
                    } else {
                        Brush.verticalGradient(
                            0f to bgColor.copy(alpha = 0.42f),
                            0.48f to bgColor.copy(alpha = 0.74f),
                            0.84f to bgColor.copy(alpha = 0.94f),
                            1f to bgColor
                        )
                    }
                )
        )
        AmbientAuroraBackground(
            accentColor = glowColor,
            intensity = if (isLight) 0.9f else 1.1f
        )
        // Soft bottom fade mask so breathing aurora merges seamlessly into page background
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(110.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to bgColor
                    )
                )
        )
    }
}

@Composable
private fun DetailTopPillRow(
    onBack: () -> Unit,
    activeFilmDownloads: List<DownloadTaskInfo> = emptyList(),
    offlineCompletedCount: Int = 0,
    onOpenDownloads: () -> Unit = {}
) {
    val accent = RezkaUiPalette.Accent
    val success = RezkaUiPalette.Success

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .bounceClick(scaleDown = 0.9f, onClick = onBack)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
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
                        .bounceClick(scaleDown = 0.94f, onClick = onOpenDownloads)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .border(1.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CircularProgressIndicator(
                        color = accent,
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.8.dp
                    )
                    Text(
                        text = "Загрузки (${activeFilmDownloads.size})$pctText",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            offlineCompletedCount > 0 -> {
                Row(
                    modifier = Modifier
                        .bounceClick(scaleDown = 0.94f, onClick = onOpenDownloads)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .border(1.dp, success.copy(alpha = 0.8f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = success,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Офлайн ($offlineCompletedCount)",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailPosterImage(
    posterUrl: String,
    contentDescription: String,
    width: Dp,
    height: Dp,
    cornerRadius: Dp,
    sharedPosterKey: String,
    onPosterBitmap: (String, Bitmap) -> Unit,
    tilt: DeviceTilt = DeviceTilt.Zero,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val surface = RezkaUiPalette.Surface
    val border = RezkaUiPalette.Border

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .rezkaSharedPoster(sharedPosterKey, cornerRadius)
            .gyroPosterTilt(tilt = tilt, maxDegrees = 8f)
            .then(modifier)
            .clip(shape)
            .background(surface)
            .border(1.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        AsyncImage(
            model = posterUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onSuccess = { success ->
                val bmp = (success.result.drawable as? BitmapDrawable)?.bitmap
                if (bmp != null) {
                    onPosterBitmap(posterUrl, bmp)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        GyroGlossGlareOverlay(
            tilt = tilt,
            cornerRadius = cornerRadius,
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
private fun FoldPosterWithHalo(
    posterUrl: String,
    contentDescription: String,
    glowColor: Color,
    sharedPosterKey: String,
    onPosterBitmap: (String, Bitmap) -> Unit,
    tilt: DeviceTilt = DeviceTilt.Zero,
    onClick: (() -> Unit)? = null
) {
    val isLight = RezkaUiPalette.IsLight
    val transition = rememberInfiniteTransition(label = "fold_poster_halo")
    val haloScale by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fold_poster_halo_scale"
    )
    val haloAlpha by transition.animateFloat(
        initialValue = if (isLight) 0.16f else 0.24f,
        targetValue = if (isLight) 0.28f else 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fold_poster_halo_alpha"
    )

    Box(
        modifier = Modifier
            .padding(vertical = 8.dp)
            .drawBehind {
                if (size.maxDimension <= 0f) return@drawBehind
                val radius = (size.maxDimension * 0.72f * haloScale).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = haloAlpha),
                            glowColor.copy(alpha = haloAlpha * 0.35f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            },
        contentAlignment = Alignment.Center
    ) {
        DetailPosterImage(
            posterUrl = posterUrl,
            contentDescription = contentDescription,
            width = 196.dp,
            height = 294.dp,
            cornerRadius = 16.dp,
            sharedPosterKey = sharedPosterKey,
            onPosterBitmap = onPosterBitmap,
            tilt = tilt,
            onClick = onClick,
            modifier = Modifier.shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = glowColor.copy(alpha = 0.45f),
                spotColor = glowColor.copy(alpha = 0.50f)
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailRatingsRow(
    imdb: String = "",
    kp: String = "",
    hr: String = "",
    centered: Boolean = false
) {
    if (imdb.isBlank() && kp.isBlank() && hr.isBlank()) return
    FlowRow(
        horizontalArrangement = if (centered) {
            Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
        } else {
            Arrangement.spacedBy(6.dp)
        },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (imdb.isNotBlank()) {
            RatingBadge(label = "IMDb", rating = imdb, onPoster = false)
        }
        if (kp.isNotBlank()) {
            RatingBadge(label = "КП", rating = kp, onPoster = false)
        }
        if (hr.isNotBlank()) {
            RatingBadge(label = "HR", rating = hr, onPoster = false)
        }
    }
}

@Composable
private fun PrimaryWatchButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val bgColor = if (enabled) RezkaUiPalette.Accent else RezkaUiPalette.Border
    val fgColor = if (enabled) RezkaUiPalette.OnAccent else RezkaUiPalette.TextSecondary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .bounceClick(
                enabled = enabled,
                scaleDown = 0.96f,
                onClick = onClick
            )
            .clip(shape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        if (enabled) {
            ShimmerSheenOverlay(modifier = Modifier.matchParentSize())
        }
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = fgColor,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FoldActionGrid(
    isBookmarkedAny: Boolean,
    isLoadingTrailer: Boolean,
    bookmarkPopTrigger: Int,
    onDownloadClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onTrailerClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val accent = RezkaUiPalette.Accent
    val textPrimary = RezkaUiPalette.TextPrimary

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FoldActionCard(
                icon = Icons.Rounded.Download,
                label = "Скачать",
                tint = textPrimary,
                onClick = onDownloadClick,
                modifier = Modifier.weight(1f)
            )
            FoldActionCard(
                icon = null,
                label = if (isBookmarkedAny) "В избранном" else "Избранное",
                tint = if (isBookmarkedAny) accent else textPrimary,
                highlighted = isBookmarkedAny,
                iconContent = { resolvedTint ->
                    MorphingWatchlistIcon(
                        isSaved = isBookmarkedAny,
                        tint = resolvedTint,
                        size = 20.dp
                    )
                },
                overlay = {
                    BookmarkSparkleOverlay(
                        trigger = bookmarkPopTrigger,
                        color = accent,
                        modifier = Modifier.size(44.dp)
                    )
                },
                onClick = onBookmarkClick,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FoldActionCard(
                icon = Icons.Rounded.Movie,
                label = if (isLoadingTrailer) "Загрузка..." else "Трейлер",
                tint = textPrimary,
                enabled = !isLoadingTrailer,
                onClick = onTrailerClick,
                modifier = Modifier.weight(1f)
            )
            FoldActionCard(
                icon = Icons.Rounded.Share,
                label = "Поделиться",
                tint = textPrimary,
                onClick = onShareClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FoldActionCard(
    icon: ImageVector?,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    iconModifier: Modifier = Modifier,
    iconContent: (@Composable (Color) -> Unit)? = null,
    overlay: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLight = RezkaUiPalette.IsLight
    val surface = RezkaUiPalette.Surface
    val accent = RezkaUiPalette.Accent
    val border = RezkaUiPalette.Border
    val textSecondary = RezkaUiPalette.TextSecondary
    val shape = RoundedCornerShape(12.dp)

    val bg = when {
        highlighted -> accent.copy(alpha = if (isLight) 0.14f else 0.18f)
        else -> surface.copy(alpha = if (isLight) 0.88f else 0.78f)
    }
    val stroke = if (highlighted) accent.copy(alpha = 0.55f) else border
    val resolvedTint = if (enabled) tint else textSecondary

    Column(
        modifier = modifier
            .height(62.dp)
            .bounceClick(
                enabled = enabled,
                scaleDown = 0.94f,
                onClick = onClick
            )
            .clip(shape)
            .background(bg)
            .border(1.dp, stroke, shape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            overlay?.invoke()
            if (iconContent != null) {
                iconContent(resolvedTint)
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = resolvedTint,
                    modifier = iconModifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) accent else textSecondary,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FoldDetailLeftPane(
    details: FilmDetails,
    posterUrl: String,
    state: FilmDetailUiState,
    adaptive: AdaptiveSpec,
    glowColor: Color,
    tilt: DeviceTilt = DeviceTilt.Zero,
    sharedPosterKey: String,
    offlineCompletedCount: Int,
    activeFilmDownloads: List<DownloadTaskInfo>,
    isBookmarkedAny: Boolean,
    bookmarkPopTrigger: Int,
    onPosterBitmap: (String, Bitmap) -> Unit,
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
        details.isPendingRelease -> "Скоро в доступе"
        progress != null && !progress.season.isNullOrBlank() && !progress.episode.isNullOrBlank() ->
            "Продолжить S${progress.season} E${progress.episode} • ${formatDurationMs(progress.positionMs)}"
        progress != null && progress.positionMs > 0L ->
            "Продолжить • ${formatDurationMs(progress.positionMs)}"
        else -> "Смотреть"
    }
    val metaParts = listOfNotNull(
        details.year.takeIf { it.isNotBlank() },
        details.countries.firstOrNull()?.takeIf { it.isNotBlank() },
        details.runtime.takeIf { it.isNotBlank() }
    )

    Column(
        modifier = Modifier
            .width(adaptive.detailLeftPaneWidth)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 20.dp, end = 12.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DetailTopPillRow(
            onBack = onBack,
            activeFilmDownloads = activeFilmDownloads,
            offlineCompletedCount = offlineCompletedCount,
            onOpenDownloads = onOpenDownloads
        )

        Spacer(modifier = Modifier.height(6.dp))

        FoldPosterWithHalo(
            posterUrl = posterUrl,
            contentDescription = "${details.title} — открыть постер",
            glowColor = glowColor,
            sharedPosterKey = sharedPosterKey,
            onPosterBitmap = onPosterBitmap,
            tilt = tilt,
            onClick = onPosterClick
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = details.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
            color = RezkaUiPalette.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )

        if (details.originalTitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = details.originalTitle,
                style = MaterialTheme.typography.bodySmall,
                color = RezkaUiPalette.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (metaParts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = metaParts.joinToString(" • "),
                style = MaterialTheme.typography.labelMedium,
                color = RezkaUiPalette.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        if (details.ratingImdb.isNotBlank() || details.ratingKp.isNotBlank() || details.ratingHr.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            DetailRatingsRow(
                imdb = details.ratingImdb,
                kp = details.ratingKp,
                hr = details.ratingHr,
                centered = true
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        PrimaryWatchButton(
            label = primaryLabel,
            enabled = !details.isPendingRelease,
            onClick = onWatchClick
        )

        Spacer(modifier = Modifier.height(10.dp))

        FoldActionGrid(
            isBookmarkedAny = isBookmarkedAny,
            isLoadingTrailer = state.isLoadingTrailer,
            bookmarkPopTrigger = bookmarkPopTrigger,
            onDownloadClick = onDownloadClick,
            onBookmarkClick = onBookmarkClick,
            onTrailerClick = onTrailerClick,
            onShareClick = onShareClick
        )
    }
}

@Composable
private fun FoldPreviewMasterDetail(
    previewFilm: FilmItem,
    adaptive: AdaptiveSpec,
    glowColor: Color,
    tilt: DeviceTilt = DeviceTilt.Zero,
    sharedPosterKey: String,
    statusBarTop: Dp,
    onPosterBitmap: (String, Bitmap) -> Unit,
    onBack: () -> Unit
) {
    val metaParts = listOf(previewFilm.year, previewFilm.country, previewFilm.genre)
        .filter { it.isNotBlank() }

    DetailFullBleedBackdrop(
        backdropUrl = previewFilm.posterUrl,
        glowColor = glowColor,
        tilt = tilt
    )

    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .width(adaptive.detailLeftPaneWidth)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = 20.dp, end = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DetailTopPillRow(onBack = onBack)

            Spacer(modifier = Modifier.height(6.dp))

            FoldPosterWithHalo(
                posterUrl = previewFilm.posterUrl,
                contentDescription = previewFilm.title,
                glowColor = glowColor,
                sharedPosterKey = sharedPosterKey,
                onPosterBitmap = onPosterBitmap,
                tilt = tilt
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = previewFilm.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = RezkaUiPalette.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )

            if (metaParts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = RezkaUiPalette.TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (previewFilm.ratingKp.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                DetailRatingsRow(kp = previewFilm.ratingKp, centered = true)
            }

            Spacer(modifier = Modifier.height(16.dp))
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                ShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(62.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = statusBarTop + 16.dp,
                    bottom = 36.dp,
                    start = 8.dp,
                    end = 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ShimmerBodyPlaceholders(horizontalPadding = 0.dp)
        }
    }
}

@Composable
private fun PhonePreviewDetail(
    previewFilm: FilmItem,
    glowColor: Color,
    tilt: DeviceTilt = DeviceTilt.Zero,
    sharedPosterKey: String,
    onPosterBitmap: (String, Bitmap) -> Unit,
    onBack: () -> Unit
) {
    val metaParts = listOf(previewFilm.year, previewFilm.country, previewFilm.genre)
        .filter { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 36.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            DetailHeroBackdrop(
                backdropUrl = previewFilm.posterUrl,
                glowColor = glowColor,
                tilt = tilt
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp)
            ) {
                DetailTopPillRow(onBack = onBack)

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    DetailPosterImage(
                        posterUrl = previewFilm.posterUrl,
                        contentDescription = previewFilm.title,
                        width = 114.dp,
                        height = 170.dp,
                        cornerRadius = 14.dp,
                        sharedPosterKey = sharedPosterKey,
                        onPosterBitmap = onPosterBitmap,
                        tilt = tilt
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = previewFilm.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = RezkaUiPalette.TextPrimary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelMedium,
                                color = RezkaUiPalette.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (previewFilm.ratingKp.isNotBlank()) {
                            DetailRatingsRow(kp = previewFilm.ratingKp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    repeat(4) {
                        ShimmerBox(
                            modifier = Modifier
                                .width(60.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        ShimmerBodyPlaceholders(horizontalPadding = 16.dp)
    }
}

@Composable
private fun ShimmerBodyPlaceholders(horizontalPadding: Dp) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShimmerBox(modifier = Modifier.width(68.dp).height(26.dp).clip(RoundedCornerShape(8.dp)))
            ShimmerBox(modifier = Modifier.width(84.dp).height(26.dp).clip(RoundedCornerShape(8.dp)))
            ShimmerBox(modifier = Modifier.width(72.dp).height(26.dp).clip(RoundedCornerShape(8.dp)))
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(6.dp)))
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.92f).height(14.dp).clip(RoundedCornerShape(6.dp)))
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.68f).height(14.dp).clip(RoundedCornerShape(6.dp)))
        }
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(14.dp))
        )
        ShimmerBox(
            modifier = Modifier
                .width(140.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(6.dp))
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) {
                ShimmerBox(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                )
            }
        }
        ShimmerBox(
            modifier = Modifier
                .width(100.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(6.dp))
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                ShimmerBox(
                    modifier = Modifier
                        .width(122.dp)
                        .height(183.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }
    }
}

@Composable
private fun HeroSection(
    details: FilmDetails,
    posterUrl: String,
    backdropUrl: String,
    state: FilmDetailUiState,
    glowColor: Color,
    tilt: DeviceTilt = DeviceTilt.Zero,
    sharedPosterKey: String,
    heroScrollOffsetProvider: () -> Int,
    offlineCompletedCount: Int,
    activeFilmDownloads: List<DownloadTaskInfo>,
    isBookmarkedAny: Boolean,
    bookmarkPopTrigger: Int,
    onPosterBitmap: (String, Bitmap) -> Unit,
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
        details.isPendingRelease -> "Скоро в доступе"
        progress != null && !progress.season.isNullOrBlank() && !progress.episode.isNullOrBlank() ->
            "Продолжить S${progress.season} E${progress.episode} • ${formatDurationMs(progress.positionMs)}"
        progress != null && progress.positionMs > 0L ->
            "Продолжить • ${formatDurationMs(progress.positionMs)}"
        else -> "Смотреть"
    }
    val accent = RezkaUiPalette.Accent
    val textPrimary = RezkaUiPalette.TextPrimary

    Box(modifier = Modifier.fillMaxWidth()) {
        DetailHeroBackdrop(
            backdropUrl = backdropUrl,
            glowColor = glowColor,
            tilt = tilt,
            heroScrollOffsetProvider = heroScrollOffsetProvider
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp)
        ) {
            DetailTopPillRow(
                onBack = onBack,
                activeFilmDownloads = activeFilmDownloads,
                offlineCompletedCount = offlineCompletedCount,
                onOpenDownloads = onOpenDownloads
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Poster (shared element + tappable for zoomable fullscreen lightbox) + Title block
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                DetailPosterImage(
                    posterUrl = posterUrl,
                    contentDescription = "${details.title} — открыть постер",
                    width = 114.dp,
                    height = 170.dp,
                    cornerRadius = 14.dp,
                    sharedPosterKey = sharedPosterKey,
                    onPosterBitmap = onPosterBitmap,
                    tilt = tilt,
                    onClick = onPosterClick
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = details.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary,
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

                    DetailRatingsRow(
                        imdb = details.ratingImdb,
                        kp = details.ratingKp,
                        hr = details.ratingHr
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            PrimaryWatchButton(
                label = primaryLabel,
                enabled = !details.isPendingRelease,
                onClick = onWatchClick
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Icon Action Row (Download & Local Favorite work without login!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ActionIconButton(
                    icon = Icons.Rounded.Download,
                    label = "Скачать",
                    tint = textPrimary,
                    onClick = onDownloadClick
                )
                ActionIconButton(
                    icon = null,
                    label = if (isBookmarkedAny) "В избранном" else "Избранное",
                    tint = if (isBookmarkedAny) accent else textPrimary,
                    iconContent = { resolvedTint ->
                        MorphingWatchlistIcon(
                            isSaved = isBookmarkedAny,
                            tint = resolvedTint,
                            size = 22.dp
                        )
                    },
                    overlay = {
                        BookmarkSparkleOverlay(
                            trigger = bookmarkPopTrigger,
                            color = accent,
                            modifier = Modifier.size(48.dp)
                        )
                    },
                    onClick = onBookmarkClick
                )
                ActionIconButton(
                    icon = Icons.Rounded.Movie,
                    label = if (state.isLoadingTrailer) "Загрузка..." else "Трейлер",
                    tint = textPrimary,
                    enabled = !state.isLoadingTrailer,
                    onClick = onTrailerClick
                )
                ActionIconButton(
                    icon = Icons.Rounded.Share,
                    label = "Поделиться",
                    tint = textPrimary,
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
    horizontalPadding: Dp = 16.dp,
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
            .padding(horizontal = horizontalPadding, vertical = 8.dp)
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
                    .bounceClick(scaleDown = 0.94f, onClick = onOpenDownloadPicker)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RezkaUiPalette.Elevated)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(10.dp))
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
                            .animateItem()
                            .bounceClick(
                                scaleDown = 0.94f,
                                hapticEnabled = false,
                                onClick = { onSelectVoice(voice) }
                            )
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
                                    .animateItem()
                                    .bounceClick(
                                        scaleDown = 0.94f,
                                        hapticEnabled = false,
                                        onClick = { onSelectSeason(season.seasonId) }
                                    )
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
                                    onClick = { onPlayEpisode(ep.seasonId, ep.episodeId) },
                                    modifier = Modifier.animateItem()
                                )
                            }
                            item(key = "inline_download_all_chip") {
                                Row(
                                    modifier = Modifier
                                        .animateItem()
                                        .height(46.dp)
                                        .bounceClick(scaleDown = 0.94f, onClick = onOpenDownloadPicker)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(RezkaUiPalette.Elevated)
                                        .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(11.dp))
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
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
        modifier = modifier
            .widthIn(min = 72.dp)
            .height(46.dp)
            .bounceClick(
                enabled = !isLaunching,
                scaleDown = 0.93f,
                hapticEnabled = false,
                onClick = onClick
            )
            .clip(RoundedCornerShape(11.dp))
            .background(containerBg)
            .border(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(11.dp))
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
    icon: ImageVector?,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    iconModifier: Modifier = Modifier,
    iconContent: (@Composable (Color) -> Unit)? = null,
    overlay: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val textSecondary = RezkaUiPalette.TextSecondary
    val resolvedTint = if (enabled) tint else textSecondary

    Column(
        modifier = Modifier
            .bounceClick(
                enabled = enabled,
                scaleDown = 0.92f,
                onClick = onClick
            )
            .clip(RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            overlay?.invoke()
            if (iconContent != null) {
                iconContent(resolvedTint)
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = resolvedTint,
                    modifier = iconModifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    horizontalPadding: Dp = 16.dp
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = RezkaUiPalette.TextPrimary,
        modifier = Modifier.padding(start = horizontalPadding, end = horizontalPadding, top = 18.dp, bottom = 10.dp)
    )
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    expanded: Boolean,
    horizontalPadding: Dp = 16.dp,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 14.dp),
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
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .width(82.dp)
            .then(
                if (onClick != null) {
                    Modifier.bounceClick(scaleDown = 0.94f, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(10.dp))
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
private fun ScheduleSectionContent(
    groups: List<ScheduleGroup>,
    horizontalPadding: Dp = 16.dp
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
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
    horizontalPadding: Dp = 16.dp,
    onItemClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .bounceClick(
                        enabled = !item.url.isNullOrBlank(),
                        scaleDown = 0.98f,
                        onClick = { item.url?.let(onItemClick) }
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .background(RezkaUiPalette.Surface)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(10.dp))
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
private fun CommentCard(
    comment: CommentItem,
    horizontalPadding: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val startPadding = horizontalPadding + (comment.indent.coerceIn(0, 4) * 14).dp
    val containsSpoiler = remember(comment.text) {
        comment.text.contains("спойлер", ignoreCase = true)
    }
    var spoilerRevealed by rememberSaveable(comment.id) { mutableStateOf(!containsSpoiler) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding, end = horizontalPadding, top = 4.dp, bottom = 6.dp)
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

package com.rezkamodern.ui.screens.home

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.CatalogLayoutMode
import com.rezkamodern.domain.model.CatalogSort
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.AmbientAuroraBackground
import com.rezkamodern.ui.components.AnimatedThemeToggleIcon
import com.rezkamodern.ui.components.CinemaRouletteSheet
import com.rezkamodern.ui.components.DeviceTilt
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.FilmListRowCard
import com.rezkamodern.ui.components.FilmTypeRibbon
import com.rezkamodern.ui.components.GyroGlossGlareOverlay
import com.rezkamodern.ui.components.LocalDockAmbientColor
import com.rezkamodern.ui.components.LocalRouletteRequest
import com.rezkamodern.ui.components.QuickPreviewSheet
import com.rezkamodern.ui.components.RatingBadge
import com.rezkamodern.ui.components.ShimmerFilmGrid
import com.rezkamodern.ui.components.ShimmerFilmList
import com.rezkamodern.ui.components.ShimmerHeroBanner
import com.rezkamodern.ui.components.ShimmerSheenOverlay
import com.rezkamodern.ui.components.StaggeredEntrance
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.gyroBackdropParallax
import com.rezkamodern.ui.components.gyroPosterTilt
import com.rezkamodern.ui.components.liquidGlassPulse
import com.rezkamodern.ui.components.rememberDeviceTiltState
import com.rezkamodern.ui.components.rezkaSharedPoster
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.navigation.LocalNavDockBottomPadding
import com.rezkamodern.ui.navigation.LocalNavigateToFilm
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.formatDurationMs
import com.rezkamodern.ui.navigation.singleViewModelFactory
import com.rezkamodern.ui.theme.PosterColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

private val HOME_MAIN_TYPES = listOf(
    FilmType.ALL,
    FilmType.FILM,
    FilmType.SERIES,
    FilmType.CARTOON,
    FilmType.ANIME,
    FilmType.SHOW
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onFilmClick: (String) -> Unit,
    onSettingsClick: () -> Unit
) {
    val viewModel: HomeViewModel = viewModel(
        factory = singleViewModelFactory {
            HomeViewModel(
                repository = container.repository,
                appSettings = container.appSettings,
                downloadFacade = container.downloadFacade
            )
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val localBookmarkUrls by viewModel.localBookmarkUrls.collectAsStateWithLifecycle()
    val catalogLayout by viewModel.catalogLayout.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val adaptive = LocalAdaptiveSpec.current
    val navigateToFilm = LocalNavigateToFilm.current
    val dockAmbient = LocalDockAmbientColor.current
    val rouletteRequest = LocalRouletteRequest.current
    val currentNavigateToFilm by rememberUpdatedState(navigateToFilm)
    val currentFilms by rememberUpdatedState(uiState.films)
    val currentWatchHistory by rememberUpdatedState(watchHistory)

    val isLight = RezkaUiPalette.IsLight
    val backgroundColor = RezkaUiPalette.Background
    val surfaceColor = RezkaUiPalette.Surface
    val elevatedColor = RezkaUiPalette.Elevated
    val borderColor = RezkaUiPalette.Border
    val accentColor = RezkaUiPalette.Accent
    val onAccentColor = RezkaUiPalette.OnAccent
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary
    val successColor = RezkaUiPalette.Success

    val columns = when (catalogLayout) {
        CatalogLayoutMode.GRID_3 -> adaptive.gridColumns
        CatalogLayoutMode.GRID_2 -> adaptive.largeGridColumns
        CatalogLayoutMode.LIST -> adaptive.listColumns
    }
    val heroHeight = if (adaptive.isExpanded) 310.dp else 224.dp
    val headerHorizontalPadding = if (adaptive.isExpanded) adaptive.horizontalPadding else 16.dp
    val navDockBottomPadding = LocalNavDockBottomPadding.current
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val gridState = rememberLazyGridState()
    val typeRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }
    var previewFilm by remember { mutableStateOf<FilmItem?>(null) }
    var lastHandledRouletteRequest by remember { mutableIntStateOf(rouletteRequest?.value ?: 0) }
    var showRoulette by remember { mutableStateOf(false) }

    val heroFilms = remember(uiState.films) {
        uiState.films.filter { it.posterUrl.isNotBlank() }.take(5)
    }
    val extractedHeroColors = remember { mutableStateMapOf<String, Color>() }
    val extractingHeroUrls = remember { mutableSetOf<String>() }
    var activeHeroPosterUrl by remember { mutableStateOf("") }

    val displayedHeroPosterUrl = remember(activeHeroPosterUrl, heroFilms) {
        activeHeroPosterUrl.takeIf { url -> heroFilms.any { it.posterUrl == url } }
            ?: heroFilms.firstOrNull()?.posterUrl.orEmpty()
    }
    val heroGlowColor = if (uiState.selectedCategoryPath == null && heroFilms.isNotEmpty()) {
        extractedHeroColors[displayedHeroPosterUrl] ?: accentColor
    } else {
        accentColor
    }

    LaunchedEffect(dockAmbient, heroGlowColor) {
        dockAmbient?.value = heroGlowColor
    }

    LaunchedEffect(rouletteRequest?.value) {
        val current = rouletteRequest?.value ?: return@LaunchedEffect
        if (current > lastHandledRouletteRequest) {
            lastHandledRouletteRequest = current
            showRoulette = true
        }
    }

    LaunchedEffect(uiState.selectedType, uiState.selectedCategoryPath) {
        if (uiState.selectedCategoryPath != null) return@LaunchedEffect
        val targetIndex = HOME_MAIN_TYPES.indexOf(uiState.selectedType)
        if (targetIndex < 0) return@LaunchedEffect
        val viewportWidth = snapshotFlow {
            val info = typeRowState.layoutInfo
            info.viewportEndOffset - info.viewportStartOffset
        }.first { it > 0 }
        val targetItem = typeRowState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
        val scrollOffset = if (targetItem != null) {
            -((viewportWidth - targetItem.size) / 2)
        } else {
            -(viewportWidth / 2)
        }
        typeRowState.animateScrollToItem(index = targetIndex, scrollOffset = scrollOffset)
    }

    val onHeroPosterBitmapLoaded: (String, Bitmap) -> Unit = { posterUrl, bitmap ->
        if (posterUrl.isNotBlank() &&
            posterUrl !in extractedHeroColors &&
            extractingHeroUrls.add(posterUrl)
        ) {
            coroutineScope.launch {
                try {
                    val extracted = withContext(Dispatchers.Default) {
                        PosterColorExtractor.extractAccentColor(bitmap, Color.Transparent)
                    }
                    if (extracted.alpha > 0f) {
                        extractedHeroColors[posterUrl] = extracted
                    }
                } finally {
                    extractingHeroUrls.remove(posterUrl)
                }
            }
        }
    }

    val showScrollToTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 6 }
    }

    LaunchedEffect(viewModel, context) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.OpenPlayer -> {
                    context.startActivity(PlayerActivity.createIntent(context, event.args))
                }
                is HomeEvent.OpenFilmFallback -> {
                    val fallbackFilm = currentFilms.firstOrNull { it.url == event.filmUrl }
                        ?: currentWatchHistory.firstOrNull { it.filmUrl == event.filmUrl }?.let {
                            FilmItem(
                                id = it.filmId,
                                title = it.filmTitle,
                                url = it.filmUrl,
                                posterUrl = it.posterUrl
                            )
                        }
                    currentNavigateToFilm(fallbackFilm, event.filmUrl, "")
                }
                is HomeEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    LaunchedEffect(gridState, columns) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val threshold = (columns * 2).coerceAtLeast(3)
            if (totalItems > 0 && lastVisible >= totalItems - threshold) totalItems else null
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect {
                viewModel.loadMore()
            }
    }

    val findOfflineMatch: (WatchProgressInfo) -> DownloadTaskInfo? = { progress ->
        completedDownloads.firstOrNull { dl ->
            dl.filmId == progress.filmId &&
                dl.voiceId == progress.voiceId &&
                dl.season == progress.season &&
                dl.episode == progress.episode &&
                (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
        }
    }

    val openHistoryItem: (WatchProgressInfo) -> Unit = { progress ->
        val localMatch = findOfflineMatch(progress)
        if (localMatch != null) {
            val localUri = localMatch.contentUri ?: localMatch.localFilePath.orEmpty()
            val offlinePlaylist = buildOfflinePlaylistForFilm(completedDownloads, localMatch.filmId)
            val args = PlayerLaunchArgs(
                filmId = localMatch.filmId,
                filmUrl = progress.filmUrl,
                filmTitle = localMatch.filmTitle,
                posterUrl = localMatch.posterUrl,
                voiceId = localMatch.voiceId,
                voiceName = localMatch.voiceName,
                season = localMatch.season,
                episode = localMatch.episode,
                quality = localMatch.quality,
                streamUrl = localUri,
                isHls = localMatch.isHls,
                isLocalFile = true,
                subtitleUrl = localMatch.subtitleLocalPath,
                subtitleLang = localMatch.subtitleLang,
                startPositionMs = progress.positionMs,
                offlinePlaylist = offlinePlaylist
            )
            context.startActivity(PlayerActivity.createIntent(context, args))
        } else {
            viewModel.resolveQuickResume(progress)
        }
    }

    val mirrorHost = remember(uiState.activeMirror) {
        uiState.activeMirror
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
            .substringBefore('/')
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        AmbientAuroraBackground(
            accentColor = heroGlowColor,
            intensity = when {
                uiState.selectedCategoryPath == null && heroFilms.isNotEmpty() && adaptive.isExpanded -> 1.15f
                uiState.selectedCategoryPath == null && heroFilms.isNotEmpty() -> 1.0f
                else -> 0.65f
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(if (adaptive.isExpanded) 540.dp else 400.dp)
                .align(Alignment.TopCenter)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Refined HDRezka-branded top header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = headerHorizontalPadding, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = textPrimary,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            ) {
                                append("Rezka")
                            }
                            withStyle(
                                SpanStyle(
                                    color = accentColor,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            ) {
                                append("Flow")
                            }
                        },
                        fontSize = 24.sp,
                        letterSpacing = (-0.5).sp
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (adaptive.isExpanded) {
                        if (mirrorHost.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .clip(CircleShape)
                                    .background(surfaceColor.copy(alpha = if (isLight) 0.88f else 0.72f))
                                    .border(1.dp, borderColor, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(successColor)
                                )
                                Text(
                                    text = mirrorHost,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        HeaderActionButton(
                            onClick = viewModel::quickToggleLightDark,
                            contentDescription = if (isLight) "Тёмная тема" else "Светлая тема"
                        ) {
                            AnimatedThemeToggleIcon(
                                isLight = isLight,
                                tint = textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    val layoutDesc = when (catalogLayout) {
                        CatalogLayoutMode.GRID_3 -> "Вид каталога: сетка"
                        CatalogLayoutMode.GRID_2 -> "Вид каталога: крупная сетка"
                        CatalogLayoutMode.LIST -> "Вид каталога: список"
                    }
                    HeaderActionButton(
                        onClick = viewModel::cycleCatalogLayout,
                        contentDescription = layoutDesc
                    ) {
                        AnimatedContent(
                            targetState = catalogLayout,
                            transitionSpec = {
                                (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.72f)) togetherWith
                                    (fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.72f))
                            },
                            label = "catalog_layout_icon"
                        ) { layout ->
                            val layoutIcon = when (layout) {
                                CatalogLayoutMode.GRID_3 -> Icons.Rounded.ViewModule
                                CatalogLayoutMode.GRID_2 -> Icons.Rounded.GridView
                                CatalogLayoutMode.LIST -> Icons.Rounded.ViewAgenda
                            }
                            Icon(
                                imageVector = layoutIcon,
                                contentDescription = null,
                                tint = textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    if (!adaptive.isExpanded) {
                        HeaderActionButton(
                            onClick = onSettingsClick,
                            contentDescription = "Настройки"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                PullToRefreshBox(
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = viewModel::refresh,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = adaptive.horizontalPadding,
                            end = adaptive.horizontalPadding,
                            bottom = navDockBottomPadding + navBarBottomInset + 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(
                            if (catalogLayout == CatalogLayoutMode.LIST) 10.dp else 12.dp
                        )
                    ) {
                        // Featured Hero Banner Carousel (or matching shimmer while loading) when no category filter is active
                        if (uiState.selectedCategoryPath == null) {
                            if (uiState.isInitialLoading) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "shimmer_hero") {
                                    ShimmerHeroBanner(
                                        height = heroHeight,
                                        modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
                                    )
                                }
                            } else if (heroFilms.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "featured_hero_carousel") {
                                    FeaturedHeroCarousel(
                                        films = heroFilms,
                                        height = heroHeight,
                                        isExpanded = adaptive.isExpanded,
                                        quickStartingHeroUrl = uiState.quickStartingHeroUrl,
                                        extractedColors = extractedHeroColors,
                                        onActiveHeroChanged = { activeHeroPosterUrl = it },
                                        onPosterBitmapLoaded = onHeroPosterBitmapLoaded,
                                        onWatchClick = viewModel::quickWatchFilm,
                                        onDetailsClick = { film ->
                                            navigateToFilm(film, film.url, "hero_${film.url}")
                                        }
                                    )
                                }
                            }
                        }

                        // Continue watching carousel
                        if (watchHistory.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "continue_watching_header") {
                                Text(
                                    text = "Продолжить просмотр",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }, key = "continue_watching_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(horizontal = 2.dp)
                                ) {
                                    items(
                                        items = watchHistory.take(12),
                                        key = { it.key }
                                    ) { progress ->
                                        val isOffline = findOfflineMatch(progress) != null
                                        ContinueWatchingCard(
                                            progress = progress,
                                            isOffline = isOffline,
                                            isResuming = uiState.quickResumingKey == progress.key,
                                            onClick = { openHistoryItem(progress) },
                                            onOpenDetails = {
                                                navigateToFilm(
                                                    FilmItem(
                                                        id = progress.filmId,
                                                        title = progress.filmTitle,
                                                        url = progress.filmUrl,
                                                        posterUrl = progress.posterUrl
                                                    ),
                                                    progress.filmUrl,
                                                    "continue_${progress.key}"
                                                )
                                            },
                                            modifier = Modifier.animateItem()
                                        )
                                    }
                                }
                            }
                        }

                        // Quick FilmType filter chips (auto-centering strip)
                        item(span = { GridItemSpan(maxLineSpan) }, key = "type_chips") {
                            LazyRow(
                                state = typeRowState,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(top = 6.dp)
                            ) {
                                items(HOME_MAIN_TYPES, key = { it.name }) { type ->
                                    val selected = uiState.selectedCategoryPath == null &&
                                        uiState.selectedType == type
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.selectType(type) },
                                        label = {
                                            Text(
                                                text = type.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = surfaceColor,
                                            labelColor = textPrimary,
                                            selectedContainerColor = accentColor,
                                            selectedLabelColor = onAccentColor
                                        ),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (selected) accentColor else borderColor
                                        )
                                    )
                                }
                            }
                        }

                        // Morphing liquid filter pill capsule + quick sort pills
                        item(span = { GridItemSpan(maxLineSpan) }, key = "sort_chips") {
                            val activeCategoryLabel = uiState.selectedCategoryLabel?.takeIf { it.isNotBlank() }
                            val hasActiveCategory = activeCategoryLabel != null
                            val hasNonDefaultSort = uiState.selectedCategoryPath == null &&
                                uiState.selectedSort != CatalogSort.LAST
                            val hasActiveFilter = hasActiveCategory || hasNonDefaultSort
                            val capsuleShape = RoundedCornerShape(14.dp)
                            val pillShape = RoundedCornerShape(10.dp)
                            val capsuleSpring = spring<androidx.compose.ui.unit.IntSize>(
                                dampingRatio = 0.78f,
                                stiffness = 400f
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Unified morphing filter capsule
                                Row(
                                    modifier = Modifier
                                        .animateContentSize(animationSpec = capsuleSpring)
                                        .clip(capsuleShape)
                                        .background(
                                            if (isLight) {
                                                elevatedColor.copy(alpha = 0.96f)
                                            } else {
                                                elevatedColor.copy(alpha = 0.88f)
                                            }
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (hasActiveFilter) {
                                                accentColor.copy(alpha = 0.56f)
                                            } else {
                                                borderColor
                                            },
                                            shape = capsuleShape
                                        )
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .bounceClick(
                                                scaleDown = 0.94f,
                                                onClick = {
                                                    viewModel.ensureCategoriesLoaded()
                                                    showCategorySheet = true
                                                }
                                            )
                                            .clip(pillShape)
                                            .background(
                                                if (hasActiveFilter) {
                                                    surfaceColor.copy(alpha = 0.72f)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                            .semantics { role = Role.Button }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Жанры",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary,
                                            maxLines = 1
                                        )
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hasActiveCategory,
                                        enter = fadeIn(tween(180)) + expandHorizontally(
                                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f)
                                        ),
                                        exit = fadeOut(tween(140)) + shrinkHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .bounceClick(
                                                    scaleDown = 0.94f,
                                                    onClick = viewModel::clearCategory
                                                )
                                                .clip(pillShape)
                                                .background(accentColor)
                                                .liquidGlassPulse(
                                                    selected = hasActiveCategory,
                                                    accentColor = onAccentColor,
                                                    cornerRadius = 10.dp
                                                )
                                                .semantics { role = Role.Button }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = activeCategoryLabel.orEmpty(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = onAccentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hasNonDefaultSort,
                                        enter = fadeIn(tween(180)) + expandHorizontally(
                                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f)
                                        ),
                                        exit = fadeOut(tween(140)) + shrinkHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(pillShape)
                                                .background(accentColor.copy(alpha = 0.16f))
                                                .border(
                                                    width = 0.75.dp,
                                                    color = accentColor.copy(alpha = 0.42f),
                                                    shape = pillShape
                                                )
                                                .liquidGlassPulse(
                                                    selected = hasNonDefaultSort,
                                                    accentColor = accentColor,
                                                    cornerRadius = 10.dp
                                                )
                                                .padding(horizontal = 9.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(accentColor)
                                            )
                                            Text(
                                                text = uiState.selectedSort.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = accentColor,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hasActiveFilter,
                                        enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.75f) + expandHorizontally(
                                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 400f)
                                        ),
                                        exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.75f) + shrinkHorizontally(
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .bounceClick(
                                                    scaleDown = 0.88f,
                                                    onClick = {
                                                        if (hasNonDefaultSort || uiState.selectedSort != CatalogSort.LAST) {
                                                            viewModel.selectSort(CatalogSort.LAST)
                                                        } else {
                                                            viewModel.clearCategory()
                                                        }
                                                    }
                                                )
                                                .clip(CircleShape)
                                                .background(surfaceColor.copy(alpha = 0.88f))
                                                .border(0.75.dp, borderColor, CircleShape)
                                                .semantics {
                                                    role = Role.Button
                                                    contentDescription = "Сбросить фильтры"
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = null,
                                                tint = textPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                // Quick sort chips alongside the morphing capsule
                                CatalogSort.entries.forEach { sort ->
                                    val selected = uiState.selectedCategoryPath == null &&
                                        uiState.selectedSort == sort
                                    Box(
                                        modifier = Modifier
                                            .bounceClick(
                                                scaleDown = 0.94f,
                                                onClick = { viewModel.selectSort(sort) }
                                            )
                                            .clip(pillShape)
                                            .background(if (selected) elevatedColor else surfaceColor)
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) accentColor else borderColor,
                                                shape = pillShape
                                            )
                                            .liquidGlassPulse(
                                                selected = selected,
                                                accentColor = accentColor,
                                                cornerRadius = 10.dp
                                            )
                                            .semantics { role = Role.Tab }
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = sort.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) textPrimary else textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Content area
                        when {
                            uiState.isInitialLoading -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "shimmer_loading") {
                                    if (catalogLayout == CatalogLayoutMode.LIST) {
                                        ShimmerFilmList(
                                            itemCount = 6,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        ShimmerFilmGrid(
                                            columns = columns,
                                            itemCount = columns * 4,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            uiState.errorMessage != null && uiState.films.isEmpty() -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "error_state") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 40.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        ErrorState(
                                            message = uiState.errorMessage.orEmpty(),
                                            onRetry = viewModel::retry,
                                            secondaryActionLabel = if (uiState.isSwitchingMirror) {
                                                "Подбираем зеркало..."
                                            } else {
                                                "Подобрать зеркало"
                                            },
                                            onSecondaryAction = viewModel::autoSwitchMirror,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (uiState.isSwitchingMirror) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    color = accentColor,
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                                Text(
                                                    text = "Проверяем доступные зеркала...",
                                                    color = textSecondary,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            uiState.films.isEmpty() -> {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                    EmptyState(
                                        title = "Ничего не найдено",
                                        subtitle = "Попробуйте изменить фильтры или выбрать другое зеркало",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 48.dp)
                                    )
                                }
                            }

                            else -> {
                                itemsIndexed(
                                    items = uiState.films,
                                    key = { _, film -> film.url }
                                ) { index, film ->
                                    val isBookmarked = film.url in localBookmarkUrls
                                    val sharedKey = "home_${film.url}"
                                    StaggeredEntrance(
                                        index = index,
                                        modifier = Modifier.animateItem()
                                    ) {
                                        if (catalogLayout == CatalogLayoutMode.LIST) {
                                            FilmListRowCard(
                                                film = film,
                                                isBookmarked = isBookmarked,
                                                sharedPosterKey = sharedKey,
                                                onClick = { navigateToFilm(film, film.url, sharedKey) },
                                                onLongClick = { previewFilm = film },
                                                onToggleBookmark = { viewModel.toggleLocalBookmark(film) }
                                            )
                                        } else {
                                            FilmCard(
                                                film = film,
                                                isBookmarked = isBookmarked,
                                                sharedPosterKey = sharedKey,
                                                onClick = { navigateToFilm(film, film.url, sharedKey) },
                                                onLongClick = { previewFilm = film }
                                            )
                                        }
                                    }
                                }

                                if (uiState.isLoadingMore) {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "footer_spinner") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 18.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                color = accentColor,
                                                modifier = Modifier.size(28.dp),
                                                strokeWidth = 2.5.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showScrollToTop,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = adaptive.horizontalPadding, bottom = navDockBottomPadding + 16.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            coroutineScope.launch {
                                gridState.animateScrollToItem(0)
                            }
                        },
                        shape = CircleShape,
                        containerColor = elevatedColor,
                        contentColor = textPrimary,
                        modifier = Modifier.border(1.dp, borderColor, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Наверх"
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = adaptive.horizontalPadding)
                        .padding(bottom = navDockBottomPadding + 12.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = elevatedColor,
                        contentColor = textPrimary,
                        actionColor = accentColor,
                        modifier = Modifier.border(
                            BorderStroke(1.dp, borderColor),
                            RoundedCornerShape(12.dp)
                        )
                    )
                }
            }
        }
    }

    if (showCategorySheet) {
        CategoryFilterSheet(
            catalog = uiState.categoriesCatalog,
            isLoading = uiState.isCategoriesLoading,
            errorMessage = uiState.categoriesError,
            selectedCategoryPath = uiState.selectedCategoryPath,
            onSelectCategory = { label, path -> viewModel.selectCategory(label, path) },
            onClearCategory = viewModel::clearCategory,
            onRetry = { viewModel.ensureCategoriesLoaded(force = true) },
            onDismiss = { showCategorySheet = false }
        )
    }

    previewFilm?.let { film ->
        QuickPreviewSheet(
            film = film,
            isBookmarked = film.url in localBookmarkUrls,
            onOpen = {
                previewFilm = null
                navigateToFilm(film, film.url, "home_${film.url}")
            },
            onToggleBookmark = {
                viewModel.toggleLocalBookmark(film)
            },
            onShare = {
                shareFilm(context, film)
                previewFilm = null
            },
            onDismiss = { previewFilm = null }
        )
    }

    if (showRoulette) {
        CinemaRouletteSheet(
            films = uiState.films,
            bookmarkedUrls = localBookmarkUrls,
            onWatch = { film ->
                showRoulette = false
                viewModel.quickWatchFilm(film)
            },
            onOpenDetail = { film ->
                showRoulette = false
                navigateToFilm(film, film.url, "")
            },
            onToggleBookmark = viewModel::toggleLocalBookmark,
            onDismiss = { showRoulette = false }
        )
    }
}

@Composable
private fun HeaderActionButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit
) {
    val surfaceColor = RezkaUiPalette.Surface
    val borderColor = RezkaUiPalette.Border
    val isLight = RezkaUiPalette.IsLight

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(surfaceColor.copy(alpha = if (isLight) 0.90f else 0.78f))
            .border(1.dp, borderColor, CircleShape)
            .bounceClick(scaleDown = 0.90f, onClick = onClick)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun FeaturedHeroCarousel(
    films: List<FilmItem>,
    height: Dp,
    isExpanded: Boolean,
    quickStartingHeroUrl: String?,
    extractedColors: Map<String, Color>,
    onActiveHeroChanged: (String) -> Unit,
    onPosterBitmapLoaded: (String, Bitmap) -> Unit,
    onWatchClick: (FilmItem) -> Unit,
    onDetailsClick: (FilmItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { films.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val progress = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val tilt by rememberDeviceTiltState()
    val accent = RezkaUiPalette.Accent
    val inactiveDotColor = if (RezkaUiPalette.IsLight) {
        RezkaUiPalette.TextSecondary.copy(alpha = 0.32f)
    } else {
        RezkaUiPalette.Border
    }

    LaunchedEffect(pagerState.currentPage, films) {
        films.getOrNull(pagerState.currentPage)?.posterUrl?.let(onActiveHeroChanged)
    }

    LaunchedEffect(
        pagerState.settledPage,
        isDragged,
        films.size,
        quickStartingHeroUrl
    ) {
        if (films.size <= 1) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        if (isDragged || quickStartingHeroUrl != null) {
            return@LaunchedEffect
        }
        snapshotFlow { pagerState.isScrollInProgress }.first { !it }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 5_500, easing = LinearEasing)
        )
        if (!isDragged && !pagerState.isScrollInProgress) {
            val nextPage = (pagerState.settledPage + 1) % films.size
            pagerState.animateScrollToPage(nextPage)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = if (isExpanded) 28.dp else 0.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val film = films[page]
            val signedPageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val clampedSigned = signedPageOffset.coerceIn(-1f, 1f)
            val pageOffset = signedPageOffset.absoluteValue.coerceIn(0f, 1f)
            val cardScale = lerp(start = if (isExpanded) 0.91f else 0.94f, stop = 1f, fraction = 1f - pageOffset)
            val cardAlpha = lerp(start = if (isExpanded) 0.62f else 0.72f, stop = 1f, fraction = 1f - pageOffset)
            val cardRotationY = if (isExpanded) clampedSigned * 6f else 0f

            val depthModifier = Modifier.graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
                alpha = cardAlpha
                rotationY = cardRotationY
                cameraDistance = 12f * density
            }

            if (isExpanded) {
                FeaturedFoldHeroSlide(
                    film = film,
                    height = height,
                    isStarting = quickStartingHeroUrl == film.url,
                    pageOffsetSigned = clampedSigned,
                    tilt = tilt,
                    posterGlowColor = extractedColors[film.posterUrl],
                    onPosterBitmapLoaded = onPosterBitmapLoaded,
                    onWatchClick = { onWatchClick(film) },
                    onDetailsClick = { onDetailsClick(film) },
                    modifier = depthModifier
                )
            } else {
                FeaturedHeroSlide(
                    film = film,
                    height = height,
                    isStarting = quickStartingHeroUrl == film.url,
                    pageOffsetSigned = clampedSigned,
                    tilt = tilt,
                    onPosterBitmapLoaded = onPosterBitmapLoaded,
                    onWatchClick = { onWatchClick(film) },
                    onDetailsClick = { onDetailsClick(film) },
                    modifier = depthModifier
                )
            }
        }

        if (films.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(films.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val fillFraction = if (isSelected) progress.value.coerceIn(0f, 1f) else 0f
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(if (isSelected) 28.dp else 6.dp)
                            .clip(CircleShape)
                            .background(inactiveDotColor)
                            .clickable {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fillFraction)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedFoldHeroSlide(
    film: FilmItem,
    height: Dp,
    isStarting: Boolean,
    pageOffsetSigned: Float,
    tilt: DeviceTilt,
    posterGlowColor: Color?,
    onPosterBitmapLoaded: (String, Bitmap) -> Unit,
    onWatchClick: () -> Unit,
    onDetailsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(18.dp)
    val posterCorner = 14.dp
    val posterShape = RoundedCornerShape(posterCorner)
    val surfaceColor = RezkaUiPalette.Surface
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val slideGlow = posterGlowColor ?: accent

    val metaLine = remember(film.year, film.country, film.genre) {
        listOf(film.year, film.country, film.genre)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
    val innerRimBrush = remember(slideGlow) {
        Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = 0.28f),
            0.4f to slideGlow.copy(alpha = 0.14f),
            1.0f to Color.White.copy(alpha = 0.06f)
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(cardShape)
            .background(Color(0xFF0B0F17))
            .border(1.dp, innerRimBrush, cardShape)
            .clickable(onClick = onDetailsClick)
    ) {
        val isRoomy = maxWidth >= 520.dp
        val contentPaddingH = if (isRoomy) 24.dp else 18.dp
        val contentGap = if (isRoomy) 22.dp else 16.dp
        val titleSize = if (isRoomy) 24.sp else 21.sp
        val titleLineHeight = if (isRoomy) 29.sp else 25.sp

        // Blurred full-bleed backdrop
        AsyncImage(
            model = film.posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.25f),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.14f
                    scaleY = 1.14f
                    translationX = -pageOffsetSigned * 32f
                }
                .gyroBackdropParallax(tilt)
                .blur(radius = 24.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
        )

        // Deep dark editorial vignette + color-tinted glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xCC070A10),
                        0.45f to Color(0xB80A0F18),
                        1.0f to Color(0xE806080D)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            slideGlow.copy(alpha = 0.34f),
                            Color.Transparent,
                            slideGlow.copy(alpha = 0.16f)
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.18f),
                        0.5f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.56f)
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = contentPaddingH, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(contentGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: crisp uncropped 2:3 framed poster with shared element transition & gyro tilt
            Box(
                modifier = Modifier
                    .size(width = 168.dp, height = 252.dp)
                    .gyroPosterTilt(tilt)
                    .shadow(
                        elevation = 18.dp,
                        shape = posterShape,
                        ambientColor = slideGlow,
                        spotColor = slideGlow
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .rezkaSharedPoster("hero_${film.url}", posterCorner)
                        .clip(posterShape)
                        .background(surfaceColor)
                        .border(1.dp, Color.White.copy(alpha = 0.26f), posterShape)
                ) {
                    AsyncImage(
                        model = film.posterUrl,
                        contentDescription = film.title,
                        contentScale = ContentScale.Crop,
                        onSuccess = { state ->
                            val bitmap = (state.result.drawable as? BitmapDrawable)?.bitmap
                            if (bitmap != null) {
                                onPosterBitmapLoaded(film.posterUrl, bitmap)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    GyroGlossGlareOverlay(
                        tilt = tilt,
                        cornerRadius = posterCorner,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(
                                width = 0.75.dp,
                                brush = Brush.verticalGradient(
                                    0.0f to Color.White.copy(alpha = 0.34f),
                                    0.35f to Color.Transparent,
                                    1.0f to Color.Black.copy(alpha = 0.20f)
                                ),
                                shape = posterShape
                            )
                    )
                }
            }

            // Right: Editorial details + bouncy CTAs
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (film.type != FilmType.ALL) {
                        FilmTypeRibbon(type = film.type)
                    }
                    if (film.ratingKp.isNotBlank()) {
                        RatingBadge(
                            label = "КП",
                            rating = film.ratingKp,
                            onPoster = true
                        )
                    }
                }

                Text(
                    text = film.title,
                    color = Color.White,
                    fontSize = titleSize,
                    lineHeight = titleLineHeight,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (film.subInfo.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.36f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = film.subInfo,
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroWatchPill(
                        isStarting = isStarting,
                        accent = accent,
                        onAccent = onAccent,
                        height = 40.dp,
                        horizontalPadding = 18.dp,
                        onClick = onWatchClick
                    )
                    HeroDetailsPill(
                        height = 40.dp,
                        horizontalPadding = 16.dp,
                        onClick = onDetailsClick
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroSlide(
    film: FilmItem,
    height: Dp,
    isStarting: Boolean,
    pageOffsetSigned: Float,
    tilt: DeviceTilt,
    onPosterBitmapLoaded: (String, Bitmap) -> Unit,
    onWatchClick: () -> Unit,
    onDetailsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardCorner = 16.dp
    val cardShape = RoundedCornerShape(cardCorner)
    val metaLine = remember(film.year, film.country, film.genre) {
        listOf(film.year, film.country, film.genre)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val surfaceColor = RezkaUiPalette.Surface
    val borderColor = RezkaUiPalette.Border

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .rezkaSharedPoster("hero_${film.url}", cardCorner)
            .clip(cardShape)
            .background(surfaceColor)
            .border(1.dp, borderColor, cardShape)
            .clickable(onClick = onDetailsClick)
    ) {
        AsyncImage(
            model = film.posterUrl,
            contentDescription = film.title,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.35f),
            onSuccess = { state ->
                val bitmap = (state.result.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null) {
                    onPosterBitmapLoaded(film.posterUrl, bitmap)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.06f
                    scaleY = 1.06f
                    translationX = -pageOffsetSigned * 28f
                }
        )

        // Vertical gradient scrim for crisp foreground legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.22f),
                        0.38f to Color.Black.copy(alpha = 0.34f),
                        1.0f to Color.Black.copy(alpha = 0.92f)
                    )
                )
        )

        // Horizontal gradient scrim along left edge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color.Black.copy(alpha = 0.68f),
                        0.55f to Color.Black.copy(alpha = 0.28f),
                        1.0f to Color.Transparent
                    )
                )
        )

        GyroGlossGlareOverlay(
            tilt = tilt,
            cornerRadius = cardCorner,
            modifier = Modifier.fillMaxSize()
        )

        // Top badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (film.type != FilmType.ALL) {
                FilmTypeRibbon(type = film.type)
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            if (film.ratingKp.isNotBlank()) {
                RatingBadge(
                    label = "КП",
                    rating = film.ratingKp,
                    onPoster = true
                )
            }
        }

        // Bottom info + CTAs
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = film.title,
                color = Color.White,
                fontSize = 19.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    color = Color.White.copy(alpha = 0.84f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroWatchPill(
                    isStarting = isStarting,
                    accent = accent,
                    onAccent = onAccent,
                    height = 36.dp,
                    horizontalPadding = 14.dp,
                    onClick = onWatchClick
                )
                HeroDetailsPill(
                    height = 36.dp,
                    horizontalPadding = 14.dp,
                    onClick = onDetailsClick
                )
            }
        }
    }
}

@Composable
private fun HeroWatchPill(
    isStarting: Boolean,
    accent: Color,
    onAccent: Color,
    height: Dp,
    horizontalPadding: Dp,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .height(height)
            .bounceClick(enabled = !isStarting, scaleDown = 0.94f, onClick = onClick)
            .clip(pillShape)
            .background(if (isStarting) accent.copy(alpha = 0.85f) else accent)
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        if (!isStarting) {
            ShimmerSheenOverlay(modifier = Modifier.matchParentSize())
        }
        Row(
            modifier = Modifier.padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isStarting) {
                CircularProgressIndicator(
                    color = onAccent,
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Запуск...",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onAccent,
                    maxLines = 1
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = onAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Смотреть",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onAccent,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HeroDetailsPill(
    height: Dp,
    horizontalPadding: Dp,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .height(height)
            .bounceClick(scaleDown = 0.94f, onClick = onClick)
            .clip(pillShape)
            .background(Color.Black.copy(alpha = 0.40f))
            .border(1.dp, Color.White.copy(alpha = 0.34f), pillShape)
            .semantics { role = Role.Button }
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Подробнее",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    progress: WatchProgressInfo,
    isOffline: Boolean,
    isResuming: Boolean,
    onClick: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardCorner = 12.dp
    val cardShape = RoundedCornerShape(cardCorner)
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent
    val surfaceColor = RezkaUiPalette.Surface
    val borderColor = RezkaUiPalette.Border

    val fraction = if (progress.durationMs > 0L) {
        (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val episodeBadge = if (!progress.season.isNullOrBlank() && !progress.episode.isNullOrBlank()) {
        "S${progress.season} E${progress.episode}"
    } else {
        formatDurationMs(progress.positionMs)
    }

    Box(
        modifier = modifier
            .width(196.dp)
            .height(112.dp)
            .bounceClick(enabled = !isResuming, scaleDown = 0.96f, onClick = onClick)
            .clip(cardShape)
            .background(surfaceColor)
            .border(1.dp, borderColor, cardShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .rezkaSharedPoster("continue_${progress.key}", cardCorner)
                .clip(cardShape)
        ) {
            AsyncImage(
                model = progress.posterUrl,
                contentDescription = progress.filmTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.28f),
                        0.55f to Color.Black.copy(alpha = 0.50f),
                        1f to Color.Black.copy(alpha = 0.90f)
                    )
                )
        )

        // Episode/time pill + optional offline badge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isOffline) {
                Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = "Скачано",
                    tint = Color(0xFF2EBD6B),
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = episodeBadge,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Top-right action badges: details info button + play badge
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .bounceClick(scaleDown = 0.88f, onClick = onOpenDetails)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "О фильме"
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Продолжить",
                    tint = onAccent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
        ) {
            Text(
                text = progress.filmTitle,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            if (progress.voiceName.isNotBlank()) {
                Text(
                    text = progress.voiceName,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 5.dp)
                )
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = accent,
                trackColor = Color.White.copy(alpha = 0.22f)
            )
        }

        if (isResuming) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = accent,
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp
                )
            }
        }
    }
}

private fun shareFilm(context: Context, film: FilmItem) {
    val shareText = if (film.url.isNotBlank()) {
        "${film.title}\n${film.url}"
    } else {
        film.title
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, film.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(sendIntent, "Поделиться"))
    }
}

private fun buildOfflinePlaylistForFilm(
    completedDownloads: List<DownloadTaskInfo>,
    filmId: Int
): List<OfflineEpisodeRef> = completedDownloads
    .filter { dl ->
        dl.filmId == filmId && (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
    }
    .sortedWith(
        compareBy<DownloadTaskInfo>(
            { it.season?.toIntOrNull() ?: Int.MAX_VALUE },
            { it.episode?.toIntOrNull() ?: Int.MAX_VALUE },
            { it.voiceName },
            { it.createdAt }
        )
    )
    .map { dl ->
        OfflineEpisodeRef(
            taskId = dl.id,
            season = dl.season,
            episode = dl.episode,
            voiceId = dl.voiceId,
            voiceName = dl.voiceName,
            quality = dl.quality,
            localUri = dl.contentUri ?: dl.localFilePath.orEmpty(),
            isHls = dl.isHls,
            subtitleLocalPath = dl.subtitleLocalPath,
            subtitleLang = dl.subtitleLang
        )
    }

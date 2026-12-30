package com.rezkamodern.ui.screens.home

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import com.rezkamodern.domain.model.ThemeMode
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.FilmListRowCard
import com.rezkamodern.ui.components.QuickPreviewSheet
import com.rezkamodern.ui.components.RatingBadge
import com.rezkamodern.ui.components.ShimmerFilmGrid
import com.rezkamodern.ui.components.ShimmerFilmList
import com.rezkamodern.ui.components.ShimmerHeroBanner
import com.rezkamodern.ui.navigation.LocalNavDockBottomPadding
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.adaptiveGridColumns
import com.rezkamodern.ui.navigation.formatDurationMs
import com.rezkamodern.ui.navigation.singleViewModelFactory
import com.rezkamodern.ui.theme.RezkaColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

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
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val columns = when (catalogLayout) {
        CatalogLayoutMode.GRID_3 -> adaptiveGridColumns(screenWidthDp)
        CatalogLayoutMode.GRID_2 -> when {
            screenWidthDp >= 840 -> 4
            screenWidthDp >= 600 -> 3
            else -> 2
        }
        CatalogLayoutMode.LIST -> 1
    }
    val heroHeight = if (screenWidthDp >= 600) 276.dp else 224.dp
    val navDockBottomPadding = LocalNavDockBottomPadding.current
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }
    var previewFilm by remember { mutableStateOf<FilmItem?>(null) }

    val heroFilms = remember(uiState.films) {
        uiState.films.filter { it.posterUrl.isNotBlank() }.take(5)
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
                is HomeEvent.OpenFilmFallback -> onFilmClick(event.filmUrl)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RezkaUiPalette.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Refined HDRezka-branded top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                                color = RezkaUiPalette.TextPrimary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        ) {
                            append("Rezka")
                        }
                        withStyle(
                            SpanStyle(
                                color = RezkaUiPalette.Accent,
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
                        .background(RezkaUiPalette.Accent)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isExplicitLight = themeMode == ThemeMode.LIGHT
                HeaderActionButton(
                    onClick = viewModel::quickToggleLightDark,
                    icon = if (isExplicitLight) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    contentDescription = if (isExplicitLight) "Тёмная тема" else "Светлая тема"
                )

                val layoutIcon = when (catalogLayout) {
                    CatalogLayoutMode.GRID_3 -> Icons.Rounded.ViewModule
                    CatalogLayoutMode.GRID_2 -> Icons.Rounded.GridView
                    CatalogLayoutMode.LIST -> Icons.Rounded.ViewAgenda
                }
                val layoutDesc = when (catalogLayout) {
                    CatalogLayoutMode.GRID_3 -> "Вид каталога: сетка 3"
                    CatalogLayoutMode.GRID_2 -> "Вид каталога: крупная сетка"
                    CatalogLayoutMode.LIST -> "Вид каталога: список"
                }
                HeaderActionButton(
                    onClick = viewModel::cycleCatalogLayout,
                    icon = layoutIcon,
                    contentDescription = layoutDesc
                )

                HeaderActionButton(
                    onClick = onSettingsClick,
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Настройки"
                )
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
                        start = 12.dp,
                        end = 12.dp,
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
                                    quickStartingHeroUrl = uiState.quickStartingHeroUrl,
                                    onWatchClick = viewModel::quickWatchFilm,
                                    onDetailsClick = onFilmClick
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
                                color = RezkaUiPalette.TextPrimary,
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
                                        onOpenDetails = { onFilmClick(progress.filmUrl) }
                                    )
                                }
                            }
                        }
                    }

                    // Quick FilmType filter chips
                    item(span = { GridItemSpan(maxLineSpan) }, key = "type_chips") {
                        val mainTypes = listOf(
                            FilmType.ALL,
                            FilmType.FILM,
                            FilmType.SERIES,
                            FilmType.CARTOON,
                            FilmType.ANIME,
                            FilmType.SHOW
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(top = 6.dp)
                        ) {
                            items(mainTypes, key = { it.name }) { type ->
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
                                        containerColor = RezkaUiPalette.Surface,
                                        labelColor = RezkaUiPalette.TextPrimary,
                                        selectedContainerColor = RezkaUiPalette.Accent,
                                        selectedLabelColor = RezkaUiPalette.OnAccent
                                    ),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                    )
                                )
                            }
                        }
                    }

                    // Sort chips + Genres button
                    item(span = { GridItemSpan(maxLineSpan) }, key = "sort_chips") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item(key = "genres_btn") {
                                AssistChip(
                                    onClick = {
                                        viewModel.ensureCategoriesLoaded()
                                        showCategorySheet = true
                                    },
                                    label = {
                                        Text(
                                            text = "Жанры",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = RezkaUiPalette.TextPrimary
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            tint = RezkaUiPalette.Accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = RezkaUiPalette.Elevated,
                                        labelColor = RezkaUiPalette.TextPrimary
                                    ),
                                    border = BorderStroke(1.dp, RezkaUiPalette.Border)
                                )
                            }

                            if (!uiState.selectedCategoryLabel.isNullOrBlank()) {
                                item(key = "selected_category_chip") {
                                    FilterChip(
                                        selected = true,
                                        onClick = viewModel::clearCategory,
                                        label = {
                                            Text(
                                                text = uiState.selectedCategoryLabel.orEmpty(),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Сбросить жанр",
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RezkaUiPalette.Accent,
                                            selectedLabelColor = RezkaUiPalette.OnAccent,
                                            selectedTrailingIconColor = RezkaUiPalette.OnAccent
                                        ),
                                        border = BorderStroke(1.dp, RezkaUiPalette.Accent)
                                    )
                                }
                            }

                            items(CatalogSort.entries, key = { it.name }) { sort ->
                                val selected = uiState.selectedCategoryPath == null &&
                                    uiState.selectedSort == sort
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.selectSort(sort) },
                                    label = {
                                        Text(
                                            text = sort.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = RezkaUiPalette.Surface,
                                        labelColor = RezkaUiPalette.TextSecondary,
                                        selectedContainerColor = RezkaUiPalette.Elevated,
                                        selectedLabelColor = RezkaUiPalette.TextPrimary
                                    ),
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                                    )
                                )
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
                                                color = RezkaUiPalette.Accent,
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = "Проверяем доступные зеркала...",
                                                color = RezkaUiPalette.TextSecondary,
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
                            items(
                                items = uiState.films,
                                key = { it.url }
                            ) { film ->
                                val isBookmarked = film.url in localBookmarkUrls
                                if (catalogLayout == CatalogLayoutMode.LIST) {
                                    FilmListRowCard(
                                        film = film,
                                        isBookmarked = isBookmarked,
                                        onClick = { onFilmClick(film.url) },
                                        onLongClick = { previewFilm = film }
                                    )
                                } else {
                                    FilmCard(
                                        film = film,
                                        isBookmarked = isBookmarked,
                                        onClick = { onFilmClick(film.url) },
                                        onLongClick = { previewFilm = film }
                                    )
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
                                            color = RezkaUiPalette.Accent,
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
                    .padding(end = 16.dp, bottom = navDockBottomPadding + 16.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        coroutineScope.launch {
                            gridState.animateScrollToItem(0)
                        }
                    },
                    shape = CircleShape,
                    containerColor = RezkaUiPalette.Elevated,
                    contentColor = RezkaUiPalette.TextPrimary,
                    modifier = Modifier.border(1.dp, RezkaUiPalette.Border, CircleShape)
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
                    .padding(horizontal = 16.dp)
                    .padding(bottom = navDockBottomPadding + 12.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(12.dp),
                    containerColor = RezkaUiPalette.Elevated,
                    contentColor = RezkaUiPalette.TextPrimary,
                    actionColor = RezkaUiPalette.Accent,
                    modifier = Modifier.border(
                        BorderStroke(1.dp, RezkaUiPalette.Border),
                        RoundedCornerShape(12.dp)
                    )
                )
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
                onFilmClick(film.url)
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
}

@Composable
private fun HeaderActionButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, CircleShape)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = RezkaUiPalette.TextPrimary,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun FeaturedHeroCarousel(
    films: List<FilmItem>,
    height: Dp,
    quickStartingHeroUrl: String?,
    onWatchClick: (FilmItem) -> Unit,
    onDetailsClick: (String) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { films.size })
    val isDragged by pagerState.interactionSource.collectIsDraggedAsState()
    val progress = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val accent = RezkaUiPalette.Accent
    val inactiveDotColor = if (RezkaUiPalette.IsLight) {
        RezkaUiPalette.TextSecondary.copy(alpha = 0.32f)
    } else {
        RezkaUiPalette.Border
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
        if (!isDragged && !pagerState.isScrollInProgress && quickStartingHeroUrl == null) {
            val nextPage = (pagerState.settledPage + 1) % films.size
            pagerState.animateScrollToPage(nextPage)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val film = films[page]
            val signedPageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val pageOffset = signedPageOffset.absoluteValue.coerceIn(0f, 1f)
            val cardScale = lerp(start = 0.94f, stop = 1f, fraction = 1f - pageOffset)
            val cardAlpha = lerp(start = 0.72f, stop = 1f, fraction = 1f - pageOffset)

            FeaturedHeroSlide(
                film = film,
                height = height,
                isStarting = quickStartingHeroUrl == film.url,
                pageOffsetSigned = signedPageOffset.coerceIn(-1f, 1f),
                onWatchClick = { onWatchClick(film) },
                onDetailsClick = { onDetailsClick(film.url) },
                modifier = Modifier.graphicsLayer {
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = cardAlpha
                }
            )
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

@Composable
private fun FeaturedHeroSlide(
    film: FilmItem,
    height: Dp,
    isStarting: Boolean,
    pageOffsetSigned: Float,
    onWatchClick: () -> Unit,
    onDetailsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)
    val metaLine = remember(film.year, film.country, film.genre) {
        listOf(film.year, film.country, film.genre)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
    val accent = RezkaUiPalette.Accent
    val onAccent = RezkaUiPalette.OnAccent

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(cardShape)
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, cardShape)
            .clickable(onClick = onDetailsClick)
    ) {
        AsyncImage(
            model = film.posterUrl,
            contentDescription = film.title,
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0f, -0.35f),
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(RezkaColors.filmTypeBadgeColor(film.type))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = film.type.displayName,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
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
                Button(
                    onClick = onWatchClick,
                    enabled = !isStarting,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = onAccent,
                        disabledContainerColor = accent.copy(alpha = 0.85f),
                        disabledContentColor = onAccent
                    ),
                    modifier = Modifier.height(36.dp)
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
                            color = onAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Смотреть",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = onAccent
                        )
                    }
                }

                OutlinedButton(
                    onClick = onDetailsClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.40f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = "Подробнее",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    progress: WatchProgressInfo,
    isOffline: Boolean,
    isResuming: Boolean,
    onClick: () -> Unit,
    onOpenDetails: () -> Unit
) {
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
        modifier = Modifier
            .width(196.dp)
            .height(112.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
            .clickable(enabled = !isResuming, onClick = onClick)
    ) {
        AsyncImage(
            model = progress.posterUrl,
            contentDescription = progress.filmTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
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
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable(onClick = onOpenDetails),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "О фильме",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(RezkaUiPalette.Accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Продолжить",
                    tint = RezkaUiPalette.OnAccent,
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
                color = RezkaUiPalette.Accent,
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
                    color = RezkaUiPalette.Accent,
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

package com.rezkamodern.ui.screens.search

import android.content.ActivityNotFoundException
import android.content.Intent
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.CatalogSort
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.AmbientAuroraBackground
import com.rezkamodern.ui.components.CinemaRouletteSheet
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.LocalDockAmbientColor
import com.rezkamodern.ui.components.LocalRouletteRequest
import com.rezkamodern.ui.components.QuickPreviewSheet
import com.rezkamodern.ui.components.RatingBadge
import com.rezkamodern.ui.components.ShimmerFilmGrid
import com.rezkamodern.ui.components.StaggeredEntrance
import com.rezkamodern.ui.components.bounceClick
import com.rezkamodern.ui.components.rezkaSharedPoster
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.navigation.LocalNavDockBottomPadding
import com.rezkamodern.ui.navigation.LocalNavigateToFilm
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.singleViewModelFactory
import com.rezkamodern.ui.theme.RezkaColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    container: AppContainer,
    onFilmClick: (String) -> Unit,
    onOpenBrowse: (String, String) -> Unit = { _, _ -> }
) {
    val viewModel: SearchViewModel = viewModel(
        factory = singleViewModelFactory {
            SearchViewModel(
                repository = container.repository,
                downloadFacade = container.downloadFacade,
                appSettings = container.appSettings
            )
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val localBookmarkUrls by viewModel.localBookmarkUrls.collectAsStateWithLifecycle()
    val mirrorUrl by viewModel.mirrorUrl.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val offlineMatches by viewModel.offlineMatches.collectAsStateWithLifecycle()
    val displayedResults = uiState.displayedResults
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val adaptive = LocalAdaptiveSpec.current
    val navigateToFilm = LocalNavigateToFilm.current
    val dockAmbient = LocalDockAmbientColor.current
    val rouletteRequest = LocalRouletteRequest.current
    val columns = adaptive.gridColumns
    val horizontalPadding = adaptive.horizontalPadding
    val dockBottomPadding = LocalNavDockBottomPadding.current
    val gridState = rememberLazyGridState()
    var previewFilm by remember { mutableStateOf<FilmItem?>(null) }
    var lastHandledRouletteRequest by remember { mutableIntStateOf(rouletteRequest?.value ?: 0) }
    var showRoulette by remember { mutableStateOf(false) }
    var roulettePopularFilms by remember { mutableStateOf<List<FilmItem>>(emptyList()) }
    var isLoadingRoulette by remember { mutableStateOf(false) }
    var rouletteFetchAttempted by remember { mutableStateOf(false) }
    val bgColor = RezkaUiPalette.Background
    val surfaceColor = RezkaUiPalette.Surface
    val elevatedColor = RezkaUiPalette.Elevated
    val borderColor = RezkaUiPalette.Border
    val accentColor = RezkaUiPalette.Accent
    val textPrimary = RezkaUiPalette.TextPrimary
    val textSecondary = RezkaUiPalette.TextSecondary

    LaunchedEffect(dockAmbient, accentColor) {
        dockAmbient?.value = accentColor
    }

    LaunchedEffect(rouletteRequest?.value) {
        val current = rouletteRequest?.value ?: return@LaunchedEffect
        if (current > lastHandledRouletteRequest) {
            lastHandledRouletteRequest = current
            focusManager.clearFocus()
            showRoulette = true
        }
    }

    LaunchedEffect(showRoulette) {
        if (!showRoulette) {
            rouletteFetchAttempted = false
            return@LaunchedEffect
        }
        if (displayedResults.isNotEmpty() || roulettePopularFilms.isNotEmpty() || rouletteFetchAttempted) {
            return@LaunchedEffect
        }
        isLoadingRoulette = true
        try {
            container.repository.getCatalog(
                page = 1,
                sort = CatalogSort.POPULAR,
                type = FilmType.ALL
            ).onSuccess { fetched ->
                roulettePopularFilms = fetched
            }
        } finally {
            isLoadingRoulette = false
            rouletteFetchAttempted = true
        }
    }

    val playOffline: (DownloadTaskInfo) -> Unit = { task ->
        val localUri = task.contentUri ?: task.localFilePath
        if (!localUri.isNullOrBlank()) {
            focusManager.clearFocus()
            coroutineScope.launch {
                val startPositionMs = viewModel.getSavedPositionMs(task)
                val offlinePlaylist = buildOfflinePlaylistForFilm(completedDownloads, task.filmId)
                val args = PlayerLaunchArgs(
                    filmId = task.filmId,
                    filmUrl = "",
                    filmTitle = task.filmTitle,
                    posterUrl = task.posterUrl,
                    voiceId = task.voiceId,
                    voiceName = task.voiceName,
                    season = task.season,
                    episode = task.episode,
                    quality = task.quality,
                    streamUrl = localUri,
                    isHls = task.isHls,
                    isLocalFile = true,
                    subtitleUrl = task.subtitleLocalPath,
                    subtitleLang = task.subtitleLang,
                    startPositionMs = startPositionMs,
                    offlinePlaylist = offlinePlaylist
                )
                context.startActivity(PlayerActivity.createIntent(context, args))
            }
        }
    }

    LaunchedEffect(gridState, columns) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (totalItems > 0 && lastVisible >= totalItems - (columns * 2)) totalItems else null
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect {
                viewModel.loadMore()
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .align(Alignment.TopCenter)
        ) {
            AmbientAuroraBackground(
                accentColor = accentColor,
                intensity = 0.65f,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.55f to Color.Transparent,
                            1.0f to bgColor
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Text(
                text = "Поиск",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = RezkaUiPalette.TextPrimary,
                modifier = Modifier.padding(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = 12.dp,
                    bottom = 8.dp
                )
            )

            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                placeholder = {
                    Text(
                        text = "Фильм, сериал, аниме...",
                        color = RezkaUiPalette.TextSecondary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = RezkaUiPalette.TextSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = viewModel::clearQuery) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = RezkaUiPalette.TextSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        focusManager.clearFocus()
                        viewModel.submitSearch()
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = RezkaUiPalette.Surface,
                    unfocusedContainerColor = RezkaUiPalette.Surface,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = RezkaUiPalette.Border,
                    focusedTextColor = RezkaUiPalette.TextPrimary,
                    unfocusedTextColor = RezkaUiPalette.TextPrimary,
                    cursorColor = accentColor
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            val showSuggestions = uiState.query.trim().length >= 2 &&
                (!uiState.hasSubmittedSearch || uiState.query.trim() != uiState.submittedQuery)

            when {
                uiState.query.isBlank() -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(adaptive.discoveryColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = 4.dp,
                            bottom = 24.dp + dockBottomPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (history.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "search_history_section") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .animateItem()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "История поиска",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = RezkaUiPalette.TextPrimary
                                        )
                                        TextButton(onClick = viewModel::clearHistory) {
                                            Text(
                                                text = "Очистить историю",
                                                color = accentColor,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        history.forEach { query ->
                                            InputChip(
                                                selected = false,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    viewModel.submitSearch(query)
                                                },
                                                label = {
                                                    Text(
                                                        text = query,
                                                        color = RezkaUiPalette.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.History,
                                                        contentDescription = null,
                                                        tint = RezkaUiPalette.TextSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                trailingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Удалить",
                                                        tint = RezkaUiPalette.TextSecondary,
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable { viewModel.removeHistoryItem(query) }
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = InputChipDefaults.inputChipColors(
                                                    containerColor = RezkaUiPalette.Surface
                                                ),
                                                border = BorderStroke(1.dp, RezkaUiPalette.Border)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }, key = "cinema_roulette_card") {
                            val cardShape = RoundedCornerShape(16.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bounceClick(
                                        scaleDown = 0.97f,
                                        onClick = {
                                            focusManager.clearFocus()
                                            showRoulette = true
                                        }
                                    )
                                    .clip(cardShape)
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                accentColor.copy(alpha = 0.20f),
                                                surfaceColor
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.42f),
                                        shape = cardShape
                                    )
                                    .semantics { role = Role.Button }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accentColor.copy(alpha = 0.18f))
                                        .border(1.dp, accentColor.copy(alpha = 0.36f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Casino,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Кино-рулетка",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Не знаете что посмотреть? Крутите барабан",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Открыть кино-рулетку",
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }, key = "discovery_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Быстрый переход",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = RezkaUiPalette.TextPrimary
                                )
                                Text(
                                    text = "Подборки и жанры HDRezka",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RezkaUiPalette.TextSecondary
                                )
                            }
                        }

                        itemsIndexed(
                            items = quickDiscoveryTiles,
                            key = { _, it -> "discover_${it.relativePath}" }
                        ) { index, tile ->
                            StaggeredEntrance(
                                index = index,
                                modifier = Modifier.animateItem()
                            ) {
                                DiscoveryTileCard(
                                    tile = tile,
                                    onClick = {
                                        focusManager.clearFocus()
                                        onOpenBrowse(
                                            tile.title,
                                            viewModel.buildDiscoveryUrl(tile.relativePath, mirrorUrl)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                showSuggestions -> {
                    if (uiState.isLoadingSuggestions && uiState.suggestions.isEmpty() && offlineMatches.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = accentColor,
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (adaptive.isExpanded) 2 else 1),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = 4.dp,
                                bottom = 24.dp + dockBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(if (adaptive.isExpanded) 10.dp else 0.dp)
                        ) {
                            if (offlineMatches.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "offline_matches_block") {
                                    OfflineMatchesSection(
                                        matches = offlineMatches,
                                        onPlayClick = playOffline,
                                        modifier = Modifier
                                            .padding(bottom = 10.dp)
                                            .animateItem()
                                    )
                                }
                            }

                            if (uiState.isLoadingSuggestions && uiState.suggestions.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "sug_loading_inline") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 18.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = accentColor,
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.5.dp
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = uiState.suggestions,
                                    key = { _, it -> "sug_${it.url}" }
                                ) { index, item ->
                                    val sharedKey = "sug_${item.url}"
                                    StaggeredEntrance(
                                        index = index,
                                        modifier = Modifier.animateItem()
                                    ) {
                                        Column {
                                            SearchSuggestionRow(
                                                film = item,
                                                sharedPosterKey = sharedKey,
                                                asCard = adaptive.isExpanded,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    navigateToFilm(item, item.url, sharedKey)
                                                }
                                            )
                                            if (!adaptive.isExpanded) {
                                                HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))
                                            }
                                        }
                                    }
                                }
                            }

                            item(span = { GridItemSpan(maxLineSpan) }, key = "full_search_cta") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .clip(RoundedCornerShape(12.dp))
                                        .bounceClick(scaleDown = 0.98f) {
                                            focusManager.clearFocus()
                                            viewModel.submitSearch()
                                        }
                                        .padding(vertical = 14.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Показать все результаты для «${uiState.query.trim()}»",
                                        color = accentColor,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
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
                                start = horizontalPadding,
                                end = horizontalPadding,
                                top = 4.dp,
                                bottom = 24.dp + dockBottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (offlineMatches.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "offline_matches_results") {
                                    OfflineMatchesSection(
                                        matches = offlineMatches,
                                        onPlayClick = playOffline,
                                        modifier = Modifier
                                            .padding(vertical = 2.dp)
                                            .animateItem()
                                    )
                                }
                            }

                            if (uiState.results.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "search_filter_sort_chips") {
                                    SearchFilterAndSortBar(
                                        selectedType = uiState.selectedType,
                                        selectedSort = uiState.selectedSort,
                                        onSelectType = viewModel::selectType,
                                        onSelectSort = viewModel::selectSort
                                    )
                                }
                            }

                            when {
                                uiState.isSearching -> {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_shimmer") {
                                        ShimmerFilmGrid(
                                            columns = columns,
                                            itemCount = columns * 3,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                uiState.errorMessage != null && uiState.results.isEmpty() -> {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_error") {
                                        ErrorState(
                                            message = uiState.errorMessage.orEmpty(),
                                            onRetry = viewModel::retry,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 48.dp)
                                        )
                                    }
                                }

                                uiState.results.isEmpty() -> {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_empty") {
                                        EmptyState(
                                            title = "Ничего не найдено",
                                            subtitle = "Попробуйте другой запрос",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 48.dp)
                                        )
                                    }
                                }

                                displayedResults.isEmpty() -> {
                                    item(span = { GridItemSpan(maxLineSpan) }, key = "search_filtered_empty") {
                                        EmptyState(
                                            title = "Нет результатов для выбранного фильтра",
                                            subtitle = "Выберите «Все», чтобы показать все найденные материалы",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 40.dp)
                                        )
                                    }
                                }

                                else -> {
                                    itemsIndexed(
                                        items = displayedResults,
                                        key = { _, it -> it.url }
                                    ) { index, film ->
                                        val sharedKey = "search_${film.url}"
                                        StaggeredEntrance(
                                            index = index,
                                            modifier = Modifier.animateItem()
                                        ) {
                                            FilmCard(
                                                film = film,
                                                sharedPosterKey = sharedKey,
                                                isBookmarked = film.url in localBookmarkUrls,
                                                onClick = {
                                                    focusManager.clearFocus()
                                                    navigateToFilm(film, film.url, sharedKey)
                                                },
                                                onLongClick = {
                                                    focusManager.clearFocus()
                                                    previewFilm = film
                                                }
                                            )
                                        }
                                    }

                                    if (uiState.isLoadingMore) {
                                        item(span = { GridItemSpan(maxLineSpan) }, key = "search_more") {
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
                }
            }
        }
    }

    val activePreviewFilm = previewFilm
    if (activePreviewFilm != null) {
        QuickPreviewSheet(
            film = activePreviewFilm,
            isBookmarked = activePreviewFilm.url in localBookmarkUrls,
            onOpen = {
                previewFilm = null
                focusManager.clearFocus()
                navigateToFilm(
                    activePreviewFilm,
                    activePreviewFilm.url,
                    "search_${activePreviewFilm.url}"
                )
            },
            onToggleBookmark = {
                viewModel.toggleLocalBookmark(activePreviewFilm)
            },
            onShare = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, activePreviewFilm.title)
                    putExtra(Intent.EXTRA_TEXT, "${activePreviewFilm.title}\n${activePreviewFilm.url}")
                }
                try {
                    context.startActivity(Intent.createChooser(shareIntent, "Поделиться"))
                } catch (_: ActivityNotFoundException) {
                }
            },
            onDismiss = { previewFilm = null }
        )
    }

    if (showRoulette) {
        val activeRouletteFilms = if (displayedResults.isNotEmpty()) {
            displayedResults
        } else {
            roulettePopularFilms
        }
        val waitingForPopularFetch = activeRouletteFilms.isEmpty() &&
            (isLoadingRoulette || !rouletteFetchAttempted)

        if (waitingForPopularFetch) {
            val loadingSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showRoulette = false },
                sheetState = loadingSheetState,
                sheetMaxWidth = 680.dp,
                containerColor = surfaceColor,
                contentColor = textPrimary,
                dragHandle = {
                    BottomSheetDefaults.DragHandle(color = textSecondary.copy(alpha = 0.45f))
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(
                        color = accentColor,
                        modifier = Modifier.size(32.dp),
                        strokeWidth = 3.dp
                    )
                    Text(
                        text = "Подбираем фильмы для рулетки...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textSecondary
                    )
                }
            }
        } else {
            CinemaRouletteSheet(
                films = activeRouletteFilms,
                bookmarkedUrls = localBookmarkUrls,
                onWatch = { film ->
                    showRoulette = false
                    focusManager.clearFocus()
                    navigateToFilm(film, film.url, "")
                },
                onOpenDetail = { film ->
                    showRoulette = false
                    focusManager.clearFocus()
                    navigateToFilm(film, film.url, "")
                },
                onToggleBookmark = viewModel::toggleLocalBookmark,
                onDismiss = { showRoulette = false }
            )
        }
    }
}

@Composable
private fun SearchFilterAndSortBar(
    selectedType: FilmType,
    selectedSort: SearchSort,
    onSelectType: (FilmType) -> Unit,
    onSelectSort: (SearchSort) -> Unit
) {
    val filterTypes = listOf(
        FilmType.ALL,
        FilmType.FILM,
        FilmType.SERIES,
        FilmType.CARTOON,
        FilmType.ANIME
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(filterTypes, key = { "type_${it.name}" }) { type ->
                val selected = selectedType == type
                FilterChip(
                    selected = selected,
                    onClick = { onSelectType(type) },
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
                        labelColor = RezkaUiPalette.TextSecondary,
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

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(SearchSort.entries, key = { "sort_${it.name}" }) { sort ->
                val selected = selectedSort == sort
                FilterChip(
                    selected = selected,
                    onClick = { onSelectSort(sort) },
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
}

@Composable
private fun OfflineMatchesSection(
    matches: List<DownloadTaskInfo>,
    onPlayClick: (DownloadTaskInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DownloadDone,
                contentDescription = null,
                tint = RezkaUiPalette.Success,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Найдено в загрузках",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = RezkaUiPalette.TextPrimary
            )
        }

        matches.take(5).forEachIndexed { index, task ->
            OfflineMatchRow(
                task = task,
                onClick = { onPlayClick(task) }
            )
            if (index < minOf(matches.size, 5) - 1) {
                HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.55f))
            }
        }
    }
}

@Composable
private fun OfflineMatchRow(
    task: DownloadTaskInfo,
    onClick: () -> Unit
) {
    val detailsLine = buildList {
        if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
            add("S${task.season} E${task.episode}")
        }
        if (task.voiceName.isNotBlank()) add(task.voiceName)
        if (task.quality.isNotBlank()) add(task.quality)
    }.joinToString(" • ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(54.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(RezkaUiPalette.Elevated)
                .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(7.dp))
        ) {
            if (task.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = task.posterUrl,
                    contentDescription = task.filmTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = null,
                    tint = RezkaUiPalette.Success,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.Center)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = task.filmTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RezkaUiPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (detailsLine.isNotBlank()) {
                Text(
                    text = detailsLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = RezkaUiPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(RezkaUiPalette.Accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Воспроизвести офлайн",
                tint = RezkaUiPalette.OnAccent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SearchSuggestionRow(
    film: FilmItem,
    sharedPosterKey: String,
    asCard: Boolean,
    onClick: () -> Unit
) {
    val rowModifier = if (asCard) {
        val cardShape = RoundedCornerShape(12.dp)
        Modifier
            .fillMaxWidth()
            .bounceClick(scaleDown = 0.97f, onClick = onClick)
            .clip(cardShape)
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, cardShape)
            .padding(10.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(60.dp)
                .rezkaSharedPoster(sharedPosterKey, 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RezkaUiPalette.Elevated)
                .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(8.dp))
        ) {
            if (film.posterUrl.isNotBlank()) {
                AsyncImage(
                    model = film.posterUrl,
                    contentDescription = film.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.Center)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = film.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RezkaUiPalette.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (film.type != FilmType.ALL) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(RezkaColors.filmTypeBadgeColor(film.type))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = film.type.displayName,
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                val extra = listOfNotNull(
                    film.year.takeIf { it.isNotBlank() },
                    film.country.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (extra.isNotBlank()) {
                    Text(
                        text = extra,
                        color = RezkaUiPalette.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (film.ratingKp.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            RatingBadge(label = "КП", rating = film.ratingKp, onPoster = false)
        }
    }
}

private data class QuickDiscoveryTile(
    val title: String,
    val subtitle: String,
    val relativePath: String,
    val color: Color,
    val icon: ImageVector
)

private val quickDiscoveryTiles: List<QuickDiscoveryTile> = listOf(
    QuickDiscoveryTile(
        title = "Популярные фильмы",
        subtitle = "Топ просмотров",
        relativePath = "films/?filter=popular",
        color = RezkaColors.BadgeFilm,
        icon = Icons.Rounded.Movie
    ),
    QuickDiscoveryTile(
        title = "Топ сериалов",
        subtitle = "Лучшие сезоны",
        relativePath = "series/?filter=popular",
        color = RezkaColors.BadgeSeries,
        icon = Icons.Rounded.Tv
    ),
    QuickDiscoveryTile(
        title = "Аниме",
        subtitle = "Хиты и онгоинги",
        relativePath = "animation/?filter=popular",
        color = RezkaColors.BadgeAnime,
        icon = Icons.Rounded.AutoAwesome
    ),
    QuickDiscoveryTile(
        title = "Мультфильмы",
        subtitle = "Для всей семьи",
        relativePath = "cartoons/?filter=popular",
        color = RezkaColors.BadgeCartoon,
        icon = Icons.Rounded.SentimentSatisfiedAlt
    ),
    QuickDiscoveryTile(
        title = "Фантастика",
        subtitle = "Жанр",
        relativePath = "films/fiction/",
        color = Color(0xFF0284C7),
        icon = Icons.Rounded.RocketLaunch
    ),
    QuickDiscoveryTile(
        title = "Комедии",
        subtitle = "Жанр",
        relativePath = "films/comedy/",
        color = Color(0xFFD97706),
        icon = Icons.Rounded.TheaterComedy
    ),
    QuickDiscoveryTile(
        title = "Триллеры",
        subtitle = "Жанр",
        relativePath = "films/thriller/",
        color = Color(0xFFDC2626),
        icon = Icons.Rounded.Psychology
    ),
    QuickDiscoveryTile(
        title = "Боевики",
        subtitle = "Жанр",
        relativePath = "films/action/",
        color = Color(0xFF059669),
        icon = Icons.Rounded.LocalFireDepartment
    )
)

@Composable
private fun DiscoveryTileCard(
    tile: QuickDiscoveryTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val deepEnd = remember(tile.color) {
        Color(
            red = (tile.color.red * 0.72f).coerceIn(0f, 1f),
            green = (tile.color.green * 0.72f).coerceIn(0f, 1f),
            blue = (tile.color.blue * 0.72f).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .bounceClick(scaleDown = 0.94f, onClick = onClick)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(tile.color, deepEnd)
                )
            )
            .background(
                Brush.linearGradient(
                    0.0f to Color.White.copy(alpha = 0.24f),
                    0.42f to Color.White.copy(alpha = 0.06f),
                    0.75f to Color.Transparent,
                    start = Offset.Zero,
                    end = Offset(280f, 180f)
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.20f),
                shape = shape
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = tile.icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .size(56.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 10.dp, y = 12.dp)
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = tile.title,
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.subtitle,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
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

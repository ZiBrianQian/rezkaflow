package com.rezkamodern.ui.screens.search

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.RatingBadge
import com.rezkamodern.ui.components.ShimmerFilmGrid
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.adaptiveGridColumns
import com.rezkamodern.ui.navigation.singleViewModelFactory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    container: AppContainer,
    onFilmClick: (String) -> Unit
) {
    val viewModel: SearchViewModel = viewModel(
        factory = singleViewModelFactory {
            SearchViewModel(
                repository = container.repository,
                downloadFacade = container.downloadFacade
            )
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val offlineMatches by viewModel.offlineMatches.collectAsStateWithLifecycle()
    val displayedResults = uiState.displayedResults
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val columns = adaptiveGridColumns(LocalConfiguration.current.screenWidthDp)
    val gridState = rememberLazyGridState()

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RezkaUiPalette.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Text(
            text = "Поиск",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = RezkaUiPalette.TextPrimary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)
        )

        OutlinedTextField(
            value = uiState.query,
            onValueChange = viewModel::onQueryChanged,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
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
                focusedBorderColor = RezkaUiPalette.Accent,
                unfocusedBorderColor = RezkaUiPalette.Border,
                focusedTextColor = RezkaUiPalette.TextPrimary,
                unfocusedTextColor = RezkaUiPalette.TextPrimary,
                cursorColor = RezkaUiPalette.Accent
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        val showSuggestions = uiState.query.trim().length >= 2 &&
            (!uiState.hasSubmittedSearch || uiState.query.trim() != uiState.submittedQuery)

        when {
            uiState.query.isBlank() -> {
                if (history.isEmpty()) {
                    EmptyState(
                        title = "Найдите что посмотреть",
                        subtitle = "Введите название фильма или сериала для быстрого поиска",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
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
                                    color = RezkaUiPalette.Accent,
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

            showSuggestions -> {
                if (uiState.isLoadingSuggestions && uiState.suggestions.isEmpty() && offlineMatches.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = RezkaUiPalette.Accent,
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        if (offlineMatches.isNotEmpty()) {
                            item(key = "offline_matches_block") {
                                OfflineMatchesSection(
                                    matches = offlineMatches,
                                    onPlayClick = playOffline,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }
                        }

                        if (uiState.isLoadingSuggestions && uiState.suggestions.isEmpty()) {
                            item(key = "sug_loading_inline") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = RezkaUiPalette.Accent,
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            }
                        } else {
                            items(
                                items = uiState.suggestions,
                                key = { "sug_${it.url}" }
                            ) { item ->
                                SearchSuggestionRow(
                                    film = item,
                                    onClick = {
                                        focusManager.clearFocus()
                                        onFilmClick(item.url)
                                    }
                                )
                                HorizontalDivider(color = RezkaUiPalette.Border.copy(alpha = 0.6f))
                            }
                        }

                        item(key = "full_search_cta") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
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
                                    tint = RezkaUiPalette.Accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Показать все результаты для «${uiState.query.trim()}»",
                                    color = RezkaUiPalette.Accent,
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
                            start = 12.dp,
                            end = 12.dp,
                            top = 4.dp,
                            bottom = 24.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (offlineMatches.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "offline_matches_results") {
                                OfflineMatchesSection(
                                    matches = offlineMatches,
                                    onPlayClick = playOffline,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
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
                                items(
                                    items = displayedResults,
                                    key = { it.url }
                                ) { film ->
                                    FilmCard(
                                        film = film,
                                        onClick = { onFilmClick(film.url) }
                                    )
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
            }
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
                        selectedLabelColor = Color.White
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
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SearchSuggestionRow(
    film: FilmItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(60.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RezkaUiPalette.Surface)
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(RezkaUiPalette.Elevated)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = film.type.displayName,
                        color = RezkaUiPalette.TextSecondary,
                        fontSize = 10.sp
                    )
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
            RatingBadge(label = "КП", rating = film.ratingKp)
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

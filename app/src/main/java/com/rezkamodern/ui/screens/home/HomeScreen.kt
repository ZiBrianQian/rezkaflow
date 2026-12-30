package com.rezkamodern.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.CatalogSort
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.player.PlayerActivity
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.ShimmerFilmGrid
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.adaptiveGridColumns
import com.rezkamodern.ui.navigation.formatDurationMs
import com.rezkamodern.ui.navigation.singleViewModelFactory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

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
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val columns = adaptiveGridColumns(screenWidthDp)
    val gridState = rememberLazyGridState()
    var showCategorySheet by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(gridState) {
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

    val openHistoryItem: (WatchProgressInfo) -> Unit = { progress ->
        val localMatch: DownloadTaskInfo? = completedDownloads.firstOrNull { dl ->
            dl.filmId == progress.filmId &&
                dl.voiceId == progress.voiceId &&
                dl.season == progress.season &&
                dl.episode == progress.episode &&
                (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
        }
        if (localMatch != null) {
            val localUri = localMatch.contentUri ?: localMatch.localFilePath.orEmpty()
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
                startPositionMs = progress.positionMs
            )
            context.startActivity(PlayerActivity.createIntent(context, args))
        } else {
            onFilmClick(progress.filmUrl)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RezkaUiPalette.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Brand top header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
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

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(RezkaUiPalette.Surface)
                    .border(1.dp, RezkaUiPalette.Border, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Настройки",
                    tint = RezkaUiPalette.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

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
                    bottom = 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                                ContinueWatchingCard(
                                    progress = progress,
                                    onClick = { openHistoryItem(progress) }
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
                                    containerColor = RezkaUiPalette.Elevated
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
                                            style = MaterialTheme.typography.labelMedium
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
                                        selectedLabelColor = Color.White,
                                        selectedTrailingIconColor = Color.White
                                    )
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
                                        style = MaterialTheme.typography.labelMedium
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
                            ShimmerFilmGrid(
                                columns = columns,
                                itemCount = columns * 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    uiState.errorMessage != null && uiState.films.isEmpty() -> {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "error_state") {
                            ErrorState(
                                message = uiState.errorMessage.orEmpty(),
                                onRetry = viewModel::retry,
                                secondaryActionLabel = "Сменить зеркало",
                                onSecondaryAction = onSettingsClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp)
                            )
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
                            FilmCard(
                                film = film,
                                onClick = { onFilmClick(film.url) }
                            )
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
}

@Composable
private fun ContinueWatchingCard(
    progress: WatchProgressInfo,
    onClick: () -> Unit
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
            .width(184.dp)
            .height(106.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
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
                        0f to Color.Black.copy(alpha = 0.25f),
                        0.55f to Color.Black.copy(alpha = 0.50f),
                        1f to Color.Black.copy(alpha = 0.90f)
                    )
                )
        )
        // Episode pill
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.72f))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                text = episodeBadge,
                color = RezkaUiPalette.TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        // Play badge
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(RezkaUiPalette.Accent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Продолжить",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
        ) {
            Text(
                text = progress.filmTitle,
                color = RezkaUiPalette.TextPrimary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            if (progress.voiceName.isNotBlank()) {
                Text(
                    text = progress.voiceName,
                    color = RezkaUiPalette.TextSecondary,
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
    }
}

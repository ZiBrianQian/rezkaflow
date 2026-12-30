package com.rezkamodern.ui.screens.library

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.SeriesUpdateEntry
import com.rezkamodern.domain.model.WatchLaterItem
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
import com.rezkamodern.ui.screens.settings.LoginDialog
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    container: AppContainer,
    onFilmClick: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val viewModel: LibraryViewModel = viewModel(
        factory = singleViewModelFactory {
            LibraryViewModel(
                repository = container.repository,
                appSettings = container.appSettings,
                downloadFacade = container.downloadFacade
            )
        }
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val completedDownloads by viewModel.completedDownloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val columns = adaptiveGridColumns(LocalConfiguration.current.screenWidthDp)
    var showLoginDialog by rememberSaveable { mutableStateOf(false) }

    val openProgress: (WatchProgressInfo) -> Unit = { progress ->
        val localMatch: DownloadTaskInfo? = completedDownloads.firstOrNull { dl ->
            dl.filmId == progress.filmId &&
                dl.voiceId == progress.voiceId &&
                dl.season == progress.season &&
                dl.episode == progress.episode &&
                (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
        }
        if (localMatch != null) {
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
                streamUrl = localMatch.contentUri ?: localMatch.localFilePath.orEmpty(),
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

    val tabs = listOf("Продолжить", "Закладки", "Обновления")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RezkaUiPalette.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Text(
            text = "Библиотека",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = RezkaUiPalette.TextPrimary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
        )

        TabRow(
            selectedTabIndex = state.selectedTab,
            containerColor = RezkaUiPalette.Background,
            contentColor = RezkaUiPalette.TextPrimary,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[state.selectedTab]),
                    color = RezkaUiPalette.Accent
                )
            },
            divider = { HorizontalDivider(color = RezkaUiPalette.Border) }
        ) {
            tabs.forEachIndexed { index, label ->
                Tab(
                    selected = state.selectedTab == index,
                    onClick = { viewModel.selectTab(index) },
                    text = {
                        Text(
                            text = label,
                            fontWeight = if (state.selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    selectedContentColor = RezkaUiPalette.TextPrimary,
                    unselectedContentColor = RezkaUiPalette.TextSecondary
                )
            }
        }

        when (state.selectedTab) {
            0 -> ContinueTab(
                watchHistory = watchHistory,
                watchLaterItems = state.watchLaterItems,
                isLoggedIn = state.userSettings.isLoggedIn,
                isRefreshing = state.isLoadingWatchLater,
                onRefresh = viewModel::refreshContinue,
                onResume = openProgress,
                onRemoveHistory = viewModel::removeWatchHistory,
                onFilmClick = onFilmClick
            )

            1 -> BookmarksTab(
                state = state,
                columns = columns,
                onLoginClick = {
                    viewModel.clearLoginError()
                    showLoginDialog = true
                },
                onSelectCategory = viewModel::selectBookmarkCategory,
                onRefresh = viewModel::refreshBookmarks,
                onLoadMore = viewModel::loadMoreBookmarks,
                onFilmClick = onFilmClick
            )

            2 -> UpdatesTab(
                state = state,
                onRefresh = { viewModel.loadSeriesUpdates(isRefresh = true) },
                onRetry = { viewModel.loadSeriesUpdates(isRefresh = false) },
                onFilmClick = onFilmClick,
                onOpenSettings = onOpenSettings
            )
        }
    }

    if (showLoginDialog) {
        LoginDialog(
            isLoading = state.isLoggingIn,
            errorMessage = state.loginError,
            onDismiss = { showLoginDialog = false },
            onSubmit = { login, password ->
                viewModel.login(login, password) {
                    showLoginDialog = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContinueTab(
    watchHistory: List<WatchProgressInfo>,
    watchLaterItems: List<WatchLaterItem>,
    isLoggedIn: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onResume: (WatchProgressInfo) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onFilmClick: (String) -> Unit
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        if (watchHistory.isEmpty() && watchLaterItems.isEmpty()) {
            EmptyState(
                title = "История просмотра пуста",
                subtitle = "Начните смотреть фильм или сериал — прогресс сохранится локально даже без интернета",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (watchHistory.isNotEmpty()) {
                    item(key = "local_history_header") {
                        Text(
                            text = "Локальная история (доступна офлайн)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RezkaUiPalette.TextPrimary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    items(
                        items = watchHistory,
                        key = { "hist_${it.key}" }
                    ) { progress ->
                        WatchHistoryRow(
                            progress = progress,
                            onClick = { onResume(progress) },
                            onDelete = { onRemoveHistory(progress.key) }
                        )
                    }
                }

                if (isLoggedIn && watchLaterItems.isNotEmpty()) {
                    item(key = "remote_watch_later_header") {
                        Text(
                            text = "Смотрю позже (аккаунт)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RezkaUiPalette.TextPrimary,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(
                        items = watchLaterItems,
                        key = { "wl_${it.id}_${it.filmUrl}" }
                    ) { item ->
                        WatchLaterRow(
                            item = item,
                            onClick = { onFilmClick(item.filmUrl) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchHistoryRow(
    progress: WatchProgressInfo,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val fraction = if (progress.durationMs > 0L) {
        (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = progress.posterUrl,
            contentDescription = progress.filmTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(56.dp)
                .height(80.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(RezkaUiPalette.Elevated)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = progress.filmTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RezkaUiPalette.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                if (!progress.season.isNullOrBlank() && !progress.episode.isNullOrBlank()) {
                    append("Сезон ${progress.season}, серия ${progress.episode}")
                } else {
                    append("Фильм")
                }
                if (progress.voiceName.isNotBlank()) append(" • ${progress.voiceName}")
            }
            Text(
                text = meta,
                fontSize = 11.sp,
                color = RezkaUiPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = RezkaUiPalette.Accent,
                trackColor = RezkaUiPalette.Elevated
            )
            val timeLabel = if (progress.durationMs > 0L) {
                "${formatDurationMs(progress.positionMs)} / ${formatDurationMs(progress.durationMs)}"
            } else {
                formatDurationMs(progress.positionMs)
            }
            Text(
                text = timeLabel,
                fontSize = 11.sp,
                color = RezkaUiPalette.TextSecondary
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onClick) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Продолжить",
                    tint = RezkaUiPalette.Accent
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить",
                    tint = RezkaUiPalette.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun WatchLaterRow(
    item: WatchLaterItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (item.posterUrl.isNotBlank()) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(48.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RezkaUiPalette.Elevated)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RezkaUiPalette.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.info.isNotBlank()) {
                Text(
                    text = item.info,
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.date.isNotBlank()) {
                Text(
                    text = item.date,
                    fontSize = 10.sp,
                    color = RezkaUiPalette.TextSecondary.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookmarksTab(
    state: LibraryUiState,
    columns: Int,
    onLoginClick: () -> Unit,
    onSelectCategory: (com.rezkamodern.domain.model.BookmarkCategory) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onFilmClick: (String) -> Unit
) {
    if (!state.userSettings.isLoggedIn) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(RezkaUiPalette.Surface)
                    .border(1.dp, RezkaUiPalette.Border, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = RezkaUiPalette.Accent,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Войдите в аккаунт",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = RezkaUiPalette.TextPrimary
                )
                Text(
                    text = "Закладки и список «Смотрю позже» синхронизируются с вашим аккаунтом HDRezka",
                    style = MaterialTheme.typography.bodySmall,
                    color = RezkaUiPalette.TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onLoginClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RezkaUiPalette.Accent,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Login,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Войти")
                }
            }
        }
        return
    }

    val gridState = rememberLazyGridState()
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (total > 0 && last >= total - (columns * 2)) total else null
        }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { onLoadMore() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (state.bookmarkCategories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.bookmarkCategories, key = { it.id }) { cat ->
                    val selected = state.selectedCategory?.id == cat.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat) },
                        label = {
                            Text(
                                text = if (cat.count > 0) "${cat.name} (${cat.count})" else cat.name,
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
                            if (selected) RezkaUiPalette.Accent else RezkaUiPalette.Border
                        )
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshingBookmarks,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    state.isLoadingBookmarks && state.bookmarkFilms.isEmpty() -> {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "bm_shimmer") {
                            ShimmerFilmGrid(columns = columns, itemCount = columns * 3)
                        }
                    }

                    state.bookmarksError != null && state.bookmarkFilms.isEmpty() -> {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "bm_err") {
                            ErrorState(
                                message = state.bookmarksError,
                                onRetry = onRefresh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp)
                            )
                        }
                    }

                    state.bookmarkFilms.isEmpty() -> {
                        item(span = { GridItemSpan(maxLineSpan) }, key = "bm_empty") {
                            EmptyState(
                                title = "В этой категории пусто",
                                subtitle = "Добавляйте фильмы в закладки со страницы фильма",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp)
                            )
                        }
                    }

                    else -> {
                        items(state.bookmarkFilms, key = { it.url }) { film ->
                            FilmCard(film = film, onClick = { onFilmClick(film.url) })
                        }
                        if (state.isLoadingMoreBookmarks) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "bm_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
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
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdatesTab(
    state: LibraryUiState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onFilmClick: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    PullToRefreshBox(
        isRefreshing = state.isRefreshingUpdates,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        when {
            state.isLoadingUpdates && state.updateGroups.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RezkaUiPalette.Accent)
                }
            }

            state.updatesError != null && state.updateGroups.isEmpty() -> {
                ErrorState(
                    message = state.updatesError,
                    onRetry = onRetry,
                    secondaryActionLabel = "Сменить зеркало",
                    onSecondaryAction = onOpenSettings,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )
            }

            state.updateGroups.isEmpty() -> {
                EmptyState(
                    title = "Обновлений пока нет",
                    subtitle = "Потяните вниз, чтобы обновить ленту новых серий",
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.updateGroups.forEach { group ->
                        item(key = "upd_hdr_${group.dateLabel}") {
                            Text(
                                text = group.dateLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = RezkaUiPalette.Accent,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(
                            items = group.items,
                            key = { "upd_${group.dateLabel}_${it.filmUrl}_${it.season}_${it.episode}_${it.voiceName}" }
                        ) { entry ->
                            SeriesUpdateRow(
                                entry = entry,
                                onClick = { onFilmClick(entry.filmUrl) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesUpdateRow(
    entry: SeriesUpdateEntry,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RezkaUiPalette.Surface)
            .border(
                1.dp,
                if (entry.isTracked) RezkaUiPalette.Accent.copy(alpha = 0.6f) else RezkaUiPalette.Border,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (entry.isTracked) {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = "Отслеживается",
                tint = RezkaUiPalette.Accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = RezkaUiPalette.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val detail = listOfNotNull(
                entry.season.takeIf { it.isNotBlank() },
                entry.voiceName.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (detail.isNotBlank()) {
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    color = RezkaUiPalette.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (entry.episode.isNotBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(RezkaUiPalette.Elevated)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = entry.episode,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RezkaUiPalette.TextPrimary
                )
            }
        }
    }
}

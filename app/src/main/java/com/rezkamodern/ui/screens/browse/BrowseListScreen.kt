package com.rezkamodern.ui.screens.browse

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.ui.components.EmptyState
import com.rezkamodern.ui.components.ErrorState
import com.rezkamodern.ui.components.FilmCard
import com.rezkamodern.ui.components.QuickPreviewSheet
import com.rezkamodern.ui.components.ShimmerFilmGrid
import com.rezkamodern.ui.components.StaggeredEntrance
import com.rezkamodern.ui.navigation.LocalAdaptiveSpec
import com.rezkamodern.ui.navigation.LocalNavDockBottomPadding
import com.rezkamodern.ui.navigation.LocalNavigateToFilm
import com.rezkamodern.ui.navigation.RezkaUiPalette
import com.rezkamodern.ui.navigation.singleViewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class BrowseUiState(
    val films: List<FilmItem> = emptyList(),
    val page: Int = 1,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val errorMessage: String? = null
)

private class BrowseListViewModel(
    private val browseUrl: String,
    private val repository: RezkaRepository,
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val localBookmarkUrls: StateFlow<Set<String>> = downloadFacade.localBookmarkUrlsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var loadJob: Job? = null

    init {
        loadPage(reset = true, isRefresh = false)
    }

    fun refresh() {
        loadPage(reset = true, isRefresh = true)
    }

    fun retry() {
        loadPage(reset = true, isRefresh = false)
    }

    fun toggleLocalBookmark(film: FilmItem) {
        viewModelScope.launch {
            val added = downloadFacade.toggleLocalBookmark(film)
            _messages.emit(
                if (added) "Добавлено в избранное" else "Удалено из избранного"
            )
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isInitialLoading || state.isRefreshing || state.isLoadingMore || !state.hasMore) return
        if (state.films.isEmpty()) return
        loadPage(reset = false, isRefresh = false)
    }

    private fun loadPage(reset: Boolean, isRefresh: Boolean) {
        if (browseUrl.isBlank()) {
            _uiState.update {
                it.copy(
                    isInitialLoading = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    hasMore = false,
                    errorMessage = "Некорректный адрес раздела"
                )
            }
            return
        }

        loadJob?.cancel()
        val targetPage = if (reset) 1 else _uiState.value.page + 1

        loadJob = viewModelScope.launch {
            _uiState.update {
                if (reset) {
                    it.copy(
                        isInitialLoading = !isRefresh && it.films.isEmpty(),
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        errorMessage = null,
                        hasMore = true
                    )
                } else {
                    it.copy(isLoadingMore = true, errorMessage = null)
                }
            }

            val result = repository.getPersonFilms(browseUrl, targetPage)
            result.fold(
                onSuccess = { incoming ->
                    _uiState.update { current ->
                        val uniqueIncoming = if (reset) {
                            incoming
                        } else {
                            val seen = current.films.map { it.url }.toHashSet()
                            incoming.filter { it.url !in seen }
                        }
                        val merged = if (reset) incoming else current.films + uniqueIncoming
                        current.copy(
                            films = merged,
                            page = targetPage,
                            isInitialLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            hasMore = uniqueIncoming.isNotEmpty(),
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        current.copy(
                            isInitialLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = if (reset) {
                                error.message ?: "Не удалось загрузить список. Проверьте подключение."
                            } else {
                                null
                            },
                            hasMore = if (!reset) false else current.hasMore
                        )
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseListScreen(
    title: String,
    browseUrl: String,
    container: AppContainer,
    onBack: () -> Unit,
    onFilmClick: (String) -> Unit
) {
    val viewModel: BrowseListViewModel = viewModel(
        key = browseUrl,
        factory = singleViewModelFactory {
            BrowseListViewModel(
                browseUrl = browseUrl,
                repository = container.repository,
                downloadFacade = container.downloadFacade
            )
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val localBookmarkUrls by viewModel.localBookmarkUrls.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptiveSpec.current
    val navigateToFilm = LocalNavigateToFilm.current
    val columns = adaptive.gridColumns
    val navDockBottomPadding = LocalNavDockBottomPadding.current
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var previewFilm by remember { mutableStateOf<FilmItem?>(null) }

    val showScrollToTop by remember {
        derivedStateOf { gridState.firstVisibleItemIndex >= 6 }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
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

    Scaffold(
        containerColor = RezkaUiPalette.Background,
        contentColor = RezkaUiPalette.TextPrimary,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = title.ifBlank { "Обзор" },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = RezkaUiPalette.Surface,
                        titleContentColor = RezkaUiPalette.TextPrimary,
                        navigationIconContentColor = RezkaUiPalette.TextPrimary
                    )
                )
                HorizontalDivider(color = RezkaUiPalette.Border, thickness = 0.5.dp)
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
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
                        top = 12.dp,
                        bottom = navDockBottomPadding + 24.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when {
                        uiState.isInitialLoading -> {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "browse_shimmer") {
                                ShimmerFilmGrid(
                                    columns = columns,
                                    itemCount = columns * 4,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        uiState.errorMessage != null && uiState.films.isEmpty() -> {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "browse_error") {
                                ErrorState(
                                    message = uiState.errorMessage.orEmpty(),
                                    onRetry = viewModel::retry,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp)
                                )
                            }
                        }

                        uiState.films.isEmpty() -> {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "browse_empty") {
                                EmptyState(
                                    title = "Ничего не найдено",
                                    subtitle = "В этом разделе пока нет доступных фильмов или сериалов",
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
                                val sharedKey = "browse_${film.url}"
                                StaggeredEntrance(
                                    index = index,
                                    modifier = Modifier.animateItem()
                                ) {
                                    FilmCard(
                                        film = film,
                                        isBookmarked = film.url in localBookmarkUrls,
                                        sharedPosterKey = sharedKey,
                                        onClick = { navigateToFilm(film, film.url, sharedKey) },
                                        onLongClick = { previewFilm = film }
                                    )
                                }
                            }

                            if (uiState.isLoadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "browse_more") {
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

            AnimatedVisibility(
                visible = showScrollToTop,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = adaptive.horizontalPadding, bottom = navDockBottomPadding + 16.dp)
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
                    .padding(horizontal = adaptive.horizontalPadding)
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

    previewFilm?.let { film ->
        QuickPreviewSheet(
            film = film,
            isBookmarked = film.url in localBookmarkUrls,
            onOpen = {
                previewFilm = null
                navigateToFilm(film, film.url, "browse_${film.url}")
            },
            onToggleBookmark = {
                viewModel.toggleLocalBookmark(film)
            },
            onShare = {
                shareBrowseFilm(context, film)
                previewFilm = null
            },
            onDismiss = { previewFilm = null }
        )
    }
}

private fun shareBrowseFilm(context: Context, film: FilmItem) {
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

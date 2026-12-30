package com.rezkamodern.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.network.MirrorManager
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.ui.navigation.buildWatchProgressKey
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchSort(val displayName: String) {
    RELEVANCE("Релевантность"),
    YEAR_DESC("Год ↓"),
    RATING_KP_DESC("Рейтинг КП ↓")
}

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val suggestions: List<FilmItem> = emptyList(),
    val isLoadingSuggestions: Boolean = false,
    val results: List<FilmItem> = emptyList(),
    val selectedType: FilmType = FilmType.ALL,
    val selectedSort: SearchSort = SearchSort.RELEVANCE,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isSearching: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasSubmittedSearch: Boolean = false,
    val errorMessage: String? = null
) {
    val displayedResults: List<FilmItem>
        get() = filterAndSortSearchResults(results, selectedType, selectedSort)
}

internal fun filterAndSortSearchResults(
    results: List<FilmItem>,
    selectedType: FilmType,
    selectedSort: SearchSort
): List<FilmItem> {
    val filtered = if (selectedType == FilmType.ALL) {
        results
    } else {
        results.filter { it.type == selectedType }
    }
    return when (selectedSort) {
        SearchSort.RELEVANCE -> filtered
        SearchSort.YEAR_DESC -> filtered.sortedByDescending { parseNumericYear(it.year) }
        SearchSort.RATING_KP_DESC -> filtered.sortedByDescending { parseNumericRating(it.ratingKp) }
    }
}

private val YEAR_REGEX = Regex("\\d{4}")
private val RATING_REGEX = Regex("\\d+(?:\\.\\d+)?")

private fun parseNumericYear(raw: String): Int =
    YEAR_REGEX.find(raw)?.value?.toIntOrNull() ?: 0

private fun parseNumericRating(raw: String): Float =
    RATING_REGEX.find(raw.replace(',', '.'))?.value?.toFloatOrNull() ?: 0f

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: RezkaRepository,
    private val downloadFacade: DownloadManagerFacade,
    private val appSettings: AppSettings? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = downloadFacade.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val localBookmarkUrls: StateFlow<Set<String>> = downloadFacade.localBookmarkUrlsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val mirrorUrl: StateFlow<String> = appSettings?.settingsFlow
        ?.map { MirrorManager.normalizeUrl(it.mirrorUrl) }
        ?.distinctUntilChanged()
        ?.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DEFAULT_MIRROR_URL)
        ?: MutableStateFlow(DEFAULT_MIRROR_URL).asStateFlow()

    val completedDownloads: StateFlow<List<DownloadTaskInfo>> = downloadFacade.downloadsFlow
        .map { list ->
            list.filter { dl ->
                dl.status == DownloadStatus.COMPLETED &&
                    (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val offlineMatches: StateFlow<List<DownloadTaskInfo>> = combine(
        _uiState.map { it.query.trim() }.distinctUntilChanged(),
        completedDownloads
    ) { query, downloads ->
        if (query.length < 2) {
            emptyList()
        } else {
            downloads
                .filter { dl ->
                    dl.filmTitle.contains(query, ignoreCase = true) ||
                        dl.voiceName.contains(query, ignoreCase = true)
                }
                .sortedWith(
                    compareBy<DownloadTaskInfo>(
                        { it.filmTitle.lowercase() },
                        { it.season?.toIntOrNull() ?: Int.MAX_VALUE },
                        { it.episode?.toIntOrNull() ?: Int.MAX_VALUE },
                        { -it.createdAt }
                    )
                )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val queryInputFlow = MutableStateFlow("")
    private var quickSearchJob: Job? = null
    private var fullSearchJob: Job? = null

    init {
        viewModelScope.launch {
            queryInputFlow
                .debounce(350L)
                .distinctUntilChanged()
                .collect { raw ->
                    val trimmed = raw.trim()
                    if (trimmed.length < 2) {
                        quickSearchJob?.cancel()
                        _uiState.update {
                            it.copy(suggestions = emptyList(), isLoadingSuggestions = false)
                        }
                    } else if (!_uiState.value.hasSubmittedSearch ||
                        trimmed != _uiState.value.submittedQuery
                    ) {
                        runQuickSearch(trimmed)
                    }
                }
        }
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update {
            it.copy(
                query = newQuery,
                errorMessage = if (newQuery.isBlank()) null else it.errorMessage,
                hasSubmittedSearch = if (newQuery.isBlank()) false else it.hasSubmittedSearch,
                results = if (newQuery.isBlank()) emptyList() else it.results,
                submittedQuery = if (newQuery.isBlank()) "" else it.submittedQuery
            )
        }
        queryInputFlow.value = newQuery
    }

    fun selectType(type: FilmType) {
        _uiState.update { it.copy(selectedType = type) }
    }

    fun selectSort(sort: SearchSort) {
        _uiState.update { it.copy(selectedSort = sort) }
    }

    fun clearQuery() {
        quickSearchJob?.cancel()
        fullSearchJob?.cancel()
        queryInputFlow.value = ""
        _uiState.value = SearchUiState()
    }

    fun submitSearch(explicitQuery: String? = null) {
        val target = (explicitQuery ?: _uiState.value.query).trim()
        if (target.isEmpty()) return

        quickSearchJob?.cancel()
        queryInputFlow.value = target
        _uiState.update {
            it.copy(
                query = target,
                submittedQuery = target,
                suggestions = emptyList(),
                isLoadingSuggestions = false,
                hasSubmittedSearch = true
            )
        }
        viewModelScope.launch {
            downloadFacade.addSearchQuery(target)
        }
        runFullSearch(query = target, reset = true, isRefresh = false)
    }

    fun refresh() {
        val q = _uiState.value.submittedQuery
        if (q.isBlank()) return
        runFullSearch(query = q, reset = true, isRefresh = true)
    }

    fun retry() {
        val q = _uiState.value.submittedQuery.ifBlank { _uiState.value.query.trim() }
        if (q.isNotBlank()) {
            runFullSearch(query = q, reset = true, isRefresh = false)
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasSubmittedSearch || state.isSearching || state.isRefreshing ||
            state.isLoadingMore || !state.hasMore || state.submittedQuery.isBlank()
        ) return
        runFullSearch(query = state.submittedQuery, reset = false, isRefresh = false)
    }

    suspend fun getSavedPositionMs(task: DownloadTaskInfo): Long {
        val key = buildWatchProgressKey(task.filmId, task.voiceId, task.season, task.episode)
        return downloadFacade.getWatchProgress(key)?.positionMs ?: 0L
    }

    fun removeHistoryItem(query: String) {
        viewModelScope.launch {
            downloadFacade.removeSearchQuery(query)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            downloadFacade.clearSearchHistory()
        }
    }

    fun toggleLocalBookmark(film: FilmItem) {
        viewModelScope.launch {
            downloadFacade.toggleLocalBookmark(film)
        }
    }

    fun buildDiscoveryUrl(relativePath: String, baseMirrorUrl: String = mirrorUrl.value): String {
        val base = baseMirrorUrl.takeIf { it.isNotBlank() }
            ?.let { MirrorManager.normalizeUrl(it) }
            ?: DEFAULT_MIRROR_URL
        return base + relativePath.trimStart('/')
    }

    private fun runQuickSearch(query: String) {
        quickSearchJob?.cancel()
        quickSearchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSuggestions = true) }
            val result = repository.quickSearch(query)
            result.fold(
                onSuccess = { list ->
                    _uiState.update { current ->
                        if (current.query.trim() == query) {
                            current.copy(suggestions = list, isLoadingSuggestions = false)
                        } else {
                            current
                        }
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingSuggestions = false) }
                }
            )
        }
    }

    private fun runFullSearch(query: String, reset: Boolean, isRefresh: Boolean) {
        fullSearchJob?.cancel()
        val targetPage = if (reset) 1 else _uiState.value.page + 1

        fullSearchJob = viewModelScope.launch {
            _uiState.update {
                if (reset) {
                    it.copy(
                        isSearching = !isRefresh,
                        isRefreshing = isRefresh,
                        isLoadingMore = false,
                        errorMessage = null,
                        hasMore = true
                    )
                } else {
                    it.copy(isLoadingMore = true, errorMessage = null)
                }
            }

            val result = repository.searchFilms(query, targetPage)
            result.fold(
                onSuccess = { incoming ->
                    _uiState.update { current ->
                        val merged = if (reset) {
                            incoming
                        } else {
                            val seen = current.results.map { it.url }.toHashSet()
                            current.results + incoming.filter { it.url !in seen }
                        }
                        current.copy(
                            results = merged,
                            page = targetPage,
                            isSearching = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            hasMore = incoming.isNotEmpty(),
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        current.copy(
                            isSearching = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = if (reset) {
                                error.message ?: "Ошибка поиска. Проверьте соединение."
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

    companion object {
        const val DEFAULT_MIRROR_URL = "https://hdrezka.ag/"
    }
}

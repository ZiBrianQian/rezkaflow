package com.rezkamodern.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.FilmItem
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val suggestions: List<FilmItem> = emptyList(),
    val isLoadingSuggestions: Boolean = false,
    val results: List<FilmItem> = emptyList(),
    val page: Int = 1,
    val hasMore: Boolean = false,
    val isSearching: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasSubmittedSearch: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: RezkaRepository,
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val searchHistory: StateFlow<List<String>> = downloadFacade.searchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
}

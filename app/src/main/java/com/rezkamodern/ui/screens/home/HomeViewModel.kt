package com.rezkamodern.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.CatalogSort
import com.rezkamodern.domain.model.CategoriesCatalog
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.WatchProgressInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedType: FilmType = FilmType.ALL,
    val selectedSort: CatalogSort = CatalogSort.LAST,
    val selectedCategoryPath: String? = null,
    val selectedCategoryLabel: String? = null,
    val films: List<FilmItem> = emptyList(),
    val page: Int = 1,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val errorMessage: String? = null,
    val categoriesCatalog: CategoriesCatalog? = null,
    val isCategoriesLoading: Boolean = false,
    val categoriesError: String? = null,
    val activeMirror: String = ""
)

class HomeViewModel(
    private val repository: RezkaRepository,
    private val appSettings: AppSettings,
    downloadFacade: DownloadManagerFacade
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val watchHistory: StateFlow<List<WatchProgressInfo>> = downloadFacade.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedDownloads: StateFlow<List<DownloadTaskInfo>> = downloadFacade.downloadsFlow
        .map { list -> list.filter { it.status == DownloadStatus.COMPLETED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var catalogJob: Job? = null

    init {
        viewModelScope.launch {
            val initialMirror = appSettings.getCurrent().mirrorUrl
            _uiState.update { it.copy(activeMirror = initialMirror) }
            loadCatalog(reset = true, isRefresh = false)
        }
        // Automatically reload catalog if the user switches mirror in Settings.
        viewModelScope.launch {
            appSettings.settingsFlow
                .map { it.mirrorUrl }
                .distinctUntilChanged()
                .drop(1)
                .collect { newMirror ->
                    _uiState.update {
                        it.copy(
                            activeMirror = newMirror,
                            categoriesCatalog = null,
                            categoriesError = null
                        )
                    }
                    loadCatalog(reset = true, isRefresh = false)
                }
        }
    }

    fun selectType(type: FilmType) {
        val current = _uiState.value
        if (current.selectedType == type && current.selectedCategoryPath == null) return
        _uiState.update {
            it.copy(
                selectedType = type,
                selectedCategoryPath = null,
                selectedCategoryLabel = null
            )
        }
        loadCatalog(reset = true, isRefresh = false)
    }

    fun selectSort(sort: CatalogSort) {
        val current = _uiState.value
        if (current.selectedSort == sort && current.selectedCategoryPath == null) return
        _uiState.update {
            it.copy(
                selectedSort = sort,
                selectedCategoryPath = null,
                selectedCategoryLabel = null
            )
        }
        loadCatalog(reset = true, isRefresh = false)
    }

    fun selectCategory(label: String, path: String) {
        _uiState.update {
            it.copy(
                selectedCategoryPath = path,
                selectedCategoryLabel = label
            )
        }
        loadCatalog(reset = true, isRefresh = false)
    }

    fun clearCategory() {
        if (_uiState.value.selectedCategoryPath == null) return
        _uiState.update {
            it.copy(
                selectedCategoryPath = null,
                selectedCategoryLabel = null
            )
        }
        loadCatalog(reset = true, isRefresh = false)
    }

    fun refresh() {
        loadCatalog(reset = true, isRefresh = true)
    }

    fun retry() {
        loadCatalog(reset = true, isRefresh = false)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isInitialLoading || state.isRefreshing || state.isLoadingMore || !state.hasMore) return
        if (state.films.isEmpty()) return
        loadCatalog(reset = false, isRefresh = false)
    }

    fun ensureCategoriesLoaded(force: Boolean = false) {
        val state = _uiState.value
        if (state.isCategoriesLoading) return
        if (!force && state.categoriesCatalog != null) return

        viewModelScope.launch {
            _uiState.update { it.copy(isCategoriesLoading = true, categoriesError = null) }
            val result = repository.getCategories()
            result.fold(
                onSuccess = { catalog ->
                    _uiState.update {
                        it.copy(
                            categoriesCatalog = catalog,
                            isCategoriesLoading = false,
                            categoriesError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isCategoriesLoading = false,
                            categoriesError = error.message ?: "Не удалось загрузить жанры"
                        )
                    }
                }
            )
        }
    }

    private fun loadCatalog(reset: Boolean, isRefresh: Boolean) {
        catalogJob?.cancel()
        val state = _uiState.value
        val targetPage = if (reset) 1 else state.page + 1

        catalogJob = viewModelScope.launch {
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

            val categoryPath = _uiState.value.selectedCategoryPath
            val result = if (!categoryPath.isNullOrBlank()) {
                repository.getCategoryFilms(categoryPath, targetPage)
            } else {
                repository.getCatalog(
                    page = targetPage,
                    sort = _uiState.value.selectedSort,
                    type = _uiState.value.selectedType
                )
            }

            result.fold(
                onSuccess = { incoming ->
                    _uiState.update { current ->
                        val merged = if (reset) {
                            incoming
                        } else {
                            val seen = current.films.map { it.url }.toHashSet()
                            current.films + incoming.filter { it.url !in seen }
                        }
                        current.copy(
                            films = merged,
                            page = targetPage,
                            isInitialLoading = false,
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
                            isInitialLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            errorMessage = if (reset) {
                                error.message ?: "Не удалось загрузить каталог. Проверьте подключение или зеркало."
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

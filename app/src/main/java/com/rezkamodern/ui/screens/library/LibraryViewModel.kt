package com.rezkamodern.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.BookmarkCategory
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.SeriesUpdateGroup
import com.rezkamodern.domain.model.WatchLaterItem
import com.rezkamodern.domain.model.WatchProgressInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val selectedTab: Int = 0,
    val userSettings: UserSettings = UserSettings(),
    // Remote Watch Later
    val watchLaterItems: List<WatchLaterItem> = emptyList(),
    val isLoadingWatchLater: Boolean = false,
    // Bookmarks
    val bookmarkCategories: List<BookmarkCategory> = emptyList(),
    val selectedCategory: BookmarkCategory? = null,
    val bookmarkFilms: List<FilmItem> = emptyList(),
    val bookmarkPage: Int = 1,
    val hasMoreBookmarks: Boolean = false,
    val isLoadingBookmarks: Boolean = false,
    val isRefreshingBookmarks: Boolean = false,
    val isLoadingMoreBookmarks: Boolean = false,
    val bookmarksError: String? = null,
    // Series Updates
    val updateGroups: List<SeriesUpdateGroup> = emptyList(),
    val isLoadingUpdates: Boolean = false,
    val isRefreshingUpdates: Boolean = false,
    val updatesError: String? = null,
    // Login modal feedback
    val isLoggingIn: Boolean = false,
    val loginError: String? = null
)

class LibraryViewModel(
    private val repository: RezkaRepository,
    private val appSettings: AppSettings,
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    val watchHistory: StateFlow<List<WatchProgressInfo>> = downloadFacade.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedDownloads: StateFlow<List<DownloadTaskInfo>> = downloadFacade.downloadsFlow
        .map { list -> list.filter { it.status == DownloadStatus.COMPLETED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val localBookmarks: StateFlow<List<FilmItem>> = downloadFacade.localBookmarksFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var bookmarkFilmsJob: Job? = null
    private var updatesLoadedOnce = false

    init {
        viewModelScope.launch {
            appSettings.settingsFlow.collect { settings ->
                _uiState.update { it.copy(userSettings = settings) }
            }
        }
        viewModelScope.launch {
            appSettings.settingsFlow
                .map { it.isLoggedIn to it.mirrorUrl }
                .distinctUntilChanged()
                .collect { (loggedIn, _) ->
                    if (loggedIn) {
                        loadWatchLater()
                        loadBookmarkCategories()
                    } else {
                        _uiState.update {
                            it.copy(
                                watchLaterItems = emptyList(),
                                bookmarkCategories = emptyList(),
                                selectedCategory = null,
                                bookmarkFilms = emptyList(),
                                bookmarksError = null
                            )
                        }
                    }
                    updatesLoadedOnce = false
                    if (_uiState.value.selectedTab == 2) {
                        loadSeriesUpdates(isRefresh = false)
                    }
                }
        }
    }

    fun selectTab(index: Int) {
        _uiState.update { it.copy(selectedTab = index) }
        when (index) {
            1 -> {
                if (_uiState.value.userSettings.isLoggedIn && _uiState.value.bookmarkCategories.isEmpty()) {
                    loadBookmarkCategories()
                }
            }
            2 -> {
                if (!updatesLoadedOnce) {
                    loadSeriesUpdates(isRefresh = false)
                }
            }
        }
    }

    fun removeWatchHistory(key: String) {
        viewModelScope.launch {
            downloadFacade.deleteWatchProgress(key)
        }
    }

    fun restoreWatchHistory(progress: WatchProgressInfo) {
        viewModelScope.launch {
            downloadFacade.saveWatchProgress(progress)
        }
    }

    fun toggleLocalBookmark(film: FilmItem) {
        viewModelScope.launch {
            downloadFacade.toggleLocalBookmark(film)
        }
    }

    fun removeLocalBookmark(url: String) {
        viewModelScope.launch {
            downloadFacade.removeLocalBookmark(url)
        }
    }

    fun restoreLocalBookmark(film: FilmItem) {
        viewModelScope.launch {
            downloadFacade.addLocalBookmark(film)
        }
    }

    fun refreshContinue() {
        if (_uiState.value.userSettings.isLoggedIn) {
            loadWatchLater()
        }
    }

    private fun loadWatchLater() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingWatchLater = true) }
            val result = repository.getWatchLater()
            result.fold(
                onSuccess = { items ->
                    _uiState.update { it.copy(watchLaterItems = items, isLoadingWatchLater = false) }
                },
                onFailure = {
                    _uiState.update { it.copy(isLoadingWatchLater = false) }
                }
            )
        }
    }

    fun loadBookmarkCategories() {
        if (!_uiState.value.userSettings.isLoggedIn) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingBookmarks = true, bookmarksError = null) }
            val res = repository.getBookmarks()
            res.fold(
                onSuccess = { cats ->
                    val currentSelected = _uiState.value.selectedCategory
                    val chosen = cats.firstOrNull { it.id == currentSelected?.id } ?: cats.firstOrNull()
                    _uiState.update {
                        it.copy(
                            bookmarkCategories = cats,
                            selectedCategory = chosen,
                            isLoadingBookmarks = false,
                            bookmarksError = null
                        )
                    }
                    if (chosen != null) {
                        loadBookmarkFilms(chosen, reset = true, isRefresh = false)
                    } else {
                        _uiState.update { it.copy(bookmarkFilms = emptyList(), isRefreshingBookmarks = false) }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingBookmarks = false,
                            isRefreshingBookmarks = false,
                            bookmarksError = err.message ?: "Не удалось загрузить закладки"
                        )
                    }
                }
            )
        }
    }

    fun selectBookmarkCategory(category: BookmarkCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
        loadBookmarkFilms(category, reset = true, isRefresh = false)
    }

    fun refreshBookmarks() {
        val cat = _uiState.value.selectedCategory
        if (cat != null) {
            loadBookmarkFilms(cat, reset = true, isRefresh = true)
        } else {
            loadBookmarkCategories()
        }
    }

    fun loadMoreBookmarks() {
        val state = _uiState.value
        val cat = state.selectedCategory ?: return
        if (state.isLoadingBookmarks || state.isRefreshingBookmarks || state.isLoadingMoreBookmarks || !state.hasMoreBookmarks) return
        loadBookmarkFilms(cat, reset = false, isRefresh = false)
    }

    private fun loadBookmarkFilms(category: BookmarkCategory, reset: Boolean, isRefresh: Boolean) {
        if (category.url.isBlank()) {
            _uiState.update {
                it.copy(bookmarkFilms = emptyList(), isLoadingBookmarks = false, isRefreshingBookmarks = false, hasMoreBookmarks = false)
            }
            return
        }
        bookmarkFilmsJob?.cancel()
        val targetPage = if (reset) 1 else _uiState.value.bookmarkPage + 1
        bookmarkFilmsJob = viewModelScope.launch {
            _uiState.update {
                if (reset) {
                    it.copy(
                        isLoadingBookmarks = !isRefresh,
                        isRefreshingBookmarks = isRefresh,
                        isLoadingMoreBookmarks = false,
                        bookmarksError = null
                    )
                } else {
                    it.copy(isLoadingMoreBookmarks = true, bookmarksError = null)
                }
            }
            val res = repository.getBookmarkFilms(category.url, targetPage)
            res.fold(
                onSuccess = { list ->
                    _uiState.update { current ->
                        val merged = if (reset) {
                            list
                        } else {
                            val seen = current.bookmarkFilms.map { it.url }.toHashSet()
                            current.bookmarkFilms + list.filter { it.url !in seen }
                        }
                        current.copy(
                            bookmarkFilms = merged,
                            bookmarkPage = targetPage,
                            hasMoreBookmarks = list.isNotEmpty(),
                            isLoadingBookmarks = false,
                            isRefreshingBookmarks = false,
                            isLoadingMoreBookmarks = false,
                            bookmarksError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingBookmarks = false,
                            isRefreshingBookmarks = false,
                            isLoadingMoreBookmarks = false,
                            bookmarksError = if (reset) err.message ?: "Ошибка загрузки списка" else null,
                            hasMoreBookmarks = if (!reset) false else it.hasMoreBookmarks
                        )
                    }
                }
            )
        }
    }

    fun loadSeriesUpdates(isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingUpdates = !isRefresh && it.updateGroups.isEmpty(),
                    isRefreshingUpdates = isRefresh,
                    updatesError = null
                )
            }
            val res = repository.getSeriesUpdates()
            res.fold(
                onSuccess = { groups ->
                    updatesLoadedOnce = true
                    _uiState.update {
                        it.copy(
                            updateGroups = groups,
                            isLoadingUpdates = false,
                            isRefreshingUpdates = false,
                            updatesError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingUpdates = false,
                            isRefreshingUpdates = false,
                            updatesError = err.message ?: "Не удалось загрузить обновления сериалов"
                        )
                    }
                }
            )
        }
    }

    fun login(username: String, password: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            val result = repository.login(username.trim(), password)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isLoggingIn = false, loginError = null) }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = err.message ?: "Неверный логин или пароль"
                        )
                    }
                }
            )
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginError = null) }
    }
}

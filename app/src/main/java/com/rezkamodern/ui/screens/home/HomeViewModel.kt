package com.rezkamodern.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.network.MirrorManager
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.CatalogLayoutMode
import com.rezkamodern.domain.model.CatalogSort
import com.rezkamodern.domain.model.CategoriesCatalog
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.StreamBundle
import com.rezkamodern.domain.model.ThemeMode
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.navigation.buildWatchProgressKey
import com.rezkamodern.ui.navigation.pickPreferredStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HomeEvent {
    data class OpenPlayer(val args: PlayerLaunchArgs) : HomeEvent
    data class OpenFilmFallback(val filmUrl: String) : HomeEvent
    data class ShowMessage(val message: String) : HomeEvent
}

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
    val activeMirror: String = "",
    val quickResumingKey: String? = null,
    val quickStartingHeroUrl: String? = null,
    val isSwitchingMirror: Boolean = false
)

class HomeViewModel(
    private val repository: RezkaRepository,
    private val appSettings: AppSettings,
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    val watchHistory: StateFlow<List<WatchProgressInfo>> = downloadFacade.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val completedDownloads: StateFlow<List<DownloadTaskInfo>> = downloadFacade.downloadsFlow
        .map { list -> list.filter { it.status == DownloadStatus.COMPLETED } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val localBookmarkUrls: StateFlow<Set<String>> = downloadFacade.localBookmarkUrlsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val catalogLayout: StateFlow<CatalogLayoutMode> = appSettings.settingsFlow
        .map { CatalogLayoutMode.fromKey(it.catalogLayout) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CatalogLayoutMode.GRID_3)

    val themeMode: StateFlow<ThemeMode> = appSettings.settingsFlow
        .map { ThemeMode.fromKey(it.themeMode) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.DARK)

    private var catalogJob: Job? = null
    private var quickResumeJob: Job? = null
    private var quickWatchJob: Job? = null

    init {
        viewModelScope.launch {
            val initialMirror = appSettings.getCurrent().mirrorUrl
            _uiState.update { it.copy(activeMirror = initialMirror) }
            loadCatalog(reset = true, isRefresh = false)
        }
        // Automatically reload catalog if the user switches mirror in Settings or via auto-switch.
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

    fun autoSwitchMirror() {
        if (_uiState.value.isSwitchingMirror) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSwitchingMirror = true) }
            try {
                val currentMirror = MirrorManager.normalizeUrl(appSettings.getCurrent().mirrorUrl)
                val best = repository.findBestWorkingMirror()
                if (best != null) {
                    val normalizedBest = MirrorManager.normalizeUrl(best.url)
                    val displayHost = normalizedBest
                        .removePrefix("https://")
                        .removePrefix("http://")
                        .trimEnd('/')
                    if (normalizedBest.equals(currentMirror, ignoreCase = true)) {
                        _events.emit(
                            HomeEvent.ShowMessage("Зеркало $displayHost доступно (${best.latencyMs} мс), обновляем каталог")
                        )
                        loadCatalog(reset = true, isRefresh = false)
                    } else {
                        appSettings.setMirrorUrl(normalizedBest)
                        _events.emit(
                            HomeEvent.ShowMessage("Переключено на $displayHost (${best.latencyMs} мс)")
                        )
                    }
                } else {
                    _events.emit(
                        HomeEvent.ShowMessage("Не удалось найти рабочее зеркало. Проверьте сеть или настройки.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _events.emit(HomeEvent.ShowMessage("Ошибка при проверке зеркал"))
            } finally {
                _uiState.update { it.copy(isSwitchingMirror = false) }
            }
        }
    }

    fun resolveQuickResume(progress: WatchProgressInfo) {
        if (_uiState.value.quickResumingKey == progress.key) return
        quickResumeJob?.cancel()
        quickResumeJob = viewModelScope.launch {
            _uiState.update { it.copy(quickResumingKey = progress.key) }
            try {
                val settings = appSettings.getCurrent()
                val details = repository.getFilmDetails(progress.filmUrl).getOrNull()
                val voiceItem = details?.voices?.firstOrNull { it.id == progress.voiceId }
                    ?: if (progress.voiceId.isNotBlank()) {
                        VoiceItem(id = progress.voiceId, name = progress.voiceName)
                    } else {
                        details?.voices?.firstOrNull { it.isActive } ?: details?.voices?.firstOrNull()
                    }

                if (voiceItem == null) {
                    _events.emit(HomeEvent.OpenFilmFallback(progress.filmUrl))
                    return@launch
                }

                val isEpisode = !progress.season.isNullOrBlank() && !progress.episode.isNullOrBlank()
                val bundleResult = if (isEpisode) {
                    repository.getEpisodeStreams(
                        filmId = progress.filmId,
                        voice = voiceItem,
                        season = progress.season.orEmpty(),
                        episode = progress.episode.orEmpty()
                    )
                } else {
                    repository.getMovieStreams(
                        filmId = progress.filmId,
                        voice = voiceItem
                    )
                }

                val bundle = bundleResult.getOrNull()
                val chosenStream = bundle?.let {
                    pickPreferredStream(it.streams, settings.preferredQuality)
                }
                val playUrl = chosenStream?.bestPlayUrl

                if (bundle == null || chosenStream == null || playUrl.isNullOrBlank()) {
                    _events.emit(HomeEvent.OpenFilmFallback(progress.filmUrl))
                    return@launch
                }

                val seasons: List<SeasonItem> = if (isEpisode) {
                    when {
                        details != null &&
                            voiceItem.id == details.lastVoiceId &&
                            details.defaultSeasons.isNotEmpty() -> details.defaultSeasons
                        else -> repository.getSeasons(progress.filmId, voiceItem).getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                            ?: details?.defaultSeasons.orEmpty()
                    }
                } else {
                    emptyList()
                }
                val (nextSeason, nextEpisode) = if (isEpisode) {
                    findNextEpisode(seasons, progress.season, progress.episode)
                } else {
                    null to null
                }

                val args = PlayerLaunchArgs(
                    filmId = progress.filmId,
                    filmUrl = progress.filmUrl,
                    filmTitle = details?.title?.ifBlank { progress.filmTitle } ?: progress.filmTitle,
                    posterUrl = details?.posterUrl?.ifBlank { progress.posterUrl } ?: progress.posterUrl,
                    voiceId = voiceItem.id,
                    voiceName = voiceItem.name.ifBlank { progress.voiceName },
                    season = progress.season,
                    episode = progress.episode,
                    quality = chosenStream.quality,
                    streamUrl = playUrl,
                    isHls = playUrl.contains(".m3u8", ignoreCase = true) || chosenStream.mp4Url == null,
                    isLocalFile = false,
                    startPositionMs = progress.positionMs,
                    qualities = bundle.streams.filter { !it.isPremiumLocked }.ifEmpty { bundle.streams },
                    subtitles = bundle.subtitles,
                    nextSeason = nextSeason,
                    nextEpisode = nextEpisode,
                    voiceCamrip = voiceItem.isCamrip,
                    voiceAds = voiceItem.isAds,
                    voiceDirector = voiceItem.isDirector,
                    voices = details?.voices.orEmpty(),
                    seasons = seasons,
                    thumbnailsUrl = bundle.thumbnailsUrl ?: details?.defaultThumbnailsUrl
                )
                _events.emit(HomeEvent.OpenPlayer(args))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _events.emit(HomeEvent.OpenFilmFallback(progress.filmUrl))
            } finally {
                _uiState.update { current ->
                    if (current.quickResumingKey == progress.key) {
                        current.copy(quickResumingKey = null)
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun toggleLocalBookmark(film: FilmItem) {
        viewModelScope.launch {
            val added = downloadFacade.toggleLocalBookmark(film)
            _events.emit(
                HomeEvent.ShowMessage(
                    if (added) "Добавлено в избранное" else "Удалено из избранного"
                )
            )
        }
    }

    fun cycleCatalogLayout() {
        viewModelScope.launch {
            val current = CatalogLayoutMode.fromKey(appSettings.getCurrent().catalogLayout)
            val next = when (current) {
                CatalogLayoutMode.GRID_3 -> CatalogLayoutMode.GRID_2
                CatalogLayoutMode.GRID_2 -> CatalogLayoutMode.LIST
                CatalogLayoutMode.LIST -> CatalogLayoutMode.GRID_3
            }
            appSettings.setCatalogLayout(next.key)
        }
    }

    fun quickToggleLightDark() {
        viewModelScope.launch {
            val current = ThemeMode.fromKey(appSettings.getCurrent().themeMode)
            val next = if (current == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
            appSettings.setThemeMode(next.key)
        }
    }

    fun quickWatchFilm(film: FilmItem) {
        if (film.url.isBlank()) return
        if (_uiState.value.quickStartingHeroUrl == film.url) return
        quickWatchJob?.cancel()
        quickWatchJob = viewModelScope.launch {
            _uiState.update { it.copy(quickStartingHeroUrl = film.url) }
            try {
                val settings = appSettings.getCurrent()
                val details = repository.getFilmDetails(film.url).getOrNull()
                if (details == null || details.isPendingRelease) {
                    _events.emit(HomeEvent.OpenFilmFallback(film.url))
                    return@launch
                }

                val voiceItem = details.voices.firstOrNull { it.id == details.lastVoiceId }
                    ?: details.voices.firstOrNull { it.isActive }
                    ?: details.voices.firstOrNull { !it.isPremium }
                    ?: details.voices.firstOrNull()

                if (voiceItem == null) {
                    _events.emit(HomeEvent.OpenFilmFallback(film.url))
                    return@launch
                }

                val isSeries = details.isSeries || details.defaultSeasons.isNotEmpty()
                val seasons: List<SeasonItem> = if (isSeries) {
                    when {
                        voiceItem.id == details.lastVoiceId &&
                            details.defaultSeasons.isNotEmpty() -> details.defaultSeasons
                        else -> repository.getSeasons(details.id, voiceItem).getOrNull()
                            ?.takeIf { it.isNotEmpty() }
                            ?: details.defaultSeasons
                    }
                } else {
                    emptyList()
                }

                val targetEpisodeItem = if (isSeries) {
                    val lastS = details.lastSeason
                    val lastE = details.lastEpisode
                    val fromLast = if (!lastS.isNullOrBlank() && !lastE.isNullOrBlank()) {
                        seasons.firstOrNull { it.seasonId == lastS }
                            ?.episodes
                            ?.firstOrNull { it.episodeId == lastE }
                    } else {
                        null
                    }
                    fromLast ?: seasons.firstOrNull { it.episodes.isNotEmpty() }?.episodes?.firstOrNull()
                } else {
                    null
                }

                if (isSeries && targetEpisodeItem == null) {
                    _events.emit(HomeEvent.OpenFilmFallback(film.url))
                    return@launch
                }

                val targetSeason = targetEpisodeItem?.seasonId
                val targetEpisode = targetEpisodeItem?.episodeId

                val bundle: StreamBundle? = if (isSeries) {
                    repository.getEpisodeStreams(
                        filmId = details.id,
                        voice = voiceItem,
                        season = targetSeason.orEmpty(),
                        episode = targetEpisode.orEmpty()
                    ).getOrNull()
                } else {
                    if (voiceItem.id == details.lastVoiceId && details.defaultStreams.isNotEmpty()) {
                        StreamBundle(
                            streams = details.defaultStreams,
                            subtitles = details.defaultSubtitles,
                            thumbnailsUrl = details.defaultThumbnailsUrl
                        )
                    } else {
                        repository.getMovieStreams(
                            filmId = details.id,
                            voice = voiceItem
                        ).getOrNull()
                    }
                }

                val unlockedStreams = bundle?.streams
                    ?.filter { !it.isPremiumLocked && !it.bestPlayUrl.isNullOrBlank() }
                    .orEmpty()
                val chosenStream = if (unlockedStreams.isNotEmpty()) {
                    pickPreferredStream(unlockedStreams, settings.preferredQuality)
                } else {
                    null
                }
                val playUrl = chosenStream?.bestPlayUrl

                if (bundle == null || chosenStream == null || playUrl.isNullOrBlank()) {
                    _events.emit(HomeEvent.OpenFilmFallback(film.url))
                    return@launch
                }

                val progressKey = buildWatchProgressKey(
                    filmId = details.id,
                    voiceId = voiceItem.id,
                    season = targetSeason,
                    episode = targetEpisode
                )
                val savedProgress = downloadFacade.getWatchProgress(progressKey)
                val startPositionMs = if (savedProgress != null && savedProgress.positionMs > 0L) {
                    if (savedProgress.durationMs > 0L && savedProgress.positionMs >= savedProgress.durationMs - 15_000L) {
                        0L
                    } else {
                        savedProgress.positionMs
                    }
                } else {
                    0L
                }

                val (nextSeason, nextEpisode) = if (isSeries) {
                    findNextEpisode(seasons, targetSeason, targetEpisode)
                } else {
                    null to null
                }

                val args = PlayerLaunchArgs(
                    filmId = details.id,
                    filmUrl = details.url.ifBlank { film.url },
                    filmTitle = details.title.ifBlank { film.title },
                    posterUrl = details.posterUrl.ifBlank { film.posterUrl },
                    voiceId = voiceItem.id,
                    voiceName = voiceItem.name,
                    season = targetSeason,
                    episode = targetEpisode,
                    quality = chosenStream.quality,
                    streamUrl = playUrl,
                    isHls = playUrl.contains(".m3u8", ignoreCase = true) || chosenStream.mp4Url == null,
                    isLocalFile = false,
                    startPositionMs = startPositionMs,
                    qualities = unlockedStreams,
                    subtitles = bundle.subtitles,
                    nextSeason = nextSeason,
                    nextEpisode = nextEpisode,
                    voiceCamrip = voiceItem.isCamrip,
                    voiceAds = voiceItem.isAds,
                    voiceDirector = voiceItem.isDirector,
                    voices = details.voices,
                    seasons = seasons,
                    thumbnailsUrl = bundle.thumbnailsUrl ?: details.defaultThumbnailsUrl
                )
                _events.emit(HomeEvent.OpenPlayer(args))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _events.emit(HomeEvent.OpenFilmFallback(film.url))
            } finally {
                _uiState.update { current ->
                    if (current.quickStartingHeroUrl == film.url) {
                        current.copy(quickStartingHeroUrl = null)
                    } else {
                        current
                    }
                }
            }
        }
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

    private fun findNextEpisode(
        seasons: List<SeasonItem>,
        currentSeasonId: String?,
        currentEpisodeId: String?
    ): Pair<String?, String?> {
        if (currentSeasonId.isNullOrBlank() || currentEpisodeId.isNullOrBlank()) return null to null
        val seasonIdx = seasons.indexOfFirst { it.seasonId == currentSeasonId }
        if (seasonIdx < 0) return null to null
        val season = seasons[seasonIdx]
        val epIdx = season.episodes.indexOfFirst { it.episodeId == currentEpisodeId }
        if (epIdx < 0) return null to null
        return when {
            epIdx + 1 < season.episodes.size -> {
                val nextEp = season.episodes[epIdx + 1]
                nextEp.seasonId to nextEp.episodeId
            }
            seasonIdx + 1 < seasons.size && seasons[seasonIdx + 1].episodes.isNotEmpty() -> {
                val nextEp = seasons[seasonIdx + 1].episodes.first()
                nextEp.seasonId to nextEp.episodeId
            }
            else -> null to null
        }
    }
}

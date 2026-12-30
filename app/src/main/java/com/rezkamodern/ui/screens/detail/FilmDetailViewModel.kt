package com.rezkamodern.ui.screens.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.parser.ParserUtils
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.domain.model.BookmarkCategory
import com.rezkamodern.domain.model.CommentItem
import com.rezkamodern.domain.model.DownloadRequest
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.EpisodeItem
import com.rezkamodern.domain.model.FilmDetails
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.player.PlayerLaunchArgs
import com.rezkamodern.ui.navigation.buildWatchProgressKey
import com.rezkamodern.ui.navigation.pickPreferredStream
import com.rezkamodern.ui.screens.downloads.buildOfflinePlaylist
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StreamPickerMode {
    WATCH,
    DOWNLOAD
}

data class FilmDetailUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isSwitchingMirror: Boolean = false,
    val details: FilmDetails? = null,
    val userSettings: UserSettings = UserSettings(),
    val latestProgress: WatchProgressInfo? = null,
    val episodeProgressMap: Map<String, WatchProgressInfo> = emptyMap(),
    val filmDownloads: List<DownloadTaskInfo> = emptyList(),
    val isLocallyBookmarked: Boolean = false,
    val launchingInlineEpisodeKey: String? = null,
    // Stream picker state
    val pickerMode: StreamPickerMode? = null,
    val selectedVoice: VoiceItem? = null,
    val seasons: List<SeasonItem> = emptyList(),
    val selectedSeasonId: String? = null,
    val selectedEpisodeId: String? = null,
    val isSeasonsLoading: Boolean = false,
    val streams: List<VideoStream> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val thumbnailsUrl: String? = null,
    val selectedQuality: String? = null,
    val selectedSubtitle: SubtitleTrack? = null,
    val isStreamsLoading: Boolean = false,
    val streamError: String? = null,
    val isBatchDownloading: Boolean = false,
    val batchDownloadProgress: String? = null,
    // Trailer
    val isLoadingTrailer: Boolean = false,
    // Bookmarks
    val bookmarks: List<BookmarkCategory> = emptyList(),
    val isUpdatingBookmark: Boolean = false,
    // Comments
    val comments: List<CommentItem> = emptyList(),
    val commentsPage: Int = 0,
    val isCommentsLoading: Boolean = false,
    val hasMoreComments: Boolean = true,
    val commentsLoadedOnce: Boolean = false,
    val commentsError: String? = null
)

sealed interface DetailEvent {
    data class ShowMessage(val message: String) : DetailEvent
    data class DownloadEnqueued(val message: String) : DetailEvent
    data class OpenPlayer(val args: PlayerLaunchArgs) : DetailEvent
    data class OpenExternalPlayer(val title: String, val url: String, val subtitleUrl: String?) : DetailEvent
    data class OpenExternalDownloader(val title: String, val url: String) : DetailEvent
    data class OpenTrailerUrl(val url: String) : DetailEvent
    data object ShowLoginPrompt : DetailEvent
}

class FilmDetailViewModel(
    private val filmUrl: String,
    private val repository: RezkaRepository,
    private val appSettings: AppSettings,
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    private val _uiState = MutableStateFlow(FilmDetailUiState())
    val uiState: StateFlow<FilmDetailUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DetailEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<DetailEvent> = _events.asSharedFlow()

    val settingsFlow: StateFlow<UserSettings> = appSettings.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings())

    private var watchObserverJob: Job? = null
    private var downloadObserverJob: Job? = null
    private var bookmarkObserverJob: Job? = null
    private var lastBookmarkUrls: Set<String> = emptySet()
    private var seasonsJob: Job? = null
    private var streamsJob: Job? = null
    private var inlineLaunchJob: Job? = null
    private var batchJob: Job? = null

    init {
        viewModelScope.launch {
            appSettings.settingsFlow.collect { settings ->
                _uiState.update { it.copy(userSettings = settings) }
            }
        }
        loadDetails(forceRefresh = false)
    }

    fun loadDetails(forceRefresh: Boolean = false) {
        if (filmUrl.isBlank()) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "Некорректная ссылка на фильм") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = repository.getFilmDetails(filmUrl, forceRefresh = forceRefresh)
            result.fold(
                onSuccess = { details ->
                    val settings = appSettings.getCurrent()
                    val preferredVoice = details.voices.firstOrNull { it.id == details.lastVoiceId }
                        ?: details.voices.firstOrNull { it.isActive }
                        ?: details.voices.firstOrNull()

                    val initialSeason = details.lastSeason
                        ?: details.defaultSeasons.firstOrNull()?.seasonId
                    val initialEpisode = details.lastEpisode
                        ?: details.defaultSeasons.firstOrNull { it.seasonId == initialSeason }
                            ?.episodes?.firstOrNull()?.episodeId
                        ?: details.defaultSeasons.firstOrNull()?.episodes?.firstOrNull()?.episodeId

                    val preferredStream = pickPreferredStream(details.defaultStreams, settings.preferredQuality)

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            details = details,
                            userSettings = settings,
                            selectedVoice = preferredVoice,
                            seasons = details.defaultSeasons,
                            selectedSeasonId = initialSeason,
                            selectedEpisodeId = initialEpisode,
                            streams = details.defaultStreams,
                            subtitles = details.defaultSubtitles,
                            thumbnailsUrl = details.defaultThumbnailsUrl?.takeIf { url -> url.isNotBlank() },
                            selectedQuality = preferredStream?.quality,
                            selectedSubtitle = null,
                            bookmarks = details.bookmarks
                        )
                    }
                    observeFilmLocalState(details.id, details.url)
                    if (details.isSeries && details.defaultSeasons.isEmpty() && preferredVoice != null) {
                        fetchSeasonsAndStreams(details.id, preferredVoice, autoSelectEpisode = true)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Не удалось загрузить страницу фильма"
                        )
                    }
                }
            )
        }
    }

    fun autoSwitchMirror() {
        if (_uiState.value.isSwitchingMirror) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSwitchingMirror = true) }
            val best = repository.findBestWorkingMirror()
            if (best != null && best.url.isNotBlank()) {
                appSettings.setMirrorUrl(best.url)
                repository.clearCache()
                _uiState.update { it.copy(isSwitchingMirror = false) }
                _events.emit(DetailEvent.ShowMessage("Выбрано зеркало: ${best.url}"))
                loadDetails(forceRefresh = true)
            } else {
                _uiState.update { it.copy(isSwitchingMirror = false) }
                _events.emit(DetailEvent.ShowMessage("Рабочее зеркало не найдено. Выберите вручную в настройках."))
            }
        }
    }

    private fun observeFilmLocalState(filmId: Int, detailsUrl: String) {
        watchObserverJob?.cancel()
        downloadObserverJob?.cancel()
        bookmarkObserverJob?.cancel()

        watchObserverJob = viewModelScope.launch {
            downloadFacade.watchHistoryFlow.collect { history ->
                val filmEntries = history.filter { it.filmId == filmId }
                val latest = filmEntries.firstOrNull()
                val epMap = buildMap<String, WatchProgressInfo> {
                    filmEntries
                        .sortedByDescending { it.updatedAt }
                        .forEach { entry ->
                            val s = entry.season
                            val e = entry.episode
                            if (!s.isNullOrBlank() && !e.isNullOrBlank()) {
                                putIfAbsent("${s}_${e}", entry)
                            }
                        }
                }
                _uiState.update {
                    it.copy(
                        latestProgress = latest,
                        episodeProgressMap = epMap
                    )
                }
            }
        }
        downloadObserverJob = viewModelScope.launch {
            downloadFacade.downloadsFlow.collect { list ->
                val matching = list.filter { it.filmId == filmId }
                _uiState.update { it.copy(filmDownloads = matching) }
            }
        }
        bookmarkObserverJob = viewModelScope.launch {
            val targetUrl = detailsUrl.ifBlank { filmUrl }.trim()
            val normalizedTarget = normalizeFilmUrlKey(targetUrl)
            val normalizedInitial = normalizeFilmUrlKey(filmUrl)
            downloadFacade.localBookmarkUrlsFlow.collect { urls ->
                lastBookmarkUrls = urls
                val isBookmarked = urls.any { stored ->
                    val trimmed = stored.trim()
                    if (trimmed == targetUrl || trimmed == filmUrl.trim()) {
                        true
                    } else if (normalizedTarget.isNotEmpty() || normalizedInitial.isNotEmpty()) {
                        val normalizedStored = normalizeFilmUrlKey(trimmed)
                        normalizedStored.isNotEmpty() &&
                            (normalizedStored == normalizedTarget || normalizedStored == normalizedInitial)
                    } else {
                        false
                    }
                }
                _uiState.update { it.copy(isLocallyBookmarked = isBookmarked) }
            }
        }
    }

    fun openStreamPicker(mode: StreamPickerMode) {
        val state = _uiState.value
        val details = state.details ?: return
        _uiState.update { it.copy(pickerMode = mode, streamError = null) }

        val voice = state.selectedVoice ?: details.voices.firstOrNull()
        if (voice != null && state.selectedVoice == null) {
            _uiState.update { it.copy(selectedVoice = voice) }
        }

        if (details.isSeries && state.seasons.isEmpty() && voice != null) {
            fetchSeasonsAndStreams(details.id, voice, autoSelectEpisode = true)
        } else if (state.streams.isEmpty() && voice != null) {
            fetchStreamsForSelection(
                filmId = details.id,
                isSeries = details.isSeries,
                voice = voice,
                seasonId = state.selectedSeasonId,
                episodeId = state.selectedEpisodeId
            )
        }
    }

    fun dismissStreamPicker() {
        _uiState.update { it.copy(pickerMode = null) }
    }

    fun selectVoice(voice: VoiceItem) {
        val state = _uiState.value
        val details = state.details ?: return
        if (state.selectedVoice?.id == voice.id && state.streams.isNotEmpty()) return

        _uiState.update {
            it.copy(
                selectedVoice = voice,
                streamError = null
            )
        }
        if (details.isSeries) {
            fetchSeasonsAndStreams(details.id, voice, autoSelectEpisode = false)
        } else {
            fetchStreamsForSelection(details.id, isSeries = false, voice = voice, seasonId = null, episodeId = null)
        }
    }

    fun selectSeason(seasonId: String) {
        val state = _uiState.value
        val details = state.details ?: return
        val season = state.seasons.firstOrNull { it.seasonId == seasonId } ?: return
        val firstEpisode = season.episodes.firstOrNull()?.episodeId
        _uiState.update {
            it.copy(
                selectedSeasonId = seasonId,
                selectedEpisodeId = firstEpisode,
                streamError = null
            )
        }
        val voice = state.selectedVoice
        if (voice != null && firstEpisode != null) {
            fetchStreamsForSelection(details.id, isSeries = true, voice = voice, seasonId = seasonId, episodeId = firstEpisode)
        }
    }

    fun selectEpisode(seasonId: String, episodeId: String) {
        val state = _uiState.value
        val details = state.details ?: return
        val voice = state.selectedVoice ?: return
        _uiState.update {
            it.copy(
                selectedSeasonId = seasonId,
                selectedEpisodeId = episodeId,
                streamError = null
            )
        }
        fetchStreamsForSelection(details.id, isSeries = true, voice = voice, seasonId = seasonId, episodeId = episodeId)
    }

    fun playInlineEpisode(seasonId: String, episodeId: String) {
        val state = _uiState.value
        val details = state.details ?: return
        val epKey = "${seasonId}_${episodeId}"
        val selectedVoice = state.selectedVoice ?: details.voices.firstOrNull()

        inlineLaunchJob?.cancel()
        streamsJob?.cancel()

        // 1) Prefer completed offline download for selected voice, else any voice for this episode
        val matchingOffline = state.filmDownloads.firstOrNull { dl ->
            dl.status == DownloadStatus.COMPLETED &&
                dl.season == seasonId &&
                dl.episode == episodeId &&
                (selectedVoice == null || dl.voiceId == selectedVoice.id) &&
                (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
        } ?: state.filmDownloads.firstOrNull { dl ->
            dl.status == DownloadStatus.COMPLETED &&
                dl.season == seasonId &&
                dl.episode == episodeId &&
                (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
        }

        if (matchingOffline != null) {
            _uiState.update {
                it.copy(
                    selectedSeasonId = seasonId,
                    selectedEpisodeId = episodeId,
                    launchingInlineEpisodeKey = null,
                    streamError = null
                )
            }
            playOfflineDownload(matchingOffline)
            return
        }

        // 2) Online 1-tap launch
        if (selectedVoice == null) {
            _uiState.update {
                it.copy(
                    selectedSeasonId = seasonId,
                    selectedEpisodeId = episodeId,
                    launchingInlineEpisodeKey = null
                )
            }
            openStreamPicker(StreamPickerMode.WATCH)
            return
        }

        inlineLaunchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedVoice = selectedVoice,
                    selectedSeasonId = seasonId,
                    selectedEpisodeId = episodeId,
                    launchingInlineEpisodeKey = epKey,
                    isStreamsLoading = true,
                    streamError = null
                )
            }

            val result = repository.getEpisodeStreams(details.id, selectedVoice, seasonId, episodeId)
            result.fold(
                onSuccess = { bundle ->
                    val currentState = _uiState.value
                    val preferredQuality = currentState.selectedQuality ?: currentState.userSettings.preferredQuality
                    val chosen = pickPreferredStream(bundle.streams, preferredQuality)
                    val playUrl = chosen?.bestPlayUrl

                    _uiState.update {
                        it.copy(
                            isStreamsLoading = false,
                            launchingInlineEpisodeKey = null,
                            streams = bundle.streams,
                            subtitles = bundle.subtitles,
                            thumbnailsUrl = bundle.thumbnailsUrl?.takeIf { url -> url.isNotBlank() } ?: it.thumbnailsUrl,
                            selectedQuality = chosen?.quality,
                            selectedSubtitle = null,
                            streamError = if (chosen == null || playUrl.isNullOrBlank()) {
                                "Потоки для этой серии недоступны"
                            } else {
                                null
                            }
                        )
                    }

                    if (chosen == null || playUrl.isNullOrBlank()) {
                        val msg = "Потоки для этой серии недоступны"
                        _events.emit(DetailEvent.ShowMessage(msg))
                        _uiState.update { it.copy(pickerMode = StreamPickerMode.WATCH) }
                        return@fold
                    }

                    if (currentState.userSettings.useExternalPlayer) {
                        _events.emit(
                            DetailEvent.OpenExternalPlayer(
                                title = details.title,
                                url = playUrl,
                                subtitleUrl = null
                            )
                        )
                        return@fold
                    }

                    val key = buildWatchProgressKey(details.id, selectedVoice.id, seasonId, episodeId)
                    val savedProgress = downloadFacade.getWatchProgress(key)
                    val latestState = _uiState.value
                    val (nextSeason, nextEpisode) = findNextEpisode(latestState.seasons, seasonId, episodeId)
                    val offlinePlaylist = buildOfflinePlaylist(latestState.filmDownloads)
                    val args = PlayerLaunchArgs(
                        filmId = details.id,
                        filmUrl = details.url,
                        filmTitle = details.title,
                        posterUrl = details.posterUrl,
                        voiceId = selectedVoice.id,
                        voiceName = selectedVoice.name,
                        season = seasonId,
                        episode = episodeId,
                        quality = chosen.quality,
                        streamUrl = playUrl,
                        isHls = playUrl.contains(".m3u8", ignoreCase = true) || chosen.mp4Url == null,
                        isLocalFile = false,
                        subtitleUrl = null,
                        subtitleLang = null,
                        startPositionMs = savedProgress?.positionMs ?: 0L,
                        qualities = bundle.streams.filter { !it.isPremiumLocked },
                        subtitles = bundle.subtitles,
                        nextSeason = nextSeason,
                        nextEpisode = nextEpisode,
                        voiceCamrip = selectedVoice.isCamrip,
                        voiceAds = selectedVoice.isAds,
                        voiceDirector = selectedVoice.isDirector,
                        voices = details.voices,
                        seasons = latestState.seasons,
                        thumbnailsUrl = latestState.thumbnailsUrl,
                        offlinePlaylist = offlinePlaylist
                    )
                    _events.emit(DetailEvent.OpenPlayer(args))
                },
                onFailure = { error ->
                    val msg = error.message ?: "Не удалось получить ссылки на серию"
                    _uiState.update {
                        it.copy(
                            isStreamsLoading = false,
                            launchingInlineEpisodeKey = null,
                            streamError = msg,
                            pickerMode = StreamPickerMode.WATCH
                        )
                    }
                    _events.emit(DetailEvent.ShowMessage(msg))
                }
            )
        }
    }

    fun selectQuality(quality: String) {
        _uiState.update { it.copy(selectedQuality = quality) }
    }

    fun selectSubtitle(track: SubtitleTrack?) {
        _uiState.update { it.copy(selectedSubtitle = track) }
    }

    fun retryStreams() {
        val state = _uiState.value
        val details = state.details ?: return
        val voice = state.selectedVoice ?: return
        if (details.isSeries && state.seasons.isEmpty()) {
            fetchSeasonsAndStreams(details.id, voice, autoSelectEpisode = true)
        } else {
            fetchStreamsForSelection(
                filmId = details.id,
                isSeries = details.isSeries,
                voice = voice,
                seasonId = state.selectedSeasonId,
                episodeId = state.selectedEpisodeId
            )
        }
    }

    private fun fetchSeasonsAndStreams(filmId: Int, voice: VoiceItem, autoSelectEpisode: Boolean) {
        seasonsJob?.cancel()
        streamsJob?.cancel()
        seasonsJob = viewModelScope.launch {
            _uiState.update { it.copy(isSeasonsLoading = true, streamError = null) }
            val res = repository.getSeasons(filmId, voice)
            res.fold(
                onSuccess = { seasons ->
                    val currentSeasonId = _uiState.value.selectedSeasonId
                    val currentEpId = _uiState.value.selectedEpisodeId
                    val chosenSeason = seasons.firstOrNull { it.seasonId == currentSeasonId }
                        ?: seasons.firstOrNull()
                    val chosenEp = chosenSeason?.episodes?.firstOrNull { it.episodeId == currentEpId }
                        ?: chosenSeason?.episodes?.firstOrNull()

                    _uiState.update {
                        it.copy(
                            isSeasonsLoading = false,
                            seasons = seasons,
                            selectedSeasonId = chosenSeason?.seasonId,
                            selectedEpisodeId = chosenEp?.episodeId
                        )
                    }
                    if (chosenSeason != null && chosenEp != null) {
                        fetchStreamsForSelection(
                            filmId = filmId,
                            isSeries = true,
                            voice = voice,
                            seasonId = chosenSeason.seasonId,
                            episodeId = chosenEp.episodeId
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSeasonsLoading = false,
                            streamError = error.message ?: "Не удалось загрузить список серий"
                        )
                    }
                }
            )
        }
    }

    private fun fetchStreamsForSelection(
        filmId: Int,
        isSeries: Boolean,
        voice: VoiceItem,
        seasonId: String?,
        episodeId: String?
    ) {
        streamsJob?.cancel()
        streamsJob = viewModelScope.launch {
            _uiState.update { it.copy(isStreamsLoading = true, streamError = null) }
            val result = if (isSeries && seasonId != null && episodeId != null) {
                repository.getEpisodeStreams(filmId, voice, seasonId, episodeId)
            } else {
                repository.getMovieStreams(filmId, voice)
            }
            result.fold(
                onSuccess = { bundle ->
                    val preferredQuality = _uiState.value.selectedQuality
                        ?: _uiState.value.userSettings.preferredQuality
                    val chosen = pickPreferredStream(bundle.streams, preferredQuality)
                    val prevSubUrl = _uiState.value.selectedSubtitle?.url
                    val chosenSub = prevSubUrl?.let { url ->
                        bundle.subtitles.firstOrNull { it.url == url }
                    }
                    _uiState.update {
                        it.copy(
                            isStreamsLoading = false,
                            streams = bundle.streams,
                            subtitles = bundle.subtitles,
                            thumbnailsUrl = bundle.thumbnailsUrl?.takeIf { url -> url.isNotBlank() } ?: it.thumbnailsUrl,
                            selectedQuality = chosen?.quality,
                            selectedSubtitle = chosenSub,
                            streamError = if (bundle.streams.isEmpty()) {
                                "Потоки для этой озвучки недоступны"
                            } else {
                                null
                            }
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isStreamsLoading = false,
                            streamError = error.message ?: "Не удалось получить ссылки на видео"
                        )
                    }
                }
            )
        }
    }

    fun getSelectedStream(): VideoStream? {
        val state = _uiState.value
        return state.selectedQuality?.let { q ->
            state.streams.firstOrNull { it.quality == q }
        } ?: pickPreferredStream(state.streams, state.userSettings.preferredQuality)
    }

    fun playSelected(forceExternal: Boolean = false) {
        viewModelScope.launch {
            val state = _uiState.value
            val details = state.details ?: return@launch
            val stream = getSelectedStream()
            val playUrl = stream?.bestPlayUrl
            if (stream == null || playUrl.isNullOrBlank()) {
                _events.emit(DetailEvent.ShowMessage("Видеопоток недоступен"))
                return@launch
            }
            if (forceExternal || state.userSettings.useExternalPlayer) {
                _events.emit(
                    DetailEvent.OpenExternalPlayer(
                        title = details.title,
                        url = playUrl,
                        subtitleUrl = state.selectedSubtitle?.url
                    )
                )
                return@launch
            }

            val voice = state.selectedVoice ?: VoiceItem(id = "0", name = "Оригинал")
            val seasonId = if (details.isSeries) state.selectedSeasonId else null
            val episodeId = if (details.isSeries) state.selectedEpisodeId else null
            val key = buildWatchProgressKey(details.id, voice.id, seasonId, episodeId)
            val savedProgress = downloadFacade.getWatchProgress(key)
            val (nextSeason, nextEpisode) = findNextEpisode(state.seasons, seasonId, episodeId)
            val offlinePlaylist = buildOfflinePlaylist(state.filmDownloads)

            val args = PlayerLaunchArgs(
                filmId = details.id,
                filmUrl = details.url,
                filmTitle = details.title,
                posterUrl = details.posterUrl,
                voiceId = voice.id,
                voiceName = voice.name,
                season = seasonId,
                episode = episodeId,
                quality = stream.quality,
                streamUrl = playUrl,
                isHls = playUrl.contains(".m3u8", ignoreCase = true) || stream.mp4Url == null,
                isLocalFile = false,
                subtitleUrl = state.selectedSubtitle?.url,
                subtitleLang = state.selectedSubtitle?.lang,
                startPositionMs = savedProgress?.positionMs ?: 0L,
                qualities = state.streams.filter { !it.isPremiumLocked },
                subtitles = state.subtitles,
                nextSeason = nextSeason,
                nextEpisode = nextEpisode,
                voiceCamrip = voice.isCamrip,
                voiceAds = voice.isAds,
                voiceDirector = voice.isDirector,
                voices = details.voices,
                seasons = state.seasons,
                thumbnailsUrl = state.thumbnailsUrl,
                offlinePlaylist = offlinePlaylist
            )
            _uiState.update { it.copy(pickerMode = null) }
            _events.emit(DetailEvent.OpenPlayer(args))
        }
    }

    fun resumePrimary() {
        val state = _uiState.value
        val progress = state.latestProgress
        if (progress != null) {
            val matchingOffline = state.filmDownloads.firstOrNull { dl ->
                dl.voiceId == progress.voiceId &&
                    dl.season == progress.season &&
                    dl.episode == progress.episode &&
                    (!dl.contentUri.isNullOrBlank() || !dl.localFilePath.isNullOrBlank())
            }
            if (matchingOffline != null) {
                viewModelScope.launch {
                    val offlinePlaylist = buildOfflinePlaylist(state.filmDownloads)
                    val args = PlayerLaunchArgs(
                        filmId = matchingOffline.filmId,
                        filmUrl = state.details?.url ?: filmUrl,
                        filmTitle = matchingOffline.filmTitle,
                        posterUrl = matchingOffline.posterUrl,
                        voiceId = matchingOffline.voiceId,
                        voiceName = matchingOffline.voiceName,
                        season = matchingOffline.season,
                        episode = matchingOffline.episode,
                        quality = matchingOffline.quality,
                        streamUrl = matchingOffline.contentUri ?: matchingOffline.localFilePath.orEmpty(),
                        isHls = matchingOffline.isHls,
                        isLocalFile = true,
                        subtitleUrl = matchingOffline.subtitleLocalPath,
                        subtitleLang = matchingOffline.subtitleLang,
                        startPositionMs = progress.positionMs,
                        voices = state.details?.voices.orEmpty(),
                        seasons = state.seasons,
                        thumbnailsUrl = state.thumbnailsUrl,
                        offlinePlaylist = offlinePlaylist
                    )
                    _events.emit(DetailEvent.OpenPlayer(args))
                }
                return
            }

            // Pre-select matching voice/season/episode and open picker ready to play
            val details = state.details
            if (details != null) {
                val voice = details.voices.firstOrNull { it.id == progress.voiceId } ?: state.selectedVoice
                _uiState.update {
                    it.copy(
                        selectedVoice = voice,
                        selectedSeasonId = progress.season ?: it.selectedSeasonId,
                        selectedEpisodeId = progress.episode ?: it.selectedEpisodeId
                    )
                }
            }
        }
        openStreamPicker(StreamPickerMode.WATCH)
    }

    fun downloadSelected(useExternalDownloaderOverride: Boolean = false) {
        viewModelScope.launch {
            val state = _uiState.value
            val details = state.details ?: return@launch
            val stream = getSelectedStream()
            val dlUrl = stream?.bestDownloadUrl
            if (stream == null || dlUrl.isNullOrBlank()) {
                _events.emit(DetailEvent.ShowMessage("Ссылка для скачивания недоступна"))
                return@launch
            }
            if (useExternalDownloaderOverride || state.userSettings.useExternalDownloader) {
                _events.emit(DetailEvent.OpenExternalDownloader(details.title, dlUrl))
                return@launch
            }

            val voice = state.selectedVoice ?: VoiceItem(id = "0", name = "Оригинал")
            val isHls = stream.mp4Url == null && dlUrl.contains(".m3u8", ignoreCase = true)
            val request = DownloadRequest(
                filmId = details.id,
                filmTitle = details.title,
                posterUrl = details.posterUrl,
                voiceId = voice.id,
                voiceName = voice.name,
                season = if (details.isSeries) state.selectedSeasonId else null,
                episode = if (details.isSeries) state.selectedEpisodeId else null,
                quality = stream.quality,
                streamUrl = dlUrl,
                isHls = isHls,
                subtitleUrl = state.selectedSubtitle?.url,
                subtitleLang = state.selectedSubtitle?.lang
            )
            downloadFacade.enqueue(request)
            _uiState.update { it.copy(pickerMode = null) }
            val epLabel = if (details.isSeries && state.selectedSeasonId != null && state.selectedEpisodeId != null) {
                " (S${state.selectedSeasonId} E${state.selectedEpisodeId})"
            } else {
                ""
            }
            _events.emit(DetailEvent.DownloadEnqueued("Началась загрузка: ${details.title}$epLabel"))
        }
    }

    fun pauseDownload(taskId: String) {
        viewModelScope.launch { downloadFacade.pause(taskId) }
    }

    fun resumeDownload(taskId: String) {
        viewModelScope.launch { downloadFacade.resume(taskId) }
    }

    fun retryDownload(taskId: String) {
        viewModelScope.launch { downloadFacade.retry(taskId) }
    }

    fun cancelDownload(taskId: String) {
        viewModelScope.launch { downloadFacade.cancelAndDelete(taskId) }
    }

    fun playOfflineDownload(task: DownloadTaskInfo) {
        val localUri = task.contentUri ?: task.localFilePath
        if (localUri.isNullOrBlank()) {
            viewModelScope.launch {
                _events.emit(DetailEvent.ShowMessage("Локальный файл не найден"))
            }
            return
        }
        viewModelScope.launch {
            val state = _uiState.value
            val key = buildWatchProgressKey(task.filmId, task.voiceId, task.season, task.episode)
            val savedProgress = downloadFacade.getWatchProgress(key)
            val offlinePlaylist = buildOfflinePlaylist(state.filmDownloads)
            val args = PlayerLaunchArgs(
                filmId = task.filmId,
                filmUrl = state.details?.url ?: filmUrl,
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
                startPositionMs = savedProgress?.positionMs ?: 0L,
                voices = state.details?.voices.orEmpty(),
                seasons = state.seasons,
                thumbnailsUrl = state.thumbnailsUrl,
                offlinePlaylist = offlinePlaylist
            )
            _uiState.update { it.copy(pickerMode = null) }
            _events.emit(DetailEvent.OpenPlayer(args))
        }
    }

    fun downloadSelectedSeason() {
        val state = _uiState.value
        val season = state.seasons.firstOrNull { it.seasonId == state.selectedSeasonId } ?: return
        downloadEpisodesBatch(season.episodes)
    }

    fun downloadSelectedEpisodes(episodeIds: Set<String>) {
        val state = _uiState.value
        val season = state.seasons.firstOrNull { it.seasonId == state.selectedSeasonId } ?: return
        val targets = season.episodes.filter { it.episodeId in episodeIds }
        if (targets.isEmpty()) {
            viewModelScope.launch {
                _events.emit(DetailEvent.ShowMessage("Выберите хотя бы одну серию"))
            }
            return
        }
        downloadEpisodesBatch(targets)
    }

    private fun downloadEpisodesBatch(episodes: List<EpisodeItem>) {
        val state = _uiState.value
        val details = state.details ?: return
        val voice = state.selectedVoice ?: return
        if (episodes.isEmpty() || state.isBatchDownloading) return

        val qualityPref = state.selectedQuality ?: state.userSettings.preferredQuality

        batchJob?.cancel()
        batchJob = viewModelScope.launch {
            val total = episodes.size
            _uiState.update {
                it.copy(
                    isBatchDownloading = true,
                    batchDownloadProgress = "Подготовка 0/$total..."
                )
            }
            val requests = mutableListOf<DownloadRequest>()
            episodes.forEachIndexed { idx, ep ->
                _uiState.update {
                    it.copy(batchDownloadProgress = "Подготовка ${idx + 1}/$total...")
                }
                val bundleRes = repository.getEpisodeStreams(details.id, voice, ep.seasonId, ep.episodeId)
                bundleRes.onSuccess { bundle ->
                    val chosen = pickPreferredStream(bundle.streams, qualityPref)
                    val dlUrl = chosen?.bestDownloadUrl
                    if (chosen != null && !dlUrl.isNullOrBlank()) {
                        val isHls = chosen.mp4Url == null && dlUrl.contains(".m3u8", ignoreCase = true)
                        requests.add(
                            DownloadRequest(
                                filmId = details.id,
                                filmTitle = details.title,
                                posterUrl = details.posterUrl,
                                voiceId = voice.id,
                                voiceName = voice.name,
                                season = ep.seasonId,
                                episode = ep.episodeId,
                                quality = chosen.quality,
                                streamUrl = dlUrl,
                                isHls = isHls,
                                subtitleUrl = state.selectedSubtitle?.let { sel ->
                                    bundle.subtitles.firstOrNull { it.lang == sel.lang }?.url
                                },
                                subtitleLang = state.selectedSubtitle?.lang
                            )
                        )
                    }
                }
            }

            if (requests.isNotEmpty()) {
                downloadFacade.enqueueBatch(requests)
                _uiState.update {
                    it.copy(
                        isBatchDownloading = false,
                        batchDownloadProgress = null,
                        pickerMode = null
                    )
                }
                _events.emit(DetailEvent.DownloadEnqueued("Добавлено в загрузки: ${formatEpisodeCountRu(requests.size)}"))
            } else {
                _uiState.update {
                    it.copy(isBatchDownloading = false, batchDownloadProgress = null)
                }
                _events.emit(DetailEvent.ShowMessage("Не удалось получить ссылки для серий"))
            }
        }
    }

    private fun formatEpisodeCountRu(count: Int): String {
        val mod100 = count % 100
        val mod10 = count % 10
        val word = when {
            mod100 in 11..14 -> "серий"
            mod10 == 1 -> "серия"
            mod10 in 2..4 -> "серии"
            else -> "серий"
        }
        return "$count $word"
    }

    fun loadTrailer() {
        val details = _uiState.value.details ?: return
        if (_uiState.value.isLoadingTrailer) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTrailer = true) }
            val result = repository.getTrailerUrl(details.id)
            _uiState.update { it.copy(isLoadingTrailer = false) }
            result.fold(
                onSuccess = { url ->
                    if (!url.isNullOrBlank()) {
                        _events.emit(DetailEvent.OpenTrailerUrl(url))
                    } else {
                        _events.emit(DetailEvent.ShowMessage("Трейлер не найден"))
                    }
                },
                onFailure = {
                    _events.emit(DetailEvent.ShowMessage("Не удалось загрузить трейлер"))
                }
            )
        }
    }

    fun toggleLocalBookmark() {
        val details = _uiState.value.details ?: return
        val targetUrl = details.url.ifBlank { filmUrl }.trim()
        if (targetUrl.isEmpty()) return

        val normalizedTarget = normalizeFilmUrlKey(targetUrl)
        val normalizedInitial = normalizeFilmUrlKey(filmUrl)
        val matchingStoredUrls = lastBookmarkUrls.filter { stored ->
            val trimmed = stored.trim()
            if (trimmed == targetUrl || trimmed == filmUrl.trim()) {
                true
            } else if (normalizedTarget.isNotEmpty() || normalizedInitial.isNotEmpty()) {
                val normalizedStored = normalizeFilmUrlKey(trimmed)
                normalizedStored.isNotEmpty() &&
                    (normalizedStored == normalizedTarget || normalizedStored == normalizedInitial)
            } else {
                false
            }
        }

        val inferredType = ParserUtils.filmTypeFromClassesOrUrl("", targetUrl)
            .let { if (it == FilmType.FILM && details.isSeries) FilmType.SERIES else it }
        val filmItem = FilmItem(
            id = details.id,
            title = details.title,
            url = targetUrl,
            posterUrl = details.posterUrl.ifBlank { details.fullPosterUrl },
            year = details.year,
            country = details.countries.firstOrNull().orEmpty(),
            genre = details.genres.firstOrNull().orEmpty(),
            ratingKp = details.ratingKp.ifBlank { details.ratingImdb },
            type = inferredType,
            subInfo = if (details.isSeries && !details.lastSeason.isNullOrBlank() && !details.lastEpisode.isNullOrBlank()) {
                "S${details.lastSeason} E${details.lastEpisode}"
            } else {
                details.runtime
            }
        )

        viewModelScope.launch {
            val isNowBookmarked = if (matchingStoredUrls.isNotEmpty()) {
                matchingStoredUrls.forEach { storedUrl ->
                    downloadFacade.removeLocalBookmark(storedUrl)
                }
                false
            } else {
                downloadFacade.toggleLocalBookmark(filmItem)
            }
            _uiState.update { it.copy(isLocallyBookmarked = isNowBookmarked) }
            _events.emit(
                DetailEvent.ShowMessage(
                    if (isNowBookmarked) "Добавлено в избранное" else "Удалено из избранного"
                )
            )
        }
    }

    private fun normalizeFilmUrlKey(raw: String): String {
        val trimmed = raw.trim().lowercase().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val withoutQuery = trimmed.substringBefore('#').substringBefore('?')
        val schemeIdx = withoutQuery.indexOf("://")
        return if (schemeIdx >= 0) {
            val afterScheme = withoutQuery.substring(schemeIdx + 3)
            val pathIdx = afterScheme.indexOf('/')
            if (pathIdx >= 0) afterScheme.substring(pathIdx).trimEnd('/') else afterScheme
        } else {
            withoutQuery.trimEnd('/')
        }
    }

    fun toggleBookmark(categoryId: String) {
        val details = _uiState.value.details ?: return
        if (!_uiState.value.userSettings.isLoggedIn) {
            viewModelScope.launch { _events.emit(DetailEvent.ShowLoginPrompt) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingBookmark = true) }
            val res = repository.toggleBookmark(details.id, categoryId)
            res.fold(
                onSuccess = {
                    _uiState.update { current ->
                        val updated = current.bookmarks.map { cat ->
                            if (cat.id == categoryId) {
                                val nextChecked = !cat.isChecked
                                cat.copy(
                                    isChecked = nextChecked,
                                    count = (cat.count + if (nextChecked) 1 else -1).coerceAtLeast(0)
                                )
                            } else cat
                        }
                        current.copy(bookmarks = updated, isUpdatingBookmark = false)
                    }
                    _events.emit(DetailEvent.ShowMessage("Закладки обновлены"))
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isUpdatingBookmark = false) }
                    _events.emit(DetailEvent.ShowMessage(err.message ?: "Ошибка обновления закладок"))
                }
            )
        }
    }

    fun loadMoreComments() {
        val details = _uiState.value.details ?: return
        val state = _uiState.value
        if (state.isCommentsLoading || !state.hasMoreComments) return
        val nextPage = state.commentsPage + 1

        viewModelScope.launch {
            _uiState.update { it.copy(isCommentsLoading = true, commentsError = null) }
            val result = repository.getComments(details.id, nextPage)
            result.fold(
                onSuccess = { list ->
                    _uiState.update { current ->
                        val seen = current.comments.map { it.id }.toHashSet()
                        current.copy(
                            comments = current.comments + list.filter { it.id !in seen },
                            commentsPage = nextPage,
                            isCommentsLoading = false,
                            hasMoreComments = list.isNotEmpty(),
                            commentsLoadedOnce = true,
                            commentsError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isCommentsLoading = false,
                            commentsLoadedOnce = true,
                            commentsError = err.message ?: "Не удалось загрузить комментарии"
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
        if (seasons.isEmpty() || currentSeasonId == null || currentEpisodeId == null) {
            return null to null
        }
        val sIdx = seasons.indexOfFirst { it.seasonId == currentSeasonId }
        if (sIdx == -1) return null to null
        val season = seasons[sIdx]
        val eIdx = season.episodes.indexOfFirst { it.episodeId == currentEpisodeId }
        if (eIdx == -1) return null to null
        if (eIdx + 1 < season.episodes.size) {
            val nextEp = season.episodes[eIdx + 1]
            return nextEp.seasonId to nextEp.episodeId
        }
        if (sIdx + 1 < seasons.size) {
            val nextSeason = seasons[sIdx + 1]
            val firstEp = nextSeason.episodes.firstOrNull()
            if (firstEp != null) return firstEp.seasonId to firstEp.episodeId
        }
        return null to null
    }
}

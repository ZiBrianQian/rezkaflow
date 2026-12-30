package com.rezkamodern.player

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SingleSampleMediaSource
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchProgressInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File

enum class PlayerResizeMode(val label: String) {
    FIT("Вписать"),
    FILL("Заполнить"),
    ZOOM("Увеличить");

    fun next(): PlayerResizeMode = when (this) {
        FIT -> FILL
        FILL -> ZOOM
        ZOOM -> FIT
    }
}

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val resizeMode: PlayerResizeMode = PlayerResizeMode.FIT,
    val currentQuality: String = "",
    val selectedSubtitleUrl: String? = null,
    val title: String = "",
    val subtitleHeader: String = "",
    val errorMessage: String? = null,
    val qualities: List<VideoStream> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val hasNextEpisode: Boolean = false,
    val nextCountdownSec: Int? = null,
    val isLoadingNext: Boolean = false,
    val isLocalFile: Boolean = false,
    val videoWidth: Int = 16,
    val videoHeight: Int = 9
)

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _player = MutableStateFlow<ExoPlayer?>(null)
    val player: StateFlow<ExoPlayer?> = _player.asStateFlow()

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val saveMutex = Mutex()

    private var initialized = false
    private var launchArgs: PlayerLaunchArgs? = null
    private var requestHeaders: Map<String, String> = emptyMap()
    private var okHttpClient: OkHttpClient = OkHttpClient()

    private var currentStreamUrl: String = ""
    private var currentIsHls: Boolean = false
    private var currentIsLocalFile: Boolean = false
    private var currentSeason: String? = null
    private var currentEpisode: String? = null
    private var currentNextSeason: String? = null
    private var currentNextEpisode: String? = null
    private var currentSubtitleLang: String? = null
    private var basePlaybackSpeed: Float = 1.0f
    private var isSpeedBoosted: Boolean = false
    private var hasPreparedCurrentStream: Boolean = false
    private var remoteWatchReportedForCurrent: Boolean = false
    private var lastSavedAtMs: Long = 0L

    private var tickerJob: Job? = null
    private var countdownJob: Job? = null
    private var nextEpisodeJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                cancelNextEpisodeCountdown()
            } else if (hasPreparedCurrentStream && _player.value?.playbackState != Player.STATE_ENDED) {
                saveProgressNow()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val exo = _player.value ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _uiState.update { it.copy(isBuffering = true) }
                }
                Player.STATE_READY -> {
                    hasPreparedCurrentStream = true
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            durationMs = exo.duration.coerceAtLeast(0L),
                            positionMs = exo.currentPosition.coerceAtLeast(0L),
                            bufferedMs = exo.bufferedPosition.coerceAtLeast(0L),
                            errorMessage = null
                        )
                    }
                    reportRemoteWatchIfNeeded()
                }
                Player.STATE_ENDED -> {
                    _uiState.update {
                        val dur = exo.duration.coerceAtLeast(0L)
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            durationMs = dur,
                            positionMs = if (dur > 0L) dur else it.positionMs
                        )
                    }
                    saveProgressNow(forceCompletedPosition = true)
                    maybeStartNextEpisodeCountdown()
                }
                Player.STATE_IDLE -> {
                    _uiState.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _uiState.update { it.copy(playbackSpeed = playbackParameters.speed) }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _uiState.update {
                    it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelNextEpisodeCountdown()
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = mapPlaybackErrorToRussian(error)
                )
            }
            if (hasPreparedCurrentStream) {
                saveProgressNow()
            }
        }
    }

    fun initialize(args: PlayerLaunchArgs) {
        if (initialized) return
        initialized = true
        launchArgs = args
        currentStreamUrl = args.streamUrl
        currentIsHls = args.isHls || args.streamUrl.contains(".m3u8", ignoreCase = true)
        currentIsLocalFile = args.isLocalFile
        currentSeason = args.season
        currentEpisode = args.episode
        currentNextSeason = args.nextSeason
        currentNextEpisode = args.nextEpisode
        currentSubtitleLang = args.subtitleLang

        _uiState.value = PlayerUiState(
            isBuffering = true,
            positionMs = args.startPositionMs.coerceAtLeast(0L),
            currentQuality = args.quality,
            selectedSubtitleUrl = args.subtitleUrl,
            title = args.filmTitle,
            subtitleHeader = buildSubtitleHeader(args.season, args.episode, args.voiceName),
            qualities = args.qualities,
            subtitles = args.subtitles,
            hasNextEpisode = !args.isLocalFile && !args.nextSeason.isNullOrBlank() && !args.nextEpisode.isNullOrBlank(),
            isLocalFile = args.isLocalFile
        )

        viewModelScope.launch {
            if (PlayerDepsHolder.isHttpClientReady) {
                okHttpClient = runCatching { PlayerDepsHolder.httpClientProvider() }
                    .getOrElse { OkHttpClient() }
            }
            if (PlayerDepsHolder.isHeadersReady && !args.isLocalFile) {
                requestHeaders = withContext(Dispatchers.IO) {
                    try {
                        PlayerDepsHolder.headersProvider().filterValues { it.isNotBlank() }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        emptyMap()
                    }
                }
            }
            createAndPreparePlayer(
                startPositionMs = args.startPositionMs.coerceAtLeast(0L),
                playWhenReady = true
            )
            startProgressTicker()
        }
    }

    @OptIn(UnstableApi::class)
    private fun createAndPreparePlayer(startPositionMs: Long, playWhenReady: Boolean) {
        val existing = _player.value
        val exo = existing ?: ExoPlayer.Builder(getApplication<Application>())
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { created ->
                created.addListener(playerListener)
                _player.value = created
            }

        prepareSourceOnPlayer(
            exo = exo,
            startPositionMs = startPositionMs,
            playWhenReady = playWhenReady
        )
    }

    @OptIn(UnstableApi::class)
    private fun prepareSourceOnPlayer(
        exo: ExoPlayer,
        startPositionMs: Long,
        playWhenReady: Boolean
    ) {
        hasPreparedCurrentStream = false
        val state = _uiState.value
        if (currentStreamUrl.isBlank()) {
            _uiState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = "Ссылка на видеопоток отсутствует."
                )
            }
            return
        }

        val mediaSource = buildMediaSource(
            url = currentStreamUrl,
            isHls = currentIsHls,
            isLocalFile = currentIsLocalFile,
            subtitleUrl = state.selectedSubtitleUrl,
            subtitleLang = currentSubtitleLang
        )

        val disableText = state.selectedSubtitleUrl.isNullOrBlank()
        exo.trackSelectionParameters = exo.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, disableText)
            .build()

        exo.setMediaSource(mediaSource, startPositionMs.coerceAtLeast(0L))
        exo.playbackParameters = PlaybackParameters(if (isSpeedBoosted) SPEED_BOOST else basePlaybackSpeed)
        exo.playWhenReady = playWhenReady
        _uiState.update { it.copy(isBuffering = true, errorMessage = null) }
        exo.prepare()
    }

    @OptIn(UnstableApi::class)
    private fun buildMediaSource(
        url: String,
        isHls: Boolean,
        isLocalFile: Boolean,
        subtitleUrl: String?,
        subtitleLang: String?
    ): MediaSource {
        val context = getApplication<Application>()
        val okHttpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setDefaultRequestProperties(requestHeaders)

        val isLocalUri = isLocalFile ||
            url.startsWith("file://") ||
            url.startsWith("content://") ||
            url.startsWith("/")

        val dataSourceFactory: DataSource.Factory = if (isLocalUri) {
            DefaultDataSource.Factory(context, okHttpFactory)
        } else {
            okHttpFactory
        }

        val subtitleDataSourceFactory: DataSource.Factory =
            DefaultDataSource.Factory(context, okHttpFactory)

        val mediaItem = MediaItem.Builder()
            .setUri(parseMediaUri(url, isLocalFile))
            .build()

        val shouldUseHls = isHls || url.contains(".m3u8", ignoreCase = true)
        val videoSource: MediaSource = if (shouldUseHls) {
            HlsMediaSource.Factory(dataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(mediaItem)
        }

        if (subtitleUrl.isNullOrBlank()) {
            return videoSource
        }

        val subMime = if (subtitleUrl.substringBefore('?').endsWith(".srt", ignoreCase = true)) {
            MimeTypes.APPLICATION_SUBRIP
        } else {
            MimeTypes.TEXT_VTT
        }
        val cleanLang = subtitleLang?.takeIf { it.isNotBlank() } ?: "Субтитры"
        val subUri = parseMediaUri(subtitleUrl, isLocalFile)
        val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
            .setMimeType(subMime)
            .setLanguage(cleanLang)
            .setLabel(cleanLang)
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val subtitleSource = SingleSampleMediaSource.Factory(subtitleDataSourceFactory)
            .setTreatLoadErrorsAsEndOfStream(true)
            .createMediaSource(subConfig, C.TIME_UNSET)

        return MergingMediaSource(videoSource, subtitleSource)
    }

    private fun parseMediaUri(raw: String, isLocal: Boolean): Uri {
        return if (isLocal && raw.startsWith("/")) {
            Uri.fromFile(File(raw))
        } else {
            Uri.parse(raw)
        }
    }

    private fun startProgressTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val exo = _player.value
                if (exo != null) {
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    val dur = exo.duration.coerceAtLeast(0L)
                    val buf = exo.bufferedPosition.coerceAtLeast(0L)
                    _uiState.update {
                        if (it.positionMs == pos && it.durationMs == dur && it.bufferedMs == buf) {
                            it
                        } else {
                            it.copy(positionMs = pos, durationMs = dur, bufferedMs = buf)
                        }
                    }

                    val now = System.currentTimeMillis()
                    if (exo.isPlaying && hasPreparedCurrentStream && now - lastSavedAtMs >= PROGRESS_SAVE_INTERVAL_MS) {
                        saveProgressNow()
                    }
                }
                delay(TICKER_INTERVAL_MS)
            }
        }
    }

    fun togglePlayPause() {
        cancelNextEpisodeCountdown()
        val exo = _player.value ?: return
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.seekTo(0L)
            exo.playWhenReady = true
            exo.play()
        } else if (exo.isPlaying) {
            exo.pause()
        } else {
            exo.play()
        }
    }

    fun pause() {
        cancelNextEpisodeCountdown()
        _player.value?.pause()
    }

    fun seekTo(positionMs: Long) {
        cancelNextEpisodeCountdown()
        val exo = _player.value ?: return
        val maxDuration = exo.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val clamped = positionMs.coerceIn(0L, maxDuration)
        exo.seekTo(clamped)
        _uiState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val exo = _player.value ?: return
        seekTo(exo.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        cancelNextEpisodeCountdown()
        val clamped = speed.coerceIn(0.25f, 3.0f)
        basePlaybackSpeed = clamped
        isSpeedBoosted = false
        _player.value?.playbackParameters = PlaybackParameters(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun startSpeedBoost() {
        if (isSpeedBoosted) return
        val exo = _player.value ?: return
        if (!exo.isPlaying) return
        isSpeedBoosted = true
        exo.playbackParameters = PlaybackParameters(SPEED_BOOST)
        _uiState.update { it.copy(playbackSpeed = SPEED_BOOST) }
    }

    fun endSpeedBoost() {
        if (!isSpeedBoosted) return
        isSpeedBoosted = false
        _player.value?.playbackParameters = PlaybackParameters(basePlaybackSpeed)
        _uiState.update { it.copy(playbackSpeed = basePlaybackSpeed) }
    }

    fun cycleResizeMode() {
        _uiState.update { it.copy(resizeMode = it.resizeMode.next()) }
    }

    fun switchQuality(stream: VideoStream) {
        val targetUrl = stream.bestPlayUrl ?: return
        if (stream.quality == _uiState.value.currentQuality && targetUrl == currentStreamUrl) return
        cancelNextEpisodeCountdown()
        val exo = _player.value ?: return
        val keepPosition = exo.currentPosition.coerceAtLeast(0L)
        val keepPlayWhenReady = exo.playWhenReady

        currentStreamUrl = targetUrl
        currentIsHls = (stream.hlsUrl != null && stream.bestPlayUrl == stream.hlsUrl) ||
            targetUrl.contains(".m3u8", ignoreCase = true)
        currentIsLocalFile = false

        _uiState.update { it.copy(currentQuality = stream.quality, errorMessage = null) }
        prepareSourceOnPlayer(exo, startPositionMs = keepPosition, playWhenReady = keepPlayWhenReady)
    }

    fun selectSubtitle(track: SubtitleTrack?) {
        cancelNextEpisodeCountdown()
        val targetUrl = track?.url
        if (targetUrl == _uiState.value.selectedSubtitleUrl) return
        val exo = _player.value ?: return
        val keepPosition = exo.currentPosition.coerceAtLeast(0L)
        val keepPlayWhenReady = exo.playWhenReady

        currentSubtitleLang = track?.lang
        _uiState.update { it.copy(selectedSubtitleUrl = targetUrl) }
        prepareSourceOnPlayer(exo, startPositionMs = keepPosition, playWhenReady = keepPlayWhenReady)
    }

    fun retry() {
        cancelNextEpisodeCountdown()
        val exo = _player.value
        val resumePos = exo?.currentPosition?.coerceAtLeast(0L)
            ?: _uiState.value.positionMs.coerceAtLeast(0L)
        viewModelScope.launch {
            if (PlayerDepsHolder.isHeadersReady && !currentIsLocalFile) {
                val refreshed = withContext(Dispatchers.IO) {
                    try {
                        PlayerDepsHolder.headersProvider().filterValues { it.isNotBlank() }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        null
                    }
                }
                if (refreshed != null) {
                    requestHeaders = refreshed
                }
            }
            val playerNow = _player.value
            if (playerNow == null) {
                createAndPreparePlayer(startPositionMs = resumePos, playWhenReady = true)
            } else {
                prepareSourceOnPlayer(playerNow, startPositionMs = resumePos, playWhenReady = true)
            }
        }
    }

    fun cancelNextEpisodeCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        if (_uiState.value.nextCountdownSec != null) {
            _uiState.update { it.copy(nextCountdownSec = null) }
        }
    }

    private fun maybeStartNextEpisodeCountdown() {
        val nextS = currentNextSeason
        val nextE = currentNextEpisode
        if (currentIsLocalFile || nextS.isNullOrBlank() || nextE.isNullOrBlank()) return
        if (_uiState.value.isLoadingNext) return
        if (!PlayerDepsHolder.isAutoPlayNextReady || !PlayerDepsHolder.isFetchNextEpisodeReady) return

        countdownJob?.cancel()
        countdownJob = viewModelScope.launch {
            val autoPlayEnabled = try {
                withContext(Dispatchers.IO) { PlayerDepsHolder.autoPlayNextProvider() }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                false
            }
            if (!autoPlayEnabled) return@launch

            for (sec in NEXT_EPISODE_COUNTDOWN_SECONDS downTo 1) {
                _uiState.update { it.copy(nextCountdownSec = sec) }
                delay(1_000L)
            }
            _uiState.update { it.copy(nextCountdownSec = null) }
            playNextEpisode()
        }
    }

    fun playNextEpisode() {
        val args = launchArgs ?: return
        val targetSeason = currentNextSeason ?: return
        val targetEpisode = currentNextEpisode ?: return
        if (_uiState.value.isLoadingNext) return
        if (!PlayerDepsHolder.isFetchNextEpisodeReady) return

        cancelNextEpisodeCountdown()
        saveProgressNow(forceCompletedPosition = true)

        nextEpisodeJob?.cancel()
        nextEpisodeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNext = true, errorMessage = null) }
            val voice = VoiceItem(
                id = args.voiceId,
                name = args.voiceName,
                isCamrip = args.voiceCamrip,
                isAds = args.voiceAds,
                isDirector = args.voiceDirector
            )
            val result = withContext(Dispatchers.IO) {
                try {
                    PlayerDepsHolder.fetchNextEpisode(args.filmId, voice, targetSeason, targetEpisode)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }

            result.onSuccess { bundle ->
                val chosenStream = pickBestStream(bundle.streams, _uiState.value.currentQuality)
                val targetUrl = chosenStream?.bestPlayUrl
                if (chosenStream == null || targetUrl.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isLoadingNext = false,
                            errorMessage = "Поток для следующей серии недоступен."
                        )
                    }
                    return@onSuccess
                }

                val matchedSubtitle = currentSubtitleLang?.let { prevLang ->
                    bundle.subtitles.firstOrNull { it.lang.equals(prevLang, ignoreCase = true) }
                }

                currentSeason = targetSeason
                currentEpisode = targetEpisode
                currentNextSeason = null
                currentNextEpisode = null
                currentStreamUrl = targetUrl
                currentIsHls = (chosenStream.hlsUrl != null && chosenStream.bestPlayUrl == chosenStream.hlsUrl) ||
                    targetUrl.contains(".m3u8", ignoreCase = true)
                currentIsLocalFile = false
                currentSubtitleLang = matchedSubtitle?.lang
                remoteWatchReportedForCurrent = false

                _uiState.update {
                    it.copy(
                        isLoadingNext = false,
                        isBuffering = true,
                        positionMs = 0L,
                        durationMs = 0L,
                        bufferedMs = 0L,
                        currentQuality = chosenStream.quality,
                        qualities = bundle.streams,
                        subtitles = bundle.subtitles,
                        selectedSubtitleUrl = matchedSubtitle?.url,
                        subtitleHeader = buildSubtitleHeader(targetSeason, targetEpisode, args.voiceName),
                        hasNextEpisode = false,
                        nextCountdownSec = null,
                        errorMessage = null,
                        isLocalFile = false
                    )
                }

                createAndPreparePlayer(startPositionMs = 0L, playWhenReady = true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingNext = false,
                        errorMessage = "Не удалось загрузить следующую серию: ${err.localizedMessage ?: "ошибка сети"}"
                    )
                }
            }
        }
    }

    private fun pickBestStream(streams: List<VideoStream>, preferredQuality: String): VideoStream? {
        val playable = streams.filter { !it.bestPlayUrl.isNullOrBlank() }
        if (playable.isEmpty()) return null
        playable.firstOrNull { it.quality.equals(preferredQuality, ignoreCase = true) }?.let { return it }
        return playable.lastOrNull { !it.isPremiumLocked } ?: playable.last()
    }

    private fun reportRemoteWatchIfNeeded() {
        val args = launchArgs ?: return
        if (currentIsLocalFile || remoteWatchReportedForCurrent) return
        if (!PlayerDepsHolder.isSaveRemoteWatchReady) return
        remoteWatchReportedForCurrent = true

        val seasonSnapshot = currentSeason
        val episodeSnapshot = currentEpisode
        viewModelScope.launch(Dispatchers.IO) {
            try {
                PlayerDepsHolder.saveRemoteWatch(args.filmId, args.voiceId, seasonSnapshot, episodeSnapshot)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Best-effort remote watch sync
            }
        }
    }

    fun saveProgressNow(forceCompletedPosition: Boolean = false) {
        val args = launchArgs ?: return
        if (!PlayerDepsHolder.isSaveProgressReady) return
        val exo = _player.value
        val state = _uiState.value
        if (!hasPreparedCurrentStream && !forceCompletedPosition) return

        val durationMs = (exo?.duration?.takeIf { it > 0L } ?: state.durationMs).coerceAtLeast(0L)
        val rawPositionMs = (exo?.currentPosition?.takeIf { it >= 0L } ?: state.positionMs).coerceAtLeast(0L)
        val positionMs = if (forceCompletedPosition && durationMs > 0L) durationMs else rawPositionMs

        if (durationMs <= 0L && positionMs <= 0L) return

        lastSavedAtMs = System.currentTimeMillis()
        val key = buildProgressKey(args.filmId, args.voiceId, currentSeason, currentEpisode)
        val progress = WatchProgressInfo(
            key = key,
            filmId = args.filmId,
            filmUrl = args.filmUrl,
            filmTitle = args.filmTitle,
            posterUrl = args.posterUrl,
            voiceId = args.voiceId,
            voiceName = args.voiceName,
            season = currentSeason,
            episode = currentEpisode,
            positionMs = positionMs,
            durationMs = durationMs,
            updatedAt = lastSavedAtMs
        )

        persistScope.launch {
            saveMutex.withLock {
                try {
                    PlayerDepsHolder.saveProgress(progress)
                } catch (_: Throwable) {
                    // Best-effort local persistence
                }
            }
        }
    }

    private fun buildProgressKey(
        filmId: Int,
        voiceId: String,
        season: String?,
        episode: String?
    ): String = "${filmId}_${voiceId}_${season ?: "movie"}_${episode ?: "0"}"

    private fun buildSubtitleHeader(season: String?, episode: String?, voiceName: String): String {
        val parts = mutableListOf<String>()
        if (!season.isNullOrBlank() && !episode.isNullOrBlank()) {
            parts.add("Сезон $season")
            parts.add("Серия $episode")
        }
        if (voiceName.isNotBlank()) {
            parts.add(voiceName)
        }
        return parts.joinToString(" • ")
    }

    @OptIn(UnstableApi::class)
    private fun mapPlaybackErrorToRussian(error: PlaybackException): String {
        val cause = error.cause
        if (cause is HttpDataSource.InvalidResponseCodeException) {
            return when (cause.responseCode) {
                403 -> "Доступ к потоку запрещён (HTTP 403). Попробуйте обновить ссылку или сменить зеркало."
                404 -> "Видеопоток не найден (HTTP 404). Возможно, ссылка устарела."
                429 -> "Слишком много запросов к серверу (HTTP 429). Повторите позже."
                in 500..599 -> "Ошибка сервера видео (HTTP ${cause.responseCode}). Повторите попытку."
                else -> "Ошибка загрузки видео (HTTP ${cause.responseCode})."
            }
        }
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ->
                "Нет подключения к сети. Проверьте интернет и повторите попытку."
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Превышено время ожидания ответа от сервера."
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                "Сервер вернул ошибку при загрузке видеопотока."
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                if (currentIsLocalFile) {
                    "Локальный файл не найден или был удалён."
                } else {
                    "Видеопоток не найден на сервере."
                }
            PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
                "Нет доступа к файлу для воспроизведения."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                "Не удалось распознать формат видеопотока."
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "Этот формат видео не поддерживается плеером."
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED ->
                "Ошибка аппаратного декодера. Попробуйте другое качество."
            PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED ->
                "Не удалось инициализировать аудиодорожку."
            else ->
                "Не удалось воспроизвести видео: ${error.localizedMessage ?: "неизвестная ошибка"}."
        }
    }

    override fun onCleared() {
        tickerJob?.cancel()
        countdownJob?.cancel()
        nextEpisodeJob?.cancel()
        if (hasPreparedCurrentStream) {
            saveProgressNow()
        }
        _player.value?.let { exo ->
            exo.removeListener(playerListener)
            exo.release()
        }
        _player.value = null
        super.onCleared()
    }

    companion object {
        private const val TICKER_INTERVAL_MS = 500L
        private const val PROGRESS_SAVE_INTERVAL_MS = 15_000L
        private const val NEXT_EPISODE_COUNTDOWN_SECONDS = 5
        private const val SPEED_BOOST = 2.0f
    }
}

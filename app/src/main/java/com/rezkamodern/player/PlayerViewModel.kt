package com.rezkamodern.player

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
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
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.SubtitleStyleSettings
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
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.roundToInt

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

enum class SleepTimerMode(val label: String, val durationMinutes: Int?) {
    OFF("Выкл", null),
    MIN_15("15 мин", 15),
    MIN_30("30 мин", 30),
    MIN_60("60 мин", 60),
    END_OF_EPISODE("До конца серии", null)
}

enum class OrientationMode(val label: String) {
    LANDSCAPE("Альбом"),
    PORTRAIT("Портрет"),
    SENSOR("Авто");

    fun next(): OrientationMode = when (this) {
        LANDSCAPE -> PORTRAIT
        PORTRAIT -> SENSOR
        SENSOR -> LANDSCAPE
    }
}

data class ThumbnailPreviewFrame(
    val bitmap: Bitmap,
    val sourceRect: Rect,
    val timestampMs: Long
)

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
    val statusMessage: String? = null,
    val qualities: List<VideoStream> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val hasNextEpisode: Boolean = false,
    val nextCountdownSec: Int? = null,
    val isLoadingNext: Boolean = false,
    val isSwitchingSource: Boolean = false,
    val isLocalFile: Boolean = false,
    val videoWidth: Int = 16,
    val videoHeight: Int = 9,
    val seekStepSeconds: Int = 10,
    val voices: List<VoiceItem> = emptyList(),
    val currentVoiceId: String = "",
    val currentVoiceName: String = "",
    val currentVoiceCamrip: String = "0",
    val currentVoiceAds: String = "0",
    val currentVoiceDirector: String = "0",
    val seasons: List<SeasonItem> = emptyList(),
    val currentSeason: String? = null,
    val currentEpisode: String? = null,
    val offlinePlaylist: List<OfflineEpisodeRef> = emptyList(),
    val currentOfflineTaskId: String? = null,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepTimerRemainingSec: Int? = null,
    val subtitleStyle: SubtitleStyleSettings = SubtitleStyleSettings(),
    val hasThumbnails: Boolean = false,
    val thumbnailSpriteVersion: Int = 0,
    val orientationMode: OrientationMode = OrientationMode.LANDSCAPE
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
    private var currentVoice: VoiceItem = VoiceItem(id = "", name = "")
    private var currentSeasons: List<SeasonItem> = emptyList()
    private var currentSeason: String? = null
    private var currentEpisode: String? = null
    private var currentNextSeason: String? = null
    private var currentNextEpisode: String? = null
    private var offlinePlaylist: List<OfflineEpisodeRef> = emptyList()
    private var currentOfflineTaskId: String? = null
    private var currentSubtitleLang: String? = null
    private var basePlaybackSpeed: Float = 1.0f
    private var activeBoostSpeed: Float = SPEED_BOOST
    private var isSpeedBoosted: Boolean = false
    private var hasPreparedCurrentStream: Boolean = false
    private var remoteWatchReportedForCurrent: Boolean = false
    private var lastSavedAtMs: Long = 0L

    private var tickerJob: Job? = null
    private var countdownJob: Job? = null
    private var nextEpisodeJob: Job? = null
    private var switchSourceJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var statusMessageJob: Job? = null

    // WebVTT seekbar preview thumbnails state (main-thread owned except IO fetches)
    private var thumbnailVttUrl: String? = null
    private var thumbnailVttAttempted: Boolean = false
    private var thumbnailCues: List<ThumbnailCue> = emptyList()
    private var thumbnailLoadJob: Job? = null
    private val spriteBitmapCache = object : LinkedHashMap<String, Bitmap>(6, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean {
            return size > MAX_CACHED_SPRITES
        }
    }
    private val loadingSpriteUrls = mutableSetOf<String>()
    private val failedSpriteUrls = mutableSetOf<String>()
    private val spriteLoadJobs = mutableListOf<Job>()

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
                    if (_uiState.value.sleepTimerMode == SleepTimerMode.END_OF_EPISODE) {
                        cancelNextEpisodeCountdown()
                        sleepTimerJob?.cancel()
                        sleepTimerJob = null
                        exo.playWhenReady = false
                        exo.pause()
                        _uiState.update {
                            it.copy(
                                sleepTimerMode = SleepTimerMode.OFF,
                                sleepTimerRemainingSec = null
                            )
                        }
                        showStatusMessage("Таймер сна: серия завершена")
                    } else {
                        maybeStartNextEpisodeCountdown()
                    }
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
        currentVoice = resolveInitialVoice(args)
        currentSeasons = args.seasons
        currentSeason = args.season
        currentEpisode = args.episode
        offlinePlaylist = args.offlinePlaylist
        currentOfflineTaskId = if (args.isLocalFile) {
            findCurrentOfflineTaskId(args)
        } else {
            null
        }
        currentSubtitleLang = args.subtitleLang

        val computedNextOnline = if (!args.isLocalFile) {
            computeNextOnlineEpisode(currentSeasons, currentSeason, currentEpisode)
        } else {
            null
        }
        currentNextSeason = computedNextOnline?.first ?: args.nextSeason?.takeIf { it.isNotBlank() }
        currentNextEpisode = computedNextOnline?.second ?: args.nextEpisode?.takeIf { it.isNotBlank() }

        val initialHasNext = if (args.isLocalFile) {
            findNextOfflineEpisode() != null
        } else {
            !currentNextSeason.isNullOrBlank() && !currentNextEpisode.isNullOrBlank()
        }

        thumbnailVttUrl = if (!args.isLocalFile) {
            args.thumbnailsUrl?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }

        _uiState.value = PlayerUiState(
            isBuffering = true,
            positionMs = args.startPositionMs.coerceAtLeast(0L),
            currentQuality = args.quality,
            selectedSubtitleUrl = args.subtitleUrl,
            title = args.filmTitle,
            subtitleHeader = buildSubtitleHeader(args.season, args.episode, currentVoice.name),
            qualities = args.qualities,
            subtitles = args.subtitles,
            hasNextEpisode = initialHasNext,
            isLocalFile = args.isLocalFile,
            voices = args.voices,
            currentVoiceId = currentVoice.id,
            currentVoiceName = currentVoice.name,
            currentVoiceCamrip = currentVoice.isCamrip,
            currentVoiceAds = currentVoice.isAds,
            currentVoiceDirector = currentVoice.isDirector,
            seasons = currentSeasons,
            currentSeason = currentSeason,
            currentEpisode = currentEpisode,
            offlinePlaylist = offlinePlaylist,
            currentOfflineTaskId = currentOfflineTaskId,
            hasThumbnails = thumbnailVttUrl != null
        )

        viewModelScope.launch {
            if (PlayerDepsHolder.isHttpClientReady) {
                okHttpClient = runCatching { PlayerDepsHolder.httpClientProvider() }
                    .getOrElse { OkHttpClient() }
            }
            if (PlayerDepsHolder.isSeekStepSecondsReady) {
                val step = withContext(Dispatchers.IO) {
                    try {
                        PlayerDepsHolder.seekStepSecondsProvider().coerceIn(5, 30)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        10
                    }
                }
                _uiState.update { it.copy(seekStepSeconds = step) }
            }
            if (PlayerDepsHolder.isSubtitleStyleReady) {
                val style = withContext(Dispatchers.IO) {
                    try {
                        PlayerDepsHolder.subtitleStyleProvider()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        SubtitleStyleSettings()
                    }
                }
                _uiState.update { it.copy(subtitleStyle = style) }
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

    private fun resolveInitialVoice(args: PlayerLaunchArgs): VoiceItem {
        val exact = args.voices.firstOrNull {
            it.id == args.voiceId &&
                it.isCamrip == args.voiceCamrip &&
                it.isAds == args.voiceAds &&
                it.isDirector == args.voiceDirector
        }
        val byId = exact ?: args.voices.firstOrNull { it.id == args.voiceId }
        return byId ?: VoiceItem(
            id = args.voiceId,
            name = args.voiceName,
            isCamrip = args.voiceCamrip,
            isAds = args.voiceAds,
            isDirector = args.voiceDirector
        )
    }

    private fun findCurrentOfflineTaskId(args: PlayerLaunchArgs): String? {
        if (args.offlinePlaylist.isEmpty()) return null
        val byUri = args.offlinePlaylist.firstOrNull { it.localUri == args.streamUrl }
        if (byUri != null) return byUri.taskId
        val byMeta = args.offlinePlaylist.firstOrNull {
            it.season == args.season && it.episode == args.episode && it.voiceId == args.voiceId
        }
        return byMeta?.taskId ?: args.offlinePlaylist.firstOrNull {
            it.season == args.season && it.episode == args.episode
        }?.taskId
    }

    private fun findNextOfflineEpisode(): OfflineEpisodeRef? {
        if (offlinePlaylist.isEmpty()) return null
        val currentIdx = when {
            !currentOfflineTaskId.isNullOrBlank() ->
                offlinePlaylist.indexOfFirst { it.taskId == currentOfflineTaskId }
            else -> -1
        }.let { idx ->
            if (idx >= 0) {
                idx
            } else {
                offlinePlaylist.indexOfFirst {
                    it.localUri == currentStreamUrl ||
                        (it.season == currentSeason && it.episode == currentEpisode && it.voiceId == currentVoice.id)
                }
            }
        }
        return if (currentIdx >= 0 && currentIdx + 1 < offlinePlaylist.size) {
            offlinePlaylist[currentIdx + 1]
        } else {
            null
        }
    }

    private fun computeNextOnlineEpisode(
        seasons: List<SeasonItem>,
        seasonId: String?,
        episodeId: String?
    ): Pair<String, String>? {
        if (seasons.isEmpty() || seasonId.isNullOrBlank() || episodeId.isNullOrBlank()) return null
        val sIdx = seasons.indexOfFirst { it.seasonId == seasonId }
        if (sIdx < 0) return null
        val season = seasons[sIdx]
        val eIdx = season.episodes.indexOfFirst { it.episodeId == episodeId }
        if (eIdx < 0) return null
        if (eIdx + 1 < season.episodes.size) {
            return season.seasonId to season.episodes[eIdx + 1].episodeId
        }
        for (nextIdx in (sIdx + 1) until seasons.size) {
            val nextSeason = seasons[nextIdx]
            val firstEp = nextSeason.episodes.firstOrNull()
            if (firstEp != null) {
                return nextSeason.seasonId to firstEp.episodeId
            }
        }
        return null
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
        exo.playbackParameters = PlaybackParameters(if (isSpeedBoosted) activeBoostSpeed else basePlaybackSpeed)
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
        val subIsLocal = subtitleUrl.startsWith("file://") ||
            subtitleUrl.startsWith("content://") ||
            subtitleUrl.startsWith("/")
        val subUri = parseMediaUri(subtitleUrl, subIsLocal || isLocalFile)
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
        val snapped = (speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED) * 20f).roundToInt() / 20f
        basePlaybackSpeed = snapped
        isSpeedBoosted = false
        activeBoostSpeed = SPEED_BOOST
        _player.value?.playbackParameters = PlaybackParameters(snapped)
        _uiState.update { it.copy(playbackSpeed = snapped) }
    }

    fun startSpeedBoost() {
        if (isSpeedBoosted) return
        val exo = _player.value ?: return
        if (!exo.isPlaying) return
        isSpeedBoosted = true
        activeBoostSpeed = SPEED_BOOST
        exo.playbackParameters = PlaybackParameters(activeBoostSpeed)
        _uiState.update { it.copy(playbackSpeed = activeBoostSpeed) }
    }

    fun updateSpeedBoost(speed: Float) {
        if (!isSpeedBoosted) return
        val clamped = speed.coerceIn(MIN_BOOST_SPEED, MAX_BOOST_SPEED)
        if (abs(clamped - activeBoostSpeed) < 0.001f) return
        activeBoostSpeed = clamped
        _player.value?.playbackParameters = PlaybackParameters(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
    }

    fun endSpeedBoost() {
        if (!isSpeedBoosted) return
        isSpeedBoosted = false
        activeBoostSpeed = SPEED_BOOST
        _player.value?.playbackParameters = PlaybackParameters(basePlaybackSpeed)
        _uiState.update { it.copy(playbackSpeed = basePlaybackSpeed) }
    }

    fun cycleResizeMode() {
        _uiState.update { it.copy(resizeMode = it.resizeMode.next()) }
    }

    fun cycleOrientationMode(): OrientationMode {
        val nextMode = _uiState.value.orientationMode.next()
        _uiState.update { it.copy(orientationMode = nextMode) }
        showStatusMessage("Ориентация: ${nextMode.label}")
        return nextMode
    }

    fun setSleepTimer(mode: SleepTimerMode) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null

        val durationMinutes = mode.durationMinutes
        _uiState.update {
            it.copy(
                sleepTimerMode = mode,
                sleepTimerRemainingSec = durationMinutes?.times(60)
            )
        }

        when (mode) {
            SleepTimerMode.OFF -> {
                showStatusMessage("Таймер сна выключен")
            }
            SleepTimerMode.END_OF_EPISODE -> {
                showStatusMessage("Пауза в конце серии")
            }
            SleepTimerMode.MIN_15, SleepTimerMode.MIN_30, SleepTimerMode.MIN_60 -> {
                val totalSec = (durationMinutes ?: 0) * 60
                showStatusMessage("Таймер сна: ${mode.label}")
                sleepTimerJob = viewModelScope.launch {
                    var remaining = totalSec
                    while (remaining > 0 && isActive) {
                        delay(1_000L)
                        remaining--
                        _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
                    }
                    if (isActive && remaining <= 0) {
                        cancelNextEpisodeCountdown()
                        pause()
                        saveProgressNow()
                        _uiState.update {
                            it.copy(
                                sleepTimerMode = SleepTimerMode.OFF,
                                sleepTimerRemainingSec = null
                            )
                        }
                        showStatusMessage("Таймер сна: воспроизведение на паузе")
                    }
                }
            }
        }
    }

    fun updateSubtitleStyle(
        textScale: Float = _uiState.value.subtitleStyle.textScale,
        bgOpacity: Float = _uiState.value.subtitleStyle.bgOpacity
    ) {
        val updated = _uiState.value.subtitleStyle.copy(
            textScale = textScale.coerceIn(0.7f, 1.6f),
            bgOpacity = bgOpacity.coerceIn(0f, 1f)
        )
        _uiState.update { it.copy(subtitleStyle = updated) }
        if (PlayerDepsHolder.isSaveSubtitleStyleReady) {
            persistScope.launch {
                try {
                    PlayerDepsHolder.saveSubtitleStyle(updated)
                } catch (_: Throwable) {
                    // Best-effort persistence
                }
            }
        }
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

    fun switchVoice(voice: VoiceItem) {
        val args = launchArgs ?: return
        if (currentIsLocalFile) return
        if (isSameVoice(voice, currentVoice)) return

        val isSeries = !currentSeason.isNullOrBlank() ||
            !currentEpisode.isNullOrBlank() ||
            currentSeasons.isNotEmpty()
        if (isSeries && !PlayerDepsHolder.isFetchNextEpisodeReady) return
        if (!isSeries && !PlayerDepsHolder.isFetchMovieStreamsReady) return

        cancelNextEpisodeCountdown()
        saveProgressNow()

        val exo = _player.value
        val keepPosition = (exo?.currentPosition ?: _uiState.value.positionMs).coerceAtLeast(0L)
        val keepPlayWhenReady = exo?.playWhenReady ?: true

        nextEpisodeJob?.cancel()
        switchSourceJob?.cancel()
        switchSourceJob = viewModelScope.launch {
            _uiState.update { it.copy(isSwitchingSource = true) }

            var resolvedSeasons = currentSeasons
            var targetSeason = currentSeason
            var targetEpisode = currentEpisode
            var episodeChanged = false

            if (isSeries && PlayerDepsHolder.isFetchSeasonsReady) {
                val seasonsResult = withContext(Dispatchers.IO) {
                    try {
                        PlayerDepsHolder.fetchSeasons(args.filmId, voice)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        Result.failure(t)
                    }
                }
                seasonsResult.onSuccess { fetched ->
                    if (fetched.isNotEmpty()) {
                        resolvedSeasons = fetched
                        val hasExact = !targetSeason.isNullOrBlank() &&
                            !targetEpisode.isNullOrBlank() &&
                            fetched.any { s ->
                                s.seasonId == targetSeason && s.episodes.any { it.episodeId == targetEpisode }
                            }
                        if (!hasExact) {
                            val sameSeason = fetched.firstOrNull {
                                it.seasonId == targetSeason && it.episodes.isNotEmpty()
                            }
                            val fallbackSeason = sameSeason ?: fetched.firstOrNull { it.episodes.isNotEmpty() }
                            if (fallbackSeason != null) {
                                targetSeason = fallbackSeason.seasonId
                                targetEpisode = fallbackSeason.episodes.first().episodeId
                                episodeChanged = true
                            }
                        }
                    }
                }
            }

            val bundleResult = withContext(Dispatchers.IO) {
                try {
                    if (isSeries && !targetSeason.isNullOrBlank() && !targetEpisode.isNullOrBlank()) {
                        PlayerDepsHolder.fetchNextEpisode(args.filmId, voice, targetSeason!!, targetEpisode!!)
                    } else if (PlayerDepsHolder.isFetchMovieStreamsReady) {
                        PlayerDepsHolder.fetchMovieStreams(args.filmId, voice)
                    } else {
                        Result.failure(IllegalStateException("Источник озвучки недоступен"))
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Result.failure(t)
                }
            }

            bundleResult.onSuccess { bundle ->
                val chosenStream = pickBestStream(bundle.streams, _uiState.value.currentQuality)
                val targetUrl = chosenStream?.bestPlayUrl
                if (chosenStream == null || targetUrl.isNullOrBlank()) {
                    _uiState.update { it.copy(isSwitchingSource = false) }
                    showStatusMessage("Поток для озвучки «${voice.name}» недоступен")
                    return@onSuccess
                }

                val matchedSubtitle = currentSubtitleLang?.let { prevLang ->
                    bundle.subtitles.firstOrNull { it.lang.equals(prevLang, ignoreCase = true) }
                }

                currentVoice = voice
                currentSeasons = resolvedSeasons
                currentSeason = if (isSeries) targetSeason else null
                currentEpisode = if (isSeries) targetEpisode else null
                val nextOnline = if (isSeries) {
                    computeNextOnlineEpisode(currentSeasons, currentSeason, currentEpisode)
                } else {
                    null
                }
                currentNextSeason = nextOnline?.first
                currentNextEpisode = nextOnline?.second
                currentStreamUrl = targetUrl
                currentIsHls = (chosenStream.hlsUrl != null && chosenStream.bestPlayUrl == chosenStream.hlsUrl) ||
                    targetUrl.contains(".m3u8", ignoreCase = true)
                currentIsLocalFile = false
                currentSubtitleLang = matchedSubtitle?.lang
                remoteWatchReportedForCurrent = false
                setThumbnailsUrl(bundle.thumbnailsUrl)

                val resumeAt = if (episodeChanged) 0L else keepPosition
                _uiState.update {
                    it.copy(
                        isSwitchingSource = false,
                        isBuffering = true,
                        positionMs = resumeAt,
                        currentQuality = chosenStream.quality,
                        qualities = bundle.streams,
                        subtitles = bundle.subtitles,
                        selectedSubtitleUrl = matchedSubtitle?.url,
                        currentVoiceId = voice.id,
                        currentVoiceName = voice.name,
                        currentVoiceCamrip = voice.isCamrip,
                        currentVoiceAds = voice.isAds,
                        currentVoiceDirector = voice.isDirector,
                        seasons = currentSeasons,
                        currentSeason = currentSeason,
                        currentEpisode = currentEpisode,
                        subtitleHeader = buildSubtitleHeader(currentSeason, currentEpisode, voice.name),
                        hasNextEpisode = nextOnline != null,
                        nextCountdownSec = null,
                        errorMessage = null,
                        isLocalFile = false,
                        hasThumbnails = thumbnailVttUrl != null
                    )
                }

                createAndPreparePlayer(startPositionMs = resumeAt, playWhenReady = keepPlayWhenReady)
                showStatusMessage(
                    if (episodeChanged) {
                        "Озвучка: ${voice.name} (Сезон $currentSeason, Серия $currentEpisode)"
                    } else {
                        "Озвучка: ${voice.name}"
                    }
                )
            }.onFailure { err ->
                _uiState.update { it.copy(isSwitchingSource = false) }
                showStatusMessage(
                    "Не удалось сменить озвучку: ${err.localizedMessage ?: "ошибка сети"}"
                )
            }
        }
    }

    fun selectOnlineEpisode(seasonId: String, episodeId: String) {
        if (currentIsLocalFile) return
        if (seasonId == currentSeason && episodeId == currentEpisode) return
        loadOnlineEpisode(
            targetSeason = seasonId,
            targetEpisode = episodeId,
            fatalOnError = false,
            forceCompletedPrevSave = false
        )
    }

    fun selectOfflineEpisode(ref: OfflineEpisodeRef) {
        if (ref.taskId == currentOfflineTaskId && ref.localUri == currentStreamUrl) return
        switchToOfflineEpisode(ref, forceCompletedPrevSave = false)
    }

    private fun switchToOfflineEpisode(
        ref: OfflineEpisodeRef,
        forceCompletedPrevSave: Boolean
    ) {
        cancelNextEpisodeCountdown()
        nextEpisodeJob?.cancel()
        switchSourceJob?.cancel()
        saveProgressNow(forceCompletedPosition = forceCompletedPrevSave)

        currentOfflineTaskId = ref.taskId
        currentSeason = ref.season
        currentEpisode = ref.episode
        currentVoice = VoiceItem(id = ref.voiceId, name = ref.voiceName)
        currentNextSeason = null
        currentNextEpisode = null
        currentStreamUrl = ref.localUri
        currentIsHls = ref.isHls || ref.localUri.contains(".m3u8", ignoreCase = true)
        currentIsLocalFile = true
        currentSubtitleLang = ref.subtitleLang
        remoteWatchReportedForCurrent = false
        setThumbnailsUrl(null)

        val offlineSubtitles = if (!ref.subtitleLocalPath.isNullOrBlank()) {
            listOf(
                SubtitleTrack(
                    lang = ref.subtitleLang?.takeIf { it.isNotBlank() } ?: "Субтитры",
                    url = ref.subtitleLocalPath
                )
            )
        } else {
            emptyList()
        }
        val hasNext = findNextOfflineEpisode() != null

        _uiState.update {
            it.copy(
                isLoadingNext = false,
                isSwitchingSource = false,
                isBuffering = true,
                positionMs = 0L,
                durationMs = 0L,
                bufferedMs = 0L,
                currentQuality = ref.quality,
                qualities = emptyList(),
                subtitles = offlineSubtitles,
                selectedSubtitleUrl = ref.subtitleLocalPath,
                currentVoiceId = ref.voiceId,
                currentVoiceName = ref.voiceName,
                currentVoiceCamrip = "0",
                currentVoiceAds = "0",
                currentVoiceDirector = "0",
                currentSeason = ref.season,
                currentEpisode = ref.episode,
                currentOfflineTaskId = ref.taskId,
                subtitleHeader = buildSubtitleHeader(ref.season, ref.episode, ref.voiceName),
                hasNextEpisode = hasNext,
                nextCountdownSec = null,
                errorMessage = null,
                isLocalFile = true,
                hasThumbnails = false
            )
        }

        createAndPreparePlayer(startPositionMs = 0L, playWhenReady = true)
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
        val canAdvance = if (currentIsLocalFile) {
            findNextOfflineEpisode() != null
        } else {
            !currentNextSeason.isNullOrBlank() &&
                !currentNextEpisode.isNullOrBlank() &&
                PlayerDepsHolder.isFetchNextEpisodeReady
        }
        if (!canAdvance || _uiState.value.isLoadingNext) return
        if (!PlayerDepsHolder.isAutoPlayNextReady) return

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
        if (currentIsLocalFile) {
            val nextRef = findNextOfflineEpisode() ?: return
            switchToOfflineEpisode(nextRef, forceCompletedPrevSave = true)
            return
        }
        val targetSeason = currentNextSeason ?: return
        val targetEpisode = currentNextEpisode ?: return
        loadOnlineEpisode(
            targetSeason = targetSeason,
            targetEpisode = targetEpisode,
            fatalOnError = true,
            forceCompletedPrevSave = true
        )
    }

    private fun loadOnlineEpisode(
        targetSeason: String,
        targetEpisode: String,
        fatalOnError: Boolean,
        forceCompletedPrevSave: Boolean
    ) {
        val args = launchArgs ?: return
        if (_uiState.value.isLoadingNext) return
        if (!PlayerDepsHolder.isFetchNextEpisodeReady) return

        cancelNextEpisodeCountdown()
        saveProgressNow(forceCompletedPosition = forceCompletedPrevSave)

        switchSourceJob?.cancel()
        nextEpisodeJob?.cancel()
        val voiceSnapshot = currentVoice
        nextEpisodeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingNext = true,
                    errorMessage = if (fatalOnError) null else it.errorMessage
                )
            }
            val result = withContext(Dispatchers.IO) {
                try {
                    PlayerDepsHolder.fetchNextEpisode(args.filmId, voiceSnapshot, targetSeason, targetEpisode)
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
                            errorMessage = if (fatalOnError) {
                                "Поток для следующей серии недоступен."
                            } else {
                                it.errorMessage
                            }
                        )
                    }
                    if (!fatalOnError) {
                        showStatusMessage("Поток для выбранной серии недоступен")
                    }
                    return@onSuccess
                }

                val matchedSubtitle = currentSubtitleLang?.let { prevLang ->
                    bundle.subtitles.firstOrNull { it.lang.equals(prevLang, ignoreCase = true) }
                }

                currentSeason = targetSeason
                currentEpisode = targetEpisode
                val nextOnline = computeNextOnlineEpisode(currentSeasons, currentSeason, currentEpisode)
                currentNextSeason = nextOnline?.first
                currentNextEpisode = nextOnline?.second
                currentStreamUrl = targetUrl
                currentIsHls = (chosenStream.hlsUrl != null && chosenStream.bestPlayUrl == chosenStream.hlsUrl) ||
                    targetUrl.contains(".m3u8", ignoreCase = true)
                currentIsLocalFile = false
                currentSubtitleLang = matchedSubtitle?.lang
                remoteWatchReportedForCurrent = false
                setThumbnailsUrl(bundle.thumbnailsUrl)

                _uiState.update {
                    it.copy(
                        isLoadingNext = false,
                        isSwitchingSource = false,
                        isBuffering = true,
                        positionMs = 0L,
                        durationMs = 0L,
                        bufferedMs = 0L,
                        currentQuality = chosenStream.quality,
                        qualities = bundle.streams,
                        subtitles = bundle.subtitles,
                        selectedSubtitleUrl = matchedSubtitle?.url,
                        currentSeason = targetSeason,
                        currentEpisode = targetEpisode,
                        subtitleHeader = buildSubtitleHeader(targetSeason, targetEpisode, voiceSnapshot.name),
                        hasNextEpisode = nextOnline != null,
                        nextCountdownSec = null,
                        errorMessage = null,
                        isLocalFile = false,
                        hasThumbnails = thumbnailVttUrl != null
                    )
                }

                createAndPreparePlayer(startPositionMs = 0L, playWhenReady = true)
            }.onFailure { err ->
                val msg = "Не удалось загрузить серию: ${err.localizedMessage ?: "ошибка сети"}"
                _uiState.update {
                    it.copy(
                        isLoadingNext = false,
                        errorMessage = if (fatalOnError) msg else it.errorMessage
                    )
                }
                if (!fatalOnError) {
                    showStatusMessage(msg)
                }
            }
        }
    }

    // --- WebVTT Thumbnail Sprite Previews ---

    fun ensureThumbnailsLoaded() {
        val url = thumbnailVttUrl ?: return
        if (currentIsLocalFile || thumbnailVttAttempted || thumbnailLoadJob?.isActive == true) return
        thumbnailVttAttempted = true
        val headersSnapshot = requestHeaders
        thumbnailLoadJob = viewModelScope.launch {
            val cues = withContext(Dispatchers.IO) {
                try {
                    val vttText = fetchBoundedBytes(url, headersSnapshot, MAX_VTT_BYTES)
                        ?.toString(Charsets.UTF_8)
                        ?: return@withContext emptyList()
                    ThumbnailSpriteParser.parse(vttText, url)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            if (url != thumbnailVttUrl) return@launch
            thumbnailCues = cues
            if (cues.isNotEmpty()) {
                _uiState.update { it.copy(thumbnailSpriteVersion = it.thumbnailSpriteVersion + 1) }
            } else {
                _uiState.update { it.copy(hasThumbnails = false) }
            }
        }
    }

    fun findThumbnailPreview(positionMs: Long): ThumbnailPreviewFrame? {
        if (currentIsLocalFile || thumbnailVttUrl == null) return null
        if (thumbnailCues.isEmpty()) {
            ensureThumbnailsLoaded()
            return null
        }
        val cue = ThumbnailSpriteParser.findCue(thumbnailCues, positionMs) ?: return null
        val bitmap = spriteBitmapCache[cue.imageUrl]
        if (bitmap == null) {
            loadSpriteBitmap(cue.imageUrl)
            return null
        }
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        val rect = if (cue.width > 0 && cue.height > 0) {
            val left = cue.x.coerceIn(0, (bitmap.width - 1).coerceAtLeast(0))
            val top = cue.y.coerceIn(0, (bitmap.height - 1).coerceAtLeast(0))
            val right = (cue.x + cue.width).coerceIn(left + 1, bitmap.width)
            val bottom = (cue.y + cue.height).coerceIn(top + 1, bitmap.height)
            Rect(left, top, right, bottom)
        } else {
            Rect(0, 0, bitmap.width, bitmap.height)
        }
        return ThumbnailPreviewFrame(
            bitmap = bitmap,
            sourceRect = rect,
            timestampMs = positionMs
        )
    }

    private fun loadSpriteBitmap(spriteUrl: String) {
        if (spriteUrl in loadingSpriteUrls || spriteUrl in failedSpriteUrls) return
        val expectedVttUrl = thumbnailVttUrl ?: return
        loadingSpriteUrls.add(spriteUrl)
        val headersSnapshot = requestHeaders
        lateinit var job: Job
        job = viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                try {
                    val bytes = fetchBoundedBytes(spriteUrl, headersSnapshot, MAX_SPRITE_BYTES)
                        ?: return@withContext null
                    val options = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            }
            loadingSpriteUrls.remove(spriteUrl)
            spriteLoadJobs.remove(job)
            if (expectedVttUrl != thumbnailVttUrl) {
                return@launch
            }
            if (decoded != null) {
                spriteBitmapCache[spriteUrl] = decoded
                _uiState.update { it.copy(thumbnailSpriteVersion = it.thumbnailSpriteVersion + 1) }
            } else {
                failedSpriteUrls.add(spriteUrl)
            }
        }
        spriteLoadJobs.add(job)
    }

    private fun fetchBoundedBytes(
        url: String,
        headers: Map<String, String>,
        maxBytes: Int
    ): ByteArray? {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (key, value) ->
            if (value.isNotBlank() && !key.equals("Range", ignoreCase = true)) {
                reqBuilder.header(key, value)
            }
        }
        okHttpClient.newCall(reqBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            val declaredLength = body.contentLength()
            if (declaredLength > maxBytes.toLong()) return null
            return readStreamBounded(body.byteStream(), maxBytes)
        }
    }

    private fun readStreamBounded(stream: InputStream, maxBytes: Int): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            output.write(buffer, 0, read)
        }
        return if (total > 0) output.toByteArray() else null
    }

    private fun setThumbnailsUrl(newUrl: String?) {
        val clean = if (currentIsLocalFile) null else newUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == thumbnailVttUrl) return
        clearThumbnailsState()
        thumbnailVttUrl = clean
        _uiState.update {
            it.copy(
                hasThumbnails = clean != null,
                thumbnailSpriteVersion = it.thumbnailSpriteVersion + 1
            )
        }
    }

    private fun clearThumbnailsState() {
        thumbnailLoadJob?.cancel()
        thumbnailLoadJob = null
        spriteLoadJobs.forEach { it.cancel() }
        spriteLoadJobs.clear()
        thumbnailVttAttempted = false
        thumbnailCues = emptyList()
        loadingSpriteUrls.clear()
        failedSpriteUrls.clear()
        spriteBitmapCache.clear()
    }

    private fun showStatusMessage(message: String) {
        statusMessageJob?.cancel()
        _uiState.update { it.copy(statusMessage = message) }
        statusMessageJob = viewModelScope.launch {
            delay(2_600L)
            _uiState.update {
                if (it.statusMessage == message) it.copy(statusMessage = null) else it
            }
        }
    }

    private fun isSameVoice(a: VoiceItem, b: VoiceItem): Boolean {
        return a.id == b.id &&
            a.isCamrip == b.isCamrip &&
            a.isAds == b.isAds &&
            a.isDirector == b.isDirector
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

        val voiceIdSnapshot = currentVoice.id
        val seasonSnapshot = currentSeason
        val episodeSnapshot = currentEpisode
        viewModelScope.launch(Dispatchers.IO) {
            try {
                PlayerDepsHolder.saveRemoteWatch(args.filmId, voiceIdSnapshot, seasonSnapshot, episodeSnapshot)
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
        val voiceSnapshot = currentVoice
        val key = buildProgressKey(args.filmId, voiceSnapshot.id, currentSeason, currentEpisode)
        val progress = WatchProgressInfo(
            key = key,
            filmId = args.filmId,
            filmUrl = args.filmUrl,
            filmTitle = args.filmTitle,
            posterUrl = args.posterUrl,
            voiceId = voiceSnapshot.id,
            voiceName = voiceSnapshot.name,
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
        switchSourceJob?.cancel()
        sleepTimerJob?.cancel()
        statusMessageJob?.cancel()
        clearThumbnailsState()
        thumbnailVttUrl = null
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
        private const val MIN_PLAYBACK_SPEED = 0.5f
        private const val MAX_PLAYBACK_SPEED = 2.5f
        private const val MIN_BOOST_SPEED = 1.25f
        private const val MAX_BOOST_SPEED = 3.0f
        private const val MAX_CACHED_SPRITES = 4
        private const val MAX_VTT_BYTES = 2 * 1024 * 1024
        private const val MAX_SPRITE_BYTES = 12 * 1024 * 1024
    }
}

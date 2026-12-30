package com.rezkamodern.player

import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.StreamBundle
import com.rezkamodern.domain.model.SubtitleStyleSettings
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchProgressInfo
import okhttp3.OkHttpClient

object PlayerDepsHolder {
    lateinit var httpClientProvider: () -> OkHttpClient
    lateinit var headersProvider: suspend () -> Map<String, String>
    lateinit var saveProgress: suspend (WatchProgressInfo) -> Unit
    lateinit var fetchNextEpisode: suspend (Int, VoiceItem, String, String) -> Result<StreamBundle>
    lateinit var saveRemoteWatch: suspend (Int, String, String?, String?) -> Unit
    lateinit var autoPlayNextProvider: suspend () -> Boolean
    lateinit var fetchSeasons: suspend (Int, VoiceItem) -> Result<List<SeasonItem>>
    lateinit var fetchMovieStreams: suspend (Int, VoiceItem) -> Result<StreamBundle>
    lateinit var seekStepSecondsProvider: suspend () -> Int
    lateinit var subtitleStyleProvider: suspend () -> SubtitleStyleSettings
    lateinit var saveSubtitleStyle: suspend (SubtitleStyleSettings) -> Unit

    val isHttpClientReady: Boolean
        get() = ::httpClientProvider.isInitialized

    val isHeadersReady: Boolean
        get() = ::headersProvider.isInitialized

    val isSaveProgressReady: Boolean
        get() = ::saveProgress.isInitialized

    val isFetchNextEpisodeReady: Boolean
        get() = ::fetchNextEpisode.isInitialized

    val isSaveRemoteWatchReady: Boolean
        get() = ::saveRemoteWatch.isInitialized

    val isAutoPlayNextReady: Boolean
        get() = ::autoPlayNextProvider.isInitialized

    val isFetchSeasonsReady: Boolean
        get() = ::fetchSeasons.isInitialized

    val isFetchMovieStreamsReady: Boolean
        get() = ::fetchMovieStreams.isInitialized

    val isSeekStepSecondsReady: Boolean
        get() = ::seekStepSecondsProvider.isInitialized

    val isSubtitleStyleReady: Boolean
        get() = ::subtitleStyleProvider.isInitialized

    val isSaveSubtitleStyleReady: Boolean
        get() = ::saveSubtitleStyle.isInitialized
}

package com.rezkamodern.player

import com.rezkamodern.domain.model.StreamBundle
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
}

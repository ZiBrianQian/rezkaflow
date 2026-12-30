package com.rezkamodern

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.rezkamodern.data.download.DownloadDepsHolder
import com.rezkamodern.di.AppContainer
import com.rezkamodern.domain.model.SubtitleStyleSettings
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.player.PlayerDepsHolder
import com.rezkamodern.ui.navigation.pickPreferredStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RezkaApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)

        DownloadDepsHolder.httpClientProvider = { container.downloadHttpClient }
        DownloadDepsHolder.appSettingsProvider = { container.appSettings }
        DownloadDepsHolder.databaseProvider = { container.database }
        DownloadDepsHolder.refreshStreamUrlProvider = { task ->
            try {
                val voice = VoiceItem(id = task.voiceId, name = task.voiceName)
                val bundleResult = if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
                    container.repository.getEpisodeStreams(task.filmId, voice, task.season, task.episode)
                } else {
                    container.repository.getMovieStreams(task.filmId, voice)
                }
                val bundle = bundleResult.getOrNull()
                bundle?.let { pickPreferredStream(it.streams, task.quality)?.bestDownloadUrl }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }

        appScope.launch {
            container.downloadFacade.reconcileOnProcessStart()
        }

        PlayerDepsHolder.httpClientProvider = { container.httpClient }
        PlayerDepsHolder.headersProvider = { container.repository.getRequestHeaders() }
        PlayerDepsHolder.saveProgress = { progress ->
            container.downloadFacade.saveWatchProgress(progress)
        }
        PlayerDepsHolder.fetchNextEpisode = { filmId, voice, season, episode ->
            container.repository.getEpisodeStreams(filmId, voice, season, episode)
        }
        PlayerDepsHolder.saveRemoteWatch = { filmId, voiceId, season, episode ->
            container.repository.saveWatchPositionRemote(filmId, voiceId, season, episode)
        }
        PlayerDepsHolder.autoPlayNextProvider = {
            container.appSettings.getCurrent().autoPlayNextEpisode
        }
        PlayerDepsHolder.fetchSeasons = { filmId, voice ->
            container.repository.getSeasons(filmId, voice)
        }
        PlayerDepsHolder.fetchMovieStreams = { filmId, voice ->
            container.repository.getMovieStreams(filmId, voice)
        }
        PlayerDepsHolder.seekStepSecondsProvider = {
            container.appSettings.getCurrent().seekStepSeconds
        }
        PlayerDepsHolder.subtitleStyleProvider = {
            val s = container.appSettings.getCurrent()
            SubtitleStyleSettings(
                textScale = s.subtitleTextScale,
                bgOpacity = s.subtitleBgOpacity
            )
        }
        PlayerDepsHolder.saveSubtitleStyle = { style ->
            container.appSettings.setSubtitleTextScale(style.textScale)
            container.appSettings.setSubtitleBgOpacity(style.bgOpacity)
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { container.httpClient }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(120L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}

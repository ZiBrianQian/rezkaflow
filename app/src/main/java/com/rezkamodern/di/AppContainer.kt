package com.rezkamodern.di

import android.content.Context
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.local.AppDatabase
import com.rezkamodern.data.network.HttpClientFactory
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.data.update.AppUpdater
import com.rezkamodern.domain.model.FilmItem
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

class FilmPreviewCache {
    private val cache = ConcurrentHashMap<String, FilmItem>()

    fun put(film: FilmItem) {
        val trimmed = film.url.trim()
        if (trimmed.isNotEmpty()) {
            cache[trimmed] = film
        }
        val normalized = normalizeUrlKey(trimmed)
        if (normalized.isNotEmpty()) {
            cache[normalized] = film
        }
    }

    fun get(url: String): FilmItem? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return null
        cache[trimmed]?.let { return it }
        val normalized = normalizeUrlKey(trimmed)
        return if (normalized.isNotEmpty()) cache[normalized] else null
    }

    internal fun normalizeUrlKey(raw: String): String {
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
}

class AppContainer(context: Context) {
    private val appContext: Context = context.applicationContext

    val appSettings: AppSettings by lazy { AppSettings(appContext) }
    val httpClient: OkHttpClient by lazy { HttpClientFactory.create(appContext, appSettings) }
    val downloadHttpClient: OkHttpClient by lazy { HttpClientFactory.createDownloadClient() }
    val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    val repository: RezkaRepository by lazy { RezkaRepository(httpClient, appSettings) }
    val downloadFacade: DownloadManagerFacade by lazy {
        DownloadManagerFacade(appContext, database, appSettings)
    }
    val appUpdater: AppUpdater by lazy { AppUpdater(downloadHttpClient) }
    val previewCache: FilmPreviewCache = FilmPreviewCache()
}

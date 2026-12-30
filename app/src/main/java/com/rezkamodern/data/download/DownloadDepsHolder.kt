package com.rezkamodern.data.download

import com.rezkamodern.data.local.AppDatabase
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.domain.model.DownloadTaskInfo
import okhttp3.OkHttpClient

/**
 * Process-scoped dependency bridge initialized in RezkaApp.onCreate()
 * so WorkManager workers can obtain shared singletons without circular deps.
 */
object DownloadDepsHolder {
    lateinit var httpClientProvider: () -> OkHttpClient
    lateinit var appSettingsProvider: () -> AppSettings
    lateinit var databaseProvider: () -> AppDatabase
    var refreshStreamUrlProvider: (suspend (DownloadTaskInfo) -> String?)? = null
}

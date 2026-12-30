package com.rezkamodern.di

import android.content.Context
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.data.local.AppDatabase
import com.rezkamodern.data.network.HttpClientFactory
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.repository.RezkaRepository
import com.rezkamodern.data.update.AppUpdater
import okhttp3.OkHttpClient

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
}

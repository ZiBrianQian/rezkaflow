package com.rezkamodern.data.network

import android.content.Context
import com.rezkamodern.data.prefs.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.File
import java.util.concurrent.TimeUnit

object HttpClientFactory {

    const val APP_HEADER_NAME = "X-Hdrezka-Android-App"
    const val APP_HEADER_VALUE = "1"
    const val APP_VERSION_HEADER_NAME = "X-Hdrezka-Android-App-Version"
    const val APP_VERSION_HEADER_VALUE = "2.2.5"

    private const val CACHE_DIR_NAME = "http_cache"
    private const val CACHE_MAX_BYTES = 25L * 1024L * 1024L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var cachedUserAgent: String = AppSettings.DEFAULT_USER_AGENT

    fun create(context: Context, appSettings: AppSettings): OkHttpClient {
        scope.launch {
            appSettings.settingsFlow
                .map { it.userAgent }
                .distinctUntilChanged()
                .collect { userAgent ->
                    cachedUserAgent = userAgent.ifBlank { AppSettings.DEFAULT_USER_AGENT }
                }
        }

        val cacheDir = File(context.cacheDir, CACHE_DIR_NAME)

        return OkHttpClient.Builder()
            .cache(Cache(cacheDir, CACHE_MAX_BYTES))
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()

                if (original.header(APP_HEADER_NAME) == null) {
                    builder.header(APP_HEADER_NAME, APP_HEADER_VALUE)
                }
                if (original.header(APP_VERSION_HEADER_NAME) == null) {
                    builder.header(APP_VERSION_HEADER_NAME, APP_VERSION_HEADER_VALUE)
                }
                if (original.header("User-Agent").isNullOrBlank()) {
                    builder.header("User-Agent", cachedUserAgent)
                }

                chain.proceed(builder.build())
            }
            .build()
    }

    fun createDownloadClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

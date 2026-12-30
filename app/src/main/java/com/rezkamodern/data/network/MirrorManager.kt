package com.rezkamodern.data.network

import com.rezkamodern.domain.model.MirrorPingResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object MirrorManager {

    private const val PING_TIMEOUT_SECONDS = 5L
    private const val DEFAULT_MIRROR = "https://hdrezka.ag/"

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return DEFAULT_MIRROR

        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> "https://$trimmed"
        }

        return withScheme.trimEnd('/') + "/"
    }

    suspend fun ping(httpClient: OkHttpClient, url: String): MirrorPingResult =
        withContext(Dispatchers.IO) {
            val normalized = normalizeUrl(url)
            val pingClient = httpClient.newBuilder()
                .connectTimeout(PING_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(PING_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(PING_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            val startNs = System.nanoTime()
            try {
                val headRequest = Request.Builder()
                    .url(normalized)
                    .head()
                    .build()

                var statusCode = pingClient.newCall(headRequest).execute().use { it.code }
                if (statusCode == 405 || statusCode == 501) {
                    val getRequest = Request.Builder()
                        .url(normalized)
                        .get()
                        .build()
                    statusCode = pingClient.newCall(getRequest).execute().use { it.code }
                }

                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
                MirrorPingResult(
                    url = normalized,
                    reachable = statusCode in 200..399,
                    latencyMs = latencyMs,
                    statusCode = statusCode
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
                MirrorPingResult(
                    url = normalized,
                    reachable = false,
                    latencyMs = latencyMs,
                    statusCode = -1
                )
            }
        }
}

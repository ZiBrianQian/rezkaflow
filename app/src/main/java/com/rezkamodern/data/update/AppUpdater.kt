package com.rezkamodern.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.rezkamodern.BuildConfig
import com.rezkamodern.domain.model.AppUpdateInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.coroutineContext

class AppUpdater(private val httpClient: OkHttpClient) {

    suspend fun checkLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API_URL)
                .get()
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "RezkaFlow")
                .build()

            val body = httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                response.body?.string().orEmpty()
            }

            Result.success(parseReleaseJson(body, currentVersion))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun downloadApk(
        context: Context,
        url: String,
        fileName: String,
        onProgress: (Int) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var partFile: File? = null
        try {
            val safeName = fileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .trim()
                .ifBlank { "rezkaflow-update.apk" }
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, safeName)
            val tempFile = File(updatesDir, "$safeName.part")
            partFile = tempFile

            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", "RezkaFlow")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${response.message}")
                }
                val body = response.body ?: throw IOException("Пустой ответ сервера")
                val totalBytes = body.contentLength()
                var downloadedBytes = 0L
                var lastProgress = -1

                onProgress(0)
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (totalBytes > 0L) {
                                val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                if (pct != lastProgress) {
                                    lastProgress = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        output.flush()
                    }
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(100)
            Result.success(targetFile)
        } catch (e: CancellationException) {
            partFile?.delete()
            throw e
        } catch (e: Exception) {
            partFile?.delete()
            Result.failure(e)
        }
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    companion object {
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/ZiBrianQian/rezkaflow/releases/latest"

        fun isNewerVersion(current: String, latest: String): Boolean {
            val cur = parseSemVer(current) ?: return false
            val lat = parseSemVer(latest) ?: return false

            val maxCore = maxOf(cur.core.size, lat.core.size)
            for (i in 0 until maxCore) {
                val c = cur.core.getOrElse(i) { 0 }
                val l = lat.core.getOrElse(i) { 0 }
                if (l != c) return l > c
            }

            val curPre = cur.preRelease
            val latPre = lat.preRelease
            if (curPre.isEmpty() && latPre.isEmpty()) return false
            if (curPre.isNotEmpty() && latPre.isEmpty()) return true
            if (curPre.isEmpty() && latPre.isNotEmpty()) return false

            val maxPre = maxOf(curPre.size, latPre.size)
            for (i in 0 until maxPre) {
                if (i >= curPre.size) return true
                if (i >= latPre.size) return false
                val cId = curPre[i]
                val lId = latPre[i]
                if (cId == lId) continue
                val cNum = cId.toIntOrNull()
                val lNum = lId.toIntOrNull()
                return when {
                    cNum != null && lNum != null -> lNum > cNum
                    cNum != null -> true
                    lNum != null -> false
                    else -> lId > cId
                }
            }
            return false
        }

        fun parseReleaseJson(jsonBody: String, currentVersion: String): AppUpdateInfo {
            val json = JSONObject(jsonBody)
            val tagName = json.optString("tag_name", "").trim()
            val latestVersion = tagName.removePrefix("v").removePrefix("V").trim()
            val releaseNotes = json.optString("body", "")
            val htmlUrl = json.optString("html_url", "")

            var apkDownloadUrl: String? = null
            var apkSizeBytes = 0L
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val downloadUrl = asset.optString("browser_download_url", "").trim()
                    if (name.endsWith(".apk", ignoreCase = true) ||
                        downloadUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
                    ) {
                        apkDownloadUrl = downloadUrl.takeIf { it.isNotBlank() }
                        apkSizeBytes = asset.optLong("size", 0L).coerceAtLeast(0L)
                        break
                    }
                }
            }

            return AppUpdateInfo(
                latestVersion = latestVersion,
                tagName = tagName,
                releaseNotes = releaseNotes,
                htmlUrl = htmlUrl,
                apkDownloadUrl = apkDownloadUrl,
                apkSizeBytes = apkSizeBytes,
                isNewer = isNewerVersion(currentVersion, latestVersion)
            )
        }

        private data class SemVer(val core: List<Int>, val preRelease: List<String>)

        private fun parseSemVer(raw: String): SemVer? {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('+')
                .trim()
            if (cleaned.isEmpty()) return null

            val dashIdx = cleaned.indexOf('-')
            val corePart = if (dashIdx >= 0) cleaned.substring(0, dashIdx) else cleaned
            val prePart = if (dashIdx >= 0) cleaned.substring(dashIdx + 1) else ""
            if (corePart.isEmpty()) return null
            if (dashIdx >= 0 && prePart.isEmpty()) return null

            val coreSegments = corePart.split('.').map { seg ->
                if (seg.isEmpty() || !seg.all { it.isDigit() }) return null
                seg.toIntOrNull() ?: return null
            }
            if (coreSegments.isEmpty()) return null

            val preSegments = if (prePart.isEmpty()) {
                emptyList()
            } else {
                val parts = prePart.split('.')
                if (parts.any { it.isEmpty() }) return null
                parts
            }

            return SemVer(coreSegments, preSegments)
        }
    }
}

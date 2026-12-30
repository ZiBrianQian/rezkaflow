package com.rezkamodern.data.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.domain.model.DownloadTaskInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class DownloadControlException(message: String) : Exception(message)

class DownloadPausedException : DownloadControlException("Загрузка приостановлена")

class DownloadCanceledException : DownloadControlException("Загрузка отменена")

class DownloadPermanentException(val userMessage: String, cause: Throwable? = null) :
    Exception(userMessage, cause)

data class ExportResult(
    val localFilePath: String?,
    val contentUri: String?
)

data class DownloadCompletion(
    val localFilePath: String?,
    val contentUri: String?,
    val subtitleLocalPath: String?,
    val totalBytes: Long
)

data class DownloadProgressUpdate(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long
)

private data class ProbeResult(
    val contentLength: Long,
    val supportsRange: Boolean,
    val finalUrl: String
)

private class RangeNotSupportedException : IOException("Сервер не поддерживает Range-запросы")

internal class SpeedTracker(initialBytes: Long = 0L) {
    private val samples = ArrayDeque<Pair<Long, Long>>()
    private val windowMs = 3_000L

    init {
        samples.addLast(System.currentTimeMillis() to initialBytes.coerceAtLeast(0L))
    }

    @Synchronized
    fun recordAndCompute(currentBytes: Long, nowMs: Long = System.currentTimeMillis()): Long {
        val safeBytes = currentBytes.coerceAtLeast(0L)
        samples.addLast(nowMs to safeBytes)
        while (samples.size > 2 && nowMs - samples.first.first > windowMs) {
            samples.removeFirst()
        }
        val first = samples.first
        val dt = nowMs - first.first
        val db = safeBytes - first.second
        return if (dt > 0L && db >= 0L) {
            (db * 1000L) / dt
        } else {
            0L
        }
    }
}

object DownloadStorageHelper {
    private const val TAG = "DownloadStorage"
    private const val SUBDIR_NAME = "RezkaFlow"
    private const val TMP_ROOT_DIR = "downloads_tmp"

    fun getTaskTempDir(context: Context, taskId: String): File {
        val safeId = FilenameSanitizer.sanitizeComponent(taskId, maxLength = 96).ifEmpty { "task" }
        return File(File(context.filesDir, TMP_ROOT_DIR), safeId).apply { mkdirs() }
    }

    fun cleanupTaskTempDir(context: Context, taskId: String) {
        val safeId = FilenameSanitizer.sanitizeComponent(taskId, maxLength = 96).ifEmpty { "task" }
        val dir = File(File(context.filesDir, TMP_ROOT_DIR), safeId)
        runCatching {
            if (dir.exists()) dir.deleteRecursively()
        }.onFailure {
            Log.w(TAG, "Failed to cleanup temp dir for $taskId", it)
        }
    }

    fun exportToStorage(
        context: Context,
        tempFile: File,
        fileName: String,
        mimeType: String
    ): ExportResult {
        if (!tempFile.exists() || tempFile.length() <= 0L) {
            throw IOException("Временный файл отсутствует или пуст")
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/$SUBDIR_NAME"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("Не удалось создать запись в MediaStore")

            try {
                val outStream = resolver.openOutputStream(uri)
                    ?: throw IOException("Не удалось открыть поток записи MediaStore")
                outStream.use { output ->
                    BufferedInputStream(FileInputStream(tempFile), 64 * 1024).use { input ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                    output.flush()
                }
                val finishValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, finishValues, null, null)
                runCatching { tempFile.delete() }
                ExportResult(localFilePath = null, contentUri = uri.toString())
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            val targetDir = File(baseDir, SUBDIR_NAME).apply { mkdirs() }
            val destFile = File(targetDir, fileName)
            if (destFile.exists()) {
                destFile.delete()
            }
            val moved = tempFile.renameTo(destFile)
            if (!moved) {
                BufferedInputStream(FileInputStream(tempFile), 64 * 1024).use { input ->
                    BufferedOutputStream(FileOutputStream(destFile), 64 * 1024).use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                        output.flush()
                    }
                }
                runCatching { tempFile.delete() }
            }
            ExportResult(localFilePath = destFile.absolutePath, contentUri = null)
        }
    }

    fun deleteExportedFiles(
        context: Context,
        localFilePath: String?,
        contentUri: String?,
        subtitleLocalPath: String?
    ) {
        deleteSingleRef(context, contentUri)
        deleteSingleRef(context, localFilePath)
        deleteSingleRef(context, subtitleLocalPath)
    }

    fun exportedFileExists(
        context: Context,
        localFilePath: String?,
        contentUri: String?
    ): Boolean {
        if (!contentUri.isNullOrBlank()) {
            val uri = runCatching { Uri.parse(contentUri) }.getOrNull() ?: return false
            return runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }.getOrDefault(false)
        }
        if (!localFilePath.isNullOrBlank()) {
            val file = File(localFilePath)
            return file.exists() && file.length() > 0L
        }
        return false
    }

    private fun deleteSingleRef(context: Context, ref: String?) {
        if (ref.isNullOrBlank()) return
        runCatching {
            if (ref.startsWith("content://", ignoreCase = true)) {
                context.contentResolver.delete(Uri.parse(ref), null, null)
            } else {
                val path = if (ref.startsWith("file://", ignoreCase = true)) {
                    Uri.parse(ref).path ?: ref
                } else {
                    ref
                }
                val file = File(path)
                if (file.exists()) file.delete()
            }
        }.onFailure {
            Log.w(TAG, "Failed to delete file ref: $ref", it)
        }
    }
}

class DownloadEngine private constructor(
    private val contextOrNull: Context?,
    private val httpClient: OkHttpClient,
    @Suppress("UNUSED_PARAMETER") marker: Unit
) {
    constructor(context: Context, httpClient: OkHttpClient) : this(context, httpClient, Unit)

    internal constructor(httpClient: OkHttpClient) : this(null, httpClient, Unit)

    private val context: Context
        get() = checkNotNull(contextOrNull) { "Android Context is required for storage export" }
    companion object {
        private const val TAG = "DownloadEngine"
        private const val MULTITHREAD_THRESHOLD_BYTES = 2L * 1024L * 1024L
        private const val BUFFER_SIZE = 32 * 1024
        private const val PROGRESS_THROTTLE_MS = 500L
        private const val CONTROL_CHECK_INTERVAL_MS = 200L
        private val RETRY_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L)

        fun buildHeaders(settings: UserSettings, targetUrl: String? = null): Map<String, String> = buildMap {
            put("User-Agent", settings.userAgent.ifBlank { AppSettings.DEFAULT_USER_AGENT })
            if (settings.mirrorUrl.isNotBlank()) {
                put("Referer", settings.mirrorUrl)
            }
            if (settings.cookiesHeader.isNotBlank() && shouldAttachCookies(settings.mirrorUrl, targetUrl)) {
                put("Cookie", settings.cookiesHeader)
            }
        }

        private fun shouldAttachCookies(mirrorUrl: String, targetUrl: String?): Boolean {
            if (targetUrl.isNullOrBlank()) return true
            val mirrorHost = extractHost(mirrorUrl) ?: return false
            val targetHost = extractHost(targetUrl) ?: return false
            return mirrorHost.equals(targetHost, ignoreCase = true)
        }

        private fun extractHost(rawUrl: String): String? {
            return runCatching { java.net.URI(rawUrl).host?.takeIf { it.isNotBlank() } }.getOrNull()
        }

        internal suspend fun executeCancellable(
            client: OkHttpClient,
            request: Request
        ): Response = suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation {
                runCatching { call.cancel() }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isCompleted) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isCompleted) {
                        response.close()
                    } else {
                        cont.resume(response)
                    }
                }
            })
        }

        internal fun Request.Builder.applyHeaders(headers: Map<String, String>): Request.Builder {
            headers.forEach { (key, value) ->
                if (value.isNotBlank()) {
                    header(key, value)
                }
            }
            return this
        }

        internal fun isRetryableHttpCode(code: Int): Boolean = code in 500..599 || code == 429 || code == 408

        internal fun throwForHttpCode(code: Int, message: String) {
            when (code) {
                404, 410 -> throw DownloadPermanentException("Файл недоступен или ссылка устарела (HTTP $code)")
                401, 403 -> throw DownloadPermanentException("Доступ к файлу отклонён (HTTP $code)")
                else -> throw IOException("HTTP $code: $message")
            }
        }

        internal fun parseContentRangeTotal(headerValue: String?): Long {
            if (headerValue.isNullOrBlank()) return -1L
            val totalPart = headerValue.substringAfterLast('/', "").trim()
            return if (totalPart == "*" || totalPart.isEmpty()) -1L else totalPart.toLongOrNull() ?: -1L
        }
    }

    suspend fun download(
        task: DownloadTaskInfo,
        settings: UserSettings,
        checkControl: suspend () -> Unit,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ): DownloadCompletion = withContext(Dispatchers.IO) {
        val headers = buildHeaders(settings, task.streamUrl)
        val tempDir = DownloadStorageHelper.getTaskTempDir(context, task.id)
        val mergedFile = File(tempDir, "video.tmp")
        val threads = settings.downloadThreads.coerceIn(1, 4)

        val totalBytes = downloadToTempFile(
            url = task.streamUrl,
            headers = headers,
            tempDir = tempDir,
            mergedFile = mergedFile,
            threadCount = threads,
            checkControl = checkControl,
            onProgress = onProgress
        )

        val finalSize = mergedFile.length()
        if (finalSize <= 0L) {
            throw IOException("Загруженный файл пуст")
        }

        checkControl()
        val exportResult = DownloadStorageHelper.exportToStorage(
            context = context,
            tempFile = mergedFile,
            fileName = task.fileName,
            mimeType = if (task.isHls) "video/mp2t" else "video/mp4"
        )

        val subtitleHeaders = task.subtitleUrl?.let { buildHeaders(settings, it) } ?: headers
        val subtitleRef = downloadAndExportSubtitle(
            subtitleUrl = task.subtitleUrl,
            subtitleLang = task.subtitleLang,
            videoFileName = task.fileName,
            headers = subtitleHeaders,
            tempDir = tempDir
        )

        DownloadCompletion(
            localFilePath = exportResult.localFilePath,
            contentUri = exportResult.contentUri,
            subtitleLocalPath = subtitleRef,
            totalBytes = maxOf(finalSize, totalBytes)
        )
    }

    internal suspend fun downloadToTempFile(
        url: String,
        headers: Map<String, String>,
        tempDir: File,
        mergedFile: File,
        threadCount: Int,
        checkControl: suspend () -> Unit,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ): Long {
        onProgress(DownloadProgressUpdate(0L, 0L, 0L))

        val probe = probeRemote(url, headers)
        val effectiveUrl = probe.finalUrl
        var totalBytes = probe.contentLength
        val safeThreads = threadCount.coerceIn(1, 4)

        val shouldMultiThread = probe.supportsRange &&
            totalBytes > MULTITHREAD_THRESHOLD_BYTES &&
            safeThreads > 1

        if (shouldMultiThread) {
            try {
                downloadMultiThreaded(
                    url = effectiveUrl,
                    headers = headers,
                    totalBytes = totalBytes,
                    threadCount = safeThreads,
                    tempDir = tempDir,
                    mergedFile = mergedFile,
                    checkControl = checkControl,
                    onProgress = onProgress
                )
            } catch (e: DownloadControlException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: RangeNotSupportedException) {
                Log.w(TAG, "Server stopped honoring Range during chunked download; falling back to single stream")
                cleanupPartFiles(tempDir, safeThreads)
                totalBytes = downloadSingleStream(
                    url = effectiveUrl,
                    headers = headers,
                    knownTotalBytes = totalBytes,
                    tempFile = mergedFile,
                    checkControl = checkControl,
                    onProgress = onProgress
                )
            } catch (e: DownloadPermanentException) {
                Log.w(TAG, "Multi-threaded Range rejected (${e.userMessage}); falling back to single stream")
                cleanupPartFiles(tempDir, safeThreads)
                totalBytes = downloadSingleStream(
                    url = effectiveUrl,
                    headers = headers,
                    knownTotalBytes = -1L,
                    tempFile = mergedFile,
                    checkControl = checkControl,
                    onProgress = onProgress
                )
            } catch (e: IOException) {
                Log.w(TAG, "Multi-threaded download error (${e.message}); falling back to single stream")
                cleanupPartFiles(tempDir, safeThreads)
                checkControl()
                totalBytes = downloadSingleStream(
                    url = effectiveUrl,
                    headers = headers,
                    knownTotalBytes = totalBytes,
                    tempFile = mergedFile,
                    checkControl = checkControl,
                    onProgress = onProgress
                )
            }
        } else {
            totalBytes = downloadSingleStream(
                url = effectiveUrl,
                headers = headers,
                knownTotalBytes = totalBytes,
                tempFile = mergedFile,
                checkControl = checkControl,
                onProgress = onProgress
            )
        }
        return totalBytes
    }

    suspend fun downloadAndExportSubtitle(
        subtitleUrl: String?,
        subtitleLang: String?,
        videoFileName: String,
        headers: Map<String, String>,
        tempDir: File
    ): String? {
        if (subtitleUrl.isNullOrBlank()) return null
        return runCatching {
            val subFileName = FilenameSanitizer.buildSubtitleFileName(videoFileName, subtitleLang)
            val tempSubFile = File(tempDir, "subtitle.vtt")
            val request = Request.Builder()
                .url(subtitleUrl)
                .applyHeaders(headers)
                .build()
            executeCancellable(httpClient, request).use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code} downloading subtitle")
                }
                val body = response.body ?: throw IOException("Empty subtitle body")
                BufferedOutputStream(FileOutputStream(tempSubFile), 8 * 1024).use { output ->
                    body.byteStream().use { input -> input.copyTo(output) }
                    output.flush()
                }
            }
            if (tempSubFile.length() <= 0L) return@runCatching null
            val export = DownloadStorageHelper.exportToStorage(
                context = context,
                tempFile = tempSubFile,
                fileName = subFileName,
                mimeType = "text/vtt"
            )
            export.contentUri ?: export.localFilePath
        }.onFailure {
            if (it is CancellationException) throw it
            Log.w(TAG, "Optional subtitle download failed: ${it.message}")
        }.getOrNull()
    }

    private suspend fun probeRemote(url: String, headers: Map<String, String>): ProbeResult {
        val headRequest = Request.Builder()
            .url(url)
            .head()
            .applyHeaders(headers)
            .build()

        var headLength = -1L
        var headAcceptsBytes = false
        var finalUrl = url
        var needRangeProbe = false

        try {
            executeCancellable(httpClient, headRequest).use { response ->
                finalUrl = response.request.url.toString()
                when {
                    response.isSuccessful -> {
                        headLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                        val acceptRanges = response.header("Accept-Ranges").orEmpty()
                        headAcceptsBytes = acceptRanges.contains("bytes", ignoreCase = true)
                        if (headLength <= 0L || acceptRanges.isBlank()) {
                            needRangeProbe = true
                        }
                    }
                    response.code == 404 || response.code == 410 -> {
                        throwForHttpCode(response.code, response.message)
                    }
                    else -> {
                        needRangeProbe = true
                    }
                }
            }
        } catch (e: DownloadPermanentException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            needRangeProbe = true
        }

        if (!needRangeProbe) {
            return ProbeResult(headLength, headAcceptsBytes, finalUrl)
        }

        val rangeRequest = Request.Builder()
            .url(finalUrl)
            .header("Range", "bytes=0-0")
            .applyHeaders(headers)
            .build()

        return try {
            executeCancellable(httpClient, rangeRequest).use { response ->
                val resolvedUrl = response.request.url.toString()
                when (response.code) {
                    206 -> {
                        val rangeTotal = parseContentRangeTotal(response.header("Content-Range"))
                        ProbeResult(
                            contentLength = if (rangeTotal > 0L) rangeTotal else headLength,
                            supportsRange = true,
                            finalUrl = resolvedUrl
                        )
                    }
                    200 -> {
                        val len = response.header("Content-Length")?.toLongOrNull() ?: headLength
                        ProbeResult(
                            contentLength = len,
                            supportsRange = false,
                            finalUrl = resolvedUrl
                        )
                    }
                    404, 410 -> {
                        throwForHttpCode(response.code, response.message)
                        error("Unreachable")
                    }
                    403, 405, 416, 501 -> {
                        Log.w(TAG, "Range probe returned HTTP ${response.code}; falling back to plain GET")
                        ProbeResult(
                            contentLength = headLength,
                            supportsRange = false,
                            finalUrl = resolvedUrl
                        )
                    }
                    else -> {
                        Log.w(TAG, "Range probe returned HTTP ${response.code}; falling back to plain GET")
                        ProbeResult(
                            contentLength = headLength,
                            supportsRange = false,
                            finalUrl = resolvedUrl
                        )
                    }
                }
            }
        } catch (e: DownloadPermanentException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "Range probe failed (${e.message}); falling back to plain GET")
            ProbeResult(
                contentLength = headLength,
                supportsRange = false,
                finalUrl = finalUrl
            )
        }
    }

    private suspend fun downloadMultiThreaded(
        url: String,
        headers: Map<String, String>,
        totalBytes: Long,
        threadCount: Int,
        tempDir: File,
        mergedFile: File,
        checkControl: suspend () -> Unit,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ) {
        val chunkSize = totalBytes / threadCount
        val ranges = (0 until threadCount).map { index ->
            val start = index * chunkSize
            val end = if (index == threadCount - 1) totalBytes - 1 else (start + chunkSize - 1)
            Triple(index, start, end)
        }

        val existingTotal = ranges.sumOf { (index, start, end) ->
            val expectedLen = end - start + 1
            val partFile = File(tempDir, "part_$index")
            if (partFile.exists() && partFile.length() in 0..expectedLen) {
                partFile.length()
            } else {
                if (partFile.exists()) partFile.delete()
                0L
            }
        }

        val totalDownloaded = AtomicLong(existingTotal)
        val lastProgressEmit = AtomicLong(0L)
        val speedTracker = SpeedTracker(initialBytes = existingTotal)

        emitProgress(
            downloaded = existingTotal,
            total = totalBytes,
            speedTracker = speedTracker,
            lastEmitMs = lastProgressEmit,
            force = true,
            onProgress = onProgress
        )

        coroutineScope {
            ranges.map { (index, start, end) ->
                async(Dispatchers.IO) {
                    val partFile = File(tempDir, "part_$index")
                    downloadChunkWithRetry(
                        url = url,
                        headers = headers,
                        startByte = start,
                        endByte = end,
                        partFile = partFile,
                        totalBytes = totalBytes,
                        totalDownloaded = totalDownloaded,
                        speedTracker = speedTracker,
                        lastProgressEmit = lastProgressEmit,
                        checkControl = checkControl,
                        onProgress = onProgress
                    )
                }
            }.awaitAll()
        }

        checkControl()
        if (mergedFile.exists()) mergedFile.delete()

        BufferedOutputStream(FileOutputStream(mergedFile), 64 * 1024).use { output ->
            for ((index, _, _) in ranges) {
                currentCoroutineContext().ensureActive()
                val partFile = File(tempDir, "part_$index")
                if (!partFile.exists()) {
                    throw IOException("Часть загрузки $index отсутствует")
                }
                BufferedInputStream(FileInputStream(partFile), 64 * 1024).use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            output.flush()
        }

        if (mergedFile.length() != totalBytes) {
            mergedFile.delete()
            throw IOException("Размер объединённого файла (${mergedFile.length()}) не совпадает с ожидаемым ($totalBytes)")
        }

        cleanupPartFiles(tempDir, threadCount)
        emitProgress(
            downloaded = totalBytes,
            total = totalBytes,
            speedTracker = speedTracker,
            lastEmitMs = lastProgressEmit,
            force = true,
            onProgress = onProgress
        )
    }

    private suspend fun downloadChunkWithRetry(
        url: String,
        headers: Map<String, String>,
        startByte: Long,
        endByte: Long,
        partFile: File,
        totalBytes: Long,
        totalDownloaded: AtomicLong,
        speedTracker: SpeedTracker,
        lastProgressEmit: AtomicLong,
        checkControl: suspend () -> Unit,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ) {
        val expectedLength = endByte - startByte + 1
        retryWithBackoff(checkControl) {
            checkControl()
            var existing = if (partFile.exists()) partFile.length() else 0L
            if (existing == expectedLength) return@retryWithBackoff
            if (existing > expectedLength) {
                totalDownloaded.addAndGet(-existing)
                partFile.delete()
                existing = 0L
            }

            val rangeStart = startByte + existing
            val request = Request.Builder()
                .url(url)
                .header("Range", "bytes=$rangeStart-$endByte")
                .applyHeaders(headers)
                .build()

            executeCancellable(httpClient, request).use { response ->
                when (response.code) {
                    206 -> Unit
                    200 -> throw RangeNotSupportedException()
                    416 -> {
                        if (partFile.exists()) {
                            totalDownloaded.addAndGet(-existing)
                            partFile.delete()
                        }
                        throw IOException("HTTP 416 Range Not Satisfiable")
                    }
                    else -> {
                        throwForHttpCode(response.code, response.message)
                        return@use
                    }
                }

                val body = response.body ?: throw IOException("Пустое тело ответа")
                val buffer = ByteArray(BUFFER_SIZE)
                var lastControlCheckMs = System.currentTimeMillis()
                var partWritten = existing

                FileOutputStream(partFile, existing > 0L).use { output ->
                    body.byteStream().use { input ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val now = System.currentTimeMillis()
                            if (now - lastControlCheckMs >= CONTROL_CHECK_INTERVAL_MS) {
                                lastControlCheckMs = now
                                checkControl()
                            }

                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read == 0) continue

                            val remaining = expectedLength - partWritten
                            val toWrite = minOf(read.toLong(), remaining).toInt()
                            if (toWrite <= 0) break

                            output.write(buffer, 0, toWrite)
                            partWritten += toWrite
                            val overall = totalDownloaded.addAndGet(toWrite.toLong())
                            emitProgress(
                                downloaded = overall,
                                total = totalBytes,
                                speedTracker = speedTracker,
                                lastEmitMs = lastProgressEmit,
                                force = false,
                                onProgress = onProgress
                            )
                        }
                    }
                    output.flush()
                }

                if (partWritten != expectedLength) {
                    throw IOException("Неполный фрагмент: $partWritten из $expectedLength байт")
                }
            }
        }
    }

    private suspend fun downloadSingleStream(
        url: String,
        headers: Map<String, String>,
        knownTotalBytes: Long,
        tempFile: File,
        checkControl: suspend () -> Unit,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ): Long {
        var totalBytes = knownTotalBytes
        val lastProgressEmit = AtomicLong(0L)
        val initialExisting = if (tempFile.exists()) tempFile.length() else 0L
        val speedTracker = SpeedTracker(initialBytes = initialExisting)

        retryWithBackoff(checkControl) {
            checkControl()
            var existing = if (tempFile.exists()) tempFile.length() else 0L
            if (totalBytes > 0L && existing == totalBytes) {
                return@retryWithBackoff
            }
            if (totalBytes > 0L && existing > totalBytes) {
                tempFile.delete()
                existing = 0L
            }

            val reqBuilder = Request.Builder()
                .url(url)
                .applyHeaders(headers)
            if (existing > 0L) {
                reqBuilder.header("Range", "bytes=$existing-")
            }

            executeCancellable(httpClient, reqBuilder.build()).use { response ->
                val append = when (response.code) {
                    206 -> {
                        val rangeTotal = parseContentRangeTotal(response.header("Content-Range"))
                        if (rangeTotal > 0L) totalBytes = rangeTotal
                        existing > 0L
                    }
                    200 -> {
                        val bodyLen = response.header("Content-Length")?.toLongOrNull() ?: -1L
                        if (bodyLen > 0L) totalBytes = bodyLen
                        if (existing > 0L) {
                            tempFile.delete()
                            existing = 0L
                        }
                        false
                    }
                    416 -> {
                        if (totalBytes > 0L && existing >= totalBytes) {
                            return@retryWithBackoff
                        }
                        tempFile.delete()
                        throw IOException("HTTP 416 Range Not Satisfiable")
                    }
                    else -> {
                        throwForHttpCode(response.code, response.message)
                        return@use
                    }
                }

                val body = response.body ?: throw IOException("Пустое тело ответа")
                val buffer = ByteArray(BUFFER_SIZE)
                var currentBytes = existing
                var lastControlCheckMs = System.currentTimeMillis()

                emitProgress(
                    downloaded = currentBytes,
                    total = totalBytes,
                    speedTracker = speedTracker,
                    lastEmitMs = lastProgressEmit,
                    force = true,
                    onProgress = onProgress
                )

                FileOutputStream(tempFile, append).use { output ->
                    body.byteStream().use { input ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val now = System.currentTimeMillis()
                            if (now - lastControlCheckMs >= CONTROL_CHECK_INTERVAL_MS) {
                                lastControlCheckMs = now
                                checkControl()
                            }

                            val read = input.read(buffer)
                            if (read == -1) break
                            if (read == 0) continue

                            output.write(buffer, 0, read)
                            currentBytes += read
                            emitProgress(
                                downloaded = currentBytes,
                                total = maxOf(totalBytes, currentBytes),
                                speedTracker = speedTracker,
                                lastEmitMs = lastProgressEmit,
                                force = false,
                                onProgress = onProgress
                            )
                        }
                    }
                    output.flush()
                }

                if (totalBytes > 0L && currentBytes < totalBytes) {
                    throw IOException("Загрузка прервана: $currentBytes из $totalBytes байт")
                }
                if (totalBytes <= 0L) {
                    totalBytes = currentBytes
                }
            }
        }

        emitProgress(
            downloaded = maxOf(tempFile.length(), 0L),
            total = maxOf(totalBytes, tempFile.length()),
            speedTracker = speedTracker,
            lastEmitMs = lastProgressEmit,
            force = true,
            onProgress = onProgress
        )
        return totalBytes
    }

    private suspend fun emitProgress(
        downloaded: Long,
        total: Long,
        speedTracker: SpeedTracker,
        lastEmitMs: AtomicLong,
        force: Boolean,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ) {
        val now = System.currentTimeMillis()
        val prev = lastEmitMs.get()
        if (!force && now - prev < PROGRESS_THROTTLE_MS) return
        if (!force && !lastEmitMs.compareAndSet(prev, now)) return
        if (force) lastEmitMs.set(now)

        val speed = speedTracker.recordAndCompute(downloaded, now)
        onProgress(
            DownloadProgressUpdate(
                downloadedBytes = downloaded.coerceAtLeast(0L),
                totalBytes = maxOf(total, downloaded).coerceAtLeast(0L),
                speedBytesPerSec = speed
            )
        )
    }

    private suspend fun <T> retryWithBackoff(
        checkControl: suspend () -> Unit,
        block: suspend () -> T
    ): T {
        var attempt = 0
        while (true) {
            try {
                return block()
            } catch (e: DownloadControlException) {
                throw e
            } catch (e: DownloadPermanentException) {
                throw e
            } catch (e: RangeNotSupportedException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (attempt >= RETRY_DELAYS_MS.size) throw e
                checkControl()
                val delayMs = RETRY_DELAYS_MS[attempt++]
                Log.w(TAG, "Transient download error, retrying in ${delayMs}ms (attempt $attempt): ${e.message}")
                delay(delayMs)
            }
        }
    }

    private fun cleanupPartFiles(tempDir: File, threadCount: Int) {
        for (i in 0 until threadCount) {
            runCatching { File(tempDir, "part_$i").delete() }
        }
    }
}

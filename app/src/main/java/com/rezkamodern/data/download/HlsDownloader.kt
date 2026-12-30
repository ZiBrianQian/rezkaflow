package com.rezkamodern.data.download

import android.content.Context
import android.util.Log
import com.rezkamodern.data.download.DownloadEngine.Companion.applyHeaders
import com.rezkamodern.data.download.DownloadEngine.Companion.executeCancellable
import com.rezkamodern.data.download.DownloadEngine.Companion.throwForHttpCode
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.domain.model.DownloadTaskInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/**
 * Pure-Kotlin HLS (M3U8) playlist parser supporting master playlists,
 * media playlists, EXT-X-MAP init segments, EXT-X-BYTERANGE, and EXT-X-KEY.
 */
object HlsPlaylistParser {

    data class ByteRange(val length: Long, val offset: Long)

    sealed class HlsEncryption {
        data object None : HlsEncryption()
        data class Aes128(val keyUrl: String, val ivHex: String?) : HlsEncryption()
        data class Unsupported(val method: String) : HlsEncryption()
    }

    data class HlsVariant(
        val url: String,
        val bandwidth: Long,
        val width: Int?,
        val height: Int?,
        val resolution: String?,
        val codecs: String?
    )

    data class HlsInitSegment(
        val url: String,
        val byteRange: ByteRange? = null
    )

    data class HlsSegment(
        val index: Int,
        val url: String,
        val durationSec: Double,
        val byteRange: ByteRange? = null,
        val encryption: HlsEncryption = HlsEncryption.None,
        val mediaSequence: Long = 0L
    )

    sealed class HlsPlaylist {
        data class Master(val variants: List<HlsVariant>) : HlsPlaylist()
        data class Media(
            val segments: List<HlsSegment>,
            val initSegment: HlsInitSegment? = null,
            val encryption: HlsEncryption = HlsEncryption.None,
            val isEndList: Boolean = true,
            val targetDurationSec: Double = 0.0
        ) : HlsPlaylist()
    }

    private val ATTRIBUTE_REGEX = Regex("""([A-Z0-9-]+)=("([^"]*)"|([^,]*))""")
    private val HEIGHT_REGEX = Regex("""(\d{3,4})p?""", RegexOption.IGNORE_CASE)

    fun parse(content: String, baseUrl: String): HlsPlaylist {
        val lines = content
            .removePrefix("\uFEFF")
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF:") }
        return if (isMaster) {
            parseMaster(lines, baseUrl)
        } else {
            parseMedia(lines, baseUrl)
        }
    }

    private fun parseMaster(lines: List<String>, baseUrl: String): HlsPlaylist.Master {
        val variants = mutableListOf<HlsVariant>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val attrs = parseAttributes(line.substringAfter(":"))
                val bandwidth = attrs["BANDWIDTH"]?.toLongOrNull()
                    ?: attrs["AVERAGE-BANDWIDTH"]?.toLongOrNull()
                    ?: 0L
                val resolution = attrs["RESOLUTION"]
                val width = resolution?.substringBefore('x', "")?.toIntOrNull()
                val height = resolution?.substringAfter('x', "")?.toIntOrNull()
                val codecs = attrs["CODECS"]

                var nextIdx = i + 1
                while (nextIdx < lines.size && lines[nextIdx].startsWith("#")) {
                    nextIdx++
                }
                if (nextIdx < lines.size) {
                    val resolved = resolveUrl(baseUrl, lines[nextIdx])
                    variants.add(
                        HlsVariant(
                            url = resolved,
                            bandwidth = bandwidth,
                            width = width,
                            height = height,
                            resolution = resolution,
                            codecs = codecs
                        )
                    )
                    i = nextIdx
                }
            }
            i++
        }
        return HlsPlaylist.Master(variants)
    }

    private fun parseMedia(lines: List<String>, baseUrl: String): HlsPlaylist.Media {
        val segments = mutableListOf<HlsSegment>()
        var initSegment: HlsInitSegment? = null
        var currentEncryption: HlsEncryption = HlsEncryption.None
        var topLevelEncryption: HlsEncryption = HlsEncryption.None
        var mediaSequence = 0L
        var targetDuration = 0.0
        var isEndList = false
        var pendingDuration = 0.0
        var pendingByteRange: ByteRange? = null
        var lastByteRangeEnd = 0L

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-TARGETDURATION:") -> {
                    targetDuration = line.substringAfter(":").trim().toDoubleOrNull() ?: 0.0
                }
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = line.substringAfter(":").trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    val attrs = parseAttributes(line.substringAfter(":"))
                    val method = attrs["METHOD"]?.uppercase().orEmpty()
                    currentEncryption = when (method) {
                        "", "NONE" -> HlsEncryption.None
                        "AES-128" -> {
                            val keyUri = attrs["URI"].orEmpty()
                            if (keyUri.isBlank()) {
                                HlsEncryption.Unsupported("AES-128 (missing URI)")
                            } else {
                                HlsEncryption.Aes128(
                                    keyUrl = resolveUrl(baseUrl, keyUri),
                                    ivHex = attrs["IV"]
                                )
                            }
                        }
                        else -> HlsEncryption.Unsupported(method)
                    }
                    if (topLevelEncryption is HlsEncryption.None && currentEncryption !is HlsEncryption.None) {
                        topLevelEncryption = currentEncryption
                    }
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val attrs = parseAttributes(line.substringAfter(":"))
                    val mapUri = attrs["URI"]
                    if (!mapUri.isNullOrBlank()) {
                        val mapRange = attrs["BYTERANGE"]?.let { parseByteRange(it, 0L) }
                        initSegment = HlsInitSegment(
                            url = resolveUrl(baseUrl, mapUri),
                            byteRange = mapRange
                        )
                    }
                }
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line.substringAfter(":")
                        .substringBefore(',')
                        .trim()
                        .toDoubleOrNull() ?: 0.0
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val rangeSpec = line.substringAfter(":").trim()
                    pendingByteRange = parseByteRange(rangeSpec, lastByteRangeEnd)
                    if (pendingByteRange != null) {
                        lastByteRangeEnd = pendingByteRange.offset + pendingByteRange.length
                    }
                }
                line == "#EXT-X-ENDLIST" -> {
                    isEndList = true
                }
                !line.startsWith("#") -> {
                    val segIndex = segments.size
                    segments.add(
                        HlsSegment(
                            index = segIndex,
                            url = resolveUrl(baseUrl, line),
                            durationSec = pendingDuration,
                            byteRange = pendingByteRange,
                            encryption = currentEncryption,
                            mediaSequence = mediaSequence + segIndex
                        )
                    )
                    pendingDuration = 0.0
                    pendingByteRange = null
                }
            }
        }

        return HlsPlaylist.Media(
            segments = segments,
            initSegment = initSegment,
            encryption = topLevelEncryption,
            isEndList = isEndList,
            targetDurationSec = targetDuration
        )
    }

    fun selectBestVariant(variants: List<HlsVariant>, requestedQuality: String?): HlsVariant? {
        if (variants.isEmpty()) return null
        if (variants.size == 1) return variants.first()

        val targetHeight = requestedQuality
            ?.takeUnless { it.contains("авто", ignoreCase = true) || it.contains("auto", ignoreCase = true) }
            ?.let { HEIGHT_REGEX.find(it)?.groupValues?.get(1)?.toIntOrNull() }

        if (targetHeight != null) {
            val exact = variants.filter { it.height == targetHeight }
            if (exact.isNotEmpty()) {
                return exact.maxByOrNull { it.bandwidth }
            }
            val withHeight = variants.filter { it.height != null }
            if (withHeight.isNotEmpty()) {
                return withHeight.minWithOrNull(
                    compareBy<HlsVariant> { abs((it.height ?: 0) - targetHeight) }
                        .thenByDescending { it.bandwidth }
                )
            }
        }

        return variants.maxWithOrNull(
            compareBy<HlsVariant> { it.height ?: 0 }.thenBy { it.bandwidth }
        )
    }

    fun resolveUrl(baseUrl: String, reference: String): String {
        val ref = reference.trim()
        if (ref.isEmpty()) return baseUrl
        if (ref.startsWith("http://", ignoreCase = true) || ref.startsWith("https://", ignoreCase = true)) {
            return ref
        }
        if (ref.startsWith("//")) {
            val scheme = runCatching { URI(baseUrl).scheme }.getOrNull()?.ifBlank { "https" } ?: "https"
            return "$scheme:$ref"
        }
        return runCatching {
            URI(baseUrl).resolve(ref).toString()
        }.getOrElse {
            val baseDir = baseUrl.substringBefore('?').substringBeforeLast('/')
            if (ref.startsWith("/")) {
                val origin = baseUrl.substringBefore('?').let { clean ->
                    val schemeEnd = clean.indexOf("://")
                    if (schemeEnd >= 0) {
                        val pathStart = clean.indexOf('/', schemeEnd + 3)
                        if (pathStart >= 0) clean.substring(0, pathStart) else clean
                    } else {
                        clean
                    }
                }
                origin + ref
            } else {
                "$baseDir/$ref"
            }
        }
    }

    internal fun parseAttributes(attributeList: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        ATTRIBUTE_REGEX.findAll(attributeList).forEach { match ->
            val key = match.groupValues[1].uppercase()
            val quoted = match.groups[3]?.value
            val unquoted = match.groups[4]?.value
            map[key] = (quoted ?: unquoted ?: "").trim()
        }
        return map
    }

    private fun parseByteRange(spec: String, defaultOffset: Long): ByteRange? {
        val trimmed = spec.trim().trim('"')
        val length = trimmed.substringBefore('@').toLongOrNull() ?: return null
        val offset = if ('@' in trimmed) {
            trimmed.substringAfter('@').toLongOrNull() ?: defaultOffset
        } else {
            defaultOffset
        }
        return ByteRange(length = length, offset = offset)
    }
}

class HlsDownloader(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val downloadEngine: DownloadEngine
) {
    companion object {
        private const val TAG = "HlsDownloader"
        private const val PROGRESS_THROTTLE_MS = 500L
        private val RETRY_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L)
    }

    suspend fun download(
        task: DownloadTaskInfo,
        settings: UserSettings,
        checkControl: suspend () -> Unit,
        onProgress: suspend (DownloadProgressUpdate) -> Unit
    ): DownloadCompletion = withContext(Dispatchers.IO) {
        val headers = DownloadEngine.buildHeaders(settings, task.streamUrl)
        val tempDir = DownloadStorageHelper.getTaskTempDir(context, task.id)
        val segmentsDir = File(tempDir, "hls_segments").apply { mkdirs() }

        val mediaPlaylist = resolveMediaPlaylist(task.streamUrl, task.quality, headers, checkControl)

        if (mediaPlaylist.encryption is HlsPlaylistParser.HlsEncryption.Unsupported) {
            val method = mediaPlaylist.encryption.method
            throw DownloadPermanentException("Поток защищён DRM ($method) и не поддерживается для скачивания")
        }
        val unsupportedSeg = mediaPlaylist.segments
            .map { it.encryption }
            .filterIsInstance<HlsPlaylistParser.HlsEncryption.Unsupported>()
            .firstOrNull()
        if (unsupportedSeg != null) {
            throw DownloadPermanentException("Поток защищён DRM (${unsupportedSeg.method}) и не поддерживается для скачивания")
        }
        if (mediaPlaylist.segments.isEmpty()) {
            throw DownloadPermanentException("HLS-плейлист не содержит видеосегментов")
        }

        val keyCache = HashMap<String, ByteArray>()
        val totalSegments = mediaPlaylist.segments.size
        val downloadedBytes = AtomicLong(0L)
        val lastProgressEmit = AtomicLong(0L)
        val speedTracker = SpeedTracker(initialBytes = 0L)

        // Download optional fMP4/CMAF init segment
        val initFile = mediaPlaylist.initSegment?.let { init ->
            checkControl()
            val target = File(segmentsDir, "init.bin")
            if (!target.exists() || target.length() <= 0L) {
                val raw = fetchBytesWithRetry(init.url, headers, init.byteRange, checkControl)
                val decrypted = decryptIfNeeded(raw, mediaPlaylist.encryption, 0L, headers, keyCache, checkControl)
                writeAtomic(target, decrypted)
            }
            downloadedBytes.addAndGet(target.length())
            target
        }

        // Account for already-downloaded segments on resume
        var completedCount = 0
        for (segment in mediaPlaylist.segments) {
            val segFile = segmentFile(segmentsDir, segment.index)
            if (segFile.exists() && segFile.length() > 0L) {
                downloadedBytes.addAndGet(segFile.length())
                completedCount++
            }
        }
        val initialEstimate = estimateTotalBytes(downloadedBytes.get(), completedCount, totalSegments)
        val resumeTracker = SpeedTracker(initialBytes = downloadedBytes.get())
        emitProgress(downloadedBytes.get(), initialEstimate, resumeTracker, lastProgressEmit, force = true, onProgress)

        for (segment in mediaPlaylist.segments) {
            currentCoroutineContext().ensureActive()
            checkControl()

            val target = segmentFile(segmentsDir, segment.index)
            if (target.exists() && target.length() > 0L) {
                continue
            }

            val raw = fetchBytesWithRetry(segment.url, headers, segment.byteRange, checkControl)
            val data = decryptIfNeeded(raw, segment.encryption, segment.mediaSequence, headers, keyCache, checkControl)
            writeAtomic(target, data)

            completedCount++
            val currentTotal = downloadedBytes.addAndGet(data.size.toLong())
            val estimatedTotal = estimateTotalBytes(currentTotal, completedCount, totalSegments)
            emitProgress(
                downloaded = currentTotal,
                total = estimatedTotal,
                speedTracker = if (completedCount == 1) speedTracker else resumeTracker,
                lastEmitMs = lastProgressEmit,
                force = completedCount == totalSegments,
                onProgress = onProgress
            )
        }

        checkControl()
        val mergedFile = File(tempDir, "hls_merged.ts")
        if (mergedFile.exists()) mergedFile.delete()

        BufferedOutputStream(FileOutputStream(mergedFile), 64 * 1024).use { output ->
            if (initFile != null && initFile.exists()) {
                BufferedInputStream(FileInputStream(initFile), 64 * 1024).use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            for (segment in mediaPlaylist.segments) {
                currentCoroutineContext().ensureActive()
                val segFile = segmentFile(segmentsDir, segment.index)
                if (!segFile.exists()) {
                    throw IOException("Сегмент HLS ${segment.index} отсутствует")
                }
                BufferedInputStream(FileInputStream(segFile), 64 * 1024).use { input ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            output.flush()
        }

        val finalSize = mergedFile.length()
        if (finalSize <= 0L) {
            throw IOException("Итоговый HLS-файл пуст")
        }

        runCatching { segmentsDir.deleteRecursively() }

        checkControl()
        val exportResult = DownloadStorageHelper.exportToStorage(
            context = context,
            tempFile = mergedFile,
            fileName = task.fileName,
            mimeType = "video/mp2t"
        )

        val subtitleRef = downloadEngine.downloadAndExportSubtitle(
            subtitleUrl = task.subtitleUrl,
            subtitleLang = task.subtitleLang,
            videoFileName = task.fileName,
            headers = headers,
            tempDir = tempDir
        )

        DownloadCompletion(
            localFilePath = exportResult.localFilePath,
            contentUri = exportResult.contentUri,
            subtitleLocalPath = subtitleRef,
            totalBytes = finalSize
        )
    }

    private suspend fun resolveMediaPlaylist(
        playlistUrl: String,
        requestedQuality: String,
        headers: Map<String, String>,
        checkControl: suspend () -> Unit
    ): HlsPlaylistParser.HlsPlaylist.Media {
        val (text, effectiveUrl) = fetchTextWithRetry(playlistUrl, headers, checkControl)
        return when (val parsed = HlsPlaylistParser.parse(text, effectiveUrl)) {
            is HlsPlaylistParser.HlsPlaylist.Media -> parsed
            is HlsPlaylistParser.HlsPlaylist.Master -> {
                val chosen = HlsPlaylistParser.selectBestVariant(parsed.variants, requestedQuality)
                    ?: throw DownloadPermanentException("В master-плейлисте нет доступных потоков")
                val (mediaText, mediaEffectiveUrl) = fetchTextWithRetry(chosen.url, headers, checkControl)
                when (val mediaParsed = HlsPlaylistParser.parse(mediaText, mediaEffectiveUrl)) {
                    is HlsPlaylistParser.HlsPlaylist.Media -> mediaParsed
                    is HlsPlaylistParser.HlsPlaylist.Master -> {
                        throw DownloadPermanentException("Вложенный master-плейлист HLS не поддерживается")
                    }
                }
            }
        }
    }

    private suspend fun decryptIfNeeded(
        raw: ByteArray,
        encryption: HlsPlaylistParser.HlsEncryption,
        mediaSequence: Long,
        headers: Map<String, String>,
        keyCache: MutableMap<String, ByteArray>,
        checkControl: suspend () -> Unit
    ): ByteArray {
        return when (encryption) {
            is HlsPlaylistParser.HlsEncryption.None -> raw
            is HlsPlaylistParser.HlsEncryption.Unsupported -> {
                throw DownloadPermanentException("Поток защищён DRM (${encryption.method}) и не поддерживается для скачивания")
            }
            is HlsPlaylistParser.HlsEncryption.Aes128 -> {
                val key = keyCache.getOrPut(encryption.keyUrl) {
                    val bytes = fetchBytesWithRetry(encryption.keyUrl, headers, null, checkControl)
                    if (bytes.size != 16) {
                        throw IOException("Неверный размер ключа AES-128: ${bytes.size}")
                    }
                    bytes
                }
                val iv = parseIv(encryption.ivHex, mediaSequence)
                val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                cipher.doFinal(raw)
            }
        }
    }

    private fun parseIv(ivHex: String?, mediaSequence: Long): ByteArray {
        if (!ivHex.isNullOrBlank()) {
            val hex = ivHex.trim()
                .removePrefix("0x")
                .removePrefix("0X")
                .padStart(32, '0')
                .takeLast(32)
            return ByteArray(16) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }
        return ByteBuffer.allocate(16).putLong(8, mediaSequence).array()
    }

    private suspend fun fetchTextWithRetry(
        url: String,
        headers: Map<String, String>,
        checkControl: suspend () -> Unit
    ): Pair<String, String> = retryWithBackoff(checkControl) {
        val request = Request.Builder().url(url).applyHeaders(headers).build()
        executeCancellable(httpClient, request).use { response ->
            if (!response.isSuccessful) {
                throwForHttpCode(response.code, response.message)
            }
            val body = response.body?.string() ?: throw IOException("Пустой HLS-плейлист")
            body to response.request.url.toString()
        }
    }

    private suspend fun fetchBytesWithRetry(
        url: String,
        headers: Map<String, String>,
        byteRange: HlsPlaylistParser.ByteRange?,
        checkControl: suspend () -> Unit
    ): ByteArray = retryWithBackoff(checkControl) {
        val builder = Request.Builder().url(url).applyHeaders(headers)
        if (byteRange != null) {
            val end = byteRange.offset + byteRange.length - 1
            builder.header("Range", "bytes=${byteRange.offset}-$end")
        }
        executeCancellable(httpClient, builder.build()).use { response ->
            if (!response.isSuccessful) {
                throwForHttpCode(response.code, response.message)
            }
            response.body?.bytes() ?: throw IOException("Пустой сегмент HLS")
        }
    }

    private fun writeAtomic(target: File, data: ByteArray) {
        val tmp = File(target.parentFile, "${target.name}.part")
        BufferedOutputStream(FileOutputStream(tmp), 32 * 1024).use { output ->
            output.write(data)
            output.flush()
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    private fun segmentFile(dir: File, index: Int): File =
        File(dir, "seg_${index.toString().padStart(5, '0')}.bin")

    private fun estimateTotalBytes(downloaded: Long, completedSegments: Int, totalSegments: Int): Long {
        if (completedSegments <= 0 || totalSegments <= 0) return downloaded
        val avg = downloaded.toDouble() / completedSegments.toDouble()
        return maxOf(downloaded, (avg * totalSegments).toLong())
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

        onProgress(
            DownloadProgressUpdate(
                downloadedBytes = downloaded.coerceAtLeast(0L),
                totalBytes = maxOf(total, downloaded).coerceAtLeast(0L),
                speedBytesPerSec = speedTracker.recordAndCompute(downloaded, now)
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (attempt >= RETRY_DELAYS_MS.size) throw e
                checkControl()
                val delayMs = RETRY_DELAYS_MS[attempt++]
                Log.w(TAG, "HLS segment error, retrying in ${delayMs}ms (attempt $attempt): ${e.message}")
                delay(delayMs)
            }
        }
    }
}

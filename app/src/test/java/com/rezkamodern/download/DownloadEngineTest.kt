package com.rezkamodern.download

import com.rezkamodern.data.download.DownloadEngine
import com.rezkamodern.data.download.DownloadProgressUpdate
import com.rezkamodern.data.prefs.UserSettings
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class DownloadEngineTest {

    private lateinit var server: MockWebServer
    private lateinit var tempDir: File
    private lateinit var engine: DownloadEngine

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = Files.createTempDirectory("rezka_dl_test").toFile()
        engine = DownloadEngine(OkHttpClient())
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    @Test
    fun buildHeaders_omitsCookieForThirdPartyCdn_keepsForMirrorHost() {
        val settings = UserSettings(
            mirrorUrl = "https://hdrezka.ag/",
            cookiesHeader = "dle_user_id=123; dle_password=abc",
            userAgent = "TestAgent/1.0"
        )

        val cdnHeaders = DownloadEngine.buildHeaders(settings, "https://cdn.streamhost.example/video/1080.mp4")
        assertEquals("TestAgent/1.0", cdnHeaders["User-Agent"])
        assertEquals("https://hdrezka.ag/", cdnHeaders["Referer"])
        assertNull(cdnHeaders["Cookie"])

        val mirrorHeaders = DownloadEngine.buildHeaders(settings, "https://hdrezka.ag/files/video.mp4")
        assertEquals("TestAgent/1.0", mirrorHeaders["User-Agent"])
        assertEquals("https://hdrezka.ag/", mirrorHeaders["Referer"])
        assertEquals("dle_user_id=123; dle_password=abc", mirrorHeaders["Cookie"])

        val sameHostUpperHeaders = DownloadEngine.buildHeaders(settings, "https://HDREZKA.AG/files/video.mp4")
        assertEquals("dle_user_id=123; dle_password=abc", sameHostUpperHeaders["Cookie"])
    }

    @Test
    fun singleStreamDownload_reportsProgressAndWritesExactPayload() = runTest {
        val payload = ByteArray(128 * 1024) { (it % 251).toByte() }
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.method == "HEAD" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Length", payload.size)
                        .setHeader("Accept-Ranges", "none")
                    else -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Length", payload.size)
                        .setBody(Buffer().write(payload))
                }
            }
        }

        val outFile = File(tempDir, "single.mp4")
        val updates = CopyOnWriteArrayList<DownloadProgressUpdate>()
        val total = engine.downloadToTempFile(
            url = server.url("/video.mp4").toString(),
            headers = emptyMap(),
            tempDir = tempDir,
            mergedFile = outFile,
            threadCount = 3,
            checkControl = {},
            onProgress = { updates.add(it) }
        )

        assertEquals(payload.size.toLong(), total)
        assertArrayEquals(payload, outFile.readBytes())
        assertTrue("Expected at least initial + final progress updates", updates.size >= 2)
        assertEquals(payload.size.toLong(), updates.last().downloadedBytes)
        assertEquals(payload.size.toLong(), updates.last().totalBytes)
    }

    @Test
    fun multiThreadedRangeDownload_mergesChunksAccurately() = runTest {
        // Must exceed MULTITHREAD_THRESHOLD_BYTES (2 MiB)
        val payload = ByteArray(2 * 1024 * 1024 + 12345) { ((it * 31) % 251).toByte() }
        val rangeCalls = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val rangeHeader = request.getHeader("Range")
                if (request.method == "HEAD") {
                    return MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Length", payload.size)
                        .setHeader("Accept-Ranges", "bytes")
                }
                if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                    rangeCalls.incrementAndGet()
                    val bounds = rangeHeader.removePrefix("bytes=").split("-")
                    val start = bounds[0].toInt()
                    val end = if (bounds.size > 1 && bounds[1].isNotEmpty()) bounds[1].toInt() else payload.lastIndex
                    val slice = payload.copyOfRange(start, end + 1)
                    return MockResponse()
                        .setResponseCode(206)
                        .setHeader("Content-Range", "bytes $start-$end/${payload.size}")
                        .setHeader("Content-Length", slice.size)
                        .setBody(Buffer().write(slice))
                }
                return MockResponse()
                    .setResponseCode(200)
                    .setHeader("Content-Length", payload.size)
                    .setBody(Buffer().write(payload))
            }
        }

        val outFile = File(tempDir, "multi.mp4")
        val total = engine.downloadToTempFile(
            url = server.url("/movie.mp4").toString(),
            headers = emptyMap(),
            tempDir = tempDir,
            mergedFile = outFile,
            threadCount = 3,
            checkControl = {},
            onProgress = {}
        )

        assertEquals(3, rangeCalls.get())
        assertEquals(payload.size.toLong(), total)
        assertArrayEquals(payload, outFile.readBytes())
        assertFalse(File(tempDir, "part_0").exists())
        assertFalse(File(tempDir, "part_1").exists())
        assertFalse(File(tempDir, "part_2").exists())
    }

    @Test
    fun rangeProbeReturns403_fallsBackToPlainGet() = runTest {
        val payload = ByteArray(64 * 1024) { ((it * 17) % 251).toByte() }
        val plainGetCalls = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.method == "HEAD" -> MockResponse().setResponseCode(405)
                    request.getHeader("Range") != null -> MockResponse().setResponseCode(403)
                    else -> {
                        plainGetCalls.incrementAndGet()
                        MockResponse()
                            .setResponseCode(200)
                            .setHeader("Content-Length", payload.size)
                            .setBody(Buffer().write(payload))
                    }
                }
            }
        }

        val outFile = File(tempDir, "fallback_probe.mp4")
        val total = engine.downloadToTempFile(
            url = server.url("/strict.mp4").toString(),
            headers = emptyMap(),
            tempDir = tempDir,
            mergedFile = outFile,
            threadCount = 3,
            checkControl = {},
            onProgress = {}
        )

        assertEquals(1, plainGetCalls.get())
        assertEquals(payload.size.toLong(), total)
        assertArrayEquals(payload, outFile.readBytes())
    }

    @Test
    fun multiThreadedChunkReturns403_fallsBackToSingleStreamGet() = runTest {
        val payload = ByteArray(2 * 1024 * 1024 + 5000) { ((it * 13) % 251).toByte() }
        val plainGetCalls = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.method == "HEAD" -> MockResponse()
                        .setResponseCode(200)
                        .setHeader("Content-Length", payload.size)
                        .setHeader("Accept-Ranges", "bytes")
                    request.getHeader("Range") != null -> MockResponse().setResponseCode(403)
                    else -> {
                        plainGetCalls.incrementAndGet()
                        MockResponse()
                            .setResponseCode(200)
                            .setHeader("Content-Length", payload.size)
                            .setBody(Buffer().write(payload))
                    }
                }
            }
        }

        val outFile = File(tempDir, "fallback_chunk.mp4")
        val total = engine.downloadToTempFile(
            url = server.url("/concurrent_blocked.mp4").toString(),
            headers = emptyMap(),
            tempDir = tempDir,
            mergedFile = outFile,
            threadCount = 3,
            checkControl = {},
            onProgress = {}
        )

        assertEquals(1, plainGetCalls.get())
        assertEquals(payload.size.toLong(), total)
        assertArrayEquals(payload, outFile.readBytes())
    }
}

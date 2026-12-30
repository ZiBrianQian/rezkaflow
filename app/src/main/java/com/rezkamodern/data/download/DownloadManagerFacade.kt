package com.rezkamodern.data.download

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import com.rezkamodern.data.local.AppDatabase
import com.rezkamodern.data.local.entity.DownloadEntity
import com.rezkamodern.data.local.entity.LocalBookmarkEntity
import com.rezkamodern.data.local.entity.SearchHistoryEntity
import com.rezkamodern.data.local.entity.WatchProgressEntity
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.domain.model.DownloadRequest
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.WatchProgressInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class DownloadManagerFacade(
    private val context: Context,
    val database: AppDatabase,
    private val appSettings: AppSettings
) {
    private val downloadDao = database.downloadDao()
    private val watchProgressDao = database.watchProgressDao()
    private val searchHistoryDao = database.searchHistoryDao()
    private val localBookmarkDao = database.localBookmarkDao()

    val downloadsFlow: Flow<List<DownloadTaskInfo>> =
        downloadDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    val watchHistoryFlow: Flow<List<WatchProgressInfo>> =
        watchProgressDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    val searchHistoryFlow: Flow<List<String>> =
        searchHistoryDao.observeAll().map { entities -> entities.map { it.query } }

    val localBookmarksFlow: Flow<List<FilmItem>> =
        localBookmarkDao.observeAll().map { entities -> entities.map { it.toFilmItem() } }

    val localBookmarkUrlsFlow: Flow<Set<String>> =
        localBookmarkDao.observeUrls().map { urls -> urls.toSet() }

    fun observeCompletedForFilm(filmId: Int): Flow<List<DownloadTaskInfo>> =
        downloadDao.observeCompletedForFilm(filmId).map { entities -> entities.map { it.toDomain() } }

    suspend fun reconcileOnProcessStart() = withContext(Dispatchers.IO) {
        runCatching { WorkManager.getInstance(context).cancelAllWork() }
        if (!DownloadForegroundService.isRunning) {
            runCatching {
                downloadDao.pauseAllStaleActive("Нажмите ▶ чтобы продолжить")
            }
        }
    }

    suspend fun enqueue(request: DownloadRequest): String = enqueueBatch(listOf(request)).first()

    suspend fun enqueueBatch(requests: List<DownloadRequest>): List<String> = withContext(Dispatchers.IO) {
        if (requests.isEmpty()) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val ids = mutableListOf<String>()
        var shouldStartService = false

        for ((index, request) in requests.withIndex()) {
            val taskId = buildTaskId(request)
            ids.add(taskId)

            val existing = downloadDao.getById(taskId)
            if (existing != null &&
                existing.status == DownloadStatus.COMPLETED.name &&
                DownloadStorageHelper.exportedFileExists(context, existing.localFilePath, existing.contentUri)
            ) {
                continue
            }
            if (existing != null &&
                existing.streamUrl == request.streamUrl &&
                (existing.status == DownloadStatus.QUEUED.name || existing.status == DownloadStatus.DOWNLOADING.name)
            ) {
                shouldStartService = true
                continue
            }

            val isHls = request.isHls || request.streamUrl.contains(".m3u8", ignoreCase = true)
            val fileName = FilenameSanitizer.buildVideoFileName(
                filmTitle = request.filmTitle,
                season = request.season,
                episode = request.episode,
                voiceName = request.voiceName,
                quality = request.quality,
                isHls = isHls
            )

            val keepProgress = existing != null &&
                existing.streamUrl == request.streamUrl &&
                existing.status == DownloadStatus.PAUSED.name

            if (existing != null && !keepProgress) {
                DownloadStorageHelper.cleanupTaskTempDir(context, taskId)
            }

            val entity = DownloadEntity(
                id = taskId,
                filmId = request.filmId,
                filmTitle = request.filmTitle,
                posterUrl = request.posterUrl,
                voiceId = request.voiceId,
                voiceName = request.voiceName,
                season = request.season,
                episode = request.episode,
                quality = request.quality,
                streamUrl = request.streamUrl,
                isHls = isHls,
                subtitleUrl = request.subtitleUrl,
                subtitleLang = request.subtitleLang,
                fileName = fileName,
                localFilePath = null,
                contentUri = null,
                subtitleLocalPath = null,
                totalBytes = if (keepProgress) existing!!.totalBytes else 0L,
                downloadedBytes = if (keepProgress) existing!!.downloadedBytes else 0L,
                speedBytesPerSec = 0L,
                status = DownloadStatus.QUEUED.name,
                errorMessage = null,
                createdAt = now + index
            )
            downloadDao.upsert(entity)
            shouldStartService = true
        }
        if (shouldStartService) {
            DownloadForegroundService.start(context)
        }
        ids
    }

    suspend fun pause(taskId: String) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getById(taskId) ?: return@withContext
        if (existing.status == DownloadStatus.COMPLETED.name) return@withContext
        downloadDao.updateStatusAndSpeed(
            id = taskId,
            status = DownloadStatus.PAUSED.name,
            speedBytesPerSec = 0L,
            errorMessage = null
        )
        DownloadForegroundService.pauseTask(context, taskId)
        runCatching {
            NotificationManagerCompat.from(context).cancel(DownloadWorker.notificationIdFor(taskId))
        }
    }

    suspend fun resume(taskId: String) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getById(taskId) ?: return@withContext
        if (existing.status == DownloadStatus.COMPLETED.name) return@withContext
        downloadDao.updateStatusAndSpeed(
            id = taskId,
            status = DownloadStatus.QUEUED.name,
            speedBytesPerSec = 0L,
            errorMessage = null
        )
        DownloadForegroundService.start(context)
    }

    suspend fun retry(taskId: String) {
        resume(taskId)
    }

    suspend fun cancelAndDelete(taskId: String) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getById(taskId)
        downloadDao.updateStatusAndSpeed(
            id = taskId,
            status = DownloadStatus.CANCELED.name,
            speedBytesPerSec = 0L,
            errorMessage = null
        )
        DownloadForegroundService.cancelTask(context, taskId)
        runCatching {
            NotificationManagerCompat.from(context).cancel(DownloadWorker.notificationIdFor(taskId))
            NotificationManagerCompat.from(context).cancel(DownloadForegroundService.notificationIdFor(taskId))
        }
        DownloadStorageHelper.cleanupTaskTempDir(context, taskId)
        if (existing != null) {
            DownloadStorageHelper.deleteExportedFiles(
                context = context,
                localFilePath = existing.localFilePath,
                contentUri = existing.contentUri,
                subtitleLocalPath = existing.subtitleLocalPath
            )
        }
        downloadDao.deleteById(taskId)
    }

    suspend fun pauseAll() = withContext(Dispatchers.IO) {
        val pending = runCatching { downloadDao.getPendingOrActive() }.getOrElse { emptyList() }
        downloadDao.pauseAllStaleActive("Приостановлено пользователем")
        DownloadForegroundService.pauseAll(context)
        runCatching {
            val manager = NotificationManagerCompat.from(context)
            pending.forEach { entity ->
                manager.cancel(DownloadWorker.notificationIdFor(entity.id))
            }
        }
    }

    suspend fun resumeAll() = withContext(Dispatchers.IO) {
        val all = downloadDao.observeAll().first()
        val paused = all.filter { it.status == DownloadStatus.PAUSED.name }
        if (paused.isEmpty()) return@withContext
        paused.forEach { entity ->
            downloadDao.updateStatusAndSpeed(
                id = entity.id,
                status = DownloadStatus.QUEUED.name,
                speedBytesPerSec = 0L,
                errorMessage = null
            )
        }
        DownloadForegroundService.start(context)
    }

    suspend fun deleteTasks(taskIds: List<String>) = withContext(Dispatchers.IO) {
        taskIds.distinct().forEach { taskId ->
            cancelAndDelete(taskId)
        }
    }

    suspend fun saveWatchProgress(progress: WatchProgressInfo) = withContext(Dispatchers.IO) {
        watchProgressDao.upsert(WatchProgressEntity.fromDomain(progress))
    }

    suspend fun getWatchProgress(key: String): WatchProgressInfo? = withContext(Dispatchers.IO) {
        watchProgressDao.getByKey(key)?.toDomain()
    }

    suspend fun getLatestFilmProgress(filmId: Int): WatchProgressInfo? = withContext(Dispatchers.IO) {
        watchProgressDao.getLatestForFilm(filmId)?.toDomain()
    }

    suspend fun deleteWatchProgress(key: String) = withContext(Dispatchers.IO) {
        watchProgressDao.deleteByKey(key)
    }

    suspend fun addSearchQuery(query: String) = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext
        searchHistoryDao.upsert(SearchHistoryEntity(query = trimmed, timestamp = System.currentTimeMillis()))
    }

    suspend fun removeSearchQuery(query: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.delete(query)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAll()
    }

    suspend fun toggleLocalBookmark(film: FilmItem): Boolean = withContext(Dispatchers.IO) {
        val url = film.url.trim()
        if (url.isEmpty()) return@withContext false
        val existing = localBookmarkDao.getByUrl(url)
        if (existing != null) {
            localBookmarkDao.deleteByUrl(url)
            false
        } else {
            localBookmarkDao.upsert(LocalBookmarkEntity.fromFilmItem(film.copy(url = url)))
            true
        }
    }

    suspend fun addLocalBookmark(film: FilmItem) = withContext(Dispatchers.IO) {
        val url = film.url.trim()
        if (url.isEmpty()) return@withContext
        localBookmarkDao.upsert(LocalBookmarkEntity.fromFilmItem(film.copy(url = url)))
    }

    suspend fun removeLocalBookmark(url: String) = withContext(Dispatchers.IO) {
        val clean = url.trim()
        if (clean.isEmpty()) return@withContext
        localBookmarkDao.deleteByUrl(clean)
    }

    fun getTotalDownloadedBytes(tasks: List<DownloadTaskInfo>): Long {
        return tasks
            .filter { it.status != DownloadStatus.CANCELED }
            .sumOf { task ->
                if (task.status == DownloadStatus.COMPLETED && task.totalBytes > 0L) {
                    maxOf(task.totalBytes, task.downloadedBytes)
                } else {
                    task.downloadedBytes.coerceAtLeast(0L)
                }
            }
    }

    private fun buildTaskId(request: DownloadRequest): String {
        val voice = FilenameSanitizer.sanitizeComponent(request.voiceId, maxLength = 20).ifEmpty { "default" }
        val season = request.season?.let { FilenameSanitizer.sanitizeComponent(it, maxLength = 12) }.orEmpty()
            .ifEmpty { "movie" }
        val episode = request.episode?.let { FilenameSanitizer.sanitizeComponent(it, maxLength = 12) }.orEmpty()
            .ifEmpty { "0" }
        val quality = FilenameSanitizer.sanitizeComponent(request.quality, maxLength = 20).ifEmpty { "auto" }
        return "${request.filmId}_${voice}_${season}_${episode}_${quality}"
    }
}

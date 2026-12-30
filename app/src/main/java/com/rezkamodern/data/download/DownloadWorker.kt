package com.rezkamodern.data.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale

class DownloadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val CHANNEL_ID = "rezkaflow_downloads"
        const val MAX_RUN_ATTEMPTS = 4
        private const val TAG = "DownloadWorker"
        private const val CHANNEL_NAME = "Загрузки RezkaFlow"
        private const val NOTIFICATION_ID_BASE = 10_000
        private const val NOTIFICATION_UPDATE_INTERVAL_MS = 600L

        fun notificationIdFor(taskId: String): Int =
            NOTIFICATION_ID_BASE + (taskId.hashCode() and 0x7FFF)
    }

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()

        ensureNotificationChannel()

        val db = DownloadDepsHolder.databaseProvider()
        val dao = db.downloadDao()
        val appSettings = DownloadDepsHolder.appSettingsProvider()
        val httpClient = DownloadDepsHolder.httpClientProvider()

        val entity = dao.getById(taskId) ?: return Result.success()
        val initialTask = entity.toDomain()

        when (initialTask.status) {
            DownloadStatus.COMPLETED,
            DownloadStatus.CANCELED,
            DownloadStatus.PAUSED -> return Result.success()
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING,
            DownloadStatus.FAILED -> Unit
        }

        val notificationId = notificationIdFor(taskId)
        val displayTitle = formatDisplayTitle(initialTask)
        trySetForeground(
            notificationId = notificationId,
            title = displayTitle,
            contentText = "Подготовка загрузки...",
            progressPercent = 0,
            indeterminate = true
        )

        dao.updateStatusAndSpeed(
            id = taskId,
            status = DownloadStatus.DOWNLOADING.name,
            speedBytesPerSec = 0L,
            errorMessage = null
        )

        val settings = appSettings.getCurrent()
        val engine = DownloadEngine(applicationContext, httpClient)
        val hlsDownloader = HlsDownloader(applicationContext, httpClient, engine)

        var lastNotificationMs = 0L

        val checkControl: suspend () -> Unit = {
            when (dao.getStatus(taskId)) {
                null, DownloadStatus.CANCELED.name -> throw DownloadCanceledException()
                DownloadStatus.PAUSED.name -> throw DownloadPausedException()
                else -> Unit
            }
        }

        val onProgress: suspend (DownloadProgressUpdate) -> Unit = { update ->
            dao.updateProgress(
                id = taskId,
                downloadedBytes = update.downloadedBytes,
                totalBytes = update.totalBytes,
                speedBytesPerSec = update.speedBytesPerSec
            )
            val now = System.currentTimeMillis()
            if (now - lastNotificationMs >= NOTIFICATION_UPDATE_INTERVAL_MS) {
                lastNotificationMs = now
                val percent = if (update.totalBytes > 0L) {
                    ((update.downloadedBytes * 100L) / update.totalBytes).toInt().coerceIn(0, 100)
                } else {
                    0
                }
                val text = formatProgressText(
                    downloaded = update.downloadedBytes,
                    total = update.totalBytes,
                    speed = update.speedBytesPerSec
                )
                tryNotify(
                    notificationId = notificationId,
                    notification = buildProgressNotification(
                        title = displayTitle,
                        contentText = text,
                        progressPercent = percent,
                        indeterminate = update.totalBytes <= 0L
                    )
                )
            }
        }

        return try {
            val isHls = initialTask.isHls ||
                initialTask.streamUrl.contains(".m3u8", ignoreCase = true)

            val completion = if (isHls) {
                hlsDownloader.download(
                    task = initialTask,
                    settings = settings,
                    checkControl = checkControl,
                    onProgress = onProgress
                )
            } else {
                engine.download(
                    task = initialTask,
                    settings = settings,
                    checkControl = checkControl,
                    onProgress = onProgress
                )
            }

            // Guard against a late cancel/pause right as export completed
            val finalStatus = dao.getStatus(taskId)
            if (finalStatus == null || finalStatus == DownloadStatus.CANCELED.name) {
                DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
                DownloadStorageHelper.deleteExportedFiles(
                    context = applicationContext,
                    localFilePath = completion.localFilePath,
                    contentUri = completion.contentUri,
                    subtitleLocalPath = completion.subtitleLocalPath
                )
                cancelNotification(notificationId)
                return Result.success()
            }

            dao.markCompleted(
                id = taskId,
                localFilePath = completion.localFilePath,
                contentUri = completion.contentUri,
                subtitleLocalPath = completion.subtitleLocalPath,
                totalBytes = completion.totalBytes,
                downloadedBytes = completion.totalBytes
            )
            DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
            tryNotify(
                notificationId = notificationId,
                notification = buildFinishedNotification(
                    title = displayTitle,
                    contentText = "Загружено • ${formatSizeMb(completion.totalBytes)}",
                    isError = false
                )
            )
            Result.success()
        } catch (_: DownloadPausedException) {
            withContext(NonCancellable) {
                dao.updateStatusAndSpeed(
                    id = taskId,
                    status = DownloadStatus.PAUSED.name,
                    speedBytesPerSec = 0L,
                    errorMessage = null
                )
                cancelNotification(notificationId)
            }
            Result.success()
        } catch (_: DownloadCanceledException) {
            withContext(NonCancellable) {
                DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
                cancelNotification(notificationId)
            }
            Result.success()
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                when (dao.getStatus(taskId)) {
                    null, DownloadStatus.CANCELED.name -> {
                        DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
                        cancelNotification(notificationId)
                    }
                    DownloadStatus.PAUSED.name -> {
                        dao.updateStatusAndSpeed(
                            id = taskId,
                            status = DownloadStatus.PAUSED.name,
                            speedBytesPerSec = 0L,
                            errorMessage = null
                        )
                        cancelNotification(notificationId)
                    }
                    DownloadStatus.DOWNLOADING.name -> {
                        dao.updateStatusAndSpeed(
                            id = taskId,
                            status = DownloadStatus.QUEUED.name,
                            speedBytesPerSec = 0L,
                            errorMessage = null
                        )
                        cancelNotification(notificationId)
                    }
                    else -> cancelNotification(notificationId)
                }
            }
            throw e
        } catch (e: DownloadPermanentException) {
            Log.w(TAG, "Permanent download failure for $taskId: ${e.userMessage}", e)
            dao.markFailed(taskId, e.userMessage)
            tryNotify(
                notificationId = notificationId,
                notification = buildFinishedNotification(
                    title = displayTitle,
                    contentText = e.userMessage,
                    isError = true
                )
            )
            Result.failure()
        } catch (e: Exception) {
            Log.w(TAG, "Download error for $taskId (attempt $runAttemptCount): ${e.message}", e)
            val userMsg = toRussianErrorMessage(e)
            if (runAttemptCount < MAX_RUN_ATTEMPTS - 1) {
                dao.updateStatusAndSpeed(
                    id = taskId,
                    status = DownloadStatus.QUEUED.name,
                    speedBytesPerSec = 0L,
                    errorMessage = "Повтор загрузки: $userMsg"
                )
                cancelNotification(notificationId)
                Result.retry()
            } else {
                dao.markFailed(taskId, userMsg)
                tryNotify(
                    notificationId = notificationId,
                    notification = buildFinishedNotification(
                        title = displayTitle,
                        contentText = userMsg,
                        isError = true
                    )
                )
                Result.failure()
            }
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE)
                    as? NotificationManager ?: return
                val existing = manager.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Уведомления о ходе загрузки фильмов и сериалов"
                        setShowBadge(false)
                    }
                    manager.createNotificationChannel(channel)
                }
            }.onFailure {
                Log.w(TAG, "Could not create notification channel", it)
            }
        }
    }

    private suspend fun trySetForeground(
        notificationId: Int,
        title: String,
        contentText: String,
        progressPercent: Int,
        indeterminate: Boolean
    ) {
        runCatching {
            val notification = buildProgressNotification(
                title = title,
                contentText = contentText,
                progressPercent = progressPercent,
                indeterminate = indeterminate
            )
            val info = createForegroundInfo(notificationId, notification)
            setForeground(info)
        }.onFailure {
            // Never abort download if POST_NOTIFICATIONS is denied or background FGS start is restricted
            Log.w(TAG, "setForeground skipped: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    private fun createForegroundInfo(
        notificationId: Int,
        notification: Notification
    ): ForegroundInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                notificationId,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }

    private fun buildProgressNotification(
        title: String,
        contentText: String,
        progressPercent: Int,
        indeterminate: Boolean
    ): Notification {
        return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(100, progressPercent.coerceIn(0, 100), indeterminate)
            .build()
    }

    private fun buildFinishedNotification(
        title: String,
        contentText: String,
        isError: Boolean
    ): Notification {
        val icon = if (isError) {
            android.R.drawable.stat_notify_error
        } else {
            android.R.drawable.stat_sys_download_done
        }
        return NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(contentText)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun tryNotify(notificationId: Int, notification: Notification) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        }.onFailure {
            Log.w(TAG, "Notification update skipped: ${it.message}")
        }
    }

    private fun cancelNotification(notificationId: Int) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).cancel(notificationId)
        }
    }

    private fun formatDisplayTitle(task: DownloadTaskInfo): String {
        return buildString {
            append(task.filmTitle)
            if (!task.season.isNullOrBlank() && !task.episode.isNullOrBlank()) {
                append(" • S${task.season} E${task.episode}")
            } else if (!task.episode.isNullOrBlank()) {
                append(" • E${task.episode}")
            }
        }
    }

    private fun formatProgressText(downloaded: Long, total: Long, speed: Long): String {
        val downloadedStr = formatSizeMb(downloaded)
        val speedStr = if (speed > 0L) " • ${formatSpeedMb(speed)}" else ""
        return if (total > 0L) {
            "$downloadedStr / ${formatSizeMb(total)}$speedStr"
        } else {
            "$downloadedStr$speedStr"
        }
    }

    private fun formatSizeMb(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format(Locale.US, "%.2f ГБ", mb / 1024.0)
        } else {
            String.format(Locale.US, "%.1f МБ", mb)
        }
    }

    private fun formatSpeedMb(bytesPerSec: Long): String {
        val mbPerSec = bytesPerSec.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0)
        return if (mbPerSec >= 1.0) {
            String.format(Locale.US, "%.1f МБ/с", mbPerSec)
        } else {
            val kbPerSec = bytesPerSec.coerceAtLeast(0L).toDouble() / 1024.0
            String.format(Locale.US, "%.0f КБ/с", kbPerSec)
        }
    }

    private fun toRussianErrorMessage(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            error is java.net.UnknownHostException -> "Нет подключения к серверу"
            error is java.net.SocketTimeoutException -> "Превышено время ожидания сервера"
            error is java.io.InterruptedIOException -> "Соединение прервано"
            error is IOException && msg.contains("ENOSPC", ignoreCase = true) -> "Недостаточно свободного места"
            error is IOException && msg.contains("HTTP ", ignoreCase = true) -> "Ошибка сервера ($msg)"
            msg.isNotBlank() -> msg.take(120)
            else -> "Ошибка загрузки"
        }
    }
}

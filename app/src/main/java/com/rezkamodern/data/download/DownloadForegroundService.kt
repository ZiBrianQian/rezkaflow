package com.rezkamodern.data.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.rezkamodern.MainActivity
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class DownloadForegroundService : Service() {

    companion object {
        private const val TAG = "DownloadFgService"
        private const val MAX_CONCURRENT_DOWNLOADS = 2
        private const val NOTIFICATION_UPDATE_INTERVAL_MS = 600L
        private const val WAKELOCK_TIMEOUT_MS = 6L * 60L * 60L * 1000L
        private const val URL_REFRESH_AGE_THRESHOLD_MS = 2L * 60L * 60L * 1000L

        const val CHANNEL_ACTIVE_ID = "rezkaflow_downloads_active"
        const val CHANNEL_DONE_ID = "rezkaflow_downloads_done"
        const val SUMMARY_NOTIFICATION_ID = 9_001
        private const val FINISHED_NOTIFICATION_ID_BASE = 20_000

        const val ACTION_SYNC_QUEUE = "com.rezkamodern.download.ACTION_SYNC_QUEUE"
        const val ACTION_PAUSE = "com.rezkamodern.download.ACTION_PAUSE"
        const val ACTION_CANCEL = "com.rezkamodern.download.ACTION_CANCEL"
        const val ACTION_PAUSE_ALL = "com.rezkamodern.download.ACTION_PAUSE_ALL"
        const val EXTRA_TASK_ID = "extra_task_id"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun notificationIdFor(taskId: String): Int =
            FINISHED_NOTIFICATION_ID_BASE + (taskId.hashCode() and 0x7FFF)

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            val intent = Intent(appCtx, DownloadForegroundService::class.java).apply {
                action = ACTION_SYNC_QUEUE
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "startForegroundService failed, trying startService fallback", e)
                runCatching { appCtx.startService(intent) }
                    .onFailure { Log.e(TAG, "startService fallback also failed", it) }
            } catch (e: SecurityException) {
                Log.w(TAG, "startForegroundService security exception, trying startService fallback", e)
                runCatching { appCtx.startService(intent) }
                    .onFailure { Log.e(TAG, "startService fallback also failed", it) }
            }
        }

        fun pauseTask(context: Context, taskId: String) {
            if (!isRunning) return
            val appCtx = context.applicationContext ?: context
            val intent = Intent(appCtx, DownloadForegroundService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_TASK_ID, taskId)
            }
            runCatching { appCtx.startService(intent) }
                .onFailure { Log.w(TAG, "pauseTask signal failed for $taskId", it) }
        }

        fun pauseAll(context: Context) {
            if (!isRunning) return
            val appCtx = context.applicationContext ?: context
            val intent = Intent(appCtx, DownloadForegroundService::class.java).apply {
                action = ACTION_PAUSE_ALL
            }
            runCatching { appCtx.startService(intent) }
                .onFailure { Log.w(TAG, "pauseAll signal failed", it) }
        }

        fun cancelTask(context: Context, taskId: String) {
            if (!isRunning) return
            val appCtx = context.applicationContext ?: context
            val intent = Intent(appCtx, DownloadForegroundService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_TASK_ID, taskId)
            }
            runCatching { appCtx.startService(intent) }
                .onFailure { Log.w(TAG, "cancelTask signal failed for $taskId", it) }
        }
    }

    private data class ActiveSnapshot(
        val taskId: String,
        val displayTitle: String,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val speedBytesPerSec: Long = 0L,
        val statusText: String = "Подключение к серверу...",
        val startedAtMs: Long = System.currentTimeMillis()
    )

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()
    private val runningJobs = ConcurrentHashMap<String, Job>()
    private val activeSnapshots = ConcurrentHashMap<String, ActiveSnapshot>()
    private val lastNotifyAtMs = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile
    private var queuedRemainingCount: Int = 0
    @Volatile
    private var shuttingDown: Boolean = false

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        shuttingDown = false
        ensureNotificationChannels()
        acquireWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always promote immediately to foreground to satisfy Android 8+/14+/15 FGS contract.
        promoteToForeground(buildActiveNotification(primary = null, extraCount = 0))

        when (intent?.action) {
            ACTION_PAUSE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (!taskId.isNullOrBlank()) {
                    serviceScope.launch { handlePauseTask(taskId) }
                } else {
                    serviceScope.launch { pumpQueue() }
                }
            }
            ACTION_CANCEL -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                if (!taskId.isNullOrBlank()) {
                    serviceScope.launch { handleCancelTask(taskId) }
                } else {
                    serviceScope.launch { pumpQueue() }
                }
            }
            ACTION_PAUSE_ALL -> {
                serviceScope.launch { handlePauseAll("Приостановлено пользователем") }
            }
            else -> {
                serviceScope.launch { pumpQueue() }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w(TAG, "Foreground service timeout reached (startId=$startId, fgsType=$fgsType)")
        shuttingDown = true
        val db = runCatching { DownloadDepsHolder.databaseProvider() }.getOrNull()
        val activeIds = runningJobs.keys().toList()
        runningJobs.values.forEach { it.cancel() }
        runningJobs.clear()
        activeSnapshots.clear()
        if (db != null) {
            val dao = db.downloadDao()
            serviceScope.launch(NonCancellable) {
                activeIds.forEach { id ->
                    runCatching {
                        dao.updateStatusAndSpeed(
                            id = id,
                            status = DownloadStatus.PAUSED.name,
                            speedBytesPerSec = 0L,
                            errorMessage = "Приостановлено системой — нажмите ▶ для продолжения"
                        )
                    }
                }
                runCatching {
                    dao.pauseAllStaleActive("Приостановлено системой — нажмите ▶ для продолжения")
                }
            }
        }
        finishService()
    }

    override fun onDestroy() {
        isRunning = false
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private suspend fun handlePauseTask(taskId: String) {
        val dao = DownloadDepsHolder.databaseProvider().downloadDao()
        runCatching {
            val currentStatus = dao.getStatus(taskId)
            if (currentStatus != null && currentStatus != DownloadStatus.COMPLETED.name) {
                dao.updateStatusAndSpeed(
                    id = taskId,
                    status = DownloadStatus.PAUSED.name,
                    speedBytesPerSec = 0L,
                    errorMessage = null
                )
            }
        }
        runningJobs.remove(taskId)?.cancel()
        activeSnapshots.remove(taskId)
        updateActiveNotification(force = true)
        pumpQueue()
    }

    private suspend fun handleCancelTask(taskId: String) {
        val dao = DownloadDepsHolder.databaseProvider().downloadDao()
        val existing = runCatching { dao.getById(taskId) }.getOrNull()
        runCatching {
            if (existing != null) {
                dao.updateStatusAndSpeed(
                    id = taskId,
                    status = DownloadStatus.CANCELED.name,
                    speedBytesPerSec = 0L,
                    errorMessage = null
                )
            }
        }
        runningJobs.remove(taskId)?.cancel()
        activeSnapshots.remove(taskId)
        DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
        if (existing != null) {
            DownloadStorageHelper.deleteExportedFiles(
                context = applicationContext,
                localFilePath = existing.localFilePath,
                contentUri = existing.contentUri,
                subtitleLocalPath = existing.subtitleLocalPath
            )
            runCatching { dao.deleteById(taskId) }
        }
        cancelFinishedNotification(taskId)
        updateActiveNotification(force = true)
        pumpQueue()
    }

    private suspend fun handlePauseAll(reason: String) {
        val dao = DownloadDepsHolder.databaseProvider().downloadDao()
        runningJobs.values.forEach { it.cancel() }
        runningJobs.clear()
        activeSnapshots.clear()
        runCatching { dao.pauseAllStaleActive(reason) }
        finishService()
    }

    private suspend fun pumpQueue() {
        if (shuttingDown) return
        queueMutex.withLock {
            if (shuttingDown) return
            val dao = DownloadDepsHolder.databaseProvider().downloadDao()
            val pending = runCatching { dao.getPendingOrActive() }.getOrElse { emptyList() }

            val candidates = pending.filter { !runningJobs.containsKey(it.id) }
            val availableSlots = (MAX_CONCURRENT_DOWNLOADS - runningJobs.size).coerceAtLeast(0)

            if (availableSlots > 0 && candidates.isNotEmpty()) {
                val appSettings = DownloadDepsHolder.appSettingsProvider()
                val settings = appSettings.getCurrent()
                val hasWifi = !settings.wifiOnlyDownloads || isWifiOrEthernetConnected()

                if (!hasWifi) {
                    for (entity in candidates) {
                        dao.updateStatusAndSpeed(
                            id = entity.id,
                            status = DownloadStatus.PAUSED.name,
                            speedBytesPerSec = 0L,
                            errorMessage = "Ожидание Wi-Fi (включено в настройках)"
                        )
                    }
                    queuedRemainingCount = 0
                } else {
                    val toStart = candidates.take(availableSlots)
                    queuedRemainingCount = (candidates.size - toStart.size).coerceAtLeast(0)
                    for (entity in toStart) {
                        val task = entity.toDomain()
                        startTaskJob(task)
                    }
                }
            } else {
                queuedRemainingCount = candidates.size
            }

            if (runningJobs.isEmpty()) {
                // Re-check once more in case another item was enqueued before shutdown
                val stillPending = runCatching { dao.getPendingOrActive() }.getOrElse { emptyList() }
                if (stillPending.isEmpty()) {
                    finishService()
                    return
                }
            }

            updateActiveNotification(force = true)
        }
    }

    private fun startTaskJob(initialTask: DownloadTaskInfo) {
        val taskId = initialTask.id
        val displayTitle = formatDisplayTitle(initialTask)
        activeSnapshots[taskId] = ActiveSnapshot(
            taskId = taskId,
            displayTitle = displayTitle,
            downloadedBytes = initialTask.downloadedBytes,
            totalBytes = initialTask.totalBytes,
            speedBytesPerSec = 0L,
            statusText = "Подключение к серверу..."
        )

        val job = serviceScope.launch {
            val db = DownloadDepsHolder.databaseProvider()
            val dao = db.downloadDao()
            val appSettings = DownloadDepsHolder.appSettingsProvider()
            val httpClient = DownloadDepsHolder.httpClientProvider()
            val engine = DownloadEngine(applicationContext, httpClient)
            val hlsDownloader = HlsDownloader(applicationContext, httpClient, engine)

            try {
                val currentStatus = dao.getStatus(taskId)
                if (currentStatus == null ||
                    currentStatus == DownloadStatus.COMPLETED.name ||
                    currentStatus == DownloadStatus.PAUSED.name ||
                    currentStatus == DownloadStatus.CANCELED.name
                ) {
                    return@launch
                }

                val settings = appSettings.getCurrent()
                if (settings.wifiOnlyDownloads && !isWifiOrEthernetConnected()) {
                    dao.updateStatusAndSpeed(
                        id = taskId,
                        status = DownloadStatus.PAUSED.name,
                        speedBytesPerSec = 0L,
                        errorMessage = "Ожидание Wi-Fi (включено в настройках)"
                    )
                    return@launch
                }

                dao.updateStatusAndSpeed(
                    id = taskId,
                    status = DownloadStatus.DOWNLOADING.name,
                    speedBytesPerSec = 0L,
                    errorMessage = null
                )
                updateActiveNotification(force = true)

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
                    val prev = activeSnapshots[taskId]
                    val nextStatusText = formatProgressText(
                        downloaded = update.downloadedBytes,
                        total = update.totalBytes,
                        speed = update.speedBytesPerSec
                    )
                    activeSnapshots[taskId] = ActiveSnapshot(
                        taskId = taskId,
                        displayTitle = displayTitle,
                        downloadedBytes = update.downloadedBytes,
                        totalBytes = update.totalBytes,
                        speedBytesPerSec = update.speedBytesPerSec,
                        statusText = nextStatusText,
                        startedAtMs = prev?.startedAtMs ?: System.currentTimeMillis()
                    )
                    updateActiveNotification(force = false)
                }

                var activeTask = initialTask
                var urlRefreshedInRun = false

                // Proactive refresh when resuming a stale task (>2h old with partial bytes)
                val taskAgeMs = System.currentTimeMillis() - activeTask.createdAt
                if (activeTask.downloadedBytes > 0L && taskAgeMs > URL_REFRESH_AGE_THRESHOLD_MS) {
                    val refreshProvider = DownloadDepsHolder.refreshStreamUrlProvider
                    if (refreshProvider != null) {
                        urlRefreshedInRun = true
                        updateRefreshingSnapshot(taskId, displayTitle, activeTask)
                        val freshUrl = tryRefreshStreamUrl(refreshProvider, activeTask)
                        if (!freshUrl.isNullOrBlank() && freshUrl != activeTask.streamUrl) {
                            Log.i(TAG, "Proactively refreshed CDN stream URL for $taskId")
                            dao.updateStreamUrl(taskId, freshUrl)
                            activeTask = activeTask.copy(streamUrl = freshUrl)
                        }
                        checkControl()
                    }
                }

                var completion: DownloadCompletion? = null
                while (completion == null) {
                    val isHls = activeTask.isHls ||
                        activeTask.streamUrl.contains(".m3u8", ignoreCase = true)
                    try {
                        completion = if (isHls) {
                            hlsDownloader.download(
                                task = activeTask,
                                settings = settings,
                                checkControl = checkControl,
                                onProgress = onProgress
                            )
                        } else {
                            engine.download(
                                task = activeTask,
                                settings = settings,
                                checkControl = checkControl,
                                onProgress = onProgress
                            )
                        }
                    } catch (e: DownloadPermanentException) {
                        if (!urlRefreshedInRun && isExpiredOrForbiddenHttpError(e)) {
                            val refreshProvider = DownloadDepsHolder.refreshStreamUrlProvider
                            urlRefreshedInRun = true
                            if (refreshProvider != null) {
                                updateRefreshingSnapshot(taskId, displayTitle, activeTask)
                                val freshUrl = tryRefreshStreamUrl(refreshProvider, activeTask)
                                if (!freshUrl.isNullOrBlank()) {
                                    Log.i(TAG, "Refreshed expired CDN stream URL after HTTP error for $taskId")
                                    dao.updateStreamUrl(taskId, freshUrl)
                                    activeTask = activeTask.copy(streamUrl = freshUrl)
                                    checkControl()
                                    continue
                                }
                            }
                        }
                        throw e
                    }
                }

                val finalStatus = dao.getStatus(taskId)
                if (finalStatus == null || finalStatus == DownloadStatus.CANCELED.name) {
                    DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
                    DownloadStorageHelper.deleteExportedFiles(
                        context = applicationContext,
                        localFilePath = completion.localFilePath,
                        contentUri = completion.contentUri,
                        subtitleLocalPath = completion.subtitleLocalPath
                    )
                    return@launch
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
                    notificationIdFor(taskId),
                    buildFinishedNotification(
                        title = displayTitle,
                        contentText = "Загружено • ${formatSizeMb(completion.totalBytes)} • Загрузки/RezkaFlow",
                        isError = false
                    )
                )
            } catch (_: DownloadPausedException) {
                withContext(NonCancellable) {
                    val status = dao.getStatus(taskId)
                    if (status != null && status != DownloadStatus.CANCELED.name && status != DownloadStatus.COMPLETED.name) {
                        dao.updateStatusAndSpeed(
                            id = taskId,
                            status = DownloadStatus.PAUSED.name,
                            speedBytesPerSec = 0L,
                            errorMessage = null
                        )
                    }
                }
            } catch (_: DownloadCanceledException) {
                withContext(NonCancellable) {
                    DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
                }
            } catch (e: CancellationException) {
                withContext(NonCancellable) {
                    when (dao.getStatus(taskId)) {
                        null, DownloadStatus.CANCELED.name -> {
                            DownloadStorageHelper.cleanupTaskTempDir(applicationContext, taskId)
                        }
                        DownloadStatus.DOWNLOADING.name -> {
                            dao.updateStatusAndSpeed(
                                id = taskId,
                                status = DownloadStatus.PAUSED.name,
                                speedBytesPerSec = 0L,
                                errorMessage = null
                            )
                        }
                        else -> Unit
                    }
                }
                throw e
            } catch (e: DownloadPermanentException) {
                Log.w(TAG, "Permanent download failure for $taskId: ${e.userMessage}", e)
                withContext(NonCancellable) {
                    dao.markFailed(taskId, e.userMessage)
                    tryNotify(
                        notificationIdFor(taskId),
                        buildFinishedNotification(
                            title = displayTitle,
                            contentText = e.userMessage,
                            isError = true
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Download error for $taskId: ${e.message}", e)
                val userMsg = toRussianErrorMessage(e)
                withContext(NonCancellable) {
                    dao.markFailed(taskId, userMsg)
                    tryNotify(
                        notificationIdFor(taskId),
                        buildFinishedNotification(
                            title = displayTitle,
                            contentText = userMsg,
                            isError = true
                        )
                    )
                }
            } finally {
                runningJobs.remove(taskId)
                activeSnapshots.remove(taskId)
                if (!shuttingDown) {
                    withContext(NonCancellable) {
                        pumpQueue()
                    }
                }
            }
        }
        runningJobs[taskId] = job
    }

    private fun isWifiOrEthernetConnected(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        // Intentionally do NOT check NET_CAPABILITY_VALIDATED because VPNs often omit it.
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun updateActiveNotification(force: Boolean) {
        if (shuttingDown) return
        val now = System.currentTimeMillis()
        val prev = lastNotifyAtMs.get()
        if (!force && now - prev < NOTIFICATION_UPDATE_INTERVAL_MS) return
        if (!force && !lastNotifyAtMs.compareAndSet(prev, now)) return
        if (force) lastNotifyAtMs.set(now)

        val snapshots = activeSnapshots.values.sortedBy { it.startedAtMs }
        val primary = snapshots.firstOrNull()
        val extraCount = (snapshots.size - 1).coerceAtLeast(0) + queuedRemainingCount
        val notification = buildActiveNotification(primary = primary, extraCount = extraCount)
        tryNotify(SUMMARY_NOTIFICATION_ID, notification)
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, SUMMARY_NOTIFICATION_ID, notification, type)
        }.onFailure {
            Log.w(TAG, "startForeground failed: ${it.javaClass.simpleName}: ${it.message}")
        }
    }

    private fun finishService() {
        shuttingDown = true
        isRunning = false
        releaseWakeLock()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        runCatching {
            NotificationManagerCompat.from(applicationContext).cancel(SUMMARY_NOTIFICATION_ID)
        }
        stopSelf()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (manager.getNotificationChannel(CHANNEL_ACTIVE_ID) == null) {
                    val activeChannel = NotificationChannel(
                        CHANNEL_ACTIVE_ID,
                        "Активные загрузки RezkaFlow",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Показывает ход загрузки, скорость и кнопки управления в шторке"
                        setSound(null, null)
                        enableVibration(false)
                        enableLights(false)
                        setShowBadge(false)
                    }
                    manager.createNotificationChannel(activeChannel)
                }
                if (manager.getNotificationChannel(CHANNEL_DONE_ID) == null) {
                    val doneChannel = NotificationChannel(
                        CHANNEL_DONE_ID,
                        "Завершённые загрузки и ошибки",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Уведомления о завершении или ошибке загрузки"
                        setShowBadge(true)
                    }
                    manager.createNotificationChannel(doneChannel)
                }
            }.onFailure {
                Log.w(TAG, "Could not create notification channels", it)
            }
        }
    }

    private fun buildActiveNotification(primary: ActiveSnapshot?, extraCount: Int): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_ROUTE, "downloads")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            9001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ACTIVE_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPendingIntent)

        if (primary == null) {
            return builder
                .setContentTitle("RezkaFlow • Загрузки")
                .setContentText("Подготовка загрузки...")
                .setProgress(100, 0, true)
                .build()
        }

        val percent = if (primary.totalBytes > 0L) {
            ((primary.downloadedBytes * 100L) / primary.totalBytes).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val indeterminate = primary.totalBytes <= 0L

        builder
            .setContentTitle(primary.displayTitle)
            .setContentText(primary.statusText)
            .setProgress(100, percent, indeterminate)

        if (extraCount > 0) {
            builder.setSubText("+$extraCount в очереди")
        }

        val pauseIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_PAUSE
            putExtra(EXTRA_TASK_ID, primary.taskId)
        }
        val pausePendingIntent = PendingIntent.getService(
            this,
            primary.taskId.hashCode() and 0x3FFF,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, DownloadForegroundService::class.java).apply {
            action = ACTION_CANCEL
            putExtra(EXTRA_TASK_ID, primary.taskId)
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            (primary.taskId.hashCode() and 0x3FFF) + 0x4000,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        builder.addAction(0, "Пауза", pausePendingIntent)
        builder.addAction(0, "Отмена", cancelPendingIntent)
        return builder.build()
    }

    private fun buildFinishedNotification(
        title: String,
        contentText: String,
        isError: Boolean
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_ROUTE, "downloads")
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            9002 + (title.hashCode() and 0xFFF),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val icon = if (isError) {
            android.R.drawable.stat_notify_error
        } else {
            android.R.drawable.stat_sys_download_done
        }
        return NotificationCompat.Builder(this, CHANNEL_DONE_ID)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(contentText)
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun tryNotify(notificationId: Int, notification: Notification) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(notificationId, notification)
        }.onFailure {
            Log.w(TAG, "Notification update skipped: ${it.message}")
        }
    }

    private fun cancelFinishedNotification(taskId: String) {
        runCatching {
            NotificationManagerCompat.from(applicationContext).cancel(notificationIdFor(taskId))
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RezkaFlow:Downloads").apply {
                setReferenceCounted(false)
                acquire(WAKELOCK_TIMEOUT_MS)
            }
        }.onFailure {
            Log.w(TAG, "WakeLock acquire skipped: ${it.message}")
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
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
        if (downloaded <= 0L && total <= 0L) {
            return "Подключение к серверу..."
        }
        if (total > 0L && downloaded >= total) {
            return "Сохранение в Загрузки/RezkaFlow..."
        }
        val parts = mutableListOf<String>()
        if (total > 0L) {
            val percent = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
            parts.add("$percent%")
            parts.add("${formatSizeMb(downloaded)} / ${formatSizeMb(total)}")
        } else {
            parts.add(formatSizeMb(downloaded))
        }
        if (speed > 0L) {
            parts.add(formatSpeedMb(speed))
            if (total > downloaded) {
                val eta = formatEta((total - downloaded), speed)
                if (eta.isNotEmpty()) parts.add(eta)
            }
        }
        return parts.joinToString(" • ")
    }

    private fun formatEta(remainingBytes: Long, speedBytesPerSec: Long): String {
        if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return ""
        val sec = (remainingBytes / speedBytesPerSec).coerceAtLeast(1L)
        return when {
            sec < 60L -> "~$sec с"
            sec < 3600L -> "~${(sec + 30L) / 60L} мин"
            else -> {
                val h = sec / 3600L
                val m = ((sec % 3600L) + 30L) / 60L
                "~$h ч $m мин"
            }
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

    private fun updateRefreshingSnapshot(
        taskId: String,
        displayTitle: String,
        task: DownloadTaskInfo
    ) {
        val prev = activeSnapshots[taskId]
        activeSnapshots[taskId] = ActiveSnapshot(
            taskId = taskId,
            displayTitle = displayTitle,
            downloadedBytes = prev?.downloadedBytes ?: task.downloadedBytes,
            totalBytes = prev?.totalBytes ?: task.totalBytes,
            speedBytesPerSec = 0L,
            statusText = "Обновление ссылки...",
            startedAtMs = prev?.startedAtMs ?: System.currentTimeMillis()
        )
        updateActiveNotification(force = true)
    }

    private suspend fun tryRefreshStreamUrl(
        provider: suspend (DownloadTaskInfo) -> String?,
        task: DownloadTaskInfo
    ): String? {
        return try {
            provider(task)?.trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Stream URL refresh failed for ${task.id}: ${e.message}")
            null
        }
    }

    private fun isExpiredOrForbiddenHttpError(error: DownloadPermanentException): Boolean {
        val msg = error.userMessage
        return msg.contains("HTTP 401") ||
            msg.contains("HTTP 403") ||
            msg.contains("HTTP 404") ||
            msg.contains("HTTP 410")
    }
}

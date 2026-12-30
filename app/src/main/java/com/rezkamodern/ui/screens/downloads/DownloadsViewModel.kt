package com.rezkamodern.ui.screens.downloads

import android.os.Environment
import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.domain.model.WatchProgressInfo
import com.rezkamodern.ui.navigation.buildWatchProgressKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CompletedEpisodeUi(
    val task: DownloadTaskInfo,
    val progress: WatchProgressInfo?,
    val isWatched: Boolean,
    val isInProgress: Boolean
)

data class SeriesDownloadFolderUi(
    val filmId: Int,
    val filmTitle: String,
    val posterUrl: String,
    val episodes: List<CompletedEpisodeUi>,
    val totalBytes: Long,
    val watchedCount: Int,
    val nextEpisode: CompletedEpisodeUi,
    val watchedTaskIds: List<String>,
    val offlinePlaylist: List<OfflineEpisodeRef>
)

sealed interface CompletedDownloadEntry {
    val sortTimestamp: Long

    data class SeriesFolder(
        val folder: SeriesDownloadFolderUi,
        override val sortTimestamp: Long
    ) : CompletedDownloadEntry

    data class SingleItem(
        val item: CompletedEpisodeUi,
        val offlinePlaylist: List<OfflineEpisodeRef>,
        override val sortTimestamp: Long
    ) : CompletedDownloadEntry
}

data class DownloadsUiState(
    val activeTasks: List<DownloadTaskInfo> = emptyList(),
    val completedTasks: List<DownloadTaskInfo> = emptyList(),
    val completedEntries: List<CompletedDownloadEntry> = emptyList(),
    val totalDownloadedBytes: Long = 0L,
    val freeStorageBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val activeRunningCount: Int = 0,
    val pausedCount: Int = 0
)

internal fun buildOfflinePlaylist(tasks: List<DownloadTaskInfo>): List<OfflineEpisodeRef> {
    return tasks
        .filter {
            it.status == DownloadStatus.COMPLETED &&
                (!it.contentUri.isNullOrBlank() || !it.localFilePath.isNullOrBlank())
        }
        .sortedWith(
            compareBy<DownloadTaskInfo>(
                { it.season?.toIntOrNull() ?: 0 },
                { it.episode?.toIntOrNull() ?: 0 },
                { it.createdAt }
            )
        )
        .map { task ->
            OfflineEpisodeRef(
                taskId = task.id,
                season = task.season,
                episode = task.episode,
                voiceId = task.voiceId,
                voiceName = task.voiceName,
                quality = task.quality,
                localUri = task.contentUri ?: task.localFilePath.orEmpty(),
                isHls = task.isHls,
                subtitleLocalPath = task.subtitleLocalPath,
                subtitleLang = task.subtitleLang
            )
        }
}

class DownloadsViewModel(
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadFacade.downloadsFlow,
        downloadFacade.watchHistoryFlow
    ) { all, watchHistory ->
        val active = all.filter {
            it.status == DownloadStatus.QUEUED ||
                it.status == DownloadStatus.DOWNLOADING ||
                it.status == DownloadStatus.PAUSED ||
                it.status == DownloadStatus.FAILED
        }
        val completed = all.filter { it.status == DownloadStatus.COMPLETED }
        val activeRunningCount = active.count {
            it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING
        }
        val pausedCount = active.count { it.status == DownloadStatus.PAUSED }

        val historyByKey = watchHistory.associateBy { it.key }
        val historyByEpisode = watchHistory
            .groupBy { Triple(it.filmId, it.season, it.episode) }
            .mapValues { (_, list) -> list.maxByOrNull { it.updatedAt } }

        val completedEntries = completed
            .groupBy { it.filmId }
            .values
            .map { group ->
                val sortedTasks = group.sortedWith(
                    compareBy<DownloadTaskInfo>(
                        { it.season?.toIntOrNull() ?: 0 },
                        { it.episode?.toIntOrNull() ?: 0 },
                        { it.createdAt }
                    )
                )
                val episodeUis = sortedTasks.map { task ->
                    val exactKey = buildWatchProgressKey(
                        filmId = task.filmId,
                        voiceId = task.voiceId,
                        season = task.season,
                        episode = task.episode
                    )
                    val progress = historyByKey[exactKey]
                        ?: historyByEpisode[Triple(task.filmId, task.season, task.episode)]
                    val watched = progress != null &&
                        progress.durationMs > 0L &&
                        (progress.positionMs.toFloat() / progress.durationMs.toFloat()) >= WATCHED_THRESHOLD
                    val inProgress = progress != null && progress.positionMs > 0L && !watched
                    CompletedEpisodeUi(
                        task = task,
                        progress = progress,
                        isWatched = watched,
                        isInProgress = inProgress
                    )
                }
                val playlist = buildOfflinePlaylist(sortedTasks)
                val latestTs = sortedTasks.maxOfOrNull { it.createdAt } ?: 0L

                if (episodeUis.size >= 2) {
                    val representative = sortedTasks.first()
                    val totalBytes = sortedTasks.sumOf { it.totalBytes.coerceAtLeast(it.downloadedBytes) }
                    val watchedItems = episodeUis.filter { it.isWatched }
                    val nextEpisode = episodeUis
                        .filter { it.isInProgress }
                        .maxByOrNull { it.progress?.updatedAt ?: 0L }
                        ?: episodeUis.firstOrNull { !it.isWatched }
                        ?: episodeUis.first()

                    CompletedDownloadEntry.SeriesFolder(
                        folder = SeriesDownloadFolderUi(
                            filmId = representative.filmId,
                            filmTitle = representative.filmTitle,
                            posterUrl = representative.posterUrl,
                            episodes = episodeUis,
                            totalBytes = totalBytes,
                            watchedCount = watchedItems.size,
                            nextEpisode = nextEpisode,
                            watchedTaskIds = watchedItems.map { it.task.id },
                            offlinePlaylist = playlist
                        ),
                        sortTimestamp = latestTs
                    )
                } else {
                    CompletedDownloadEntry.SingleItem(
                        item = episodeUis.first(),
                        offlinePlaylist = playlist,
                        sortTimestamp = latestTs
                    )
                }
            }
            .sortedByDescending { it.sortTimestamp }

        val (freeStorageBytes, totalStorageBytes) = readStorageStats()

        DownloadsUiState(
            activeTasks = active,
            completedTasks = completed,
            completedEntries = completedEntries,
            totalDownloadedBytes = downloadFacade.getTotalDownloadedBytes(all),
            freeStorageBytes = freeStorageBytes,
            totalStorageBytes = totalStorageBytes,
            activeRunningCount = activeRunningCount,
            pausedCount = pausedCount
        )
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun pause(taskId: String) {
        viewModelScope.launch { downloadFacade.pause(taskId) }
    }

    fun resume(taskId: String) {
        viewModelScope.launch { downloadFacade.resume(taskId) }
    }

    fun retry(taskId: String) {
        viewModelScope.launch { downloadFacade.retry(taskId) }
    }

    fun cancelAndDelete(taskId: String) {
        viewModelScope.launch { downloadFacade.cancelAndDelete(taskId) }
    }

    fun pauseAll() {
        viewModelScope.launch { downloadFacade.pauseAll() }
    }

    fun resumeAll() {
        viewModelScope.launch { downloadFacade.resumeAll() }
    }

    fun deleteTasks(taskIds: List<String>) {
        if (taskIds.isEmpty()) return
        viewModelScope.launch { downloadFacade.deleteTasks(taskIds) }
    }

    suspend fun getSavedPositionMs(task: DownloadTaskInfo): Long {
        val key = buildWatchProgressKey(task.filmId, task.voiceId, task.season, task.episode)
        return downloadFacade.getWatchProgress(key)?.positionMs ?: 0L
    }

    private fun readStorageStats(): Pair<Long, Long> {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes.coerceAtLeast(0L) to stat.totalBytes.coerceAtLeast(0L)
        }.getOrDefault(0L to 0L)
    }

    companion object {
        private const val WATCHED_THRESHOLD = 0.90f
    }
}

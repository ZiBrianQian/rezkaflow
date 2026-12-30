package com.rezkamodern.ui.screens.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezkamodern.data.download.DownloadManagerFacade
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val activeTasks: List<DownloadTaskInfo> = emptyList(),
    val completedTasks: List<DownloadTaskInfo> = emptyList(),
    val totalDownloadedBytes: Long = 0L
)

class DownloadsViewModel(
    private val downloadFacade: DownloadManagerFacade
) : ViewModel() {

    val uiState: StateFlow<DownloadsUiState> = downloadFacade.downloadsFlow
        .map { all ->
            val active = all.filter {
                it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.PAUSED ||
                    it.status == DownloadStatus.FAILED
            }
            val completed = all.filter { it.status == DownloadStatus.COMPLETED }
            DownloadsUiState(
                activeTasks = active,
                completedTasks = completed,
                totalDownloadedBytes = downloadFacade.getTotalDownloadedBytes(all)
            )
        }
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

    suspend fun getSavedPositionMs(task: DownloadTaskInfo): Long {
        val key = "${task.filmId}_${task.voiceId}_${task.season ?: "movie"}_${task.episode ?: "0"}"
        return downloadFacade.getWatchProgress(key)?.positionMs ?: 0L
    }
}

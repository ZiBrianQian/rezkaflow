package com.rezkamodern.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.rezkamodern.domain.model.DownloadStatus
import com.rezkamodern.domain.model.DownloadTaskInfo

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val filmId: Int,
    val filmTitle: String,
    val posterUrl: String,
    val voiceId: String,
    val voiceName: String,
    val season: String?,
    val episode: String?,
    val quality: String,
    val streamUrl: String,
    val isHls: Boolean,
    val subtitleUrl: String?,
    val subtitleLang: String?,
    val fileName: String,
    val localFilePath: String?,
    val contentUri: String?,
    val subtitleLocalPath: String?,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val speedBytesPerSec: Long,
    val status: String,
    val errorMessage: String?,
    val createdAt: Long
) {
    fun toDomain(): DownloadTaskInfo = DownloadTaskInfo(
        id = id,
        filmId = filmId,
        filmTitle = filmTitle,
        posterUrl = posterUrl,
        voiceId = voiceId,
        voiceName = voiceName,
        season = season,
        episode = episode,
        quality = quality,
        streamUrl = streamUrl,
        isHls = isHls,
        subtitleUrl = subtitleUrl,
        subtitleLang = subtitleLang,
        fileName = fileName,
        localFilePath = localFilePath,
        contentUri = contentUri,
        subtitleLocalPath = subtitleLocalPath,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        speedBytesPerSec = speedBytesPerSec,
        status = DownloadStatus.entries.firstOrNull { it.name == status } ?: DownloadStatus.FAILED,
        errorMessage = errorMessage,
        createdAt = createdAt
    )
}

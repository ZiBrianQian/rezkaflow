package com.rezkamodern.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezkamodern.data.local.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query(
        "SELECT * FROM downloads " +
            "WHERE filmId = :filmId AND status = 'COMPLETED' " +
            "ORDER BY CAST(season AS INTEGER) ASC, CAST(episode AS INTEGER) ASC, createdAt DESC"
    )
    fun observeCompletedForFilm(filmId: Int): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT status FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getStatus(id: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DownloadEntity>)

    @Query(
        "UPDATE downloads " +
            "SET downloadedBytes = :downloadedBytes, totalBytes = :totalBytes, speedBytesPerSec = :speedBytesPerSec " +
            "WHERE id = :id"
    )
    suspend fun updateProgress(
        id: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long
    )

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, errorMessage: String? = null)

    @Query(
        "UPDATE downloads " +
            "SET status = :status, speedBytesPerSec = :speedBytesPerSec, errorMessage = :errorMessage " +
            "WHERE id = :id"
    )
    suspend fun updateStatusAndSpeed(
        id: String,
        status: String,
        speedBytesPerSec: Long,
        errorMessage: String? = null
    )

    @Query(
        "UPDATE downloads SET " +
            "status = 'COMPLETED', " +
            "localFilePath = :localFilePath, " +
            "contentUri = :contentUri, " +
            "subtitleLocalPath = :subtitleLocalPath, " +
            "totalBytes = :totalBytes, " +
            "downloadedBytes = :downloadedBytes, " +
            "speedBytesPerSec = 0, " +
            "errorMessage = NULL " +
            "WHERE id = :id"
    )
    suspend fun markCompleted(
        id: String,
        localFilePath: String?,
        contentUri: String?,
        subtitleLocalPath: String?,
        totalBytes: Long,
        downloadedBytes: Long
    )

    @Query(
        "UPDATE downloads " +
            "SET status = 'FAILED', speedBytesPerSec = 0, errorMessage = :errorMessage " +
            "WHERE id = :id"
    )
    suspend fun markFailed(id: String, errorMessage: String)

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED', 'DOWNLOADING') ORDER BY createdAt ASC")
    suspend fun getPendingOrActive(): List<DownloadEntity>

    @Query(
        "UPDATE downloads " +
            "SET status = 'PAUSED', speedBytesPerSec = 0, errorMessage = :reason " +
            "WHERE status IN ('QUEUED', 'DOWNLOADING')"
    )
    suspend fun pauseAllStaleActive(reason: String?)

    @Query("UPDATE downloads SET streamUrl = :streamUrl WHERE id = :id")
    suspend fun updateStreamUrl(id: String, streamUrl: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)
}

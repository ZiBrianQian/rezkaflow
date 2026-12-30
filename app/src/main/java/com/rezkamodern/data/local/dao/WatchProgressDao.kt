package com.rezkamodern.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezkamodern.data.local.entity.WatchProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchProgressDao {

    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE `key` = :key LIMIT 1")
    suspend fun getByKey(key: String): WatchProgressEntity?

    @Query("SELECT * FROM watch_progress WHERE filmId = :filmId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestForFilm(filmId: Int): WatchProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchProgressEntity)

    @Query("DELETE FROM watch_progress WHERE `key` = :key")
    suspend fun deleteByKey(key: String)
}

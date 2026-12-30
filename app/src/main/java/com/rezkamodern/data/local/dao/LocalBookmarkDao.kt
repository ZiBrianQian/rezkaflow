package com.rezkamodern.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezkamodern.data.local.entity.LocalBookmarkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalBookmarkDao {

    @Query("SELECT * FROM local_bookmarks ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<LocalBookmarkEntity>>

    @Query("SELECT url FROM local_bookmarks")
    fun observeUrls(): Flow<List<String>>

    @Query("SELECT * FROM local_bookmarks WHERE url = :url LIMIT 1")
    suspend fun getByUrl(url: String): LocalBookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocalBookmarkEntity)

    @Query("DELETE FROM local_bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)

    @Query("DELETE FROM local_bookmarks")
    suspend fun clearAll()
}

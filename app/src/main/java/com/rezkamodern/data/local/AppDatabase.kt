package com.rezkamodern.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.rezkamodern.data.local.dao.DownloadDao
import com.rezkamodern.data.local.dao.SearchHistoryDao
import com.rezkamodern.data.local.dao.WatchProgressDao
import com.rezkamodern.data.local.entity.DownloadEntity
import com.rezkamodern.data.local.entity.SearchHistoryEntity
import com.rezkamodern.data.local.entity.WatchProgressEntity

@Database(
    entities = [
        DownloadEntity::class,
        WatchProgressEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun downloadDao(): DownloadDao
    abstract fun watchProgressDao(): WatchProgressDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        private const val DATABASE_NAME = "rezkaflow.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun create(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}

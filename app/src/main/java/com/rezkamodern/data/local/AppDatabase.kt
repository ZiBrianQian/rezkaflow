package com.rezkamodern.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rezkamodern.data.local.dao.DownloadDao
import com.rezkamodern.data.local.dao.LocalBookmarkDao
import com.rezkamodern.data.local.dao.SearchHistoryDao
import com.rezkamodern.data.local.dao.WatchProgressDao
import com.rezkamodern.data.local.entity.DownloadEntity
import com.rezkamodern.data.local.entity.LocalBookmarkEntity
import com.rezkamodern.data.local.entity.SearchHistoryEntity
import com.rezkamodern.data.local.entity.WatchProgressEntity

@Database(
    entities = [
        DownloadEntity::class,
        WatchProgressEntity::class,
        SearchHistoryEntity::class,
        LocalBookmarkEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun downloadDao(): DownloadDao
    abstract fun watchProgressDao(): WatchProgressDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun localBookmarkDao(): LocalBookmarkDao

    companion object {
        private const val DATABASE_NAME = "rezkaflow.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `local_bookmarks` (
                        `url` TEXT NOT NULL,
                        `filmId` INTEGER,
                        `title` TEXT NOT NULL,
                        `posterUrl` TEXT NOT NULL,
                        `year` TEXT NOT NULL,
                        `country` TEXT NOT NULL,
                        `genre` TEXT NOT NULL,
                        `ratingKp` TEXT NOT NULL,
                        `typeName` TEXT NOT NULL,
                        `subInfo` TEXT NOT NULL,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`url`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun create(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}

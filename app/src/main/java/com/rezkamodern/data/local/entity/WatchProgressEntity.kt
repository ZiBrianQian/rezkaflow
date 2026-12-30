package com.rezkamodern.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.rezkamodern.domain.model.WatchProgressInfo

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val key: String,
    val filmId: Int,
    val filmUrl: String,
    val filmTitle: String,
    val posterUrl: String,
    val voiceId: String,
    val voiceName: String,
    val season: String?,
    val episode: String?,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
) {
    fun toDomain(): WatchProgressInfo = WatchProgressInfo(
        key = key,
        filmId = filmId,
        filmUrl = filmUrl,
        filmTitle = filmTitle,
        posterUrl = posterUrl,
        voiceId = voiceId,
        voiceName = voiceName,
        season = season,
        episode = episode,
        positionMs = positionMs,
        durationMs = durationMs,
        updatedAt = updatedAt
    )

    companion object {
        fun fromDomain(info: WatchProgressInfo): WatchProgressEntity = WatchProgressEntity(
            key = info.key,
            filmId = info.filmId,
            filmUrl = info.filmUrl,
            filmTitle = info.filmTitle,
            posterUrl = info.posterUrl,
            voiceId = info.voiceId,
            voiceName = info.voiceName,
            season = info.season,
            episode = info.episode,
            positionMs = info.positionMs,
            durationMs = info.durationMs,
            updatedAt = info.updatedAt
        )
    }
}

package com.rezkamodern.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType

@Entity(tableName = "local_bookmarks")
data class LocalBookmarkEntity(
    @PrimaryKey val url: String,
    val filmId: Int?,
    val title: String,
    val posterUrl: String,
    val year: String,
    val country: String,
    val genre: String,
    val ratingKp: String,
    val typeName: String,
    val subInfo: String,
    val addedAt: Long
) {
    fun toFilmItem(): FilmItem = FilmItem(
        id = filmId,
        title = title,
        url = url,
        posterUrl = posterUrl,
        year = year,
        country = country,
        genre = genre,
        ratingKp = ratingKp,
        type = FilmType.entries.firstOrNull { it.name == typeName } ?: FilmType.FILM,
        subInfo = subInfo
    )

    companion object {
        fun fromFilmItem(
            film: FilmItem,
            addedAt: Long = System.currentTimeMillis()
        ): LocalBookmarkEntity = LocalBookmarkEntity(
            url = film.url,
            filmId = film.id,
            title = film.title,
            posterUrl = film.posterUrl,
            year = film.year,
            country = film.country,
            genre = film.genre,
            ratingKp = film.ratingKp,
            typeName = film.type.name,
            subInfo = film.subInfo,
            addedAt = addedAt
        )
    }
}

package com.rezkamodern.domain.model

enum class FilmType(
    val displayName: String,
    val pathSegment: String,
    val genreParam: String
) {
    ALL("Все", "", "0"),
    FILM("Фильмы", "films", "1"),
    SERIES("Сериалы", "series", "2"),
    CARTOON("Мультфильмы", "cartoons", "3"),
    ANIME("Аниме", "animation", "82"),
    SHOW("ТВ-шоу", "show", "0")
}

enum class CatalogSort(
    val displayName: String,
    val queryParam: String
) {
    LAST("Последние", "last"),
    POPULAR("Популярные", "popular"),
    WATCHING("Смотрят", "watching"),
    SOON("Скоро", "soon"),
    NEW("Новинки", "new")
}

data class FilmItem(
    val id: Int?,
    val title: String,
    val url: String,
    val posterUrl: String,
    val year: String = "",
    val country: String = "",
    val genre: String = "",
    val ratingKp: String = "",
    val type: FilmType = FilmType.FILM,
    val subInfo: String = ""
)

data class PersonItem(
    val id: Int,
    val name: String,
    val role: String = "",
    val photoUrl: String = "",
    val url: String = ""
)

data class VoiceItem(
    val id: String,
    val name: String,
    val isCamrip: String = "0",
    val isAds: String = "0",
    val isDirector: String = "0",
    val isPremium: Boolean = false,
    val isActive: Boolean = false
)

data class EpisodeItem(
    val seasonId: String,
    val episodeId: String,
    val title: String
)

data class SeasonItem(
    val seasonId: String,
    val title: String,
    val episodes: List<EpisodeItem>
)

data class VideoStream(
    val quality: String,
    val mp4Url: String?,
    val hlsUrl: String?,
    val isPremiumLocked: Boolean = false
) {
    val bestPlayUrl: String?
        get() = hlsUrl ?: mp4Url

    val bestDownloadUrl: String?
        get() = mp4Url ?: hlsUrl
}

data class SubtitleTrack(
    val lang: String,
    val url: String
)

data class StreamBundle(
    val streams: List<VideoStream>,
    val subtitles: List<SubtitleTrack>,
    val thumbnailsUrl: String? = null
)

data class ScheduleEntry(
    val episodeLabel: String,
    val name: String,
    val date: String,
    val isReleased: Boolean,
    val isWatched: Boolean,
    val watchId: Int?,
    val statusText: String
)

data class ScheduleGroup(
    val title: String,
    val items: List<ScheduleEntry>
)

data class CollectionItem(
    val index: Int,
    val title: String,
    val year: String,
    val rating: String,
    val url: String?
)

data class BookmarkCategory(
    val id: String,
    val name: String,
    val url: String = "",
    val count: Int = 0,
    val isChecked: Boolean = false
)

data class WatchLaterItem(
    val id: String,
    val date: String,
    val filmUrl: String,
    val title: String,
    val info: String,
    val posterUrl: String = ""
)

data class SeriesUpdateEntry(
    val filmUrl: String,
    val title: String,
    val season: String,
    val episode: String,
    val voiceName: String,
    val isTracked: Boolean
)

data class SeriesUpdateGroup(
    val dateLabel: String,
    val items: List<SeriesUpdateEntry>
)

data class CommentItem(
    val id: Int,
    val author: String,
    val avatarUrl: String,
    val date: String,
    val text: String,
    val indent: Int,
    val likes: Int,
    val isLiked: Boolean
)

data class GenreOption(
    val name: String,
    val url: String
)

data class CategoryGroup(
    val title: String,
    val url: String,
    val genres: List<GenreOption>
)

data class CategoriesCatalog(
    val groups: List<CategoryGroup>,
    val years: List<String>
)

data class FilmDetails(
    val id: Int,
    val url: String,
    val title: String,
    val originalTitle: String = "",
    val posterUrl: String = "",
    val fullPosterUrl: String = "",
    val description: String = "",
    val releaseDate: String = "",
    val year: String = "",
    val runtime: String = "",
    val countries: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val ratingImdb: String = "",
    val votesImdb: String = "",
    val ratingKp: String = "",
    val votesKp: String = "",
    val ratingHr: String = "",
    val votesHr: String = "",
    val isSeries: Boolean = false,
    val isPendingRelease: Boolean = false,
    val directors: List<PersonItem> = emptyList(),
    val actors: List<PersonItem> = emptyList(),
    val voices: List<VoiceItem> = emptyList(),
    val defaultSeasons: List<SeasonItem> = emptyList(),
    val defaultStreams: List<VideoStream> = emptyList(),
    val defaultSubtitles: List<SubtitleTrack> = emptyList(),
    val lastVoiceId: String? = null,
    val lastSeason: String? = null,
    val lastEpisode: String? = null,
    val schedule: List<ScheduleGroup> = emptyList(),
    val collection: List<CollectionItem> = emptyList(),
    val related: List<FilmItem> = emptyList(),
    val bookmarks: List<BookmarkCategory> = emptyList(),
    val genreLinks: List<GenreOption> = emptyList(),
    val defaultThumbnailsUrl: String? = null
)

enum class ThemeMode(
    val key: String,
    val label: String
) {
    DARK("dark", "Тёмная"),
    LIGHT("light", "Светлая"),
    AMOLED("amoled", "AMOLED"),
    SYSTEM("system", "Системная");

    companion object {
        fun fromKey(key: String): ThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DARK
    }
}

enum class CatalogLayoutMode(
    val key: String,
    val label: String
) {
    GRID_3("grid_3", "Сетка 3"),
    GRID_2("grid_2", "Крупная 2"),
    LIST("list", "Список");

    companion object {
        fun fromKey(key: String): CatalogLayoutMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GRID_3
    }
}

enum class AccentColorPreset(
    val key: String,
    val label: String,
    val colorHex: Long
) {
    REZKA("rezka", "HDRezka", 0xFF2CB5E8),
    RED("red", "Кино", 0xFFE53935),
    GOLD("gold", "Золото", 0xFFF5B400),
    BLUE("blue", "Синий", 0xFF3B82F6),
    PURPLE("purple", "Фиолет", 0xFF8B5CF6),
    EMERALD("emerald", "Изумруд", 0xFF10B981),
    DYNAMIC("dynamic", "Material You", 0xFF2CB5E8);

    companion object {
        fun fromKey(key: String): AccentColorPreset =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: REZKA
    }
}

data class SubtitleStyleSettings(
    val textScale: Float = 1.0f,
    val bgOpacity: Float = 0.68f,
    val bottomPaddingFraction: Float = 0.08f
)

data class OfflineEpisodeRef(
    val taskId: String,
    val season: String?,
    val episode: String?,
    val voiceId: String,
    val voiceName: String,
    val quality: String,
    val localUri: String,
    val isHls: Boolean,
    val subtitleLocalPath: String?,
    val subtitleLang: String?
)

data class AppUpdateInfo(
    val latestVersion: String,
    val tagName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val isNewer: Boolean
)

enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED
}

data class DownloadTaskInfo(
    val id: String,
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
    val status: DownloadStatus,
    val errorMessage: String?,
    val createdAt: Long
)

data class DownloadRequest(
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
    val subtitleUrl: String? = null,
    val subtitleLang: String? = null
)

data class WatchProgressInfo(
    val key: String,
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
)

data class UserSession(
    val isLoggedIn: Boolean = false,
    val username: String = "",
    val userId: String = "",
    val avatarUrl: String = "",
    val isPremium: Boolean = false
)

data class MirrorPingResult(
    val url: String,
    val reachable: Boolean,
    val latencyMs: Long,
    val statusCode: Int
)

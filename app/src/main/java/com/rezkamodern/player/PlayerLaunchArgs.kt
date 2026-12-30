package com.rezkamodern.player

import com.rezkamodern.domain.model.EpisodeItem
import com.rezkamodern.domain.model.OfflineEpisodeRef
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import org.json.JSONArray
import org.json.JSONObject

data class PlayerLaunchArgs(
    val filmId: Int,
    val filmUrl: String,
    val filmTitle: String,
    val posterUrl: String,
    val voiceId: String,
    val voiceName: String,
    val season: String? = null,
    val episode: String? = null,
    val quality: String,
    val streamUrl: String,
    val isHls: Boolean,
    val isLocalFile: Boolean = false,
    val subtitleUrl: String? = null,
    val subtitleLang: String? = null,
    val startPositionMs: Long = 0L,
    val qualities: List<VideoStream> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val nextSeason: String? = null,
    val nextEpisode: String? = null,
    val voiceCamrip: String = "0",
    val voiceAds: String = "0",
    val voiceDirector: String = "0",
    val voices: List<VoiceItem> = emptyList(),
    val seasons: List<SeasonItem> = emptyList(),
    val thumbnailsUrl: String? = null,
    val offlinePlaylist: List<OfflineEpisodeRef> = emptyList()
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("filmId", filmId)
        obj.put("filmUrl", filmUrl)
        obj.put("filmTitle", filmTitle)
        obj.put("posterUrl", posterUrl)
        obj.put("voiceId", voiceId)
        obj.put("voiceName", voiceName)
        obj.putNullable("season", season)
        obj.putNullable("episode", episode)
        obj.put("quality", quality)
        obj.put("streamUrl", streamUrl)
        obj.put("isHls", isHls)
        obj.put("isLocalFile", isLocalFile)
        obj.putNullable("subtitleUrl", subtitleUrl)
        obj.putNullable("subtitleLang", subtitleLang)
        obj.put("startPositionMs", startPositionMs)

        val qualitiesArray = JSONArray()
        qualities.forEach { stream ->
            qualitiesArray.put(
                JSONObject().apply {
                    put("quality", stream.quality)
                    putNullable("mp4Url", stream.mp4Url)
                    putNullable("hlsUrl", stream.hlsUrl)
                    put("isPremiumLocked", stream.isPremiumLocked)
                }
            )
        }
        obj.put("qualities", qualitiesArray)

        val subtitlesArray = JSONArray()
        subtitles.forEach { track ->
            subtitlesArray.put(
                JSONObject().apply {
                    put("lang", track.lang)
                    put("url", track.url)
                }
            )
        }
        obj.put("subtitles", subtitlesArray)

        obj.putNullable("nextSeason", nextSeason)
        obj.putNullable("nextEpisode", nextEpisode)
        obj.put("voiceCamrip", voiceCamrip)
        obj.put("voiceAds", voiceAds)
        obj.put("voiceDirector", voiceDirector)

        val voicesArray = JSONArray()
        voices.forEach { voice ->
            voicesArray.put(
                JSONObject().apply {
                    put("id", voice.id)
                    put("name", voice.name)
                    put("isCamrip", voice.isCamrip)
                    put("isAds", voice.isAds)
                    put("isDirector", voice.isDirector)
                    put("isPremium", voice.isPremium)
                    put("isActive", voice.isActive)
                }
            )
        }
        obj.put("voices", voicesArray)

        val seasonsArray = JSONArray()
        seasons.forEach { seasonItem ->
            val episodesArray = JSONArray()
            seasonItem.episodes.forEach { ep ->
                episodesArray.put(
                    JSONObject().apply {
                        put("seasonId", ep.seasonId)
                        put("episodeId", ep.episodeId)
                        put("title", ep.title)
                    }
                )
            }
            seasonsArray.put(
                JSONObject().apply {
                    put("seasonId", seasonItem.seasonId)
                    put("title", seasonItem.title)
                    put("episodes", episodesArray)
                }
            )
        }
        obj.put("seasons", seasonsArray)

        obj.putNullable("thumbnailsUrl", thumbnailsUrl)

        val offlineArray = JSONArray()
        offlinePlaylist.forEach { ref ->
            offlineArray.put(
                JSONObject().apply {
                    put("taskId", ref.taskId)
                    putNullable("season", ref.season)
                    putNullable("episode", ref.episode)
                    put("voiceId", ref.voiceId)
                    put("voiceName", ref.voiceName)
                    put("quality", ref.quality)
                    put("localUri", ref.localUri)
                    put("isHls", ref.isHls)
                    putNullable("subtitleLocalPath", ref.subtitleLocalPath)
                    putNullable("subtitleLang", ref.subtitleLang)
                }
            )
        }
        obj.put("offlinePlaylist", offlineArray)

        return obj.toString()
    }

    companion object {
        fun fromJson(json: String): PlayerLaunchArgs {
            val obj = JSONObject(json)

            val qualities = mutableListOf<VideoStream>()
            val qualitiesArray = obj.optJSONArray("qualities")
            if (qualitiesArray != null) {
                for (i in 0 until qualitiesArray.length()) {
                    val item = qualitiesArray.optJSONObject(i) ?: continue
                    qualities.add(
                        VideoStream(
                            quality = item.optString("quality", ""),
                            mp4Url = item.optNullableString("mp4Url"),
                            hlsUrl = item.optNullableString("hlsUrl"),
                            isPremiumLocked = item.optBoolean("isPremiumLocked", false)
                        )
                    )
                }
            }

            val subtitles = mutableListOf<SubtitleTrack>()
            val subtitlesArray = obj.optJSONArray("subtitles")
            if (subtitlesArray != null) {
                for (i in 0 until subtitlesArray.length()) {
                    val item = subtitlesArray.optJSONObject(i) ?: continue
                    val url = item.optNullableString("url") ?: continue
                    subtitles.add(
                        SubtitleTrack(
                            lang = item.optString("lang", ""),
                            url = url
                        )
                    )
                }
            }

            val voices = mutableListOf<VoiceItem>()
            val voicesArray = obj.optJSONArray("voices")
            if (voicesArray != null) {
                for (i in 0 until voicesArray.length()) {
                    val item = voicesArray.optJSONObject(i) ?: continue
                    val id = item.optString("id", "")
                    if (id.isEmpty()) continue
                    voices.add(
                        VoiceItem(
                            id = id,
                            name = item.optString("name", ""),
                            isCamrip = item.optString("isCamrip", "0"),
                            isAds = item.optString("isAds", "0"),
                            isDirector = item.optString("isDirector", "0"),
                            isPremium = item.optBoolean("isPremium", false),
                            isActive = item.optBoolean("isActive", false)
                        )
                    )
                }
            }

            val seasons = mutableListOf<SeasonItem>()
            val seasonsArray = obj.optJSONArray("seasons")
            if (seasonsArray != null) {
                for (i in 0 until seasonsArray.length()) {
                    val sObj = seasonsArray.optJSONObject(i) ?: continue
                    val seasonId = sObj.optString("seasonId", "")
                    if (seasonId.isEmpty()) continue
                    val episodes = mutableListOf<EpisodeItem>()
                    val epArray = sObj.optJSONArray("episodes")
                    if (epArray != null) {
                        for (j in 0 until epArray.length()) {
                            val epObj = epArray.optJSONObject(j) ?: continue
                            val episodeId = epObj.optString("episodeId", "")
                            if (episodeId.isEmpty()) continue
                            episodes.add(
                                EpisodeItem(
                                    seasonId = epObj.optString("seasonId", seasonId),
                                    episodeId = episodeId,
                                    title = epObj.optString("title", "")
                                )
                            )
                        }
                    }
                    seasons.add(
                        SeasonItem(
                            seasonId = seasonId,
                            title = sObj.optString("title", ""),
                            episodes = episodes
                        )
                    )
                }
            }

            val offlinePlaylist = mutableListOf<OfflineEpisodeRef>()
            val offlineArray = obj.optJSONArray("offlinePlaylist")
            if (offlineArray != null) {
                for (i in 0 until offlineArray.length()) {
                    val item = offlineArray.optJSONObject(i) ?: continue
                    val localUri = item.optString("localUri", "")
                    if (localUri.isEmpty()) continue
                    offlinePlaylist.add(
                        OfflineEpisodeRef(
                            taskId = item.optString("taskId", ""),
                            season = item.optNullableString("season"),
                            episode = item.optNullableString("episode"),
                            voiceId = item.optString("voiceId", ""),
                            voiceName = item.optString("voiceName", ""),
                            quality = item.optString("quality", ""),
                            localUri = localUri,
                            isHls = item.optBoolean("isHls", false),
                            subtitleLocalPath = item.optNullableString("subtitleLocalPath"),
                            subtitleLang = item.optNullableString("subtitleLang")
                        )
                    )
                }
            }

            return PlayerLaunchArgs(
                filmId = obj.optInt("filmId", 0),
                filmUrl = obj.optString("filmUrl", ""),
                filmTitle = obj.optString("filmTitle", ""),
                posterUrl = obj.optString("posterUrl", ""),
                voiceId = obj.optString("voiceId", ""),
                voiceName = obj.optString("voiceName", ""),
                season = obj.optNullableString("season"),
                episode = obj.optNullableString("episode"),
                quality = obj.optString("quality", ""),
                streamUrl = obj.optString("streamUrl", ""),
                isHls = obj.optBoolean("isHls", false),
                isLocalFile = obj.optBoolean("isLocalFile", false),
                subtitleUrl = obj.optNullableString("subtitleUrl"),
                subtitleLang = obj.optNullableString("subtitleLang"),
                startPositionMs = obj.optLong("startPositionMs", 0L),
                qualities = qualities,
                subtitles = subtitles,
                nextSeason = obj.optNullableString("nextSeason"),
                nextEpisode = obj.optNullableString("nextEpisode"),
                voiceCamrip = obj.optString("voiceCamrip", "0"),
                voiceAds = obj.optString("voiceAds", "0"),
                voiceDirector = obj.optString("voiceDirector", "0"),
                voices = voices,
                seasons = seasons,
                thumbnailsUrl = obj.optNullableString("thumbnailsUrl"),
                offlinePlaylist = offlinePlaylist
            )
        }
    }
}

private fun JSONObject.putNullable(key: String, value: String?) {
    if (value != null) {
        put(key, value)
    } else {
        put(key, JSONObject.NULL)
    }
}

private fun JSONObject.optNullableString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    return optString(key).takeIf { it.isNotEmpty() }
}

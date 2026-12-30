package com.rezkamodern.data.parser

import com.rezkamodern.data.network.StreamDecoder
import com.rezkamodern.domain.model.BookmarkCategory
import com.rezkamodern.domain.model.CollectionItem
import com.rezkamodern.domain.model.EpisodeItem
import com.rezkamodern.domain.model.FilmDetails
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.GenreOption
import com.rezkamodern.domain.model.PersonItem
import com.rezkamodern.domain.model.ScheduleEntry
import com.rezkamodern.domain.model.ScheduleGroup
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import com.rezkamodern.domain.model.VoiceItem
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

object FilmDetailsParser {

    private val RATING_VALUE_REGEX = Regex("\\d+(?:\\.\\d+)?")
    private val NON_IGNORED_LANG_ALTS = setOf("ru", "rus", "рус")

    fun parse(html: String, filmUrl: String, baseUrl: String): FilmDetails {
        val doc = Jsoup.parse(html, baseUrl)

        val id = doc.selectFirst("div.b-userset__fav_holder[data-post_id]")
            ?.attr("data-post_id")?.trim()?.toIntOrNull()
            ?: ParserUtils.extractIdFromUrl(filmUrl)
            ?: 0

        val title = doc.selectFirst("div.b-post__title h1")?.text()?.trim().orEmpty()
        val originalTitle = doc.selectFirst("div.b-post__origtitle")?.text()?.trim().orEmpty()
        val description = doc.selectFirst("div.b-post__description_text")?.text()?.trim().orEmpty()

        val sideCoverImg = doc.selectFirst("div.b-sidecover a img")
        val posterUrl = ParserUtils.resolveUrl(
            baseUrl,
            sideCoverImg?.attr("src").orEmpty().ifBlank { sideCoverImg?.attr("data-src").orEmpty() }
        )
        val fullPosterUrl = ParserUtils.resolveUrl(
            baseUrl,
            doc.selectFirst("div.b-sidecover a[href]")?.attr("href")
        ).ifBlank { posterUrl }

        var ratingImdb = ""
        var votesImdb = ""
        var ratingKp = ""
        var votesKp = ""
        var releaseDate = ""
        var year = ""
        var runtime = ""
        val countries = mutableListOf<String>()
        val genres = mutableListOf<String>()
        val genreLinks = mutableListOf<GenreOption>()
        val directors = mutableListOf<PersonItem>()
        val actors = mutableListOf<PersonItem>()

        for (row in doc.select("table.b-post__info tbody tr")) {
            val heading = row.selectFirst("h2")?.text()?.trim()?.lowercase()?.removeSuffix(":") ?: ""
            val valueCell = row.select("td").getOrNull(1)

            if (row.selectFirst("td[itemprop=duration]") != null) {
                runtime = row.selectFirst("td[itemprop=duration]")?.text()?.trim().orEmpty()
            }

            when {
                heading.contains("рейтинг") -> {
                    row.selectFirst("span.imdb")?.let { imdb ->
                        val (rating, votes) = extractRatingPair(imdb)
                        ratingImdb = rating
                        votesImdb = votes
                    }
                    row.selectFirst("span.kp")?.let { kp ->
                        val (rating, votes) = extractRatingPair(kp)
                        ratingKp = rating
                        votesKp = votes
                    }
                }
                heading.contains("жанр") && valueCell != null -> {
                    val items = valueCell.select("span[itemprop=genre]")
                        .ifEmpty { valueCell.select("a") }
                        .ifEmpty { valueCell.select("span") }
                        .map { it.text().trim() }
                        .filter { it.isNotEmpty() }
                    genres += if (items.isNotEmpty()) {
                        items
                    } else {
                        valueCell.text().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    }
                    valueCell.select("a[href]").forEach { link ->
                        val name = link.text().trim()
                        val url = ParserUtils.resolveUrl(baseUrl, link.attr("href"))
                        if (name.isNotEmpty() && url.isNotBlank()) {
                            genreLinks += GenreOption(name = name, url = url)
                        }
                    }
                }
                heading.contains("стран") && valueCell != null -> {
                    val items = valueCell.select("a")
                        .map { it.text().trim() }
                        .filter { it.isNotEmpty() }
                    countries += if (items.isNotEmpty()) {
                        items
                    } else {
                        valueCell.text().split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    }
                }
                heading.contains("дата выхода") && valueCell != null -> {
                    val own = valueCell.ownText().trim()
                    val linkText = valueCell.selectFirst("a")?.text()?.trim().orEmpty()
                    releaseDate = listOf(own, linkText)
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                        .trim()
                    year = ParserUtils.extractYear(releaseDate)
                }
            }
        }

        if (runtime.isBlank()) {
            runtime = doc.selectFirst("td[itemprop=duration]")?.text()?.trim().orEmpty()
        }

        val ratingHr = doc.selectFirst("div.b-post__rating span.num")?.text()?.trim().orEmpty()
        val votesHr = doc.selectFirst("div.b-post__rating span.votes span")?.text()?.trim().orEmpty()

        for (holder in doc.select("div.persons-list-holder")) {
            val header = holder.selectFirst("span.inline h2")?.text()?.trim()
                ?: holder.selectFirst("h2")?.text()?.trim().orEmpty()
            val isActors = header.equals("В ролях актеры", ignoreCase = true) ||
                header.contains("актер", ignoreCase = true)

            val people = holder.select("span.person-name-item").mapNotNull { personEl ->
                val name = personEl.selectFirst("span[itemprop=name]")?.text()?.trim()
                    .takeUnless { it.isNullOrBlank() }
                    ?: personEl.text().trim()
                if (name.isBlank()) return@mapNotNull null

                val personId = personEl.attr("data-id").trim().toIntOrNull()
                    ?: personEl.attr("data-pid").trim().toIntOrNull()
                    ?: 0
                val photoUrl = ParserUtils.resolveUrl(baseUrl, personEl.attr("data-photo"))
                val role = personEl.attr("data-job").trim()
                val personUrl = ParserUtils.resolveUrl(
                    baseUrl,
                    personEl.selectFirst("a[href]")?.attr("href")
                )

                PersonItem(
                    id = personId,
                    name = name,
                    role = role,
                    photoUrl = photoUrl,
                    url = personUrl
                )
            }

            if (isActors) actors += people else directors += people
        }

        val voices = doc.select(".b-translator__item").mapNotNull { voiceEl ->
            val voiceId = voiceEl.attr("data-translator_id").trim()
            if (voiceId.isBlank()) return@mapNotNull null

            val baseName = voiceEl.attr("title").trim()
                .ifBlank { voiceEl.text().trim() }
            val imgAlt = voiceEl.selectFirst("img")?.attr("alt")?.trim().orEmpty()
            val name = if (
                imgAlt.isNotBlank() &&
                imgAlt.lowercase() !in NON_IGNORED_LANG_ALTS &&
                !baseName.contains(imgAlt, ignoreCase = true) &&
                imgAlt.length <= 24
            ) {
                if (baseName.isNotBlank()) "$baseName ($imgAlt)" else imgAlt
            } else {
                baseName
            }

            VoiceItem(
                id = voiceId,
                name = name,
                isCamrip = voiceEl.attr("data-camrip").trim().ifBlank { "0" },
                isAds = voiceEl.attr("data-ads").trim().ifBlank { "0" },
                isDirector = voiceEl.attr("data-director").trim().ifBlank { "0" },
                isPremium = voiceEl.hasClass("b-prem_translator") ||
                    voiceEl.selectFirst(".b-prem_translator") != null,
                isActive = voiceEl.hasClass("active")
            )
        }

        val ogType = doc.selectFirst("meta[property=og:type]")?.attr("content")?.trim().orEmpty()
        val isSeries = when {
            ogType.equals("video.movie", ignoreCase = true) -> false
            ogType.equals("video.tv_show", ignoreCase = true) -> true
            html.contains("initCDNSeriesEvents") -> true
            doc.selectFirst("ul.b-simple_episodes__list") != null -> true
            else -> false
        }

        val initCall = extractInitCdnCall(html)
        val defaultStreams: List<VideoStream>
        val defaultSubtitles: List<SubtitleTrack>
        val defaultThumbnailsUrl: String?
        if (initCall != null) {
            val rawStreams = initCall.config.optString("streams")
                .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
                ?: initCall.config.optString("url")
                    .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
            defaultStreams = rawStreams?.let { StreamDecoder.parseStreams(it) }.orEmpty()

            val rawSubtitles = initCall.config.optString("subtitle")
                .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
            defaultSubtitles = StreamDecoder.parseSubtitles(rawSubtitles)

            defaultThumbnailsUrl = initCall.config.optString("thumbnails")
                .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
                ?.let { ParserUtils.resolveUrl(baseUrl, it) }
        } else {
            defaultStreams = emptyList()
            defaultSubtitles = emptyList()
            defaultThumbnailsUrl = null
        }

        val defaultSeasons = parseSeasonsFromDocument(doc)
        val activeEpisode = doc.selectFirst("li.b-simple_episode__item.active")
        val lastSeason = activeEpisode?.attr("data-season_id")?.trim()?.takeIf { it.isNotEmpty() }
            ?: initCall?.season
        val lastEpisode = activeEpisode?.attr("data-episode_id")?.trim()?.takeIf { it.isNotEmpty() }
            ?: initCall?.episode
        val lastVoiceId = voices.firstOrNull { it.isActive }?.id
            ?: initCall?.translatorId
            ?: voices.firstOrNull()?.id

        val hasPlayer = doc.selectFirst("#cdnplayer") != null || initCall != null
        val isPendingRelease = !hasPlayer &&
            defaultStreams.isEmpty() &&
            doc.selectFirst("div.b-post__status_wrapper, div.b-post__restricted") != null

        val schedule = parseSchedule(doc)
        val collection = parseCollection(doc, baseUrl)
        val related = parseRelated(doc, baseUrl)
        val bookmarks = parseBookmarkCheckboxes(doc)

        return FilmDetails(
            id = id,
            url = filmUrl,
            title = title,
            originalTitle = originalTitle,
            posterUrl = posterUrl,
            fullPosterUrl = fullPosterUrl,
            description = description,
            releaseDate = releaseDate,
            year = year,
            runtime = runtime,
            countries = countries.distinct(),
            genres = genres.distinct(),
            ratingImdb = ratingImdb,
            votesImdb = votesImdb,
            ratingKp = ratingKp,
            votesKp = votesKp,
            ratingHr = ratingHr,
            votesHr = votesHr,
            isSeries = isSeries,
            isPendingRelease = isPendingRelease,
            directors = directors,
            actors = actors,
            voices = voices,
            defaultSeasons = defaultSeasons,
            defaultStreams = defaultStreams,
            defaultSubtitles = defaultSubtitles,
            lastVoiceId = lastVoiceId,
            lastSeason = lastSeason,
            lastEpisode = lastEpisode,
            schedule = schedule,
            collection = collection,
            related = related,
            bookmarks = bookmarks,
            genreLinks = genreLinks.distinctBy { it.url },
            defaultThumbnailsUrl = defaultThumbnailsUrl
        )
    }

    fun parseSeasons(episodesHtml: String, seasonsHtml: String? = null): List<SeasonItem> {
        if (episodesHtml.isBlank()) return emptyList()
        val combined = buildString {
            if (!seasonsHtml.isNullOrBlank()) {
                append(seasonsHtml)
                append('\n')
            }
            append(episodesHtml)
        }
        return parseSeasonsFromDocument(Jsoup.parse(combined))
    }

    private fun parseSeasonsFromDocument(doc: Document): List<SeasonItem> {
        val seasonTitles = doc.select("li.b-simple_season__item")
            .mapNotNull { li ->
                val id = li.attr("data-tab_id").trim()
                val title = li.text().trim()
                if (id.isNotEmpty() && title.isNotEmpty()) id to title else null
            }
            .toMap()

        return doc.select("ul.b-simple_episodes__list").mapNotNull { listEl ->
            val rawId = listEl.attr("id").trim()
            val seasonId = rawId.removePrefix("simple-episodes-list-").trim()
                .ifBlank {
                    listEl.selectFirst("li.b-simple_episode__item")?.attr("data-season_id")?.trim().orEmpty()
                }
            if (seasonId.isBlank()) return@mapNotNull null

            val episodes = listEl.select("li.b-simple_episode__item").mapNotNull { epEl ->
                val epSeasonId = epEl.attr("data-season_id").trim().ifBlank { seasonId }
                val episodeId = epEl.attr("data-episode_id").trim()
                if (episodeId.isBlank()) return@mapNotNull null
                val epTitle = epEl.text().trim().ifBlank { "Серия $episodeId" }
                EpisodeItem(
                    seasonId = epSeasonId,
                    episodeId = episodeId,
                    title = epTitle
                )
            }

            if (episodes.isEmpty()) return@mapNotNull null

            SeasonItem(
                seasonId = seasonId,
                title = seasonTitles[seasonId] ?: "Сезон $seasonId",
                episodes = episodes
            )
        }
    }

    private fun extractRatingPair(container: Element): Pair<String, String> {
        val ratingSource = container.selectFirst("span.bold")?.text()?.trim()
            ?: container.selectFirst("span")?.text()?.trim()
            ?: container.ownText().trim()
        val rating = RATING_VALUE_REGEX.find(ratingSource)?.value.orEmpty()

        val votes = container.selectFirst("i")?.text()?.trim()
            ?.removePrefix("(")?.removeSuffix(")")?.trim().orEmpty()

        return rating to votes
    }

    private fun parseSchedule(doc: Document): List<ScheduleGroup> {
        return doc.select("div.b-post__schedule div.b-post__schedule_block").mapNotNull { block ->
            val title = block.selectFirst("div.b-post__schedule_block_title div.title")?.text()?.trim().orEmpty()
            val rows = block.select("div.b-post__schedule_list table tbody tr").mapNotNull { tr ->
                val episodeLabel = tr.selectFirst("td.td-1")?.text()?.trim().orEmpty()
                val name = tr.selectFirst("td.td-2 b")?.text()?.trim()
                    .takeUnless { it.isNullOrBlank() }
                    ?: tr.selectFirst("td.td-2")?.text()?.trim().orEmpty()
                if (episodeLabel.isBlank() && name.isBlank()) return@mapNotNull null

                val icon = tr.selectFirst("td.td-3 i")
                val isWatched = icon?.hasClass("watched") == true
                val watchId = icon?.attr("data-id")?.trim()?.toIntOrNull()
                val date = tr.selectFirst("td.td-4")?.text()?.trim().orEmpty()
                val statusText = tr.selectFirst("td.td-5")?.text()?.trim().orEmpty()
                val isReleased = isWatched ||
                    icon != null ||
                    statusText.contains("выш", ignoreCase = true)

                ScheduleEntry(
                    episodeLabel = episodeLabel,
                    name = name,
                    date = date,
                    isReleased = isReleased,
                    isWatched = isWatched,
                    watchId = watchId,
                    statusText = statusText
                )
            }

            if (rows.isEmpty()) null else ScheduleGroup(title = title, items = rows)
        }
    }

    private fun parseCollection(doc: Document, baseUrl: String): List<CollectionItem> {
        return doc.select("div.b-post__partcontent_item").mapIndexedNotNull { idx, item ->
            val titleLink = item.selectFirst("div.title a")
            val title = titleLink?.text()?.trim()
                ?: item.selectFirst("div.title")?.text()?.trim().orEmpty()
            if (title.isBlank()) return@mapIndexedNotNull null

            val url = titleLink?.attr("href")?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { ParserUtils.resolveUrl(baseUrl, it) }
            val year = item.selectFirst("div.year")?.text()?.trim().orEmpty()
            val rating = item.selectFirst("div.rating i")?.text()?.trim().orEmpty()
            val index = item.selectFirst("div.num")?.text()?.trim()?.toIntOrNull() ?: (idx + 1)

            CollectionItem(
                index = index,
                title = title,
                year = year,
                rating = rating,
                url = url
            )
        }
    }

    private fun parseRelated(doc: Document, baseUrl: String): List<FilmItem> {
        val items = doc.select("div.b-content__inline_item")
        return items.mapNotNull { el ->
            FilmsListParser.parseItem(el, baseUrl)
        }
    }

    private fun parseBookmarkCheckboxes(doc: Document): List<BookmarkCategory> {
        return doc.select("div.hd-label-row").mapNotNull { row ->
            val label = row.selectFirst("label")
            val name = label?.ownText()?.trim().orEmpty()
                .ifBlank { label?.text()?.trim().orEmpty() }
            val count = ParserUtils.safeInt(row.selectFirst("b")?.text())
            val input = row.selectFirst("input")
            val isChecked = input?.hasAttr("checked") == true
            val id = input?.attr("value")?.trim().orEmpty()

            if (id.isBlank() && name.isBlank()) null
            else BookmarkCategory(
                id = id,
                name = name,
                count = count,
                isChecked = isChecked
            )
        }
    }

    private data class InitCdnCall(
        val config: JSONObject,
        val translatorId: String?,
        val season: String?,
        val episode: String?
    )

    private fun extractInitCdnCall(html: String): InitCdnCall? {
        val movieIdx = html.indexOf("initCDNMoviesEvents(")
        val seriesIdx = html.indexOf("initCDNSeriesEvents(")

        val (isSeriesCall, callStart) = when {
            seriesIdx >= 0 && (movieIdx < 0 || seriesIdx < movieIdx) -> true to seriesIdx + "initCDNSeriesEvents(".length
            movieIdx >= 0 -> false to movieIdx + "initCDNMoviesEvents(".length
            else -> return null
        }

        val callEnd = findMatchingParen(html, callStart - 1) ?: return null
        val argsContent = html.substring(callStart, callEnd)
        val jsonSubstring = extractFirstJsonObject(argsContent) ?: return null

        val config = try {
            JSONObject(jsonSubstring)
        } catch (_: Exception) {
            return null
        }

        val scalarArgs = splitTopLevelArgs(argsContent)
        val translatorId = scalarArgs.getOrNull(1)?.trim()?.trim('\'', '"')?.takeIf { it.isNotEmpty() && it != "0" }
        val season = if (isSeriesCall) {
            scalarArgs.getOrNull(2)?.trim()?.trim('\'', '"')?.takeIf { it.isNotEmpty() }
        } else null
        val episode = if (isSeriesCall) {
            scalarArgs.getOrNull(3)?.trim()?.trim('\'', '"')?.takeIf { it.isNotEmpty() }
        } else null

        return InitCdnCall(
            config = config,
            translatorId = translatorId,
            season = season,
            episode = episode
        )
    }

    private fun findMatchingParen(source: String, openParenIndex: Int): Int? {
        var depth = 0
        var quote: Char? = null
        var escaped = false

        for (i in openParenIndex until source.length) {
            val c = source[i]
            if (quote != null) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == quote) {
                    quote = null
                }
                continue
            }

            when (c) {
                '"', '\'' -> quote = c
                '(' -> depth++
                ')' -> {
                    depth--
                    if (depth == 0) return i
                }
            }
        }
        return null
    }

    private fun extractFirstJsonObject(source: String): String? {
        val start = source.indexOf('{')
        if (start < 0) return null

        var depth = 0
        var quote: Char? = null
        var escaped = false

        for (i in start until source.length) {
            val c = source[i]
            if (quote != null) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == quote) {
                    quote = null
                }
                continue
            }

            when (c) {
                '"', '\'' -> quote = c
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        return source.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun splitTopLevelArgs(args: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var depthParen = 0
        var depthBrace = 0
        var quote: Char? = null
        var escaped = false

        for (c in args) {
            if (quote != null) {
                current.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == quote) {
                    quote = null
                }
                continue
            }

            when (c) {
                '"', '\'' -> {
                    quote = c
                    current.append(c)
                }
                '(' -> {
                    depthParen++
                    current.append(c)
                }
                ')' -> {
                    depthParen--
                    current.append(c)
                }
                '{' -> {
                    depthBrace++
                    current.append(c)
                }
                '}' -> {
                    depthBrace--
                    current.append(c)
                }
                ',' -> {
                    if (depthParen == 0 && depthBrace == 0) {
                        result += current.toString()
                        current.clear()
                    } else {
                        current.append(c)
                    }
                }
                else -> current.append(c)
            }
        }
        if (current.isNotEmpty()) {
            result += current.toString()
        }
        return result
    }
}

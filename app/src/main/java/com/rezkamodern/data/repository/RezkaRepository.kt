package com.rezkamodern.data.repository

import com.rezkamodern.data.network.HttpClientFactory
import com.rezkamodern.data.network.MirrorManager
import com.rezkamodern.data.network.StreamDecoder
import com.rezkamodern.data.parser.BookmarksParser
import com.rezkamodern.data.parser.CategoriesParser
import com.rezkamodern.data.parser.CommentsParser
import com.rezkamodern.data.parser.FilmDetailsParser
import com.rezkamodern.data.parser.FilmsListParser
import com.rezkamodern.data.parser.ParserUtils
import com.rezkamodern.data.parser.SearchParser
import com.rezkamodern.data.parser.SeriesUpdatesParser
import com.rezkamodern.data.parser.WatchLaterParser
import com.rezkamodern.data.prefs.AppSettings
import com.rezkamodern.data.prefs.UserSettings
import com.rezkamodern.domain.model.BookmarkCategory
import com.rezkamodern.domain.model.CatalogSort
import com.rezkamodern.domain.model.CategoriesCatalog
import com.rezkamodern.domain.model.CommentItem
import com.rezkamodern.domain.model.FilmDetails
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.MirrorPingResult
import com.rezkamodern.domain.model.SeasonItem
import com.rezkamodern.domain.model.SeriesUpdateGroup
import com.rezkamodern.domain.model.StreamBundle
import com.rezkamodern.domain.model.UserSession
import com.rezkamodern.domain.model.VoiceItem
import com.rezkamodern.domain.model.WatchLaterItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class RezkaRepository(
    val httpClient: OkHttpClient,
    private val appSettings: AppSettings
) {

    private companion object {
        const val FILM_CACHE_MAX_SIZE = 20
        val AUTH_COOKIE_NAMES = setOf("dle_user_id", "dle_password", "PHPSESSID")
        val TRAILER_URL_REGEX = Regex("(https?://[^\"'\\s<>\\\\]+|//[^\"'\\s<>\\\\]+)")
    }

    // Pure-Kotlin bounded LRU cache so JVM unit tests run without Android LruCache stubs.
    private val filmHtmlCache = object : LinkedHashMap<String, String>(FILM_CACHE_MAX_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
            size > FILM_CACHE_MAX_SIZE
    }

    suspend fun getCatalog(
        page: Int,
        sort: CatalogSort,
        type: FilmType
    ): Result<List<FilmItem>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val safePage = page.coerceAtLeast(1)

        val path = buildString {
            append(mirror)
            when {
                sort == CatalogSort.NEW -> append("new/")
                type == FilmType.SHOW -> append("${type.pathSegment}/")
            }
            if (safePage > 1) {
                append("page/$safePage/")
            }
        }

        val queryParts = mutableListOf<String>()
        if (sort != CatalogSort.NEW) {
            queryParts += "filter=${sort.queryParam}"
        }
        if (type.genreParam != "0") {
            queryParts += "genre=${type.genreParam}"
        }

        val fullUrl = if (queryParts.isNotEmpty()) "$path?${queryParts.joinToString("&")}" else path
        val html = executeGet(fullUrl, mirror, settings)
        FilmsListParser.parse(html, mirror)
    }

    suspend fun getCategories(): Result<CategoriesCatalog> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val html = executeGet(mirror, mirror, settings)
        CategoriesParser.parse(html, mirror)
    }

    suspend fun getCategoryFilms(categoryPath: String, page: Int): Result<List<FilmItem>> =
        runRepoCall {
            val settings = appSettings.getCurrent()
            val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
            val resolved = ParserUtils.resolveUrl(mirror, categoryPath)
            val pagedUrl = appendPageSegment(resolved, page.coerceAtLeast(1))
            val html = executeGet(pagedUrl, mirror, settings)
            FilmsListParser.parse(html, mirror)
        }

    suspend fun quickSearch(query: String): Result<List<FilmItem>> = runRepoCall {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@runRepoCall emptyList()

        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val html = executePost(
            url = "${mirror}engine/ajax/search.php",
            mirror = mirror,
            params = mapOf("q" to trimmed),
            settings = settings
        )
        SearchParser.parseQuickSearch(html, mirror)
    }

    suspend fun searchFilms(query: String, page: Int): Result<List<FilmItem>> = runRepoCall {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@runRepoCall emptyList()

        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        val safePage = page.coerceAtLeast(1)
        val url = "${mirror}search/?do=search&subaction=search&q=$encoded&page=$safePage"
        val html = executeGet(url, mirror, settings)
        FilmsListParser.parse(html, mirror)
    }

    suspend fun getFilmDetails(
        filmUrl: String,
        forceRefresh: Boolean = false
    ): Result<FilmDetails> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val resolvedUrl = ParserUtils.resolveUrl(mirror, filmUrl)
        if (resolvedUrl.isBlank()) throw IllegalArgumentException("Некорректный URL фильма")

        val html = if (!forceRefresh) {
            synchronized(filmHtmlCache) { filmHtmlCache[resolvedUrl] }
        } else {
            null
        } ?: executeGet(resolvedUrl, mirror, settings).also { fetched ->
            synchronized(filmHtmlCache) { filmHtmlCache[resolvedUrl] = fetched }
        }

        FilmDetailsParser.parse(html, resolvedUrl, mirror)
    }

    suspend fun getTrailerUrl(filmId: Int): Result<String?> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val body = executePost(
            url = "${mirror}engine/ajax/gettrailervideo.php",
            mirror = mirror,
            params = mapOf("id" to filmId.toString()),
            settings = settings
        )
        val json = JSONObject(body)
        if (!json.optBoolean("success", false)) return@runRepoCall null

        val code = json.optString("code")
        val match = TRAILER_URL_REGEX.find(code)?.value ?: return@runRepoCall null
        if (match.startsWith("//")) "https:$match" else match
    }

    suspend fun getSeasons(filmId: Int, voice: VoiceItem): Result<List<SeasonItem>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val url = "${mirror}ajax/get_cdn_series/?t=${System.currentTimeMillis()}"
        val body = executePost(
            url = url,
            mirror = mirror,
            params = mapOf(
                "id" to filmId.toString(),
                "translator_id" to voice.id,
                "action" to "get_episodes"
            ),
            settings = settings
        )
        val json = JSONObject(body)
        if (!json.optBoolean("success", false)) {
            throw IOException(json.optString("message").ifBlank { "Не удалось загрузить список серий" })
        }
        val episodesHtml = json.optString("episodes")
        val seasonsHtml = json.optString("seasons").takeIf { it.isNotBlank() && it != "false" }
        FilmDetailsParser.parseSeasons(episodesHtml, seasonsHtml)
    }

    suspend fun getMovieStreams(filmId: Int, voice: VoiceItem): Result<StreamBundle> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val url = "${mirror}ajax/get_cdn_series/?t=${System.currentTimeMillis()}"
        val body = executePost(
            url = url,
            mirror = mirror,
            params = mapOf(
                "id" to filmId.toString(),
                "translator_id" to voice.id,
                "is_camrip" to voice.isCamrip,
                "is_ads" to voice.isAds,
                "is_director" to voice.isDirector,
                "action" to "get_movie"
            ),
            settings = settings
        )
        parseStreamBundleResponse(body, mirror)
    }

    suspend fun getEpisodeStreams(
        filmId: Int,
        voice: VoiceItem,
        season: String,
        episode: String
    ): Result<StreamBundle> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val url = "${mirror}ajax/get_cdn_series/?t=${System.currentTimeMillis()}"
        val body = executePost(
            url = url,
            mirror = mirror,
            params = mapOf(
                "id" to filmId.toString(),
                "translator_id" to voice.id,
                "season" to season,
                "episode" to episode,
                "action" to "get_stream"
            ),
            settings = settings
        )
        parseStreamBundleResponse(body, mirror)
    }

    suspend fun getSeriesUpdates(): Result<List<SeriesUpdateGroup>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val html = executeGet(mirror, mirror, settings)
        SeriesUpdatesParser.parse(html, mirror)
    }

    suspend fun getBookmarks(): Result<List<BookmarkCategory>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val html = executeGet("${mirror}favorites/", mirror, settings)
        BookmarksParser.parseCategories(html, mirror)
    }

    suspend fun getBookmarkFilms(link: String, page: Int): Result<List<FilmItem>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val resolved = ParserUtils.resolveUrl(mirror, link)
        val paged = appendPageSegment(resolved, page.coerceAtLeast(1))
        val url = when {
            paged.contains("filter=") -> paged
            paged.contains("?") -> "$paged&filter=added"
            else -> "$paged?filter=added"
        }
        val html = executeGet(url, mirror, settings)
        FilmsListParser.parse(html, mirror)
    }

    suspend fun toggleBookmark(filmId: Int, catId: String): Result<Unit> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val body = executePost(
            url = "${mirror}ajax/favorites/",
            mirror = mirror,
            params = mapOf(
                "action" to "add_post",
                "post_id" to filmId.toString(),
                "cat_id" to catId
            ),
            settings = settings
        )
        val trimmed = body.trim()
        if (trimmed.startsWith("{")) {
            val json = JSONObject(trimmed)
            if (json.has("success") && !json.optBoolean("success", false)) {
                throw IOException(json.optString("message").ifBlank { "Не удалось обновить закладку" })
            }
        }
    }

    suspend fun createBookmarkCategory(name: String): Result<BookmarkCategory> = runRepoCall {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) throw IllegalArgumentException("Название категории не может быть пустым")

        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val body = executePost(
            url = "${mirror}ajax/favorites/",
            mirror = mirror,
            params = mapOf(
                "action" to "add_cat",
                "name" to trimmedName
            ),
            settings = settings
        )
        val json = JSONObject(body)
        if (json.has("success") && !json.optBoolean("success", false)) {
            throw IOException(json.optString("message").ifBlank { "Не удалось создать категорию" })
        }
        BookmarkCategory(
            id = json.optString("id"),
            name = json.optString("name").ifBlank { trimmedName },
            url = json.optString("url"),
            count = 0
        )
    }

    suspend fun getWatchLater(): Result<List<WatchLaterItem>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val html = executeGet("${mirror}continue/", mirror, settings)
        WatchLaterParser.parse(html, mirror)
    }

    suspend fun saveWatchPositionRemote(
        filmId: Int,
        voiceId: String,
        season: String?,
        episode: String?
    ): Result<Unit> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val params = buildMap {
            put("post_id", filmId.toString())
            put("translator_id", voiceId)
            if (!season.isNullOrBlank()) put("season", season)
            if (!episode.isNullOrBlank()) put("episode", episode)
            put("current_time", "1")
        }
        executePost(
            url = "${mirror}ajax/send_save/?t=${System.currentTimeMillis()}",
            mirror = mirror,
            params = params,
            settings = settings
        )
        Unit
    }

    suspend fun getComments(filmId: Int, page: Int): Result<List<CommentItem>> = runRepoCall {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val safePage = page.coerceAtLeast(1)
        val url = "${mirror}ajax/get_comments/?t=${System.currentTimeMillis()}&news_id=$filmId&cstart=$safePage&type=0&comment_id=0&skin=hdrezka"
        val body = executeGet(url, mirror, settings)
        val json = JSONObject(body)
        val commentsHtml = json.optString("comments")
        if (commentsHtml.isBlank() || commentsHtml.equals("false", ignoreCase = true)) {
            emptyList()
        } else {
            CommentsParser.parse(commentsHtml, mirror)
        }
    }

    suspend fun login(username: String, password: String): Result<UserSession> = runRepoCall {
        val trimmedUser = username.trim()
        if (trimmedUser.isEmpty() || password.isEmpty()) {
            throw IllegalArgumentException("Введите логин и пароль")
        }

        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        val formBody = FormBody.Builder()
            .add("login_name", trimmedUser)
            .add("login_password", password)
            .add("login_not_save", "0")
            .build()

        val request = Request.Builder()
            .url("${mirror}ajax/login/")
            .post(formBody)
            .applyBaseHeaders(mirror, settings, includeCookies = false)
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        val (responseBody, setCookies) = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            val text = response.body?.string().orEmpty()
            text to response.headers("Set-Cookie")
        }

        val json = JSONObject(responseBody)
        if (!json.optBoolean("success", false)) {
            throw IOException(json.optString("message").ifBlank { "Неверный логин или пароль" })
        }

        val cookieMap = LinkedHashMap<String, String>()
        for (rawHeader in setCookies) {
            val pair = rawHeader.substringBefore(';').trim()
            val eqIdx = pair.indexOf('=')
            if (eqIdx <= 0) continue
            val name = pair.substring(0, eqIdx).trim()
            val value = pair.substring(eqIdx + 1).trim()
            if (name in AUTH_COOKIE_NAMES && value.isNotEmpty() && !value.equals("deleted", ignoreCase = true)) {
                cookieMap[name] = value
            }
        }

        val cookieHeader = cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
        val userId = cookieMap["dle_user_id"].orEmpty()

        appSettings.saveAuth(
            username = trimmedUser,
            userId = userId,
            cookiesHeader = cookieHeader
        )
        clearCache()

        UserSession(
            isLoggedIn = true,
            username = trimmedUser,
            userId = userId
        )
    }

    suspend fun logout() {
        appSettings.clearAuth()
        clearCache()
    }

    suspend fun pingMirror(url: String): MirrorPingResult = MirrorManager.ping(httpClient, url)

    suspend fun getPersonFilms(personUrl: String, page: Int = 1): Result<List<FilmItem>> =
        runRepoCall {
            val settings = appSettings.getCurrent()
            val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
            val resolved = ParserUtils.resolveUrl(mirror, personUrl)
            if (resolved.isBlank()) throw IllegalArgumentException("Некорректный URL персоны")
            val pagedUrl = appendPageSegment(resolved, page.coerceAtLeast(1))
            val html = executeGet(pagedUrl, mirror, settings)
            FilmsListParser.parse(html, mirror)
        }

    suspend fun findBestWorkingMirror(): MirrorPingResult? = coroutineScope {
        val mirrors = appSettings.getCurrent().customMirrors
            .map { MirrorManager.normalizeUrl(it) }
            .filter { it.isNotBlank() }
            .distinct()
        if (mirrors.isEmpty()) return@coroutineScope null
        mirrors
            .map { mirror ->
                async(Dispatchers.IO) {
                    try {
                        pingMirror(mirror)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            .awaitAll()
            .filterNotNull()
            .filter { it.reachable }
            .minByOrNull { it.latencyMs }
    }

    suspend fun getRequestHeaders(): Map<String, String> {
        val settings = appSettings.getCurrent()
        val mirror = MirrorManager.normalizeUrl(settings.mirrorUrl)
        return buildMap {
            put("User-Agent", settings.userAgent.ifBlank { AppSettings.DEFAULT_USER_AGENT })
            put("Referer", mirror)
            put(HttpClientFactory.APP_HEADER_NAME, HttpClientFactory.APP_HEADER_VALUE)
            put(HttpClientFactory.APP_VERSION_HEADER_NAME, HttpClientFactory.APP_VERSION_HEADER_VALUE)
            if (settings.cookiesHeader.isNotBlank()) {
                put("Cookie", settings.cookiesHeader)
            }
        }
    }

    fun clearCache() {
        synchronized(filmHtmlCache) {
            filmHtmlCache.clear()
        }
        try {
            httpClient.cache?.evictAll()
        } catch (_: IOException) {
            // Ignore cache eviction IO errors.
        }
    }

    private fun parseStreamBundleResponse(body: String, mirror: String): StreamBundle {
        val json = JSONObject(body)
        if (!json.optBoolean("success", false)) {
            throw IOException(json.optString("message").ifBlank { "Не удалось получить видеопоток" })
        }

        val rawStream = json.optString("url")
            .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
            ?: json.optString("streams")
                .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
            .orEmpty()

        val rawSubtitle = json.optString("subtitle")
            .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }

        val thumbnailsUrl = json.optString("thumbnails")
            .takeIf { it.isNotBlank() && !it.equals("false", ignoreCase = true) }
            ?.let { ParserUtils.resolveUrl(mirror, it) }

        return StreamBundle(
            streams = StreamDecoder.parseStreams(rawStream),
            subtitles = StreamDecoder.parseSubtitles(rawSubtitle),
            thumbnailsUrl = thumbnailsUrl
        )
    }

    private fun executeGet(url: String, mirror: String, settings: UserSettings): String {
        val request = Request.Builder()
            .url(url)
            .get()
            .applyBaseHeaders(mirror, settings, includeCookies = isSameHost(url, mirror))
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            response.body?.string().orEmpty()
        }
    }

    private fun executePost(
        url: String,
        mirror: String,
        params: Map<String, String>,
        settings: UserSettings
    ): String {
        val formBody = FormBody.Builder().apply {
            for ((key, value) in params) {
                add(key, value)
            }
        }.build()

        val request = Request.Builder()
            .url(url)
            .post(formBody)
            .applyBaseHeaders(mirror, settings, includeCookies = isSameHost(url, mirror))
            .header("X-Requested-With", "XMLHttpRequest")
            .build()

        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            response.body?.string().orEmpty()
        }
    }

    private fun Request.Builder.applyBaseHeaders(
        mirror: String,
        settings: UserSettings,
        includeCookies: Boolean
    ): Request.Builder {
        header("User-Agent", settings.userAgent.ifBlank { AppSettings.DEFAULT_USER_AGENT })
        header("Referer", mirror)
        header(HttpClientFactory.APP_HEADER_NAME, HttpClientFactory.APP_HEADER_VALUE)
        header(HttpClientFactory.APP_VERSION_HEADER_NAME, HttpClientFactory.APP_VERSION_HEADER_VALUE)
        if (includeCookies && settings.cookiesHeader.isNotBlank()) {
            header("Cookie", settings.cookiesHeader)
        }
        return this
    }

    private fun isSameHost(targetUrl: String, mirrorUrl: String): Boolean {
        val targetHost = targetUrl.toHttpUrlOrNull()?.host ?: return false
        val mirrorHost = mirrorUrl.toHttpUrlOrNull()?.host ?: return false
        return targetHost.equals(mirrorHost, ignoreCase = true)
    }

    private fun appendPageSegment(url: String, page: Int): String {
        if (page <= 1) return url
        val queryIdx = url.indexOf('?')
        val basePart = if (queryIdx >= 0) url.substring(0, queryIdx) else url
        val queryPart = if (queryIdx >= 0) url.substring(queryIdx) else ""
        val cleanBase = basePart.trimEnd('/')
        return if (cleanBase.endsWith("/page/$page")) {
            "$cleanBase/$queryPart"
        } else {
            "$cleanBase/page/$page/$queryPart"
        }
    }

    private suspend fun <T> runRepoCall(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

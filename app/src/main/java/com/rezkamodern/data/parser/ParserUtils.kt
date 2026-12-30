package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.FilmType
import java.net.URI

internal object ParserUtils {

    private val FILM_ID_REGEX = Regex("/(\\d+)-")
    private val INT_REGEX = Regex("-?\\d+")
    private val YEAR_REGEX = Regex("(\\d{4})")

    fun resolveUrl(baseUrl: String, rawHref: String?): String {
        val href = rawHref?.trim().orEmpty()
        if (href.isEmpty() || href.startsWith("#") || href.startsWith("javascript:", ignoreCase = true)) {
            return ""
        }
        if (href.startsWith("http://", ignoreCase = true) || href.startsWith("https://", ignoreCase = true)) {
            return href
        }
        if (href.startsWith("//")) {
            return "https:$href"
        }

        val normalizedBase = ensureTrailingSlash(baseUrl)
        return try {
            URI(normalizedBase).resolve(href).toString()
        } catch (_: Exception) {
            if (href.startsWith("/")) {
                val origin = extractOrigin(normalizedBase)
                origin + href
            } else {
                normalizedBase + href
            }
        }
    }

    fun ensureTrailingSlash(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return "https://hdrezka.ag/"
        val withScheme = when {
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> "https://$trimmed"
        }
        return withScheme.trimEnd('/') + "/"
    }

    fun extractOrigin(url: String): String {
        return try {
            val uri = URI(url)
            val port = if (uri.port != -1) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$port"
        } catch (_: Exception) {
            url.trimEnd('/')
        }
    }

    fun extractIdFromUrl(url: String): Int? =
        FILM_ID_REGEX.find(url)?.groupValues?.getOrNull(1)?.toIntOrNull()

    fun extractYear(text: String?): String =
        YEAR_REGEX.find(text.orEmpty())?.groupValues?.getOrNull(1).orEmpty()

    fun safeInt(text: String?): Int {
        val compact = text.orEmpty().replace(" ", "").replace("\u00A0", "")
        return INT_REGEX.find(compact)?.value?.toIntOrNull() ?: 0
    }

    fun filmTypeFromClassesOrUrl(classNames: String, url: String): FilmType {
        val tokens = classNames.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }.toSet()
        when {
            "films" in tokens -> return FilmType.FILM
            "series" in tokens -> return FilmType.SERIES
            "cartoons" in tokens -> return FilmType.CARTOON
            "animation" in tokens -> return FilmType.ANIME
            "show" in tokens -> return FilmType.SHOW
        }

        val lowerUrl = url.lowercase()
        return when {
            "/films/" in lowerUrl -> FilmType.FILM
            "/series/" in lowerUrl -> FilmType.SERIES
            "/cartoons/" in lowerUrl -> FilmType.CARTOON
            "/animation/" in lowerUrl -> FilmType.ANIME
            "/show/" in lowerUrl -> FilmType.SHOW
            else -> FilmType.FILM
        }
    }
}

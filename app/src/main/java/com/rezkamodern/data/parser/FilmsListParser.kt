package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.FilmItem
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object FilmsListParser {

    fun parse(html: String, baseUrl: String): List<FilmItem> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)
        return doc.select("div.b-content__inline_item").mapNotNull { element ->
            parseItem(element, baseUrl)
        }
    }

    internal fun parseItem(element: Element, baseUrl: String): FilmItem? {
        val coverLink = element.selectFirst("div.b-content__inline_item-cover a")
        val titleLink = element.selectFirst("div.b-content__inline_item-link a")

        val rawUrl = element.attr("data-url").trim()
            .ifBlank { coverLink?.attr("href").orEmpty().trim() }
            .ifBlank { titleLink?.attr("href").orEmpty().trim() }
        val url = ParserUtils.resolveUrl(baseUrl, rawUrl)

        val title = titleLink?.text()?.trim().orEmpty()
        if (title.isBlank() || url.isBlank()) return null

        val id = element.attr("data-id").trim().toIntOrNull()
            ?: ParserUtils.extractIdFromUrl(url)

        val img = coverLink?.selectFirst("img") ?: element.selectFirst("img")
        val rawPoster = img?.attr("src").orEmpty().trim()
            .ifBlank { img?.attr("data-src").orEmpty().trim() }
        val posterUrl = ParserUtils.resolveUrl(baseUrl, rawPoster)

        val subInfo = coverLink?.selectFirst("span.info")?.text()?.trim().orEmpty()

        val metaText = element.selectFirst("div.b-content__inline_item-link div")?.text()?.trim()
            .takeUnless { it.isNullOrBlank() }
            ?: element.selectFirst("div.misc")?.text()?.trim().orEmpty()
        val metaParts = metaText.split(",").map { it.trim() }.filter { it.isNotEmpty() }

        val year = metaParts.getOrNull(0).orEmpty()
        val country = metaParts.getOrNull(1).orEmpty()
        val genre = metaParts.getOrNull(2).orEmpty()

        val ratingKp = element.selectFirst("i.b-category-bestrating")?.text()?.trim()
            ?.removePrefix("(")?.removeSuffix(")")?.trim().orEmpty()

        val catClasses = element.selectFirst("span.cat")?.className().orEmpty()
        val type = ParserUtils.filmTypeFromClassesOrUrl(catClasses, url)

        return FilmItem(
            id = id,
            title = title,
            url = url,
            posterUrl = posterUrl,
            year = year,
            country = country,
            genre = genre,
            ratingKp = ratingKp,
            type = type,
            subInfo = subInfo
        )
    }
}

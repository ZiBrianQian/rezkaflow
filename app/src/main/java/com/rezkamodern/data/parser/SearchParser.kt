package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.FilmItem
import org.jsoup.Jsoup

object SearchParser {

    fun parseQuickSearch(html: String, baseUrl: String): List<FilmItem> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)

        return doc.select("li").mapNotNull { li ->
            val anchor = li.selectFirst("a[href]") ?: return@mapNotNull null
            val url = ParserUtils.resolveUrl(baseUrl, anchor.attr("href"))
            if (url.isBlank()) return@mapNotNull null

            val title = li.selectFirst("span.enty")?.text()?.trim()
                .takeUnless { it.isNullOrBlank() }
                ?: anchor.ownText().trim()
            if (title.isBlank()) return@mapNotNull null

            val rating = li.selectFirst("span.rating i")?.text()?.trim().orEmpty()
            val year = ParserUtils.extractYear(anchor.text())
            val type = ParserUtils.filmTypeFromClassesOrUrl("", url)
            val id = ParserUtils.extractIdFromUrl(url)

            FilmItem(
                id = id,
                title = title,
                url = url,
                posterUrl = "",
                year = year,
                ratingKp = rating,
                type = type
            )
        }
    }
}

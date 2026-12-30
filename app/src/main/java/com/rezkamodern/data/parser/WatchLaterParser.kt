package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.WatchLaterItem
import org.jsoup.Jsoup

object WatchLaterParser {

    fun parse(html: String, baseUrl: String): List<WatchLaterItem> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)

        return doc.select("div.b-videosaves__list_item").mapNotNull { item ->
            if (item.hasClass("b-videosaves__list_item_head")) return@mapNotNull null

            val titleLink = item.selectFirst("div.title a") ?: return@mapNotNull null
            val filmUrl = ParserUtils.resolveUrl(baseUrl, titleLink.attr("href"))
            if (filmUrl.isBlank()) return@mapNotNull null

            val mainTitle = titleLink.text().trim()
            val smallText = item.selectFirst("div.title small")?.text()?.trim().orEmpty()
            val title = if (smallText.isNotBlank() && !mainTitle.contains(smallText)) {
                "$mainTitle $smallText".trim()
            } else {
                mainTitle
            }
            if (title.isBlank()) return@mapNotNull null

            val id = item.attr("id").removePrefix("videosave-").trim()
            val date = item.selectFirst("div.date")?.text()?.trim().orEmpty()
            val info = item.selectFirst("div.info")?.text()?.trim().orEmpty()
            val posterUrl = ParserUtils.resolveUrl(
                baseUrl,
                item.selectFirst("a[data-cover_url]")?.attr("data-cover_url")
            )

            WatchLaterItem(
                id = id,
                date = date,
                filmUrl = filmUrl,
                title = title,
                info = info,
                posterUrl = posterUrl
            )
        }
    }
}

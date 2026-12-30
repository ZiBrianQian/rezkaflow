package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.SeriesUpdateEntry
import com.rezkamodern.domain.model.SeriesUpdateGroup
import org.jsoup.Jsoup

object SeriesUpdatesParser {

    fun parse(html: String, baseUrl: String): List<SeriesUpdateGroup> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)

        return doc.select("div.b-seriesupdate__block").mapNotNull { block ->
            val dateLabel = block.selectFirst("div.b-seriesupdate__block_date")?.text()
                ?.replace(" развернуть", "")
                ?.trim()
                .orEmpty()

            val items = block.select("li.b-seriesupdate__block_list_item").mapNotNull { li ->
                val link = li.selectFirst("a.b-seriesupdate__block_list_link") ?: return@mapNotNull null
                val filmUrl = ParserUtils.resolveUrl(baseUrl, link.attr("href"))
                val title = link.text().trim()
                if (title.isBlank() || filmUrl.isBlank()) return@mapNotNull null

                val season = li.selectFirst("span.season")?.text()?.trim().orEmpty()
                val cell = li.selectFirst("span.cell")
                val voiceName = cell?.selectFirst("i")?.text()?.trim()
                    ?.removePrefix("(")?.removeSuffix(")")?.trim().orEmpty()
                val episode = cell?.ownText()?.trim().orEmpty()
                val isTracked = li.hasClass("tracked") ||
                    cell?.hasClass("tracked") == true ||
                    link.hasClass("tracked")

                SeriesUpdateEntry(
                    filmUrl = filmUrl,
                    title = title,
                    season = season,
                    episode = episode,
                    voiceName = voiceName,
                    isTracked = isTracked
                )
            }

            if (items.isEmpty()) null
            else SeriesUpdateGroup(dateLabel = dateLabel, items = items)
        }
    }
}

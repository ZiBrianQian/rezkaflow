package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.BookmarkCategory
import org.jsoup.Jsoup

object BookmarksParser {

    fun parseCategories(html: String, baseUrl: String): List<BookmarkCategory> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)

        return doc.select("div.b-favorites_content__cats_list_item").mapNotNull { item ->
            val id = item.attr("data-cat_id").trim()
            val name = item.selectFirst("span.name")?.text()?.trim().orEmpty()
            if (id.isBlank() && name.isBlank()) return@mapNotNull null

            val url = ParserUtils.resolveUrl(
                baseUrl,
                item.selectFirst("a.b-favorites_content__cats_list_link")?.attr("href")
            )
            val count = ParserUtils.safeInt(item.selectFirst("span.num-holder b")?.text())

            BookmarkCategory(
                id = id,
                name = name,
                url = url,
                count = count
            )
        }
    }
}

package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.CategoriesCatalog
import com.rezkamodern.domain.model.CategoryGroup
import com.rezkamodern.domain.model.GenreOption
import org.jsoup.Jsoup

object CategoriesParser {

    fun parse(html: String, baseUrl: String): CategoriesCatalog {
        if (html.isBlank()) return CategoriesCatalog(emptyList(), emptyList())
        val doc = Jsoup.parse(html, baseUrl)

        val groups = doc.select("li.b-topnav__item")
            .filterNot { it.hasClass("single") }
            .mapNotNull { item ->
                val link = item.selectFirst("a.b-topnav__item-link") ?: return@mapNotNull null
                val title = link.text().trim()
                if (title.isBlank()) return@mapNotNull null

                val groupUrl = ParserUtils.resolveUrl(baseUrl, link.attr("href"))

                val selectGenres = item.select("select.select-category option")
                    .mapNotNull { opt ->
                        val optName = opt.text().trim()
                        val optVal = opt.attr("value").trim()
                        if (optName.isBlank() || optVal.isBlank() || optVal == "0" || optVal == "all" || optVal.startsWith("#")) {
                            return@mapNotNull null
                        }
                        val resolved = ParserUtils.resolveUrl(baseUrl, optVal)
                        if (resolved.isBlank()) null else GenreOption(name = optName, url = resolved)
                    }

                val genres = if (selectGenres.isNotEmpty()) {
                    selectGenres.distinctBy { it.url }
                } else {
                    item.select("ul.left li a, ul.right li a, div.b-topnav__sub a")
                        .mapNotNull { a ->
                            val optName = a.text().trim()
                            val resolved = ParserUtils.resolveUrl(baseUrl, a.attr("href"))
                            if (optName.isBlank() || resolved.isBlank()) null
                            else GenreOption(name = optName, url = resolved)
                        }
                        .distinctBy { it.url }
                }

                CategoryGroup(
                    title = title,
                    url = groupUrl,
                    genres = genres
                )
            }

        val years = doc.select("select.select-year option")
            .mapNotNull { opt ->
                val value = opt.attr("value").trim()
                val text = opt.text().trim()
                val candidate = if (value.matches(Regex("\\d{4}"))) value else text
                candidate.takeIf { it.matches(Regex("\\d{4}")) }
            }
            .distinct()

        return CategoriesCatalog(
            groups = groups,
            years = years
        )
    }
}

package com.rezkamodern.data.parser

import com.rezkamodern.domain.model.CommentItem
import org.jsoup.Jsoup

object CommentsParser {

    fun parse(html: String, baseUrl: String): List<CommentItem> {
        if (html.isBlank()) return emptyList()
        val doc = Jsoup.parse(html, baseUrl)

        return doc.select("li.comments-tree-item").mapNotNull { li ->
            val indent = li.attr("data-indent").trim().toIntOrNull() ?: 0
            val commentDiv = li.selectFirst("div[id^=\"comment-id-\"]")
            val id = commentDiv?.attr("id")?.removePrefix("comment-id-")?.trim()?.toIntOrNull() ?: 0

            val scope = commentDiv ?: li
            val author = scope.selectFirst("span.name")?.text()?.trim().orEmpty()
            val date = scope.selectFirst("span.date")?.text()?.trim().orEmpty()
            val avatarUrl = ParserUtils.resolveUrl(baseUrl, scope.selectFirst("div.ava img")?.attr("src"))
            val text = scope.selectFirst("div.text div")?.text()?.trim()
                .takeUnless { it.isNullOrBlank() }
                ?: scope.selectFirst("div.text")?.text()?.trim().orEmpty()

            if (author.isBlank() && text.isBlank()) return@mapNotNull null

            val likes = ParserUtils.safeInt(scope.selectFirst("span.b-comment__likes_count i")?.text())
            val isLiked = scope.selectFirst("span.show-likes-comment.disabled") != null

            CommentItem(
                id = id,
                author = author,
                avatarUrl = avatarUrl,
                date = date,
                text = text,
                indent = indent,
                likes = likes,
                isLiked = isLiked
            )
        }
    }
}

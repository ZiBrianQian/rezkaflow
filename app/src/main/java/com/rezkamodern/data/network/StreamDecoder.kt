package com.rezkamodern.data.network

import com.rezkamodern.domain.model.SubtitleTrack
import com.rezkamodern.domain.model.VideoStream
import okio.ByteString.Companion.decodeBase64

object StreamDecoder {

    private const val TRASH_MARKER = "//_//"
    private const val LEGACY_TRASH_SEGMENT_LENGTH = 21 // "//_//" (5 chars) + 16 chars
    private val TRASH_CHARS = setOf('@', '#', '!', '^', '$')
    private val CANDIDATE_TRASH_TOKEN_LENGTHS = intArrayOf(28, 24, 20, 16, 12, 8, 4)

    private val OR_SPLIT_REGEX = Regex("\\s+or\\s+", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("<[^>]*>")
    private val WHITESPACE_REGEX = Regex("\\s+")

    // Known HDRezka Base64 trash tokens (kept explicitly alongside dynamic detection).
    private val KNOWN_TRASH_TOKENS = listOf(
        "JCRAJCRAXiFAIyQkQA==",
        "QCMhQEBAIyMhXl5e",
        "QEBAQEAhIyMhXl5e",
        "IyMjI14hISMjIUBA",
        "JCQhIUAjIUAjIUA=",
        "Xl5eIUAjIyEhIyM=",
        "I0AjIUBAIyMhXl5e",
        "ISEhI0AjIV4hIyMh"
    )

    fun decodeStreamsString(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("#h")) return raw

        var data = trimmed.substring(2)

        for (token in KNOWN_TRASH_TOKENS) {
            val full = TRASH_MARKER + token
            if (data.contains(full)) {
                data = data.replace(full, "")
            }
        }

        while (true) {
            val idx = data.indexOf(TRASH_MARKER)
            if (idx < 0) break

            val afterMarker = idx + TRASH_MARKER.length
            val matchedTokenLength = findTrashTokenLength(data, afterMarker)
            val endIdx = if (matchedTokenLength != null) {
                (afterMarker + matchedTokenLength).coerceAtMost(data.length)
            } else {
                val nextMarker = data.indexOf(TRASH_MARKER, afterMarker)
                val legacyEnd = (idx + LEGACY_TRASH_SEGMENT_LENGTH).coerceAtMost(data.length)
                if (nextMarker in afterMarker until legacyEnd) nextMarker else legacyEnd
            }

            data = data.removeRange(idx, endIdx)
        }

        val cleaned = data.replace(WHITESPACE_REGEX, "")
        return cleaned.decodeBase64()?.utf8() ?: ""
    }

    private fun findTrashTokenLength(data: String, startIndex: Int): Int? {
        val remaining = data.length - startIndex
        for (len in CANDIDATE_TRASH_TOKEN_LENGTHS) {
            if (remaining < len) continue
            val candidate = data.substring(startIndex, startIndex + len)
            if (candidate.contains('_')) continue
            val decoded = candidate.decodeBase64()?.utf8() ?: continue
            if (decoded.isNotEmpty() && decoded.all { it in TRASH_CHARS }) {
                return len
            }
        }
        return null
    }

    fun parseStreams(raw: String): List<VideoStream> {
        val decoded = decodeStreamsString(raw).trim()
        if (decoded.isEmpty() || decoded.equals("false", ignoreCase = true) || decoded.equals("null", ignoreCase = true)) {
            return emptyList()
        }

        val merged = LinkedHashMap<String, VideoStream>()

        for (rawEntry in decoded.split(",")) {
            val entry = rawEntry.trim()
            if (!entry.startsWith("[")) continue

            val closeBracket = entry.indexOf(']')
            if (closeBracket <= 1) continue

            val rawQuality = entry.substring(1, closeBracket)
            val urlsPart = entry.substring(closeBracket + 1).trim()

            val isLocked = rawQuality.contains("<img", ignoreCase = true) ||
                rawQuality.contains("~~") ||
                urlsPart.contains("~~")

            val cleanQuality = rawQuality
                .replace(HTML_TAG_REGEX, "")
                .replace("~~", "")
                .replace(WHITESPACE_REGEX, " ")
                .trim()

            if (cleanQuality.isEmpty()) continue

            var hlsUrl: String? = null
            var mp4Url: String? = null

            val cleanUrlsPart = urlsPart.replace("~~", "").trim()
            if (cleanUrlsPart.isNotEmpty()) {
                for (candidate in cleanUrlsPart.split(OR_SPLIT_REGEX)) {
                    val url = normalizeHttpUrl(candidate) ?: continue
                    if (url.contains(".m3u8", ignoreCase = true)) {
                        if (hlsUrl == null) hlsUrl = url
                    } else {
                        if (mp4Url == null) mp4Url = url
                    }
                }
            }

            if (!isLocked && hlsUrl == null && mp4Url == null) continue

            val existing = merged[cleanQuality]
            merged[cleanQuality] = if (existing == null) {
                VideoStream(
                    quality = cleanQuality,
                    mp4Url = mp4Url,
                    hlsUrl = hlsUrl,
                    isPremiumLocked = isLocked
                )
            } else {
                val combinedMp4 = existing.mp4Url ?: mp4Url
                val combinedHls = existing.hlsUrl ?: hlsUrl
                val combinedLocked = if (combinedMp4 != null || combinedHls != null) {
                    existing.isPremiumLocked && isLocked
                } else {
                    existing.isPremiumLocked || isLocked
                }
                VideoStream(
                    quality = cleanQuality,
                    mp4Url = combinedMp4,
                    hlsUrl = combinedHls,
                    isPremiumLocked = combinedLocked
                )
            }
        }

        return merged.values.toList()
    }

    fun parseSubtitles(raw: String?): List<SubtitleTrack> {
        val trimmed = raw?.trim() ?: return emptyList()
        if (trimmed.isEmpty() || trimmed.equals("false", ignoreCase = true) || trimmed.equals("null", ignoreCase = true)) {
            return emptyList()
        }

        val tracks = mutableListOf<SubtitleTrack>()
        for (rawEntry in trimmed.split(",")) {
            val entry = rawEntry.trim()
            if (!entry.startsWith("[")) continue

            val closeBracket = entry.indexOf(']')
            if (closeBracket <= 1) continue

            val lang = entry.substring(1, closeBracket)
                .replace(HTML_TAG_REGEX, "")
                .trim()
            if (lang.isEmpty()) continue

            val urlsPart = entry.substring(closeBracket + 1).trim()
            val validUrls = urlsPart
                .split(OR_SPLIT_REGEX)
                .mapNotNull(::normalizeHttpUrl)

            val chosenUrl = validUrls.getOrNull(1) ?: validUrls.firstOrNull() ?: continue
            tracks += SubtitleTrack(lang = lang, url = chosenUrl)
        }

        return tracks
    }

    private fun normalizeHttpUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd(',', ';')
        if (trimmed.isEmpty() || trimmed.equals("false", ignoreCase = true)) return null
        val normalized = when {
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> trimmed
        }
        return if (normalized.startsWith("http://", ignoreCase = true) ||
            normalized.startsWith("https://", ignoreCase = true)
        ) {
            normalized
        } else {
            null
        }
    }
}

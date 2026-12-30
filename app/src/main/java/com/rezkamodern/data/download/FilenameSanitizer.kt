package com.rezkamodern.data.download

/**
 * Pure-Kotlin filename sanitizer safe for Android scoped storage, FAT32/exFAT,
 * and JVM unit tests.
 */
object FilenameSanitizer {

    private const val MAX_BASE_NAME_LENGTH = 120
    private val ILLEGAL_CHARS_REGEX = Regex("""[\\/:*?"<>|\u0000-\u001F\u007F]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val MULTI_UNDERSCORE_REGEX = Regex("""_+""")
    private val RESERVED_NAMES = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    )

    fun sanitizeComponent(raw: String, maxLength: Int = MAX_BASE_NAME_LENGTH): String {
        if (maxLength <= 0) return ""
        val cleaned = raw
            .replace(ILLEGAL_CHARS_REGEX, " ")
            .replace(WHITESPACE_REGEX, "_")
            .replace(MULTI_UNDERSCORE_REGEX, "_")
            .trim('_', '.', ' ')

        if (cleaned.isEmpty()) return ""

        val capped = if (cleaned.length > maxLength) {
            cleaned.substring(0, maxLength).trimEnd('_', '.', ' ')
        } else {
            cleaned
        }

        if (capped.isEmpty()) return ""
        return if (capped.uppercase() in RESERVED_NAMES) "${capped}_file" else capped
    }

    fun buildVideoFileName(
        filmTitle: String,
        season: String?,
        episode: String?,
        voiceName: String,
        quality: String,
        isHls: Boolean
    ): String {
        val ext = if (isHls) "ts" else "mp4"
        val seTag = formatSeasonEpisode(season, episode)
        val voicePart = sanitizeComponent(voiceName, maxLength = 28)
        val qualityPart = sanitizeComponent(quality, maxLength = 20)

        val suffixParts = buildList {
            if (seTag.isNotEmpty()) add(seTag)
            if (voicePart.isNotEmpty()) add(voicePart)
            if (qualityPart.isNotEmpty()) add(qualityPart)
        }
        val suffix = if (suffixParts.isNotEmpty()) "_" + suffixParts.joinToString("_") else ""

        val maxTitleLen = (MAX_BASE_NAME_LENGTH - suffix.length).coerceAtLeast(16)
        val titlePart = sanitizeComponent(filmTitle, maxLength = maxTitleLen).ifEmpty { "video" }

        val rawBase = (titlePart + suffix)
            .replace(MULTI_UNDERSCORE_REGEX, "_")
            .trim('_', '.', ' ')
        val finalBase = if (rawBase.length > MAX_BASE_NAME_LENGTH) {
            rawBase.substring(0, MAX_BASE_NAME_LENGTH).trimEnd('_', '.', ' ')
        } else {
            rawBase
        }.ifEmpty { "video" }

        return "$finalBase.$ext"
    }

    fun buildSubtitleFileName(videoFileName: String, subtitleLang: String? = null): String {
        val baseWithoutExt = videoFileName
            .substringBeforeLast('.', missingDelimiterValue = videoFileName)
            .let { sanitizeComponent(it, maxLength = MAX_BASE_NAME_LENGTH) }
            .ifEmpty { "subtitle" }

        val langTag = subtitleLang?.let { sanitizeComponent(it, maxLength = 20) }.orEmpty()
        return if (langTag.isNotEmpty()) {
            val maxBase = (MAX_BASE_NAME_LENGTH - langTag.length - 1).coerceAtLeast(16)
            val trimmedBase = baseWithoutExt.take(maxBase).trimEnd('_', '.', ' ').ifEmpty { "subtitle" }
            "$trimmedBase.$langTag.vtt"
        } else {
            "$baseWithoutExt.vtt"
        }
    }

    private fun formatSeasonEpisode(season: String?, episode: String?): String {
        val cleanSeason = season?.trim().orEmpty()
        val cleanEpisode = episode?.trim().orEmpty()
        return when {
            cleanSeason.isNotEmpty() && cleanEpisode.isNotEmpty() -> {
                "S${padIfNumeric(cleanSeason)}E${padIfNumeric(cleanEpisode)}"
            }
            cleanEpisode.isNotEmpty() -> "E${padIfNumeric(cleanEpisode)}"
            else -> ""
        }
    }

    private fun padIfNumeric(value: String): String {
        val num = value.toIntOrNull()
        return if (num != null && num >= 0) {
            num.toString().padStart(2, '0')
        } else {
            sanitizeComponent(value, maxLength = 12).ifEmpty { "00" }
        }
    }
}

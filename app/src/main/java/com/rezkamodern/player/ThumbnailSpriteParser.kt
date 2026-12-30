package com.rezkamodern.player

import java.net.URI

data class ThumbnailCue(
    val startMs: Long,
    val endMs: Long,
    val imageUrl: String,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int
)

object ThumbnailSpriteParser {
    private val TIMESTAMP_RANGE_REGEX = Regex(
        """^\s*([0-9:.,]+)\s*-->\s*([0-9:.,]+)"""
    )
    private val XYWH_REGEX = Regex(
        """#xywh=(\d+),(\d+),(\d+),(\d+)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(vttContent: String, baseVttUrl: String): List<ThumbnailCue> {
        val normalized = vttContent.removePrefix("\uFEFF")
        val lines = normalized.lines()
        val cues = mutableListOf<ThumbnailCue>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) {
                i++
                continue
            }
            if (line.startsWith("NOTE", ignoreCase = true) ||
                line.startsWith("STYLE", ignoreCase = true) ||
                line.startsWith("REGION", ignoreCase = true)
            ) {
                while (i < lines.size && lines[i].isNotBlank()) {
                    i++
                }
                continue
            }
            val match = TIMESTAMP_RANGE_REGEX.find(line)
            if (match == null) {
                i++
                continue
            }
            val startMs = parseTimestampMs(match.groupValues[1])
            val endMs = parseTimestampMs(match.groupValues[2])
            i++
            var payloadLine: String? = null
            while (i < lines.size && lines[i].isNotBlank()) {
                if (payloadLine == null) {
                    payloadLine = lines[i].trim()
                }
                i++
            }
            if (startMs != null && endMs != null && endMs >= startMs && !payloadLine.isNullOrBlank()) {
                val cue = parseCuePayload(payloadLine, baseVttUrl, startMs, endMs)
                if (cue != null) {
                    cues.add(cue)
                }
            }
        }
        return cues.sortedBy { it.startMs }
    }

    fun findCue(cues: List<ThumbnailCue>, positionMs: Long): ThumbnailCue? {
        if (cues.isEmpty()) return null
        val sorted = if (isSortedByStart(cues)) cues else cues.sortedBy { it.startMs }
        val target = positionMs.coerceAtLeast(0L)
        var low = 0
        var high = sorted.lastIndex
        var candidateIndex = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (sorted[mid].startMs <= target) {
                candidateIndex = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        if (candidateIndex < 0) return null
        val candidate = sorted[candidateIndex]
        if (target <= candidate.endMs) {
            return candidate
        }
        // Fallback scan in case of overlapping cues with an earlier start and later end.
        for (idx in candidateIndex - 1 downTo 0) {
            val cue = sorted[idx]
            if (target in cue.startMs..cue.endMs) return cue
            if (target - cue.startMs > 300_000L) break
        }
        return null
    }

    private fun isSortedByStart(cues: List<ThumbnailCue>): Boolean {
        for (i in 1 until cues.size) {
            if (cues[i].startMs < cues[i - 1].startMs) return false
        }
        return true
    }

    internal fun parseTimestampMs(raw: String): Long? {
        val trimmed = raw.trim().replace(',', '.')
        if (trimmed.isEmpty()) return null
        val secParts = trimmed.split('.')
        if (secParts.size > 2) return null
        val millis = if (secParts.size == 2) {
            val frac = secParts[1]
            if (frac.isEmpty() || !frac.all { it.isDigit() }) return null
            frac.padEnd(3, '0').take(3).toLongOrNull() ?: return null
        } else {
            0L
        }
        val timeSegments = secParts[0].split(':')
        if (timeSegments.size !in 2..3) return null
        val parsed = timeSegments.map { seg ->
            if (seg.isEmpty() || !seg.all { it.isDigit() }) return null
            seg.toLongOrNull() ?: return null
        }
        return when (parsed.size) {
            2 -> {
                val (m, s) = parsed
                if (s >= 60) return null
                (m * 60_000L) + (s * 1_000L) + millis
            }
            3 -> {
                val (h, m, s) = parsed
                if (m >= 60 || s >= 60) return null
                (h * 3_600_000L) + (m * 60_000L) + (s * 1_000L) + millis
            }
            else -> null
        }
    }

    private fun parseCuePayload(
        payload: String,
        baseVttUrl: String,
        startMs: Long,
        endMs: Long
    ): ThumbnailCue? {
        val xywhMatch = XYWH_REGEX.find(payload)
        val rawUrl = if (xywhMatch != null) {
            payload.substring(0, xywhMatch.range.first).trim()
        } else {
            payload.substringBefore('#').trim()
        }
        if (rawUrl.isEmpty()) return null
        val resolvedUrl = resolveUrl(baseVttUrl, rawUrl) ?: return null
        val x = xywhMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        val y = xywhMatch?.groupValues?.get(2)?.toIntOrNull() ?: 0
        val width = xywhMatch?.groupValues?.get(3)?.toIntOrNull() ?: 0
        val height = xywhMatch?.groupValues?.get(4)?.toIntOrNull() ?: 0
        if (xywhMatch != null && (width <= 0 || height <= 0)) return null
        return ThumbnailCue(
            startMs = startMs,
            endMs = endMs,
            imageUrl = resolvedUrl,
            x = x,
            y = y,
            width = width,
            height = height
        )
    }

    internal fun resolveUrl(baseVttUrl: String, refUrl: String): String? {
        val trimmedRef = refUrl.trim()
        if (trimmedRef.isEmpty()) return null
        if (trimmedRef.startsWith("http://", ignoreCase = true) ||
            trimmedRef.startsWith("https://", ignoreCase = true)
        ) {
            return trimmedRef
        }
        if (trimmedRef.startsWith("//")) {
            val scheme = runCatching { URI(baseVttUrl.trim()).scheme }.getOrNull() ?: "https"
            return "$scheme:$trimmedRef"
        }
        if (baseVttUrl.isBlank()) return trimmedRef
        return runCatching {
            URI(baseVttUrl.trim()).resolve(trimmedRef).toString()
        }.getOrElse { trimmedRef }
    }
}

package com.rezkamodern.download

import com.rezkamodern.data.download.FilenameSanitizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilenameSanitizerTest {

    @Test
    fun sanitizeComponent_removesIllegalAndControlChars() {
        val raw = "Film: \"Name\" / Part\\1*? <>|\u0000\u0007...  "
        val result = FilenameSanitizer.sanitizeComponent(raw)
        assertFalse(result.contains(':'))
        assertFalse(result.contains('"'))
        assertFalse(result.contains('/'))
        assertFalse(result.contains('\\'))
        assertFalse(result.contains('*'))
        assertFalse(result.contains('?'))
        assertFalse(result.contains('<'))
        assertFalse(result.contains('>'))
        assertFalse(result.contains('|'))
        assertFalse(result.endsWith("."))
        assertFalse(result.endsWith(" "))
        assertFalse(result.contains('\u0000'))
        assertEquals("Film_Name_Part_1", result)
    }

    @Test
    fun sanitizeComponent_preservesCyrillicAndHandlesReservedNames() {
        assertEquals("Во_все_тяжкие", FilenameSanitizer.sanitizeComponent("Во   все тяжкие"))
        assertEquals("CON_file", FilenameSanitizer.sanitizeComponent("CON"))
        assertEquals("nul_file", FilenameSanitizer.sanitizeComponent("nul"))
    }

    @Test
    fun buildVideoFileName_seriesAndMovieFormats() {
        val seriesMp4 = FilenameSanitizer.buildVideoFileName(
            filmTitle = "Breaking Bad: Pilot?",
            season = "1",
            episode = "2",
            voiceName = "LostFilm / HD",
            quality = "1080p",
            isHls = false
        )
        assertEquals("Breaking_Bad_Pilot_S01E02_LostFilm_HD_1080p.mp4", seriesMp4)

        val movieHls = FilenameSanitizer.buildVideoFileName(
            filmTitle = "Интерстеллар",
            season = null,
            episode = null,
            voiceName = "Дубляж",
            quality = "720p",
            isHls = true
        )
        assertEquals("Интерстеллар_Дубляж_720p.ts", movieHls)
    }

    @Test
    fun buildVideoFileName_capsLengthAndPreservesSuffixAndExtension() {
        val longTitle = "Very_Long_Title_".repeat(20) + "..."
        val fileName = FilenameSanitizer.buildVideoFileName(
            filmTitle = longTitle,
            season = "3",
            episode = "14",
            voiceName = "HDRezka Studio",
            quality = "1080p Ultra",
            isHls = false
        )
        assertTrue(fileName.endsWith(".mp4"))
        val base = fileName.removeSuffix(".mp4")
        assertTrue("Base length ${base.length} should be <= 120", base.length <= 120)
        assertTrue(base.endsWith("_S03E14_HDRezka_Studio_1080p_Ultra"))
    }

    @Test
    fun buildVideoFileName_blankTitleFallsBackSafely() {
        val fileName = FilenameSanitizer.buildVideoFileName(
            filmTitle = "///:::*?...",
            season = null,
            episode = null,
            voiceName = "",
            quality = "480p",
            isHls = false
        )
        assertEquals("video_480p.mp4", fileName)
    }

    @Test
    fun buildSubtitleFileName_matchesVideoBaseName() {
        assertEquals(
            "Breaking_Bad_S01E02_LostFilm_1080p.Русский.vtt",
            FilenameSanitizer.buildSubtitleFileName(
                "Breaking_Bad_S01E02_LostFilm_1080p.mp4",
                "Русский"
            )
        )
        assertEquals(
            "Movie_720p.vtt",
            FilenameSanitizer.buildSubtitleFileName("Movie_720p.ts", null)
        )
    }
}

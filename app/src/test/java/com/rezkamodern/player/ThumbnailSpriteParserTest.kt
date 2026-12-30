package com.rezkamodern.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailSpriteParserTest {

    @Test
    fun parse_handlesStandardWebVttWithRelativeAndAbsoluteUrls() {
        val vtt = """
            WEBVTT

            NOTE This is a comment
            00:00:00.000 --> 00:00:05.000
            ignored_inside_note.jpg#xywh=0,0,10,10

            STYLE
            ::cue { color: white; }

            1
            00:00:00.000 --> 00:00:05.000
            sprites/sheet1.jpg#xywh=0,0,160,90

            2
            00:05.000 --> 00:10.500 align:start
            ../alt/sheet2.jpg?v=2#xywh=160,90,160,90

            01:02:03.250 --> 01:02:08.000
            https://cdn.example.org/thumb.jpg#xywh=320,180,120,68
        """.trimIndent()

        val cues = ThumbnailSpriteParser.parse(
            vttContent = "\uFEFF$vtt",
            baseVttUrl = "https://static.example.com/videos/123/thumbs.vtt"
        )

        assertEquals(3, cues.size)

        assertEquals(0L, cues[0].startMs)
        assertEquals(5_000L, cues[0].endMs)
        assertEquals("https://static.example.com/videos/123/sprites/sheet1.jpg", cues[0].imageUrl)
        assertEquals(0, cues[0].x)
        assertEquals(0, cues[0].y)
        assertEquals(160, cues[0].width)
        assertEquals(90, cues[0].height)

        assertEquals(5_000L, cues[1].startMs)
        assertEquals(10_500L, cues[1].endMs)
        assertEquals("https://static.example.com/videos/alt/sheet2.jpg?v=2", cues[1].imageUrl)
        assertEquals(160, cues[1].x)
        assertEquals(90, cues[1].y)
        assertEquals(160, cues[1].width)
        assertEquals(90, cues[1].height)

        assertEquals(3_723_250L, cues[2].startMs)
        assertEquals(3_728_000L, cues[2].endMs)
        assertEquals("https://cdn.example.org/thumb.jpg", cues[2].imageUrl)
        assertEquals(320, cues[2].x)
        assertEquals(180, cues[2].y)
        assertEquals(120, cues[2].width)
        assertEquals(68, cues[2].height)
    }

    @Test
    fun parse_resolvesRootRelativeAndProtocolRelativeUrls() {
        val vtt = """
            WEBVTT

            00:00.000 --> 00:04.000
            /media/sprite_a.webp#xywh=10,20,100,56

            00:04.000 --> 00:08.000
            //img.cdn.test/sprite_b.webp#xywh=0,0,100,56

            00:08.000 --> 00:12.000
            single_frame.jpg
        """.trimIndent()

        val cues = ThumbnailSpriteParser.parse(vtt, "https://hdrezka.ag/vtt/list.vtt")
        assertEquals(3, cues.size)
        assertEquals("https://hdrezka.ag/media/sprite_a.webp", cues[0].imageUrl)
        assertEquals("https://img.cdn.test/sprite_b.webp", cues[1].imageUrl)
        assertEquals("https://hdrezka.ag/vtt/single_frame.jpg", cues[2].imageUrl)
        assertEquals(0, cues[2].width)
        assertEquals(0, cues[2].height)
    }

    @Test
    fun parse_skipsMalformedCuesAndZeroSizedXywh() {
        val vtt = """
            WEBVTT

            bad --> 00:05.000
            a.jpg#xywh=0,0,160,90

            00:05.000 --> 00:03.000
            reversed.jpg#xywh=0,0,160,90

            00:05.000 --> 00:10.000
            zero.jpg#xywh=0,0,0,90

            00:10.000 --> 00:15.000
            valid.jpg#xywh=10,10,160,90
        """.trimIndent()

        val cues = ThumbnailSpriteParser.parse(vtt, "https://example.com/t.vtt")
        assertEquals(1, cues.size)
        assertEquals("https://example.com/valid.jpg", cues[0].imageUrl)
    }

    @Test
    fun findCue_handlesBoundariesGapsAndUnsortedInput() {
        val cues = listOf(
            ThumbnailCue(10_000L, 15_000L, "https://example.com/s.jpg", 320, 0, 160, 90),
            ThumbnailCue(0L, 5_000L, "https://example.com/s.jpg", 0, 0, 160, 90),
            ThumbnailCue(5_000L, 8_000L, "https://example.com/s.jpg", 160, 0, 160, 90)
        )

        assertNull(ThumbnailSpriteParser.findCue(emptyList(), 1_000L))
        assertEquals(0, ThumbnailSpriteParser.findCue(cues, 0L)?.x)
        assertEquals(0, ThumbnailSpriteParser.findCue(cues, 4_999L)?.x)
        // Exact boundary belongs to next cue starting at 5000ms
        assertEquals(160, ThumbnailSpriteParser.findCue(cues, 5_000L)?.x)
        // Gap between 8000 and 10000
        assertNull(ThumbnailSpriteParser.findCue(cues, 9_000L))
        assertEquals(320, ThumbnailSpriteParser.findCue(cues, 15_000L)?.x)
        assertNull(ThumbnailSpriteParser.findCue(cues, 15_001L))
        val negCue = ThumbnailSpriteParser.findCue(cues, -500L)
        assertNotNull(negCue)
        assertEquals(0, negCue?.x)
        assertTrue(ThumbnailSpriteParser.parse("WEBVTT", "https://example.com/a.vtt").isEmpty())
    }
}

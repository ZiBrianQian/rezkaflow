package com.rezkamodern.data

import com.rezkamodern.data.network.StreamDecoder
import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamDecoderTest {

    @Test
    fun `decodeStreamsString returns non-obfuscated input unchanged`() {
        val plain = "[360p]https://cdn.example.com/360.mp4"
        assertEquals(plain, StreamDecoder.decodeStreamsString(plain))
    }

    @Test
    fun `decodeStreamsString removes known trash tokens and decodes base64`() {
        val original = "[360p]https://cdn.example.com/v360.mp4 or https://cdn.example.com/v360.m3u8,[720p]https://cdn.example.com/v720.mp4"
        val b64 = original.encodeUtf8().base64()
        val split1 = b64.length / 3
        val split2 = (b64.length * 2) / 3
        val obfuscated = "#h" +
            b64.substring(0, split1) +
            "//_//QCMhQEBAIyMhXl5e" +
            b64.substring(split1, split2) +
            "//_//JCRAJCRAXiFAIyQkQA==" +
            b64.substring(split2)

        assertEquals(original, StreamDecoder.decodeStreamsString(obfuscated))
    }

    @Test
    fun `decodeStreamsString removes arbitrary 16-char trash segment after marker`() {
        val original = "[480p]https://cdn.example.com/480.mp4"
        val b64 = original.encodeUtf8().base64()
        val mid = b64.length / 2
        val obfuscated = "#h" + b64.substring(0, mid) + "//_//ABCDEFGHIJKLMNOP" + b64.substring(mid)

        assertEquals(original, StreamDecoder.decodeStreamsString(obfuscated))
    }

    @Test
    fun `decodeStreamsString handles trailing truncated marker and consecutive markers safely`() {
        val original = "[360p]https://cdn.example.com/360.mp4"
        val b64 = original.encodeUtf8().base64()
        val obfuscated = "#h//_////_//ABCDEFGHIJKLMNOP" + b64 + "//_//xyz"

        assertEquals(original, StreamDecoder.decodeStreamsString(obfuscated))
    }

    @Test
    fun `decodeStreamsString handles dynamic base64 trash combos of varying lengths`() {
        val original = "[1080p]https://cdn.example.com/1080.m3u8"
        val b64 = original.encodeUtf8().base64()
        val trash8 = "@#!^$#".encodeUtf8().base64() // 8 chars
        val trash12 = "@#!^$#!@^".encodeUtf8().base64() // 12 chars
        val obfuscated = "#h//_//$trash8" + b64.substring(0, 10) + "//_//$trash12" + b64.substring(10)

        assertEquals(original, StreamDecoder.decodeStreamsString(obfuscated))
    }

    @Test
    fun `decodeStreamsString returns empty string on corrupt base64`() {
        assertEquals("", StreamDecoder.decodeStreamsString("#h!!!not_base64!!!"))
    }

    @Test
    fun `parseStreams assigns hls and mp4 urls and normalizes protocol relative urls`() {
        val raw = "[360p]https://cdn.example.com/360.mp4 or https://cdn.example.com/360/index.m3u8," +
            "[720p]//cdn.example.com/720.mp4"

        val streams = StreamDecoder.parseStreams(raw)

        assertEquals(2, streams.size)
        assertEquals("360p", streams[0].quality)
        assertEquals("https://cdn.example.com/360.mp4", streams[0].mp4Url)
        assertEquals("https://cdn.example.com/360/index.m3u8", streams[0].hlsUrl)
        assertFalse(streams[0].isPremiumLocked)

        assertEquals("720p", streams[1].quality)
        assertEquals("https://cdn.example.com/720.mp4", streams[1].mp4Url)
        assertNull(streams[1].hlsUrl)
    }

    @Test
    fun `parseStreams handles premium locked qualities and strips html and tildes`() {
        val raw = "[720p]https://cdn.example.com/720.mp4," +
            "[<img src=\"/templates/hdrezka/images/prem.png\" /> 1080p Ultra]~~locked~~," +
            "[~~2160p 4K~~]"

        val streams = StreamDecoder.parseStreams(raw)

        assertEquals(3, streams.size)
        assertEquals("1080p Ultra", streams[1].quality)
        assertTrue(streams[1].isPremiumLocked)
        assertNull(streams[1].mp4Url)
        assertNull(streams[1].hlsUrl)

        assertEquals("2160p 4K", streams[2].quality)
        assertTrue(streams[2].isPremiumLocked)
    }

    @Test
    fun `parseStreams merges duplicate qualities and ignores malformed entries`() {
        val raw = "garbage,[720p]https://cdn.example.com/720.m3u8,broken[noend," +
            "[720p]https://cdn.example.com/720.mp4,[1080p]not-a-url"

        val streams = StreamDecoder.parseStreams(raw)

        assertEquals(1, streams.size)
        assertEquals("720p", streams[0].quality)
        assertEquals("https://cdn.example.com/720.m3u8", streams[0].hlsUrl)
        assertEquals("https://cdn.example.com/720.mp4", streams[0].mp4Url)
    }

    @Test
    fun `parseSubtitles handles null blank false and selects second url when present`() {
        assertTrue(StreamDecoder.parseSubtitles(null).isEmpty())
        assertTrue(StreamDecoder.parseSubtitles("").isEmpty())
        assertTrue(StreamDecoder.parseSubtitles("false").isEmpty())
        assertTrue(StreamDecoder.parseSubtitles("null").isEmpty())

        val raw = "[Русский]https://sub1.example.com/ru.vtt or https://sub2.example.com/ru.vtt," +
            "[English]//sub.example.com/en.vtt"

        val tracks = StreamDecoder.parseSubtitles(raw)
        assertEquals(2, tracks.size)
        assertEquals("Русский", tracks[0].lang)
        assertEquals("https://sub2.example.com/ru.vtt", tracks[0].url)
        assertEquals("English", tracks[1].lang)
        assertEquals("https://sub.example.com/en.vtt", tracks[1].url)
    }
}

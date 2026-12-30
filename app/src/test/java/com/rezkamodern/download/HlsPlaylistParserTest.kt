package com.rezkamodern.download

import com.rezkamodern.data.download.HlsPlaylistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsPlaylistParserTest {

    @Test
    fun parseMasterPlaylist_andSelectQuality() {
        val master = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,CODECS="avc1.4d401f,mp4a.40.2"
            360p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720,CODECS="avc1.4d401f,mp4a.40.2"
            /streams/720p/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
            //cdn2.example.com/1080p/index.m3u8
        """.trimIndent()

        val parsed = HlsPlaylistParser.parse(master, "https://cdn1.example.com/video/master.m3u8")
        assertTrue(parsed is HlsPlaylistParser.HlsPlaylist.Master)
        val variants = (parsed as HlsPlaylistParser.HlsPlaylist.Master).variants
        assertEquals(3, variants.size)
        assertEquals("https://cdn1.example.com/video/360p/index.m3u8", variants[0].url)
        assertEquals("https://cdn1.example.com/streams/720p/index.m3u8", variants[1].url)
        assertEquals("https://cdn2.example.com/1080p/index.m3u8", variants[2].url)
        assertEquals("avc1.4d401f,mp4a.40.2", variants[0].codecs)

        val auto = HlsPlaylistParser.selectBestVariant(variants, "Авто")
        assertEquals(1080, auto?.height)

        val exact720 = HlsPlaylistParser.selectBestVariant(variants, "720p")
        assertEquals(720, exact720?.height)

        val ultra = HlsPlaylistParser.selectBestVariant(variants, "1080p Ultra")
        assertEquals(1080, ultra?.height)

        val closest480 = HlsPlaylistParser.selectBestVariant(variants, "480p")
        assertEquals(360, closest480?.height)
    }

    @Test
    fun parseMediaPlaylist_withInitSegmentAndByteRange() {
        val media = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:10
            #EXT-X-MAP:URI="init.mp4",BYTERANGE="720@0"
            #EXTINF:6.000,
            #EXT-X-BYTERANGE:1000@720
            main.m4s
            #EXTINF:5.500,
            #EXT-X-BYTERANGE:1500
            main.m4s
            #EXT-X-ENDLIST
        """.trimIndent()

        val parsed = HlsPlaylistParser.parse(media, "https://cdn.example.com/hls/720p/index.m3u8?token=abc")
        assertTrue(parsed is HlsPlaylistParser.HlsPlaylist.Media)
        val playlist = parsed as HlsPlaylistParser.HlsPlaylist.Media

        assertTrue(playlist.isEndList)
        assertEquals(6.0, playlist.targetDurationSec, 0.001)
        assertNotNull(playlist.initSegment)
        assertEquals("https://cdn.example.com/hls/720p/init.mp4", playlist.initSegment?.url)
        assertEquals(HlsPlaylistParser.ByteRange(720L, 0L), playlist.initSegment?.byteRange)

        assertEquals(2, playlist.segments.size)
        assertEquals(10L, playlist.segments[0].mediaSequence)
        assertEquals(HlsPlaylistParser.ByteRange(1000L, 720L), playlist.segments[0].byteRange)
        assertEquals(11L, playlist.segments[1].mediaSequence)
        assertEquals(HlsPlaylistParser.ByteRange(1500L, 1720L), playlist.segments[1].byteRange)
        assertTrue(playlist.encryption is HlsPlaylistParser.HlsEncryption.None)
    }

    @Test
    fun parseMediaPlaylist_detectsAes128Encryption() {
        val media = """
            #EXTM3U
            #EXT-X-TARGETDURATION:4
            #EXT-X-KEY:METHOD=AES-128,URI="keys/enc.key",IV=0x00000000000000000000000000000001
            #EXTINF:4.0,
            seg_000.ts
            #EXT-X-KEY:METHOD=NONE
            #EXTINF:4.0,
            seg_001.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val playlist = HlsPlaylistParser.parse(media, "https://cdn.example.com/v1/list.m3u8")
            as HlsPlaylistParser.HlsPlaylist.Media

        assertTrue(playlist.encryption is HlsPlaylistParser.HlsEncryption.Aes128)
        val enc = playlist.segments[0].encryption as HlsPlaylistParser.HlsEncryption.Aes128
        assertEquals("https://cdn.example.com/v1/keys/enc.key", enc.keyUrl)
        assertEquals("0x00000000000000000000000000000001", enc.ivHex)
        assertTrue(playlist.segments[1].encryption is HlsPlaylistParser.HlsEncryption.None)
    }

    @Test
    fun parseMediaPlaylist_detectsUnsupportedSampleAesDrm() {
        val media = """
            #EXTM3U
            #EXT-X-KEY:METHOD=SAMPLE-AES,URI="skd://license"
            #EXTINF:4.0,
            seg_000.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val playlist = HlsPlaylistParser.parse(media, "https://cdn.example.com/list.m3u8")
            as HlsPlaylistParser.HlsPlaylist.Media

        assertTrue(playlist.encryption is HlsPlaylistParser.HlsEncryption.Unsupported)
        assertEquals(
            "SAMPLE-AES",
            (playlist.encryption as HlsPlaylistParser.HlsEncryption.Unsupported).method
        )
    }

    @Test
    fun resolveUrl_handlesAllRelativeForms() {
        val base = "https://cdn.example.com/a/b/master.m3u8?x=1"
        assertEquals(
            "https://other.example.com/seg.ts",
            HlsPlaylistParser.resolveUrl(base, "https://other.example.com/seg.ts")
        )
        assertEquals(
            "https://proto.example.com/seg.ts",
            HlsPlaylistParser.resolveUrl(base, "//proto.example.com/seg.ts")
        )
        assertEquals(
            "https://cdn.example.com/root/seg.ts",
            HlsPlaylistParser.resolveUrl(base, "/root/seg.ts")
        )
        assertEquals(
            "https://cdn.example.com/a/b/seg01.ts?sig=2",
            HlsPlaylistParser.resolveUrl(base, "seg01.ts?sig=2")
        )
        assertEquals(
            "https://cdn.example.com/a/seg02.ts",
            HlsPlaylistParser.resolveUrl(base, "../seg02.ts")
        )
        assertNull(HlsPlaylistParser.selectBestVariant(emptyList(), "720p"))
    }
}

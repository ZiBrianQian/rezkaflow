package com.rezkamodern.theme

import com.rezkamodern.ui.theme.PosterColorExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PosterColorExtractorTest {

    private val fallback = 0xFFE53935.toInt()

    @Test
    fun `pickBestAccentArgb selects vibrant red from red array`() {
        val red = 0xFFD92B2B.toInt()
        val result = PosterColorExtractor.pickBestAccentArgb(IntArray(16) { red }, fallback)

        assertEquals(red, result)
    }

    @Test
    fun `pickBestAccentArgb selects vibrant blue from blue array`() {
        val blue = 0xFF2563EB.toInt()
        val result = PosterColorExtractor.pickBestAccentArgb(IntArray(16) { blue }, fallback)

        val r = (result ushr 16) and 0xFF
        val g = (result ushr 8) and 0xFF
        val b = result and 0xFF
        assertEquals(0xFF, (result ushr 24) and 0xFF)
        assertTrue("Expected blue channel to dominate, got r=$r g=$g b=$b", b > r && b > g)
        assertEquals(blue, result)
    }

    @Test
    fun `pickBestAccentArgb selects vibrant emerald from emerald array`() {
        val emerald = 0xFF10B981.toInt()
        val result = PosterColorExtractor.pickBestAccentArgb(IntArray(16) { emerald }, fallback)

        val r = (result ushr 16) and 0xFF
        val g = (result ushr 8) and 0xFF
        val b = result and 0xFF
        assertEquals(0xFF, (result ushr 24) and 0xFF)
        assertTrue("Expected green channel to dominate, got r=$r g=$g b=$b", g > r && g > b)
        assertEquals(emerald, result)
    }

    @Test
    fun `pickBestAccentArgb ignores dark white grayscale and transparent pixels`() {
        val neutralPixels = intArrayOf(
            0xFF000000.toInt(),
            0xFFFFFFFF.toInt(),
            0xFF111111.toInt(),
            0xFF808080.toInt(),
            0xFFCCCCCC.toInt(),
            0xFFEDEDED.toInt(),
            0x40FF0000.toInt()
        )
        val result = PosterColorExtractor.pickBestAccentArgb(neutralPixels, fallback)

        assertEquals(fallback, result)
    }

    @Test
    fun `pickBestAccentArgb returns vibrant hue over mostly grayscale image`() {
        val emerald = 0xFF10B981.toInt()
        val pixels = IntArray(20) { idx ->
            if (idx < 3) emerald else 0xFF404040.toInt()
        }

        val result = PosterColorExtractor.pickBestAccentArgb(pixels, fallback)
        assertEquals(emerald, result)
    }

    @Test
    fun `pickBestAccentArgb returns fallback for empty array`() {
        val result = PosterColorExtractor.pickBestAccentArgb(IntArray(0), fallback)

        assertEquals(fallback, result)
    }
}

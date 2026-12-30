package com.rezkamodern.navigation

import androidx.compose.ui.unit.dp
import com.rezkamodern.di.FilmPreviewCache
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.ui.navigation.WindowTier
import com.rezkamodern.ui.navigation.computeAdaptiveSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun compactPhoneReturnsExpectedSpec() {
        val spec = computeAdaptiveSpec(widthDp = 390, heightDp = 844)
        assertEquals(WindowTier.COMPACT, spec.tier)
        assertFalse(spec.isExpanded)
        assertEquals(390, spec.widthDp)
        assertEquals(844, spec.heightDp)
        assertEquals(12.dp, spec.horizontalPadding)
        assertEquals(0.dp, spec.detailLeftPaneWidth)
        assertEquals(3, spec.gridColumns)
        assertEquals(2, spec.largeGridColumns)
        assertEquals(1, spec.listColumns)
        assertEquals(2, spec.discoveryColumns)

        val boundary = computeAdaptiveSpec(widthDp = 599, heightDp = 800)
        assertEquals(WindowTier.COMPACT, boundary.tier)
        assertFalse(boundary.isExpanded)
    }

    @Test
    fun foldExpandedSizesReturnExpectedSpec() {
        val sizes = listOf(600 to 800, 680 to 780, 768 to 820, 840 to 720, 899 to 720)
        for ((w, h) in sizes) {
            val spec = computeAdaptiveSpec(widthDp = w, heightDp = h)
            assertEquals("tier for ${w}x$h", WindowTier.FOLD_EXPANDED, spec.tier)
            assertTrue("isExpanded for ${w}x$h", spec.isExpanded)
            assertEquals(w, spec.widthDp)
            assertEquals(h, spec.heightDp)
            assertEquals(20.dp, spec.horizontalPadding)
            assertEquals(304.dp, spec.detailLeftPaneWidth)
            assertEquals(4, spec.gridColumns)
            assertEquals(3, spec.largeGridColumns)
            assertEquals(2, spec.listColumns)
            assertEquals(4, spec.discoveryColumns)
        }
    }

    @Test
    fun largeTabletSizesReturnExpectedSpec() {
        val sizes = listOf(900 to 720, 1024 to 768)
        for ((w, h) in sizes) {
            val spec = computeAdaptiveSpec(widthDp = w, heightDp = h)
            assertEquals("tier for ${w}x$h", WindowTier.LARGE_TABLET, spec.tier)
            assertTrue("isExpanded for ${w}x$h", spec.isExpanded)
            assertEquals(24.dp, spec.horizontalPadding)
            assertEquals(348.dp, spec.detailLeftPaneWidth)
            assertEquals(5, spec.gridColumns)
            assertEquals(4, spec.largeGridColumns)
            assertEquals(2, spec.listColumns)
            assertEquals(4, spec.discoveryColumns)
        }
    }

    @Test
    fun filmPreviewCacheSupportsExactAndNormalizedLookup() {
        val cache = FilmPreviewCache()
        val film = FilmItem(
            id = 4242,
            title = "Дюна: Часть вторая",
            url = "https://hdrezka.ag/films/fiction/4242-dyuna-2.html?from=home",
            posterUrl = "https://static.hdrezka.ac/poster.jpg",
            year = "2024",
            type = FilmType.FILM
        )
        cache.put(film)

        assertEquals(film, cache.get("https://hdrezka.ag/films/fiction/4242-dyuna-2.html?from=home"))
        assertEquals(film, cache.get("https://mirror.example.org/films/fiction/4242-dyuna-2.html/"))
        assertEquals(film, cache.get("/films/fiction/4242-dyuna-2.html#comments"))
        assertNull(cache.get("https://hdrezka.ag/films/fiction/9999-missing.html"))
        assertNull(cache.get("   "))
    }

    @Test
    fun filmPreviewCachePrefersExactMatchOverNormalizedMatch() {
        val cache = FilmPreviewCache()
        val mirrorA = FilmItem(
            id = 10,
            title = "Film A",
            url = "https://hdrezka.ag/films/drama/10-test.html",
            posterUrl = "https://img/a.jpg"
        )
        val mirrorB = mirrorA.copy(
            title = "Film B",
            url = "https://rezka.ag/films/drama/10-test.html",
            posterUrl = "https://img/b.jpg"
        )
        cache.put(mirrorA)
        cache.put(mirrorB)

        assertEquals("Film A", cache.get("https://hdrezka.ag/films/drama/10-test.html")?.title)
        assertEquals("Film B", cache.get("https://rezka.ag/films/drama/10-test.html")?.title)
    }
}

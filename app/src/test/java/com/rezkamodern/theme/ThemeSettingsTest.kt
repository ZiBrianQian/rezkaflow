package com.rezkamodern.theme

import com.rezkamodern.data.local.entity.LocalBookmarkEntity
import com.rezkamodern.domain.model.AccentColorPreset
import com.rezkamodern.domain.model.CatalogLayoutMode
import com.rezkamodern.domain.model.FilmItem
import com.rezkamodern.domain.model.FilmType
import com.rezkamodern.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeSettingsTest {

    @Test
    fun themeModeFromKeyResolvesAllPresetsAndDefaultsToDark() {
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("dark"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromKey("LIGHT"))
        assertEquals(ThemeMode.AMOLED, ThemeMode.fromKey("amoled"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromKey("System"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey("unknown"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromKey(""))
    }

    @Test
    fun catalogLayoutModeFromKeyResolvesAllPresetsAndDefaultsToGrid3() {
        assertEquals(CatalogLayoutMode.GRID_3, CatalogLayoutMode.fromKey("grid_3"))
        assertEquals(CatalogLayoutMode.GRID_2, CatalogLayoutMode.fromKey("GRID_2"))
        assertEquals(CatalogLayoutMode.LIST, CatalogLayoutMode.fromKey("list"))
        assertEquals(CatalogLayoutMode.GRID_3, CatalogLayoutMode.fromKey("invalid"))
        assertEquals(CatalogLayoutMode.GRID_3, CatalogLayoutMode.fromKey(""))
    }

    @Test
    fun accentColorPresetDefaultsToRezkaAndResolvesAllPresets() {
        assertEquals(AccentColorPreset.REZKA, AccentColorPreset.entries.first())
        assertEquals(AccentColorPreset.REZKA, AccentColorPreset.fromKey("rezka"))
        assertEquals(AccentColorPreset.REZKA, AccentColorPreset.fromKey("unknown"))
        assertEquals(AccentColorPreset.REZKA, AccentColorPreset.fromKey(""))
        assertEquals(AccentColorPreset.RED, AccentColorPreset.fromKey("RED"))
        assertEquals(AccentColorPreset.GOLD, AccentColorPreset.fromKey("gold"))
        assertEquals(AccentColorPreset.BLUE, AccentColorPreset.fromKey("blue"))
        assertEquals(AccentColorPreset.PURPLE, AccentColorPreset.fromKey("purple"))
        assertEquals(AccentColorPreset.EMERALD, AccentColorPreset.fromKey("emerald"))
        assertEquals(AccentColorPreset.DYNAMIC, AccentColorPreset.fromKey("dynamic"))
    }

    @Test
    fun localBookmarkEntityRoundTripsFilmItem() {
        val original = FilmItem(
            id = 4242,
            title = "Дюна: Часть вторая",
            url = "https://hdrezka.ag/films/fiction/4242-dyuna-2.html",
            posterUrl = "https://static.hdrezka.ac/poster.jpg",
            year = "2024",
            country = "США",
            genre = "Фантастика",
            ratingKp = "8.5",
            type = FilmType.SERIES,
            subInfo = "2 сезон 5 серия"
        )

        val entity = LocalBookmarkEntity.fromFilmItem(original, addedAt = 123456789L)
        assertEquals(123456789L, entity.addedAt)
        assertEquals(original, entity.toFilmItem())
    }

    @Test
    fun localBookmarkEntityHandlesNullIdAndUnknownTypeFallback() {
        val entity = LocalBookmarkEntity(
            url = "https://hdrezka.ag/films/drama/99-test.html",
            filmId = null,
            title = "Тест",
            posterUrl = "",
            year = "2025",
            country = "",
            genre = "Драма",
            ratingKp = "",
            typeName = "UNKNOWN_TYPE",
            subInfo = "",
            addedAt = 10L
        )

        val film = entity.toFilmItem()
        assertNull(film.id)
        assertEquals(FilmType.FILM, film.type)
        assertEquals("Тест", film.title)
        assertEquals("https://hdrezka.ag/films/drama/99-test.html", film.url)
    }
}

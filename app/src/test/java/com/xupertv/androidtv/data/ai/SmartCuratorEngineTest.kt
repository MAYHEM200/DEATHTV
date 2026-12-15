package com.xupertv.androidtv.data.ai

import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.WatchHistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartCuratorEngineTest {

    private fun item(
        id: String,
        title: String,
        isSeries: Boolean = false,
        score: String = "8.0",
        year: String = "2025",
        source: String = "magis"
    ) = MediaItem(
        contentId = id,
        title = title,
        posterUrl = "https://example.com/$id.jpg",
        isSeries = isSeries,
        score = score,
        year = year,
        source = source
    )

    @Test
    fun enforceTabPurity_filtersMoviesSeriesAnimeKidsCorrectly() {
        val mixed = listOf(
            CatalogSection(
                title = "Tendencias",
                items = listOf(
                    item("m1", "Gladiador II", isSeries = false),
                    item("s1", "Breaking Bad T1", isSeries = true),
                    item("a1", "Naruto Shippuden", isSeries = true),
                    item("k1", "Frozen", isSeries = false),
                    item("k2", "Peppa Pig", isSeries = true),
                    item("x1", "El Conjuro", isSeries = false),
                    item("x2", "Narcos", isSeries = true),
                    item("w1", "Betty la fea", isSeries = true)
                )
            )
        )

        val movies = SmartCuratorEngine.enforceTabPurity("movies", mixed).flatMap { it.items }.map { it.contentId }
        assertTrue(movies.contains("m1"))
        assertFalse(movies.contains("s1"))
        assertFalse(movies.contains("a1"))

        val series = SmartCuratorEngine.enforceTabPurity("series", mixed).flatMap { it.items }.map { it.contentId }
        assertTrue(series.contains("s1"))
        assertFalse(series.contains("m1"))
        assertFalse(series.contains("a1"))

        val anime = SmartCuratorEngine.enforceTabPurity("anime", mixed).flatMap { it.items }.map { it.contentId }
        assertTrue(anime.contains("a1"))
        assertFalse(anime.contains("k2")) // Peppa blocked
        assertFalse(anime.contains("w1")) // Betty la fea blocked

        val kids = SmartCuratorEngine.enforceTabPurity("kids", mixed).flatMap { it.items }.map { it.contentId }
        assertTrue(kids.contains("k1"))
        assertTrue(kids.contains("k2"))
        assertFalse(kids.contains("x1")) // El Conjuro blocked
        assertFalse(kids.contains("x2")) // Narcos blocked
    }

    @Test
    fun enforceTabPurity_kidsFallbackStillBlocksUnsafeItems() {
        val sections = listOf(
            CatalogSection(
                title = "Estrenos",
                items = listOf(
                    item("safe1", "Aventura en la Montaña"),
                    item("bad1", "El Conjuro 3"),
                    item("bad2", "Terrifier")
                )
            )
        )

        val result = SmartCuratorEngine.enforceTabPurity("kids", sections)
        val ids = result.flatMap { it.items }.map { it.contentId }
        assertEquals(listOf("safe1"), ids)
    }

    @Test
    fun buildPersonalizedSection_usesActiveProfileNameAndExcludesWatched() {
        val watchedItem = item("m_watched", "Dragon Ball Super", isSeries = false)
        val catalog = listOf(
            CatalogSection(
                title = "Catálogo",
                items = listOf(
                    watchedItem,
                    item("m_affinity", "Dragon Ball Z: La Batalla", score = "8.5"),
                    item("m_other1", "Comedia Romántica", score = "7.0"),
                    item("m_other2", "Documental Naturaleza", score = "7.1"),
                    item("m_other3", "Viaje Espacial", score = "7.2"),
                    item("m_other4", "Misterio en París", score = "7.3"),
                    item("m_other5", "Historia Antigua", score = "7.4")
                )
            )
        )
        val profileData = ProfileData(
            history = listOf(WatchHistoryEntry(item = watchedItem)),
            favorites = listOf(item("fav_db", "Dragon Ball GT"))
        )

        val section = SmartCuratorEngine.buildPersonalizedSection("Principal", profileData, catalog)
        assertNotNull(section)
        assertEquals("✨ IA Para ti • Principal", section!!.title)
        assertFalse(section.title.contains("death", ignoreCase = true))
        assertFalse(section.items.any { it.contentId == "m_watched" })
        assertEquals("m_affinity", section.items.first().contentId)
    }

    @Test
    fun buildPersonalizedSection_returnsNullWhenCatalogTooSmall() {
        val smallCatalog = listOf(
            CatalogSection(
                title = "Corto",
                items = (1..5).map { item("id_$it", "Película $it") }
            )
        )
        assertNull(SmartCuratorEngine.buildPersonalizedSection("Principal", ProfileData(), smallCatalog))

        val sufficientCatalog = listOf(
            CatalogSection(
                title = "Suficiente",
                items = (1..6).map { item("id_$it", "Película $it") }
            )
        )
        val genericSection = SmartCuratorEngine.buildPersonalizedSection("Principal", ProfileData(), sufficientCatalog)
        assertNotNull(genericSection)
        assertEquals("✨ Selección IA Destacada", genericSection!!.title)
    }

    @Test
    fun rankSearchResults_prioritizesExactThenPrefixThenSubstringAndTokens() {
        val items = listOf(
            item("other", "Película Aleatoria", score = "9.5"),
            item("substr", "La Historia de El Conjuro", score = "7.0"),
            item("prefix", "El Conjuro: El Diablo", score = "7.0"),
            item("exact", "El Conjuro", score = "6.5")
        )

        val ranked = SmartCuratorEngine.rankSearchResults("el conjúro", items)
        assertEquals(listOf("exact", "prefix", "substr", "other"), ranked.map { it.contentId })
    }
}

package com.xupertv.androidtv.e2e

import androidx.compose.ui.graphics.Color
import com.xupertv.androidtv.data.ai.SmartCuratorEngine
import com.xupertv.androidtv.data.ai.SmartGenreChip
import com.xupertv.androidtv.data.ai.SmartMood
import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.profile.CloudSyncConfig
import com.xupertv.androidtv.data.profile.CustomM3uSource
import com.xupertv.androidtv.data.profile.EpisodeProgress
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.ProfileStore
import com.xupertv.androidtv.data.profile.UserProfile
import com.xupertv.androidtv.data.profile.WatchHistoryEntry
import com.xupertv.androidtv.ui.theme.AppThemePreset
import com.xupertv.androidtv.ui.theme.XuperColors
import com.xupertv.androidtv.ui.viewmodel.ActivePlayback
import com.xupertv.androidtv.ui.viewmodel.CatalogSort
import com.xupertv.androidtv.ui.viewmodel.NavTab
import com.xupertv.androidtv.ui.viewmodel.SearchFilter
import com.xupertv.androidtv.ui.viewmodel.XuperUiState
import com.xupertv.androidtv.ui.viewmodel.YearFilter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Phase A Opaque-Box E2E Suite (JVM-pure contracts).
 * Covers Theme Preservation (R2), SmartCuratorEngine & Personalization (R1, R2, R4),
 * Navigation/Filter/Playback State Data Contracts (R2, R3, R4), and Tier 3 Pairwise Flows.
 */
class E2eThemeAndCuratorTest {

    @Before
    fun resetThemeBefore() {
        XuperColors.applyPreset(AppThemePreset.CRIMSON)
    }

    @After
    fun resetThemeAfter() {
        XuperColors.applyPreset(AppThemePreset.CRIMSON)
    }

    private fun item(
        id: String,
        title: String,
        isSeries: Boolean = false,
        score: String = "8.0",
        year: String = "2024",
        posterUrl: String = "https://cdn.example.com/$id.jpg",
        source: String = "magis"
    ) = MediaItem(
        contentId = id,
        title = title,
        posterUrl = posterUrl,
        isSeries = isSeries,
        score = score,
        year = year,
        source = source
    )

    // =========================================================================
    // 1. 4-PALETTE THEME PRESERVATION (AppThemePreset & XuperColors, R2)
    // =========================================================================

    @Test
    fun tier1_allFourThemePresetsExistWithExpectedIdsLabelsAndColors() {
        val presets = AppThemePreset.entries
        assertEquals(4, presets.size)
        assertEquals(
            listOf(AppThemePreset.CRIMSON, AppThemePreset.GOLD, AppThemePreset.CYBER, AppThemePreset.PURPLE),
            presets
        )

        assertEquals("CRIMSON", AppThemePreset.CRIMSON.id)
        assertEquals("Carmesí DEATH", AppThemePreset.CRIMSON.label)
        assertEquals(Color(0xFFE50914), AppThemePreset.CRIMSON.primary)

        assertEquals("GOLD", AppThemePreset.GOLD.id)
        assertEquals("Dorado Cine", AppThemePreset.GOLD.label)
        assertEquals(Color(0xFFE4A434), AppThemePreset.GOLD.primary)

        assertEquals("CYBER", AppThemePreset.CYBER.id)
        assertEquals("Cyber Neón", AppThemePreset.CYBER.label)
        assertEquals(Color(0xFF06B6D4), AppThemePreset.CYBER.primary)

        assertEquals("PURPLE", AppThemePreset.PURPLE.id)
        assertEquals("Púrpura OLED", AppThemePreset.PURPLE.label)
        assertEquals(Color(0xFF9333EA), AppThemePreset.PURPLE.primary)

        // Ensure all 4 palettes are visually distinct across every semantic accent slot
        assertEquals(4, presets.map { it.primary }.toSet().size)
        assertEquals(4, presets.map { it.warm }.toSet().size)
        assertEquals(4, presets.map { it.deep }.toSet().size)
        assertEquals(4, presets.map { it.dark }.toSet().size)
        assertEquals(4, presets.map { it.highlight }.toSet().size)
        assertEquals(4, presets.map { it.badgeBg }.toSet().size)
    }

    @Test
    fun tier1_applyPresetUpdatesAllReactiveXuperColorTokens() {
        for (preset in AppThemePreset.entries) {
            XuperColors.applyPreset(preset)
            assertEquals(preset, XuperColors.currentPreset)
            assertEquals(preset.primary, XuperColors.GoldPrimary)
            assertEquals(preset.warm, XuperColors.GoldWarm)
            assertEquals(preset.deep, XuperColors.GoldDeep)
            assertEquals(preset.dark, XuperColors.GoldDark)
            assertEquals(preset.highlight, XuperColors.GoldHighlight)
            assertEquals(preset.badgeBg, XuperColors.GoldBadgeBg)
        }
    }

    @Test
    fun tier1_staticCinemaBentoBaseColorsRemainUnchangedAcrossPresetSwitches() {
        val initialBgBlack = XuperColors.BgBlack
        val initialBgCanvas = XuperColors.BgCanvas
        val initialSurfaceCard = XuperColors.SurfaceCard
        val initialTextPrimary = XuperColors.TextPrimary

        XuperColors.applyPreset(AppThemePreset.CYBER)
        XuperColors.applyPreset(AppThemePreset.PURPLE)

        assertEquals(initialBgBlack, XuperColors.BgBlack)
        assertEquals(initialBgCanvas, XuperColors.BgCanvas)
        assertEquals(initialSurfaceCard, XuperColors.SurfaceCard)
        assertEquals(initialTextPrimary, XuperColors.TextPrimary)
        assertEquals(Color(0xFFFACC15), XuperColors.StarGold)
        assertEquals(Color(0xFFFF1744), XuperColors.LiveRed)
        assertEquals(Color(0xFFFFFFFF), XuperColors.FocusWhite)
    }

    @Test
    fun tier2_themePresetFromIdIsCaseInsensitiveAndFallsBackToCrimson() {
        assertEquals(AppThemePreset.GOLD, AppThemePreset.fromId("gold"))
        assertEquals(AppThemePreset.CYBER, AppThemePreset.fromId("Cyber"))
        assertEquals(AppThemePreset.PURPLE, AppThemePreset.fromId("pUrPlE"))
        assertEquals(AppThemePreset.CRIMSON, AppThemePreset.fromId("crimson"))

        assertEquals(AppThemePreset.CRIMSON, AppThemePreset.fromId(null))
        assertEquals(AppThemePreset.CRIMSON, AppThemePreset.fromId(""))
        assertEquals(AppThemePreset.CRIMSON, AppThemePreset.fromId("   "))
        assertEquals(AppThemePreset.CRIMSON, AppThemePreset.fromId("UNKNOWN_PALETTE"))
        assertEquals(AppThemePreset.CRIMSON, AppThemePreset.fromId("GOLD "))
    }

    // =========================================================================
    // 2. SMART CURATOR ENGINE & KIDS/ANIME/SEARCH/PERSONALIZATION (R1, R2, R4)
    // =========================================================================

    @Test
    fun tier1_isSafeForKidsAllowsFamilyTitlesAndBlocksMatureContent() {
        val frozen = item("k1", "Frozen: Una Aventura Congelada")
        val bluey = item("k2", "Bluey", isSeries = true)
        val genericInKidsSection = item("k3", "Aventuras del Bosque")

        assertTrue(SmartCuratorEngine.isSafeForKids(frozen))
        assertTrue(SmartCuratorEngine.isSafeForKids(bluey))
        assertTrue(SmartCuratorEngine.isSafeForKids(genericInKidsSection, sectionTitle = "Cine Infantil"))

        assertFalse(SmartCuratorEngine.isSafeForKids(item("m1", "El Conjuro 3")))
        assertFalse(SmartCuratorEngine.isSafeForKids(item("m2", "Deadpool & Wolverine")))
        assertFalse(SmartCuratorEngine.isSafeForKids(item("m3", "Breaking Bad", isSeries = true)))
        assertFalse(SmartCuratorEngine.isSafeForKids(item("m4", "Coco"), sectionTitle = "Terror Nocturno"))
    }

    @Test
    fun tier1_enforceTabPurityKidsRemovesMatureSectionsAndAdultItems() {
        val sections = listOf(
            CatalogSection(
                title = "Terror y Suspenso",
                items = listOf(item("h1", "El Exorcista"), item("h2", "Bluey"))
            ),
            CatalogSection(
                title = "Estrenos Familiares",
                items = listOf(
                    item("f1", "Toy Story 4"),
                    item("f2", "John Wick 4"),
                    item("f3", "Encanto"),
                    item("f4", "Chainsaw Man", isSeries = true)
                )
            )
        )

        val purified = SmartCuratorEngine.enforceTabPurity("kids", sections)
        assertEquals(1, purified.size)
        assertEquals("Estrenos Familiares", purified.first().title)
        assertEquals(listOf("Toy Story 4", "Encanto"), purified.first().items.map { it.title })
    }

    @Test
    fun tier1_isLikelyAnimeAndEnforceTabPurityAnimeFilterWesternNonAnime() {
        val prefixedAnime = item("mz_animes_101", "Episodio Especial", source = "moviezone")
        val titledAnime = item("a1", "Jujutsu Kaisen", isSeries = true, source = "moviezone")
        val westernBlocklisted = item("w1", "Peppa Pig", isSeries = true, source = "magis")
        val westernNovela = item("w2", "Yo Soy Betty la Fea", isSeries = true, source = "magis")

        assertTrue(SmartCuratorEngine.isLikelyAnime(prefixedAnime))
        assertTrue(SmartCuratorEngine.isLikelyAnime(titledAnime))
        assertFalse(SmartCuratorEngine.isLikelyAnime(westernBlocklisted, sectionTitle = "Anime Top"))
        assertFalse(SmartCuratorEngine.isLikelyAnime(westernNovela, sectionTitle = "Anime"))

        val sections = listOf(
            CatalogSection("Telenovelas Populares", listOf(titledAnime)),
            CatalogSection("Infantil", listOf(westernBlocklisted)),
            CatalogSection(
                "Temporada Anime",
                listOf(prefixedAnime, titledAnime, westernBlocklisted, westernNovela)
            )
        )

        val purified = SmartCuratorEngine.enforceTabPurity("anime", sections)
        assertEquals(1, purified.size)
        assertEquals(listOf("mz_animes_101", "a1"), purified.first().items.map { it.contentId })
    }

    @Test
    fun tier1_enforceTabPurityMoviesAndSeriesSeparateContentTypes() {
        val movie = item("m1", "Dune: Parte Dos", isSeries = false)
        val seriesViaFlag = item("s1", "The Last of Us", isSeries = true)
        val seriesViaRegex = item("s2", "Mandalorian Temporada 3", isSeries = false)
        val animeSeries = item("a1", "Solo Leveling", isSeries = true)

        val sections = listOf(
            CatalogSection("Lo más visto", listOf(movie, seriesViaFlag, seriesViaRegex, animeSeries)),
            CatalogSection("Anime Destacado", listOf(movie, animeSeries))
        )

        val moviesOnly = SmartCuratorEngine.enforceTabPurity("movies", sections)
        assertEquals(listOf("m1"), moviesOnly.flatMap { it.items }.map { it.contentId })

        val seriesOnly = SmartCuratorEngine.enforceTabPurity("series", sections)
        assertEquals(listOf("s1", "s2"), seriesOnly.flatMap { it.items }.map { it.contentId })
    }

    @Test
    fun tier1_genresForTabAndMatchesGenreAndMoodWorkAcrossTabs() {
        listOf("movies", "series", "anime", "kids").forEach { tab ->
            val chips = SmartCuratorEngine.genresForTab(tab)
            assertTrue("Tab $tab must expose >= 4 genre chips", chips.size >= 4)
            assertEquals("all", chips.first().id)
        }

        val actionChip = SmartCuratorEngine.genresForTab("movies").first { it.id == "action" }
        val topMovieChip = SmartCuratorEngine.genresForTab("movies").first { it.id == "top_movies" }
        val allChip = SmartGenreChip("all", "Todo")

        val johnWick = item("m1", "John Wick 4", score = "8.4")
        val lowDrama = item("m2", "Historia Tranquila", score = "6.2")

        assertTrue(SmartCuratorEngine.matchesGenre(johnWick, "Estrenos", allChip))
        assertTrue(SmartCuratorEngine.matchesGenre(johnWick, "Estrenos", actionChip))
        assertFalse(SmartCuratorEngine.matchesGenre(lowDrama, "Estrenos", actionChip))
        assertTrue(SmartCuratorEngine.matchesGenre(johnWick, "Estrenos", topMovieChip))
        assertFalse(SmartCuratorEngine.matchesGenre(lowDrama, "Estrenos", topMovieChip))

        assertTrue(SmartCuratorEngine.matchesMood(lowDrama, "Drama", SmartMood.NONE))
        assertTrue(SmartCuratorEngine.matchesMood(johnWick, "Acción", SmartMood.ADRENALINE))
        assertTrue(SmartCuratorEngine.matchesMood(johnWick, "Acción", SmartMood.TOP_CLASSIC))
        assertFalse(SmartCuratorEngine.matchesMood(lowDrama, "Drama", SmartMood.TOP_CLASSIC))
        assertTrue(SmartCuratorEngine.matchesMood(item("c1", "Minions: Nace un Villano"), "Comedia", SmartMood.LAUGH))
        assertTrue(SmartCuratorEngine.matchesMood(item("t1", "El Conjuro"), "Terror", SmartMood.THRILL))
    }

    @Test
    fun tier1_rankSearchResultsPrioritizesExactPrefixContainsAndTokens() {
        val exact = item("1", "Matrix", score = "7.0")
        val prefix = item("2", "Matrix Reloaded", score = "9.0")
        val contains = item("3", "The Matrix Revolutions", score = "9.5")
        val partial = item("4", "Neo Digital", score = "9.9")

        val ranked = SmartCuratorEngine.rankSearchResults("matrix", listOf(partial, contains, prefix, exact))
        assertEquals(listOf("1", "2", "3", "4"), ranked.map { it.contentId })
    }

    @Test
    fun tier1_buildPersonalizedSectionUsesCustomNonDeathProfileNameAndRequiresSixItems() {
        val fewItems = (1..5).map { item("id_$it", "Película $it") }
        val profileData = ProfileData(
            favorites = listOf(item("fav1", "Interstellar Ciencia Ficcion")),
            recentSearches = listOf("espacio")
        )

        assertNull(
            SmartCuratorEngine.buildPersonalizedSection(
                profileName = "Sofía",
                profileData = profileData,
                rawSections = listOf(CatalogSection("Estrenos", fewItems))
            )
        )

        val catalog = listOf(
            item("c1", "Interstellar", score = "8.7", year = "2024"),
            item("c2", "Aventura en el Espacio", score = "7.5", year = "2025"),
            item("c3", "Comedia Romántica", score = "8.0", year = "2020"),
            item("c4", "Documental Naturaleza", score = "7.2", year = "2021"),
            item("c5", "Planeta Azul", score = "7.8", year = "2022"),
            item("c6", "Viaje Estelar", score = "7.4", year = "2023")
        )

        val section = SmartCuratorEngine.buildPersonalizedSection(
            profileName = "Sofía",
            profileData = profileData,
            rawSections = listOf(CatalogSection("Destacados", catalog))
        )

        assertNotNull(section)
        assertTrue(section!!.title.contains("Sofía"))
        assertEquals("✨ IA Para ti • Sofía", section.title)
        assertFalse(section.title.contains("Death", ignoreCase = true))
        assertTrue(section.items.take(2).any { it.contentId == "c1" || it.contentId == "c2" })
    }

    @Test
    fun tier2_emptySectionsAndAllWatchedReturnSafeEmptyOrNull() {
        assertTrue(SmartCuratorEngine.enforceTabPurity("movies", emptyList()).isEmpty())
        assertTrue(SmartCuratorEngine.enforceTabPurity("kids", emptyList()).isEmpty())
        assertTrue(SmartCuratorEngine.enforceTabPurity("anime", emptyList()).isEmpty())

        val sixItems = (1..6).map { item("w_$it", "Película $it") }
        val allWatchedData = ProfileData(
            history = sixItems.map { WatchHistoryEntry(item = it) }
        )

        assertNull(
            SmartCuratorEngine.buildPersonalizedSection(
                profileName = "Mateo",
                profileData = allWatchedData,
                rawSections = listOf(CatalogSection("Catálogo", sixItems))
            )
        )
    }

    @Test
    fun tier2_kidsPurityFallbackStillBlocksMatureKeywordsWhenNoPositiveKidsMatch() {
        val neutral = item("n1", "Documental de Montañas")
        val blockedHorror = item("b1", "Terrifier")
        val blockedCrime = item("b2", "Narcos: México", isSeries = true)
        val blockedAnime = item("b3", "Attack on Titan", isSeries = true)

        val result = SmartCuratorEngine.enforceTabPurity(
            "kids",
            listOf(CatalogSection("Variados", listOf(neutral, blockedHorror, blockedCrime, blockedAnime)))
        )
        assertEquals(listOf("n1"), result.flatMap { it.items }.map { it.contentId })

        val allBlocked = SmartCuratorEngine.enforceTabPurity(
            "kids",
            listOf(CatalogSection("Solo Adultos", listOf(blockedHorror, blockedCrime, blockedAnime)))
        )
        assertTrue(allBlocked.isEmpty())
    }

    @Test
    fun tier2_searchRankingHandlesBlankQueriesAccentsAndEmptyInputs() {
        assertTrue(SmartCuratorEngine.rankSearchResults("dragon", emptyList()).isEmpty())

        val accented = item("a1", "Película de Acción Máxima", score = "7.5", posterUrl = "")
        val plain = item("p1", "Drama Simple", score = "8.5", posterUrl = "")

        val blankRanked = SmartCuratorEngine.rankSearchResults("   ", listOf(accented, plain))
        assertEquals(2, blankRanked.size)

        val accentRanked = SmartCuratorEngine.rankSearchResults("pelicula accion", listOf(plain, accented))
        assertEquals("a1", accentRanked.first().contentId)

        val dragon = item("d1", "Dragón Ball Súper", score = "8.0")
        val other = item("d2", "La Casa del Lago", score = "9.0")
        val dragonRanked = SmartCuratorEngine.rankSearchResults("dragon ball", listOf(other, dragon))
        assertEquals("d1", dragonRanked.first().contentId)
    }

    @Test
    fun tier2_personalizedSectionFallsBackWhenAffinityTokensAreEmptyAndHandlesInvalidScores() {
        val items = (1..6).map { idx ->
            item(
                id = "item_$idx",
                title = "Título $idx",
                score = if (idx == 1) "N/A" else "7.$idx",
                year = if (idx == 1) "TBD" else "2024"
            )
        }
        val emptyAffinityProfile = ProfileData()

        val section = SmartCuratorEngine.buildPersonalizedSection(
            profileName = "Lucía",
            profileData = emptyAffinityProfile,
            rawSections = listOf(CatalogSection("Catálogo", items))
        )

        assertNotNull(section)
        assertEquals("✨ Selección IA Destacada", section!!.title)
        assertEquals(6, section.items.size)

        // Boundary: invalid score string should not crash genre/mood minScore checks
        val invalidScoreItem = item("bad_score", "Sin Puntaje", score = "invalid")
        assertFalse(
            SmartCuratorEngine.matchesGenre(
                invalidScoreItem,
                "Películas",
                SmartGenreChip("top", "Top", minScore = 8.0)
            )
        )
        assertFalse(SmartCuratorEngine.matchesMood(invalidScoreItem, "Películas", SmartMood.TOP_CLASSIC))
    }

    // =========================================================================
    // 3. NAVIGATION, FILTER & PLAYBACK STATE DATA CONTRACTS (R2, R3, R4)
    // =========================================================================

    @Test
    fun tier1_navTabAndFilterEnumsExposeExpectedCompleteContracts() {
        assertEquals(
            listOf(
                NavTab.MOVIES,
                NavTab.SERIES,
                NavTab.ANIME,
                NavTab.KIDS,
                NavTab.LIVE,
                NavTab.JAM,
                NavTab.MY_LIST,
                NavTab.SEARCH,
                NavTab.SETTINGS
            ),
            NavTab.entries
        )
        assertEquals(NavTab.entries.size, NavTab.entries.map { it.rootKey }.toSet().size)
        assertTrue(NavTab.entries.all { it.label.isNotBlank() && it.rootKey.isNotBlank() })

        assertEquals(
            listOf(CatalogSort.FEATURED, CatalogSort.TOP_RATED, CatalogSort.NEWEST, CatalogSort.ALPHA),
            CatalogSort.entries
        )
        assertEquals(
            listOf(YearFilter.ALL, YearFilter.Y2026, YearFilter.Y2025, YearFilter.Y2024, YearFilter.CLASSIC),
            YearFilter.entries
        )
        assertEquals(
            listOf(SearchFilter.ALL, SearchFilter.MOVIES, SearchFilter.SERIES, SearchFilter.LIVE),
            SearchFilter.entries
        )
    }

    @Test
    fun tier1_profileDataAndAvatarConstantsHaveExpectedDefaults() {
        val defaults = ProfileData()
        assertEquals("MEDIUM", defaults.subtitleSize)
        assertEquals("WHITE", defaults.subtitleColor)
        assertEquals("es", defaults.preferredAudioLang)
        assertEquals("CRIMSON", defaults.themePresetId)
        assertTrue(defaults.uiSoundsEnabled)
        assertTrue(defaults.heroAutoPreview)
        assertTrue(defaults.history.isEmpty())
        assertTrue(defaults.favorites.isEmpty())
        assertTrue(defaults.favoriteChannels.isEmpty())
        assertTrue(defaults.recentSearches.isEmpty())
        assertTrue(defaults.customM3uSources.isEmpty())
        assertTrue(defaults.watchedEpisodes.isEmpty())
        assertTrue(defaults.episodeProgress.isEmpty())
        assertTrue(defaults.ratings.isEmpty())

        assertEquals(6, ProfileStore.AVATAR_COLORS.size)
        assertEquals(6, ProfileStore.AVATAR_COLORS.toSet().size)
        assertEquals(6, ProfileStore.AVATAR_STYLES.size)
        assertEquals(6, ProfileStore.AVATAR_STYLES.map { it.first }.toSet().size)
    }

    @Test
    fun tier1_xuperUiStateAndActivePlaybackHaveExpectedDefaults() {
        val uiState = XuperUiState()
        assertFalse(uiState.resolvingStream)
        assertEquals(1, uiState.selectedSeasonNumber)
        assertEquals(NavTab.MOVIES, uiState.selectedTab)
        assertNull(uiState.activeProfile)
        assertNull(uiState.error)
        assertNull(uiState.activePlayback)
        assertNull(uiState.pipPlayback)
        assertEquals(CatalogSort.FEATURED, uiState.catalogSort)
        assertEquals(YearFilter.ALL, uiState.yearFilter)
        assertEquals(SearchFilter.ALL, uiState.searchFilter)
        assertEquals(SmartCuratorEngine.genresForTab("movies"), uiState.availableGenres)
        assertEquals("all", uiState.selectedGenreId)
        assertEquals(SmartMood.NONE, uiState.selectedMood)

        val stream = ResolvedStream(title = "Película Demo", url = "https://cdn.example.com/demo.m3u8", isHls = true)
        val playback = ActivePlayback(stream = stream)
        assertEquals(0L, playback.startPositionMs)
        assertEquals(1, playback.seasonNumber)
        assertEquals(0, playback.episodeNumber)
        assertEquals("", playback.episodeLabel)
        assertEquals("", playback.episodeContentId)
        assertEquals("", playback.currentChannelCode)
        assertNull(playback.currentLiveChannel)
        assertNull(playback.nextEpisode)
        assertNull(playback.sourceDetail)
    }

    @Test
    fun tier2_episodeProgressAndWatchHistoryEntryHandleBoundaryDurations() {
        val zeroDuration = EpisodeProgress(positionMs = 30_000L, durationMs = 0L)
        assertEquals(0f, zeroDuration.progressFraction, 0.0001f)
        assertEquals(0, zeroDuration.remainingMinutes)

        val halfway = EpisodeProgress(positionMs = 600_000L, durationMs = 1_200_000L)
        assertEquals(0.5f, halfway.progressFraction, 0.0001f)
        assertEquals(10, halfway.remainingMinutes)

        val oneSecondLeft = EpisodeProgress(positionMs = 59_000L, durationMs = 60_000L)
        assertEquals(1, oneSecondLeft.remainingMinutes)

        val overshoot = EpisodeProgress(positionMs = 150_000L, durationMs = 100_000L)
        assertEquals(1.0f, overshoot.progressFraction, 0.0001f)
        assertEquals(0, overshoot.remainingMinutes)

        val history = WatchHistoryEntry(
            item = item("s1", "Serie Test", isSeries = true),
            positionMs = 90_000L,
            durationMs = 180_000L,
            seasonNumber = 2,
            episodeNumber = 5,
            episodeTitle = "Capítulo 5"
        )
        assertEquals(0.5f, history.progressFraction, 0.0001f)
        assertEquals(2, history.remainingMinutes)
    }

    @Test
    fun tier2_activePlaybackSeriesEpisodeAndLiveChannelContracts() {
        val ep1 = EpisodeItem("ep_1", "ser_1", 1, "Piloto", duration = "45m")
        val ep2 = EpisodeItem("ep_2", "ser_1", 2, "Segundo", duration = "47m")
        val detail = MediaDetail(
            contentId = "ser_1",
            title = "Serie Épica",
            posterUrl = "p.jpg",
            backdropUrl = "b.jpg",
            description = "Sinopsis",
            score = "8.9",
            year = "2025",
            duration = "45m",
            genres = "Drama",
            cast = "Actor",
            isSeries = true,
            episodes = listOf(ep1, ep2)
        )
        val live = LiveChannel(channelCode = "ch_101", channelNumber = 101, name = "Cine HD", isUhd = true)
        val state = XuperUiState(
            resolvingStream = true,
            selectedSeasonNumber = 3,
            activeDetail = detail,
            activePlayback = ActivePlayback(
                stream = ResolvedStream("Serie Épica • T3E1", "https://cdn.example.com/ep1.m3u8", isHls = true),
                sourceItem = item("ser_1", "Serie Épica", isSeries = true),
                startPositionMs = 120_000L,
                episodeLabel = "T3 • E1",
                episodeContentId = "ep_1",
                seasonNumber = 3,
                episodeNumber = 1,
                episodeTitle = "Piloto",
                nextEpisode = ep2,
                sourceDetail = detail
            ),
            pipPlayback = ActivePlayback(
                stream = ResolvedStream("Cine HD", "https://cdn.example.com/live.m3u8", isLive = true, isHls = true),
                currentChannelCode = live.channelCode,
                currentLiveChannel = live
            )
        )

        assertTrue(state.resolvingStream)
        assertEquals(3, state.selectedSeasonNumber)
        assertEquals(ep2, state.activePlayback?.nextEpisode)
        assertEquals("ep_1", state.activePlayback?.episodeContentId)
        assertEquals("ch_101", state.pipPlayback?.currentChannelCode)
        assertTrue(state.pipPlayback?.currentLiveChannel?.isUhd == true)
    }

    // =========================================================================
    // 4. TIER 3 CROSS-FEATURE PAIRWISE COMBINATIONS
    // =========================================================================

    @Test
    fun tier3_kidsProfileWithPurpleThemeAndPureCatalogAndPersonalization() {
        val kidsProfile = UserProfile(
            id = "kids_sofia",
            name = "Sofía",
            colorHex = ProfileStore.AVATAR_COLORS[3],
            isKids = true,
            pin = "1234",
            avatarStyle = "STAR"
        )
        val kidsData = ProfileData(
            themePresetId = "PURPLE",
            favorites = listOf(item("k_fav", "Frozen Disney")),
            recentSearches = listOf("disney"),
            subtitleSize = "LARGE",
            subtitleColor = "YELLOW",
            preferredAudioLang = "es"
        )

        val preset = AppThemePreset.fromId(kidsData.themePresetId)
        XuperColors.applyPreset(preset)
        assertEquals(AppThemePreset.PURPLE, XuperColors.currentPreset)
        assertEquals(Color(0xFF9333EA), XuperColors.GoldPrimary)

        val mixedCatalog = listOf(
            CatalogSection("Terror", listOf(item("h1", "El Conjuro"), item("h2", "Saw 2"))),
            CatalogSection(
                "Películas",
                listOf(
                    item("k1", "Frozen 2", score = "8.2", year = "2024"),
                    item("k2", "Encanto Disney", score = "8.6", year = "2025"),
                    item("k3", "Moana 2", score = "8.0", year = "2024"),
                    item("k4", "Toy Story", score = "8.8"),
                    item("k5", "Coco Pixar", score = "8.9"),
                    item("k6", "Bluey Especial", score = "8.4"),
                    item("a1", "Deadpool", score = "8.1")
                )
            )
        )

        val pureKids = SmartCuratorEngine.enforceTabPurity("kids", mixedCatalog)
        assertEquals(1, pureKids.size)
        assertFalse(pureKids.flatMap { it.items }.any { it.contentId in setOf("h1", "h2", "a1") })

        val forYou = SmartCuratorEngine.buildPersonalizedSection(
            profileName = kidsProfile.name,
            profileData = kidsData,
            rawSections = pureKids
        )
        assertNotNull(forYou)
        assertEquals("✨ IA Para ti • Sofía", forYou!!.title)
        assertEquals("k2", forYou.items.first().contentId) // Matches "disney" + 2025 + 8.6
    }

    @Test
    fun tier3_animePurityCombinedWithGenreMoodAndSearchRanking() {
        val rawAnimeSections = listOf(
            CatalogSection(
                "Anime Populares",
                listOf(
                    item("a1", "Dragon Ball Daima", isSeries = true, score = "8.8"),
                    item("a2", "Frieren: Beyond Journey's End", isSeries = true, score = "9.1"),
                    item("a3", "Jujutsu Kaisen", isSeries = true, score = "8.7"),
                    item("w1", "Peppa Pig", isSeries = true, score = "7.0")
                )
            )
        )

        val pureAnime = SmartCuratorEngine.enforceTabPurity("anime", rawAnimeSections)
        val flatAnime = pureAnime.flatMap { sec -> sec.items.map { it to sec.title } }
        assertFalse(flatAnime.any { it.first.contentId == "w1" })

        val shonenChip = SmartCuratorEngine.genresForTab("anime").first { it.id == "shonen" }
        val filtered = flatAnime
            .filter { (media, secTitle) ->
                SmartCuratorEngine.matchesGenre(media, secTitle, shonenChip) &&
                    SmartCuratorEngine.matchesMood(media, secTitle, SmartMood.ADRENALINE)
            }
            .map { it.first }

        assertEquals(setOf("a1", "a3"), filtered.map { it.contentId }.toSet())

        val ranked = SmartCuratorEngine.rankSearchResults("jujutsu", filtered)
        assertEquals("a3", ranked.first().contentId)
    }

    @Test
    fun tier3_profileDataThemePresetAndSubtitleAudioRoundTripIntoUiState() {
        val profile = UserProfile(
            id = "profile_mateo",
            name = "Mateo",
            colorHex = ProfileStore.AVATAR_COLORS[1],
            isKids = false,
            avatarStyle = "ROBOT"
        )
        val data = ProfileData(
            themePresetId = "cyber",
            subtitleSize = "LARGE",
            subtitleColor = "YELLOW",
            preferredAudioLang = "orig",
            customM3uSources = listOf(CustomM3uSource("m3u_1", "Deportes", "https://example.com/list.m3u")),
            uiSoundsEnabled = false,
            heroAutoPreview = false
        )

        val resolvedPreset = AppThemePreset.fromId(data.themePresetId)
        XuperColors.applyPreset(resolvedPreset)

        val uiState = XuperUiState(
            activeProfile = profile,
            profileData = data,
            selectedTab = NavTab.SERIES,
            availableGenres = SmartCuratorEngine.genresForTab(NavTab.SERIES.rootKey),
            cloudSyncConfig = CloudSyncConfig(githubToken = "tok", gistId = "gist_1", lastSyncedAt = 12345L)
        )

        assertEquals(AppThemePreset.CYBER, XuperColors.currentPreset)
        assertEquals(AppThemePreset.CYBER.warm, XuperColors.GoldWarm)
        assertEquals("Mateo", uiState.activeProfile?.name)
        assertEquals("LARGE", uiState.profileData.subtitleSize)
        assertEquals("YELLOW", uiState.profileData.subtitleColor)
        assertEquals("orig", uiState.profileData.preferredAudioLang)
        assertEquals("series", uiState.selectedTab.rootKey)
        assertTrue(uiState.availableGenres.any { it.id == "scifi_series" })
    }

    @Test
    fun tier3_multiProfilePersonalizationIsolationProducesDistinctRecommendations() {
        val sharedCatalog = listOf(
            CatalogSection(
                "Estrenos",
                listOf(
                    item("m1", "John Wick: Acción Total", score = "8.4", year = "2024"),
                    item("m2", "Misión Imposible Acción", score = "8.2", year = "2024"),
                    item("m3", "Comedia Familiar Loca", score = "7.9", year = "2024"),
                    item("m4", "Risa y Comedia 2", score = "7.8", year = "2025"),
                    item("m5", "Drama Clásico", score = "7.5", year = "2021"),
                    item("m6", "Aventura Espacial", score = "7.6", year = "2022"),
                    item("m7", "Documental Océano", score = "7.4", year = "2023")
                )
            )
        )

        val actionFanData = ProfileData(
            favorites = listOf(item("f_act", "Acción Extrema")),
            recentSearches = listOf("john wick")
        )
        val comedyFanData = ProfileData(
            favorites = listOf(item("f_com", "Comedia Nocturna")),
            recentSearches = listOf("risa")
        )

        val mateoSection = SmartCuratorEngine.buildPersonalizedSection("Mateo", actionFanData, sharedCatalog)!!
        val luciaSection = SmartCuratorEngine.buildPersonalizedSection("Lucía", comedyFanData, sharedCatalog)!!

        assertEquals("✨ IA Para ti • Mateo", mateoSection.title)
        assertEquals("✨ IA Para ti • Lucía", luciaSection.title)
        assertNotEquals(mateoSection.items.first().contentId, luciaSection.items.first().contentId)
        assertTrue(mateoSection.items.first().contentId in setOf("m1", "m2"))
        assertTrue(luciaSection.items.first().contentId in setOf("m3", "m4"))
    }
}

package com.xupertv.androidtv.e2e

import com.xupertv.androidtv.data.ai.SmartCuratorEngine
import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.profile.CloudSyncConfig
import com.xupertv.androidtv.data.profile.ProfileData
import com.xupertv.androidtv.data.profile.ProfileStore
import com.xupertv.androidtv.ui.theme.AppThemePreset
import com.xupertv.androidtv.ui.theme.XuperColors
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Phase B1 Opaque-Box E2E Suite (M1 ProfileStore Lifecycle, Neutral Defaults & Cross-Feature Flows).
 * Covers R1, R3, R4 contracts and Scenarios 1, 2, 3, 5 from TEST_INFRA.md without UI click automation.
 */
class E2eProfileLifecycleTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun resetThemeBefore() {
        XuperColors.applyPreset(AppThemePreset.CRIMSON)
    }

    @After
    fun resetThemeAfter() {
        XuperColors.applyPreset(AppThemePreset.CRIMSON)
    }

    private fun newStore(
        fileName: String = "profiles_e2e.json",
        backupDir: File? = null
    ): ProfileStore = ProfileStore(File(tempFolder.root, fileName), backupDir)

    private fun mediaItem(
        id: String,
        title: String,
        isSeries: Boolean = false,
        score: String = "8.3",
        year: String = "2025",
        source: String = "magis"
    ) = MediaItem(
        contentId = id,
        title = title,
        posterUrl = "https://cdn.example.com/$id.jpg",
        isSeries = isSeries,
        score = score,
        year = year,
        source = source
    )

    private fun liveChannel(
        code: String,
        number: Int,
        name: String,
        category: String = "Entretenimiento"
    ) = LiveChannel(
        channelCode = code,
        channelNumber = number,
        name = name,
        logoUrl = "https://cdn.example.com/$code.png",
        streamUrl = "https://stream.example.com/$code.m3u8",
        categoryName = category
    )

    // =========================================================================
    // TIER 1 — FEATURE COVERAGE (R1, R3, R4)
    // =========================================================================

    @Test
    fun tier1_defaultProfiles_areNeutralAndPersistAcrossReload() {
        val storageFile = File(tempFolder.root, "neutral_defaults.json")
        val backupDir = tempFolder.newFolder("neutral_backup")
        val store = ProfileStore(storageFile, backupDir)

        val profiles = store.getProfiles()
        assertTrue("Expected at least 3 default profiles", profiles.size >= 3)
        assertTrue(profiles.any { it.id == "main_profile" && it.name == "Principal" && !it.isKids })
        assertTrue(profiles.any { it.id == "guest" && it.name == "Invitado" && !it.isKids })
        assertTrue(profiles.any { it.id == "kids" && it.name == "Kids" && it.isKids })

        profiles.forEach { profile ->
            assertFalse(
                "Profile id '${profile.id}' must not contain 'death'",
                profile.id.contains("death", ignoreCase = true)
            )
            assertFalse(
                "Profile name '${profile.name}' must not contain 'death'",
                profile.name.contains("death", ignoreCase = true)
            )
        }

        val rawJson = store.exportRawJson()
        assertFalse("Default exported JSON must not contain 'death'", rawJson.contains("death", ignoreCase = true))

        val exportedPath = store.exportBackup()
        assertFalse(
            "Default backup filename must not contain 'death'",
            File(exportedPath).name.contains("death", ignoreCase = true)
        )

        val reloaded = ProfileStore(storageFile, backupDir).getProfiles()
        assertEquals(profiles, reloaded)
    }

    @Test
    fun tier1_profileCrud_createUpdatePinDelete_persistsAcrossReload() {
        val storageFile = File(tempFolder.root, "crud_lifecycle.json")
        val store = ProfileStore(storageFile)

        // Create
        val created = store.createProfile(
            name = "Familia Cine",
            colorHex = ProfileStore.AVATAR_COLORS[2],
            isKids = false,
            pin = "2468",
            avatarStyle = "STAR"
        )
        assertEquals("Familia Cine", created.name)
        assertEquals(ProfileStore.AVATAR_COLORS[2], created.colorHex)
        assertFalse(created.isKids)
        assertEquals("2468", created.pin)
        assertEquals("STAR", created.avatarStyle)

        // Update (rename + toggle kids + change color/avatar)
        val afterUpdate = store.updateProfile(
            profileId = created.id,
            name = "Peque Hogar",
            colorHex = ProfileStore.AVATAR_COLORS[4],
            isKids = true,
            pin = "1357",
            avatarStyle = "CAT"
        )
        val updated = afterUpdate.first { it.id == created.id }
        assertEquals("Peque Hogar", updated.name)
        assertEquals(ProfileStore.AVATAR_COLORS[4], updated.colorHex)
        assertTrue(updated.isKids)
        assertEquals("1357", updated.pin)
        assertEquals("CAT", updated.avatarStyle)

        // Update PIN
        val afterPinChange = store.updateProfilePin(created.id, "9090")
        assertEquals("9090", afterPinChange.first { it.id == created.id }.pin)

        // Reload verification before delete
        val reloadedMid = ProfileStore(storageFile).getProfiles().first { it.id == created.id }
        assertEquals("Peque Hogar", reloadedMid.name)
        assertEquals("9090", reloadedMid.pin)
        assertTrue(reloadedMid.isKids)

        // Delete
        store.toggleFavorite(created.id, mediaItem("fav_temp", "Encanto"))
        assertTrue(store.canDeleteProfile(created.id))
        assertTrue(store.deleteProfile(created.id))

        val reloadedAfterDelete = ProfileStore(storageFile)
        assertFalse(reloadedAfterDelete.getProfiles().any { it.id == created.id })
        assertTrue(reloadedAfterDelete.getProfileData(created.id).favorites.isEmpty())
    }

    @Test
    fun tier1_profileDataPreferences_isolatedBetweenProfilesAndPersisted() {
        val storageFile = File(tempFolder.root, "prefs_isolation.json")
        val store = ProfileStore(storageFile)
        val profiles = store.getProfiles()
        val principalId = profiles[0].id
        val guestId = profiles[1].id

        store.setThemePreset(principalId, AppThemePreset.GOLD.id)
        store.setSubtitlePrefs(principalId, size = "LARGE", color = "YELLOW", audioLang = "en")
        store.setUiSoundsEnabled(principalId, false)
        store.setHeroAutoPreview(principalId, false)
        store.setRating(principalId, "mov_1", 1)

        store.setThemePreset(guestId, AppThemePreset.CYBER.id)
        store.setSubtitlePrefs(guestId, size = "SMALL", color = "CYAN", audioLang = "orig")
        store.setUiSoundsEnabled(guestId, true)
        store.setHeroAutoPreview(guestId, true)
        store.setRating(guestId, "mov_1", -1)

        val reloaded = ProfileStore(storageFile)
        val principalData = reloaded.getProfileData(principalId)
        val guestData = reloaded.getProfileData(guestId)
        val kidsData = reloaded.getProfileData(profiles[2].id)

        assertEquals("GOLD", principalData.themePresetId)
        assertEquals("LARGE", principalData.subtitleSize)
        assertEquals("YELLOW", principalData.subtitleColor)
        assertEquals("en", principalData.preferredAudioLang)
        assertFalse(principalData.uiSoundsEnabled)
        assertFalse(principalData.heroAutoPreview)
        assertEquals(1, principalData.ratings["mov_1"])

        assertEquals("CYBER", guestData.themePresetId)
        assertEquals("SMALL", guestData.subtitleSize)
        assertEquals("CYAN", guestData.subtitleColor)
        assertEquals("orig", guestData.preferredAudioLang)
        assertTrue(guestData.uiSoundsEnabled)
        assertTrue(guestData.heroAutoPreview)
        assertEquals(-1, guestData.ratings["mov_1"])

        // Default third profile remains untouched
        assertEquals(ProfileData(), kidsData)
    }

    @Test
    fun tier1_exportAndImportBackup_roundTripsViaExternalBackupDir() {
        val storageDir = tempFolder.newFolder("storage_dir")
        val externalBackupDir = tempFolder.newFolder("external_backup_dir")
        val storageFile = File(storageDir, "profiles.json")

        val store = ProfileStore(storageFile, externalBackupDir)
        val custom = store.createProfile("Andrés", ProfileStore.AVATAR_COLORS[3], isKids = false, pin = "5555", avatarStyle = "ROBOT")
        store.setThemePreset(custom.id, AppThemePreset.PURPLE.id)
        store.setSubtitlePrefs(custom.id, size = "LARGE", color = "YELLOW", audioLang = "en")
        store.setUiSoundsEnabled(custom.id, false)
        store.setHeroAutoPreview(custom.id, false)
        store.toggleFavorite(custom.id, mediaItem("m_10", "Interestelar"))
        store.toggleFavoriteChannel(custom.id, liveChannel("caracol_hd", 5, "Caracol HD"))
        store.addRecentSearch(custom.id, "ciencia ficcion")
        store.addCustomM3u(custom.id, "Deportes", "https://example.com/sports.m3u")
        store.recordWatchProgress(
            profileId = custom.id,
            item = mediaItem("s_50", "Dark", isSeries = true),
            positionMs = 450_000L,
            durationMs = 1_800_000L,
            episodeLabel = "T1:E3",
            episodeContentId = "dark_s1e3",
            seasonNumber = 1,
            episodeNumber = 3,
            episodeTitle = "Pasado y Presente"
        )

        val exportedPath = store.exportBackup()
        val exportedFile = File(exportedPath)
        assertTrue(exportedFile.exists())
        assertEquals(externalBackupDir.absolutePath, exportedFile.parentFile?.absolutePath)
        assertEquals("xuper-tv-backup.json", exportedFile.name)

        // Wipe local storage file and create fresh store pointing to same externalBackupDir
        assertTrue(storageFile.delete())
        val freshStore = ProfileStore(storageFile, externalBackupDir)
        assertFalse(freshStore.getProfiles().any { it.id == custom.id })

        val restoreMsg = freshStore.importBackup()
        assertTrue(restoreMsg.contains("xuper-tv-backup.json"))

        val reloaded = ProfileStore(storageFile, externalBackupDir)
        val restoredProfile = reloaded.getProfiles().firstOrNull { it.id == custom.id }
        assertNotNull(restoredProfile)
        assertEquals("Andrés", restoredProfile?.name)
        assertEquals("5555", restoredProfile?.pin)

        val restoredData = reloaded.getProfileData(custom.id)
        assertEquals("PURPLE", restoredData.themePresetId)
        assertEquals("LARGE", restoredData.subtitleSize)
        assertEquals("YELLOW", restoredData.subtitleColor)
        assertEquals("en", restoredData.preferredAudioLang)
        assertFalse(restoredData.uiSoundsEnabled)
        assertFalse(restoredData.heroAutoPreview)
        assertEquals(listOf("m_10"), restoredData.favorites.map { it.contentId })
        assertEquals(listOf("caracol_hd"), restoredData.favoriteChannels.map { it.channelCode })
        assertEquals(listOf("ciencia ficcion"), restoredData.recentSearches)
        assertEquals(listOf("https://example.com/sports.m3u"), restoredData.customM3uSources.map { it.url })
        assertEquals(450_000L, restoredData.episodeProgress["dark_s1e3"]?.positionMs)
    }

    @Test
    fun tier1_clearHistory_togglesEpisodeProgressAndWatchedReset() {
        val storageFile = File(tempFolder.root, "clear_history.json")
        val store = ProfileStore(storageFile)
        val pid = store.getProfiles().first().id
        val series = mediaItem("s_01", "Aventura Galáctica", isSeries = true)

        store.recordWatchProgress(
            profileId = pid,
            item = series,
            positionMs = 900_000L,
            durationMs = 1_000_000L,
            episodeLabel = "T1:E1",
            episodeContentId = "ep_1",
            seasonNumber = 1,
            episodeNumber = 1,
            episodeTitle = "Despegue"
        )
        store.recordWatchProgress(
            profileId = pid,
            item = series,
            positionMs = 400_000L,
            durationMs = 1_000_000L,
            episodeLabel = "T1:E2",
            episodeContentId = "ep_2",
            seasonNumber = 1,
            episodeNumber = 2,
            episodeTitle = "Órbita"
        )

        val preserved = store.clearHistory(pid, clearEpisodeProgress = false)
        assertTrue(preserved.history.isEmpty())
        assertEquals(2, preserved.episodeProgress.size)
        assertTrue(preserved.watchedEpisodes.contains("ep_1"))

        store.recordWatchProgress(
            profileId = pid,
            item = series,
            positionMs = 950_000L,
            durationMs = 1_000_000L,
            episodeLabel = "T1:E3",
            episodeContentId = "ep_3",
            seasonNumber = 1,
            episodeNumber = 3,
            episodeTitle = "Estrella"
        )

        val wiped = store.clearHistory(pid, clearEpisodeProgress = true)
        assertTrue(wiped.history.isEmpty())
        assertTrue(wiped.episodeProgress.isEmpty())
        assertTrue(wiped.watchedEpisodes.isEmpty())

        val reloaded = ProfileStore(storageFile).getProfileData(pid)
        assertTrue(reloaded.history.isEmpty())
        assertTrue(reloaded.episodeProgress.isEmpty())
        assertTrue(reloaded.watchedEpisodes.isEmpty())
    }

    @Test
    fun tier1_mergeFromRemoteJson_mergesAllProfileAndDataFields_andStripsCloudSecretsOnExport() {
        val storageFile = File(tempFolder.root, "remote_merge_full.json")
        val store = ProfileStore(storageFile)
        val pid = store.getProfiles().first().id

        // Pre-populate local records to verify conflict resolution rules
        store.saveCloudSyncConfig(CloudSyncConfig(githubToken = "ghp_secret_token", gistId = "gist_123", lastSyncedAt = 999L))
        store.recordWatchProgress(
            profileId = pid,
            item = mediaItem("m_local_old", "Local Movie"),
            positionMs = 100_000L,
            durationMs = 1_000_000L,
            episodeContentId = "ep_shared"
        )
        store.setRating(pid, "local_rated", 1)

        val remotePayload = JSONObject().apply {
            put("profiles", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", pid)
                    put("name", "Principal")
                    put("colorHex", 0xFFE50914L)
                })
                put(JSONObject().apply {
                    put("id", "p_remote_2")
                    put("name", "Invitada")
                    put("colorHex", 0xFF9333EAL)
                    put("isKids", false)
                    put("pin", "7788")
                    put("avatarStyle", "CROWN")
                })
            })
            put("data", JSONObject().apply {
                put(pid, JSONObject().apply {
                    put("history", JSONArray().apply {
                        put(JSONObject().apply {
                            put("item", JSONObject().apply {
                                put("contentId", "m_remote_new")
                                put("title", "Dune 2")
                                put("posterUrl", "https://cdn.example.com/dune2.jpg")
                                put("isSeries", false)
                                put("score", "8.9")
                                put("year", "2024")
                                put("source", "magis")
                            })
                            put("positionMs", 600_000L)
                            put("durationMs", 2_000_000L)
                            put("updatedAt", System.currentTimeMillis() + 50_000L)
                        })
                    })
                    put("favorites", JSONArray().apply {
                        put(JSONObject().apply {
                            put("contentId", "fav_remote")
                            put("title", "Inception")
                            put("posterUrl", "https://cdn.example.com/inc.jpg")
                        })
                    })
                    put("favoriteChannels", JSONArray().apply {
                        put(JSONObject().apply {
                            put("channelCode", "tnt_lat")
                            put("channelNumber", 42)
                            put("name", "TNT")
                            put("logoUrl", "https://cdn.example.com/tnt.png")
                            put("streamUrl", "https://stream.example.com/tnt.m3u8")
                            put("categoryName", "Cine")
                        })
                    })
                    put("recentSearches", JSONArray().apply {
                        put("oppenheimer")
                        put("avatar")
                    })
                    put("customM3uSources", JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "m3u_r1")
                            put("name", "Lista HD")
                            put("url", "https://iptv.example.com/hd.m3u")
                        })
                    })
                    put("themePresetId", "GOLD")
                    put("subtitleSize", "LARGE")
                    put("subtitleColor", "YELLOW")
                    put("preferredAudioLang", "en")
                    put("uiSoundsEnabled", false)
                    put("heroAutoPreview", false)
                    put("watchedEpisodes", JSONArray().apply { put("ep_watched_99") })
                    put("episodeProgress", JSONObject().apply {
                        put("ep_shared", JSONObject().put("pos", 750_000L).put("dur", 1_000_000L))
                    })
                    put("ratings", JSONObject().apply {
                        put("remote_rated", -1)
                    })
                })
            })
        }

        val touched = store.mergeFromRemoteJson(remotePayload.toString())
        assertEquals(2, touched)

        val reloaded = ProfileStore(storageFile)
        assertTrue(reloaded.getProfiles().any { it.id == "p_remote_2" && it.name == "Invitada" && it.pin == "7788" })

        val mergedData = reloaded.getProfileData(pid)
        assertTrue(mergedData.history.any { it.item.contentId == "m_remote_new" })
        assertTrue(mergedData.history.any { it.item.contentId == "m_local_old" })
        assertEquals(listOf("fav_remote"), mergedData.favorites.map { it.contentId })
        assertEquals(listOf("tnt_lat"), mergedData.favoriteChannels.map { it.channelCode })
        assertEquals(listOf("oppenheimer", "avatar"), mergedData.recentSearches)
        assertEquals(listOf("https://iptv.example.com/hd.m3u"), mergedData.customM3uSources.map { it.url })
        assertEquals("GOLD", mergedData.themePresetId)
        assertEquals("LARGE", mergedData.subtitleSize)
        assertEquals("YELLOW", mergedData.subtitleColor)
        assertEquals("en", mergedData.preferredAudioLang)
        assertFalse(mergedData.uiSoundsEnabled)
        assertFalse(mergedData.heroAutoPreview)
        assertTrue(mergedData.watchedEpisodes.contains("ep_watched_99"))
        assertEquals(750_000L, mergedData.episodeProgress["ep_shared"]?.positionMs)
        assertEquals(1, mergedData.ratings["local_rated"])
        assertEquals(-1, mergedData.ratings["remote_rated"])

        // Exported raw JSON never leaks sensitive cloudSync tokens
        val exportedRaw = reloaded.exportRawJson()
        assertFalse(exportedRaw.contains("ghp_secret_token"))
        assertFalse(exportedRaw.contains("cloudSync"))
        assertEquals("ghp_secret_token", reloaded.getCloudSyncConfig().githubToken)
    }

    // =========================================================================
    // TIER 2 — BOUNDARY & CORNER CASES
    // =========================================================================

    @Test
    fun tier2_blankAndWhitespaceNames_rejectedOnCreateAndUpdate() {
        val store = newStore("blank_names.json")
        val initialProfiles = store.getProfiles()
        val targetId = initialProfiles.first().id

        listOf("", "   ", "\t\n  ").forEach { blank ->
            val createErr = runCatching {
                store.createProfile(blank, ProfileStore.AVATAR_COLORS[0], isKids = false)
            }.exceptionOrNull()
            assertTrue("Expected IllegalArgumentException on create for '$blank'", createErr is IllegalArgumentException)

            val updateErr = runCatching {
                store.updateProfile(targetId, blank, ProfileStore.AVATAR_COLORS[0], isKids = false, pin = "", avatarStyle = "CLASSIC")
            }.exceptionOrNull()
            assertTrue("Expected IllegalArgumentException on update for '$blank'", updateErr is IllegalArgumentException)
        }

        assertEquals(initialProfiles, store.getProfiles())
    }

    @Test
    fun tier2_longNamesNormalizedAndDuplicateCaseInsensitiveRejected() {
        val storageFile = File(tempFolder.root, "name_boundaries.json")
        val store = ProfileStore(storageFile)

        // > 18 chars truncated and trimmed
        val longCreated = store.createProfile("  123456789012345678901234  ", ProfileStore.AVATAR_COLORS[1], isKids = false)
        assertEquals("123456789012345678", longCreated.name)

        // Trailing spaces inside the 18-char boundary normalized
        val spacedCreated = store.createProfile("Valentina         EXTRA", ProfileStore.AVATAR_COLORS[2], isKids = false)
        assertEquals("Valentina", spacedCreated.name)

        // Case-insensitive + whitespace duplicate rejected on create
        val dupCreateErr = runCatching {
            store.createProfile("  VALENTINA  ", ProfileStore.AVATAR_COLORS[3], isKids = false)
        }.exceptionOrNull()
        assertTrue(dupCreateErr is IllegalArgumentException)

        // Post-truncation duplicate rejected on create
        val truncDupErr = runCatching {
            store.createProfile("Principal         SUFIX", ProfileStore.AVATAR_COLORS[3], isKids = false)
        }.exceptionOrNull()
        assertTrue(truncDupErr is IllegalArgumentException)

        // Updating a profile keeping its own name (with case tweak) succeeds & preserves ID
        val selfUpdated = store.updateProfile(
            profileId = spacedCreated.id,
            name = "  valentina ",
            colorHex = ProfileStore.AVATAR_COLORS[4],
            isKids = true,
            pin = "4321",
            avatarStyle = "STAR"
        )
        val self = selfUpdated.first { it.id == spacedCreated.id }
        assertEquals("valentina", self.name)
        assertEquals(ProfileStore.AVATAR_COLORS[4], self.colorHex)

        // Updating to another existing profile's name (case-insensitive) rejected
        val dupUpdateErr = runCatching {
            store.updateProfile(spacedCreated.id, "KIDS", ProfileStore.AVATAR_COLORS[4], isKids = false, pin = "", avatarStyle = "STAR")
        }.exceptionOrNull()
        assertTrue(dupUpdateErr is IllegalArgumentException)

        // Reload confirms only valid updates persisted
        val reloaded = ProfileStore(storageFile).getProfiles()
        assertEquals("valentina", reloaded.first { it.id == spacedCreated.id }.name)
    }

    @Test
    fun tier2_lastProfileDeletionProtection_andMissingProfileId() {
        val storageFile = File(tempFolder.root, "last_profile_guard.json")
        val store = ProfileStore(storageFile)

        // Non-existent ID
        assertFalse(store.canDeleteProfile("non_existent_id"))
        assertFalse(store.deleteProfile("non_existent_id"))

        // Delete down to 1 remaining profile
        val initial = store.getProfiles()
        for (i in 1 until initial.size) {
            val pid = initial[i].id
            assertTrue(store.canDeleteProfile(pid))
            assertTrue(store.deleteProfile(pid))
        }

        val remaining = store.getProfiles()
        assertEquals(1, remaining.size)
        val last = remaining.single()

        assertFalse(store.canDeleteProfile(last.id))
        assertFalse(store.deleteProfile(last.id))

        val reloaded = ProfileStore(storageFile).getProfiles()
        assertEquals(1, reloaded.size)
        assertEquals(last.id, reloaded.single().id)
    }

    @Test
    fun tier2_pinBoundaries_zeroZeroZeroZero_nineNineNineNine_andRemoval() {
        val storageFile = File(tempFolder.root, "pin_bounds.json")
        val store = ProfileStore(storageFile)

        val minPinProfile = store.createProfile("PinMin", ProfileStore.AVATAR_COLORS[0], isKids = false, pin = "0000")
        val maxPinProfile = store.createProfile("PinMax", ProfileStore.AVATAR_COLORS[1], isKids = false, pin = "9999")
        val shortPinProfile = store.createProfile("PinShort", ProfileStore.AVATAR_COLORS[2], isKids = false, pin = "12")
        val mixedPinProfile = store.createProfile("PinMix", ProfileStore.AVATAR_COLORS[3], isKids = false, pin = "a1b2c3d4e5")

        assertEquals("0000", minPinProfile.pin)
        assertEquals("9999", maxPinProfile.pin)
        assertEquals("", shortPinProfile.pin)
        assertEquals("1234", mixedPinProfile.pin)

        // Remove PIN via updateProfilePin("")
        store.updateProfilePin(minPinProfile.id, "")
        store.updateProfilePin(shortPinProfile.id, "4567")

        val reloaded = ProfileStore(storageFile).getProfiles()
        assertEquals("", reloaded.first { it.id == minPinProfile.id }.pin)
        assertEquals("9999", reloaded.first { it.id == maxPinProfile.id }.pin)
        assertEquals("4567", reloaded.first { it.id == shortPinProfile.id }.pin)
    }

    @Test
    fun tier2_mergeFromRemoteJson_invalidCorruptOrEmptyDoesNotCorruptStore() {
        val storageFile = File(tempFolder.root, "corrupt_merge.json")
        val store = ProfileStore(storageFile)
        val created = store.createProfile("Segura", ProfileStore.AVATAR_COLORS[0], isKids = false, pin = "1111")
        store.toggleFavorite(created.id, mediaItem("keep_1", "Matrix"))

        // Valid JSON without profiles returns 0
        assertEquals(0, store.mergeFromRemoteJson("{}"))
        assertEquals(0, store.mergeFromRemoteJson("""{"data":{"${created.id}":{"themePresetId":"GOLD"}}}"""))

        // Empty or corrupt payloads must not corrupt persisted profiles or data
        listOf("", "not-json", "{broken_json", "[]").forEach { badPayload ->
            val attempt = runCatching { store.mergeFromRemoteJson(badPayload) }
            val resultOk = attempt.isFailure && attempt.exceptionOrNull() is JSONException ||
                attempt.getOrNull() == 0
            assertTrue("Unexpected outcome for payload '$badPayload': $attempt", resultOk)
        }

        val reloaded = ProfileStore(storageFile)
        val safeProfile = reloaded.getProfiles().firstOrNull { it.id == created.id }
        assertNotNull(safeProfile)
        assertEquals("Segura", safeProfile?.name)
        assertEquals(listOf("keep_1"), reloaded.getProfileData(created.id).favorites.map { it.contentId })
        assertEquals("CRIMSON", reloaded.getProfileData(created.id).themePresetId)
    }

    // =========================================================================
    // TIER 3 — CROSS-FEATURE PAIRWISE COMBINATIONS (M1 + Theme + SmartCurator)
    // =========================================================================

    @Test
    fun tier3_customProfileThemeAndPlaybackPrefs_isolateOnProfileSwitch() {
        val storageFile = File(tempFolder.root, "pairwise_switch.json")
        val store = ProfileStore(storageFile)

        val cineProfile = store.createProfile("Cinéfilo", ProfileStore.AVATAR_COLORS[4], isKids = false, avatarStyle = "CROWN")
        val guestId = store.getProfiles().first { it.name == "Invitado" }.id

        store.setThemePreset(cineProfile.id, AppThemePreset.GOLD.id)
        store.setSubtitlePrefs(cineProfile.id, size = "LARGE", color = "YELLOW", audioLang = "en")

        store.setThemePreset(guestId, AppThemePreset.CYBER.id)
        store.setSubtitlePrefs(guestId, size = "SMALL", color = "WHITE", audioLang = "es")

        val reloaded = ProfileStore(storageFile)

        // Switch to Cinéfilo
        val cineData = reloaded.getProfileData(cineProfile.id)
        XuperColors.applyPreset(AppThemePreset.fromId(cineData.themePresetId))
        assertEquals(AppThemePreset.GOLD, XuperColors.currentPreset)
        assertEquals(AppThemePreset.GOLD.primary, XuperColors.GoldPrimary)
        assertEquals("LARGE", cineData.subtitleSize)
        assertEquals("YELLOW", cineData.subtitleColor)
        assertEquals("en", cineData.preferredAudioLang)

        // Switch to Invitado
        val guestData = reloaded.getProfileData(guestId)
        XuperColors.applyPreset(AppThemePreset.fromId(guestData.themePresetId))
        assertEquals(AppThemePreset.CYBER, XuperColors.currentPreset)
        assertEquals(AppThemePreset.CYBER.primary, XuperColors.GoldPrimary)
        assertEquals("SMALL", guestData.subtitleSize)
        assertEquals("WHITE", guestData.subtitleColor)
        assertEquals("es", guestData.preferredAudioLang)
    }

    @Test
    fun tier3_kidsProfileWithCuratorTabPurityAndPersonalizedSection() {
        val storageFile = File(tempFolder.root, "pairwise_kids_curator.json")
        val store = ProfileStore(storageFile)

        val kids = store.createProfile("Lucía", ProfileStore.AVATAR_COLORS[3], isKids = true, avatarStyle = "STAR")
        store.setThemePreset(kids.id, AppThemePreset.PURPLE.id)
        store.toggleFavorite(kids.id, mediaItem("k_fav", "Encanto Disney", score = "8.7"))
        store.addRecentSearch(kids.id, "disney")

        val reloaded = ProfileStore(storageFile)
        val persistedKids = reloaded.getProfiles().first { it.id == kids.id }
        val kidsData = reloaded.getProfileData(kids.id)
        XuperColors.applyPreset(AppThemePreset.fromId(kidsData.themePresetId))

        assertEquals(AppThemePreset.PURPLE, XuperColors.currentPreset)
        assertTrue(persistedKids.isKids)
        assertFalse(persistedKids.name.contains("death", ignoreCase = true))

        val mixedCatalog = listOf(
            CatalogSection("Terror Nocturno", listOf(mediaItem("h1", "El Conjuro"), mediaItem("h2", "Saw 3"))),
            CatalogSection(
                "Estrenos Familia",
                listOf(
                    mediaItem("k1", "Moana 2 Disney", score = "8.5", year = "2025"),
                    mediaItem("k2", "Frozen 2", score = "8.2", year = "2024"),
                    mediaItem("k3", "Toy Story 4", score = "8.4", year = "2023"),
                    mediaItem("k4", "Coco Pixar", score = "8.9", year = "2022"),
                    mediaItem("k5", "Bluey Especial", score = "8.3", year = "2024"),
                    mediaItem("k6", "Minions Nace un Villano", score = "7.9", year = "2024"),
                    mediaItem("m_bad", "Deadpool 3", score = "8.1", year = "2024")
                )
            )
        )

        val safeCatalog = SmartCuratorEngine.enforceTabPurity("kids", mixedCatalog)
        val safeIds = safeCatalog.flatMap { it.items }.map { it.contentId }.toSet()
        assertFalse(safeIds.contains("h1"))
        assertFalse(safeIds.contains("h2"))
        assertFalse(safeIds.contains("m_bad"))

        val personalized = SmartCuratorEngine.buildPersonalizedSection(persistedKids.name, kidsData, safeCatalog)
        assertNotNull(personalized)
        assertEquals("✨ IA Para ti • Lucía", personalized!!.title)
        assertEquals("k1", personalized.items.first().contentId)
        assertFalse(personalized.items.any { it.contentId in setOf("h1", "h2", "m_bad") })
    }

    @Test
    fun tier3_backupExportWipeImport_reappliesThemeUiSoundsAndSubtitles() {
        val storageDir = tempFolder.newFolder("t3_storage")
        val backupDir = tempFolder.newFolder("t3_backup")
        val storageFile = File(storageDir, "profiles.json")

        val store = ProfileStore(storageFile, backupDir)
        val pid = store.getProfiles().first().id
        store.setThemePreset(pid, AppThemePreset.CYBER.id)
        store.setUiSoundsEnabled(pid, false)
        store.setHeroAutoPreview(pid, false)
        store.setSubtitlePrefs(pid, size = "LARGE", color = "YELLOW", audioLang = "en")
        store.exportBackup()

        assertTrue(storageFile.delete())
        val wipedStore = ProfileStore(storageFile, backupDir)
        // Fresh store starts at default CRIMSON & uiSoundsEnabled = true
        val beforeImport = wipedStore.getProfileData(pid)
        assertEquals("CRIMSON", beforeImport.themePresetId)
        assertTrue(beforeImport.uiSoundsEnabled)

        wipedStore.importBackup()
        val afterImport = ProfileStore(storageFile, backupDir).getProfileData(pid)
        XuperColors.applyPreset(AppThemePreset.fromId(afterImport.themePresetId))

        assertEquals(AppThemePreset.CYBER, XuperColors.currentPreset)
        assertFalse(afterImport.uiSoundsEnabled)
        assertFalse(afterImport.heroAutoPreview)
        assertEquals("LARGE", afterImport.subtitleSize)
        assertEquals("YELLOW", afterImport.subtitleColor)
        assertEquals("en", afterImport.preferredAudioLang)
    }

    // =========================================================================
    // TIER 4 — END-TO-END USER SCENARIOS (TEST_INFRA Scenarios 1, 2, 3, 5)
    // =========================================================================

    @Test
    fun tier4_scenario1_newUserOnboardingWithoutDeathBranding() {
        val storageFile = File(tempFolder.root, "scenario1_onboarding.json")
        val store = ProfileStore(storageFile)

        // Step 1: Verify neutral initial defaults (no "Death")
        val defaults = store.getProfiles()
        assertTrue(defaults.size >= 3)
        assertTrue(defaults.none { it.name.contains("death", ignoreCase = true) || it.id.contains("death", ignoreCase = true) })

        // Step 2: Create personalized profile with 4-digit PIN and GOLD theme
        val user = store.createProfile(
            name = "Camila",
            colorHex = ProfileStore.AVATAR_COLORS[4],
            isKids = false,
            pin = "4829",
            avatarStyle = "CROWN"
        )
        store.setThemePreset(user.id, AppThemePreset.GOLD.id)
        store.toggleFavorite(user.id, mediaItem("f_sci", "Dune Ciencia Ficción", score = "8.8"))
        store.addRecentSearch(user.id, "dune")

        // Step 3: Reload store from disk and activate profile + theme
        val reloaded = ProfileStore(storageFile)
        val activeUser = reloaded.getProfiles().first { it.id == user.id }
        val activeData = reloaded.getProfileData(activeUser.id)
        XuperColors.applyPreset(AppThemePreset.fromId(activeData.themePresetId))

        assertEquals("Camila", activeUser.name)
        assertEquals("4829", activeUser.pin)
        assertEquals(AppThemePreset.GOLD, XuperColors.currentPreset)

        // Step 4: Personalized AI section uses Camila's name with zero "Death" branding
        val catalog = listOf(
            CatalogSection(
                "Estrenos Sci-Fi",
                listOf(
                    mediaItem("c1", "Dune Parte Dos", score = "9.0", year = "2024"),
                    mediaItem("c2", "Interstellar", score = "8.7", year = "2014"),
                    mediaItem("c3", "Arrival", score = "8.0", year = "2016"),
                    mediaItem("c4", "Blade Runner 2049", score = "8.1", year = "2017"),
                    mediaItem("c5", "Gravity", score = "7.7", year = "2013"),
                    mediaItem("c6", "The Martian", score = "8.0", year = "2015")
                )
            )
        )
        val section = SmartCuratorEngine.buildPersonalizedSection(activeUser.name, activeData, catalog)
        assertNotNull(section)
        assertEquals("✨ IA Para ti • Camila", section!!.title)
        assertFalse(section.title.contains("death", ignoreCase = true))
        assertEquals("c1", section.items.first().contentId)
    }

    @Test
    fun tier4_scenario2_familyKidsProfileSessionIsolationAndPurity() {
        val storageFile = File(tempFolder.root, "scenario2_kids_family.json")
        val store = ProfileStore(storageFile)

        val principal = store.getProfiles().first { it.name == "Principal" }
        val kids = store.getProfiles().first { it.isKids }

        // Main adult profile builds mature watch history, favorites, and CRIMSON theme
        store.setThemePreset(principal.id, AppThemePreset.CRIMSON.id)
        store.toggleFavorite(principal.id, mediaItem("ad_1", "John Wick 4", score = "8.4"))
        store.recordWatchProgress(principal.id, mediaItem("ad_2", "El Conjuro", score = "7.8"), 300_000L, 1_000_000L)

        // Switch to Kids profile with PURPLE theme & family favorites
        store.setThemePreset(kids.id, AppThemePreset.PURPLE.id)
        store.toggleFavorite(kids.id, mediaItem("kd_fav", "Toy Story Pixar", score = "8.8"))
        store.addRecentSearch(kids.id, "pixar")

        val reloaded = ProfileStore(storageFile)
        val principalData = reloaded.getProfileData(principal.id)
        val kidsData = reloaded.getProfileData(kids.id)

        // Strict data isolation
        assertEquals(listOf("ad_1"), principalData.favorites.map { it.contentId })
        assertEquals(listOf("kd_fav"), kidsData.favorites.map { it.contentId })
        assertTrue(kidsData.history.isEmpty())
        assertEquals("PURPLE", kidsData.themePresetId)

        // Apply Kids theme and enforce tab purity over mixed catalog
        XuperColors.applyPreset(AppThemePreset.fromId(kidsData.themePresetId))
        assertEquals(AppThemePreset.PURPLE, XuperColors.currentPreset)

        val mixedCatalog = listOf(
            CatalogSection("Crimen y Mafia", listOf(mediaItem("bad_1", "Narcos"), mediaItem("bad_2", "El Padrino"))),
            CatalogSection(
                "Recomendados",
                listOf(
                    mediaItem("bad_3", "John Wick 4"),
                    mediaItem("bad_4", "El Conjuro"),
                    mediaItem("good_1", "Inside Out 2 Pixar", score = "8.7", year = "2024"),
                    mediaItem("good_2", "Coco Pixar", score = "8.9", year = "2022"),
                    mediaItem("good_3", "Encanto Disney", score = "8.5", year = "2023"),
                    mediaItem("good_4", "Moana Disney", score = "8.4", year = "2022"),
                    mediaItem("good_5", "Bluey", score = "8.6", year = "2024"),
                    mediaItem("good_6", "Mario Bros Animacion", score = "8.1", year = "2023")
                )
            )
        )
        val pureKids = SmartCuratorEngine.enforceTabPurity("kids", mixedCatalog)
        val pureIds = pureKids.flatMap { it.items }.map { it.contentId }
        assertTrue(pureIds.none { it.startsWith("bad_") })

        val kidsSection = SmartCuratorEngine.buildPersonalizedSection(kids.name, kidsData, pureKids)
        assertNotNull(kidsSection)
        assertTrue(kidsSection!!.items.none { it.contentId.startsWith("bad_") })
    }

    @Test
    fun tier4_scenario3_seriesBingeSeasonSwitchAndClearHistoryWipe() {
        val storageFile = File(tempFolder.root, "scenario3_series_binge.json")
        val store = ProfileStore(storageFile)
        val pid = store.getProfiles().first().id
        val series = mediaItem("ser_100", "Crónicas del Cosmos", isSeries = true)

        // User tunes playback adjustments while watching series
        store.setSubtitlePrefs(pid, size = "LARGE", color = "CYAN", audioLang = "orig")
        store.setThemePreset(pid, AppThemePreset.CYBER.id)

        // Season 1 binge (E1 and E2 >= 85% -> watched)
        store.recordWatchProgress(pid, series, 950_000L, 1_000_000L, "T1:E1", "cosmos_s1e1", 1, 1, "Origen")
        store.recordWatchProgress(pid, series, 900_000L, 1_000_000L, "T1:E2", "cosmos_s1e2", 1, 2, "Viaje")
        // Season 2 switch (E1 in progress at 40%)
        store.recordWatchProgress(pid, series, 400_000L, 1_000_000L, "T2:E1", "cosmos_s2e1", 2, 1, "Retorno")

        val midData = ProfileStore(storageFile).getProfileData(pid)
        assertEquals(setOf("cosmos_s1e1", "cosmos_s1e2"), midData.watchedEpisodes)
        assertEquals(3, midData.episodeProgress.size)
        assertEquals(2, midData.history.single().seasonNumber)
        assertEquals("cosmos_s2e1", midData.history.single().episodeContentId)
        assertEquals("LARGE", midData.subtitleSize)
        assertEquals("CYAN", midData.subtitleColor)
        assertEquals("orig", midData.preferredAudioLang)

        // Preserve episode progress while clearing Continue Watching
        val keptProgress = store.clearHistory(pid, clearEpisodeProgress = false)
        assertTrue(keptProgress.history.isEmpty())
        assertEquals(3, keptProgress.episodeProgress.size)

        // Full clear wipes episodeProgress & watchedEpisodes, while keeping playback settings
        val fullCleared = store.clearHistory(pid, clearEpisodeProgress = true)
        assertTrue(fullCleared.history.isEmpty())
        assertTrue(fullCleared.episodeProgress.isEmpty())
        assertTrue(fullCleared.watchedEpisodes.isEmpty())

        val reloadedAfterWipe = ProfileStore(storageFile).getProfileData(pid)
        assertTrue(reloadedAfterWipe.episodeProgress.isEmpty())
        assertTrue(reloadedAfterWipe.watchedEpisodes.isEmpty())
        assertEquals("LARGE", reloadedAfterWipe.subtitleSize)
        assertEquals("CYAN", reloadedAfterWipe.subtitleColor)
        assertEquals("orig", reloadedAfterWipe.preferredAudioLang)
        assertEquals("CYBER", reloadedAfterWipe.themePresetId)
    }

    @Test
    fun tier4_scenario5_remoteSyncBackupRestoreAndThemeSoundReapply() {
        val storageDir = tempFolder.newFolder("s5_storage")
        val backupDir = tempFolder.newFolder("s5_backup")
        val storageFile = File(storageDir, "profiles.json")

        val localStore = ProfileStore(storageFile, backupDir)
        val mainId = localStore.getProfiles().first().id
        localStore.toggleFavorite(mainId, mediaItem("local_fav", "Película Local"))

        // Step 1: Remote sync payload brings new profile + channels + searches + M3U + prefs + progress
        val remoteJson = JSONObject().apply {
            put("profiles", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", mainId)
                    put("name", "Principal")
                    put("colorHex", ProfileStore.AVATAR_COLORS[0])
                })
                put(JSONObject().apply {
                    put("id", "p_travel")
                    put("name", "Viajero")
                    put("colorHex", ProfileStore.AVATAR_COLORS[1])
                    put("isKids", false)
                    put("pin", "2026")
                    put("avatarStyle", "COOL")
                })
            })
            put("data", JSONObject().apply {
                put(mainId, JSONObject().apply {
                    put("favoriteChannels", JSONArray().apply {
                        put(JSONObject().apply {
                            put("channelCode", "rcn_hd")
                            put("channelNumber", 4)
                            put("name", "RCN HD")
                            put("categoryName", "Nacional")
                        })
                    })
                    put("recentSearches", JSONArray().apply { put("interestelar") })
                    put("customM3uSources", JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "m3u_tv")
                            put("name", "TV Abierta")
                            put("url", "https://tv.example.com/open.m3u")
                        })
                    })
                    put("themePresetId", "CYBER")
                    put("subtitleSize", "LARGE")
                    put("subtitleColor", "YELLOW")
                    put("preferredAudioLang", "en")
                    put("uiSoundsEnabled", false)
                    put("heroAutoPreview", false)
                    put("watchedEpisodes", JSONArray().apply { put("ep_sync_1") })
                    put("episodeProgress", JSONObject().apply {
                        put("ep_sync_1", JSONObject().put("pos", 920_000L).put("dur", 1_000_000L))
                    })
                    put("ratings", JSONObject().apply { put("local_fav", 1) })
                })
                put("p_travel", JSONObject().apply {
                    put("themePresetId", "GOLD")
                    put("subtitleSize", "SMALL")
                    put("preferredAudioLang", "orig")
                })
            })
        }

        val mergedProfiles = localStore.mergeFromRemoteJson(remoteJson.toString())
        assertEquals(2, mergedProfiles)

        // Step 2: Export backup, wipe local storage, and restore from backup on fresh store
        localStore.exportBackup()
        assertTrue(storageFile.delete())

        val freshStore = ProfileStore(storageFile, backupDir)
        freshStore.importBackup()

        val restored = ProfileStore(storageFile, backupDir)
        val restoredProfiles = restored.getProfiles()
        assertTrue(restoredProfiles.any { it.id == "p_travel" && it.name == "Viajero" && it.pin == "2026" })

        val mainRestored = restored.getProfileData(mainId)
        val travelRestored = restored.getProfileData("p_travel")

        // Step 3: Re-apply theme & verify zero data loss
        XuperColors.applyPreset(AppThemePreset.fromId(mainRestored.themePresetId))
        assertEquals(AppThemePreset.CYBER, XuperColors.currentPreset)
        assertNotEquals(AppThemePreset.CRIMSON, XuperColors.currentPreset)
        assertFalse(mainRestored.uiSoundsEnabled)
        assertFalse(mainRestored.heroAutoPreview)
        assertEquals("LARGE", mainRestored.subtitleSize)
        assertEquals("YELLOW", mainRestored.subtitleColor)
        assertEquals("en", mainRestored.preferredAudioLang)
        assertEquals(listOf("local_fav"), mainRestored.favorites.map { it.contentId })
        assertEquals(listOf("rcn_hd"), mainRestored.favoriteChannels.map { it.channelCode })
        assertEquals(listOf("interestelar"), mainRestored.recentSearches)
        assertEquals(listOf("https://tv.example.com/open.m3u"), mainRestored.customM3uSources.map { it.url })
        assertTrue(mainRestored.watchedEpisodes.contains("ep_sync_1"))
        assertEquals(920_000L, mainRestored.episodeProgress["ep_sync_1"]?.positionMs)
        assertEquals(1, mainRestored.ratings["local_fav"])

        assertEquals("GOLD", travelRestored.themePresetId)
        assertEquals("SMALL", travelRestored.subtitleSize)
        assertEquals("orig", travelRestored.preferredAudioLang)
    }
}

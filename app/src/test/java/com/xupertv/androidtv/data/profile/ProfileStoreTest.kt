package com.xupertv.androidtv.data.profile

import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ProfileStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newStore(fileName: String = "profiles.json", backupDir: File? = null): ProfileStore {
        return ProfileStore(File(tempFolder.root, fileName), backupDir)
    }

    private fun sampleItem(id: String, title: String = "Película $id", isSeries: Boolean = false) = MediaItem(
        contentId = id,
        title = title,
        posterUrl = "https://example.com/$id.jpg",
        isSeries = isSeries,
        score = "8.2",
        year = "2025",
        source = "magis"
    )

    @Test
    fun defaultProfiles_areNeutralAndHaveNoDeathReference() {
        val store = newStore()
        val profiles = store.getProfiles()

        assertTrue("Expected at least 3 default profiles", profiles.size >= 3)
        assertTrue("Expected Principal default profile", profiles.any { it.name == "Principal" })
        assertTrue("Expected Invitado default profile", profiles.any { it.name == "Invitado" })
        assertTrue("Expected Kids default profile", profiles.any { it.name == "Kids" && it.isKids })

        profiles.forEach { profile ->
            assertFalse("Profile id '${profile.id}' must not contain 'death'", profile.id.contains("death", ignoreCase = true))
            assertFalse("Profile name '${profile.name}' must not contain 'death'", profile.name.contains("death", ignoreCase = true))
        }
    }

    @Test
    fun createProfile_persistsAcrossReload() {
        val file = File(tempFolder.root, "profiles_persist.json")
        val store = ProfileStore(file)

        val created = store.createProfile(
            name = "  Sofía  ",
            colorHex = 0xFF2563EBL,
            isKids = false,
            pin = "1234",
            avatarStyle = "STAR"
        )

        val reloaded = ProfileStore(file)
        val found = reloaded.getProfiles().firstOrNull { it.id == created.id }
        assertNotNull(found)
        assertEquals("Sofía", found?.name)
        assertEquals(0xFF2563EBL, found?.colorHex)
        assertEquals(false, found?.isKids)
        assertEquals("1234", found?.pin)
        assertEquals("STAR", found?.avatarStyle)
    }

    @Test
    fun createProfile_rejectsBlankAndDuplicateNames() {
        val store = newStore()
        val initialCount = store.getProfiles().size

        val blankError = runCatching {
            store.createProfile("   ", 0xFFE50914L, isKids = false)
        }.exceptionOrNull()
        assertTrue(blankError is IllegalArgumentException)

        val duplicateDefaultError = runCatching {
            store.createProfile("principal", 0xFF9333EAL, isKids = false)
        }.exceptionOrNull()
        assertTrue(duplicateDefaultError is IllegalArgumentException)

        store.createProfile("Sofía", 0xFF10B981L, isKids = false)
        val duplicateCaseError = runCatching {
            store.createProfile("  SOFÍA ", 0xFFF59E0BL, isKids = false)
        }.exceptionOrNull()
        assertTrue(duplicateCaseError is IllegalArgumentException)

        assertEquals(initialCount + 1, store.getProfiles().size)
    }

    @Test
    fun updateProfile_renamesAndPreservesId_andRejectsDuplicateWithOtherProfile() {
        val file = File(tempFolder.root, "profiles_edit.json")
        val store = ProfileStore(file)
        val created = store.createProfile("Camila", 0xFF2563EBL, isKids = false, pin = "4321", avatarStyle = "CAT")

        val updated = store.updateProfile(
            profileId = created.id,
            name = "Mateo",
            colorHex = 0xFFF59E0BL,
            isKids = true,
            pin = "9876",
            avatarStyle = "ROBOT"
        )
        val edited = updated.firstOrNull { it.id == created.id }
        assertNotNull(edited)
        assertEquals("Mateo", edited?.name)
        assertEquals(0xFFF59E0BL, edited?.colorHex)
        assertTrue(edited?.isKids == true)
        assertEquals("9876", edited?.pin)
        assertEquals("ROBOT", edited?.avatarStyle)

        // Updating same profile with its own name (different color) succeeds
        store.updateProfile(created.id, "Mateo", 0xFFEC4899L, isKids = false, pin = "", avatarStyle = "COOL")

        // Blank name rejected
        val blankErr = runCatching {
            store.updateProfile(created.id, "   ", 0xFFEC4899L, isKids = false, pin = "", avatarStyle = "COOL")
        }.exceptionOrNull()
        assertTrue(blankErr is IllegalArgumentException)

        // Renaming to another profile's name (case-insensitive) rejected
        val dupErr = runCatching {
            store.updateProfile(created.id, "invitado", 0xFFEC4899L, isKids = false, pin = "", avatarStyle = "COOL")
        }.exceptionOrNull()
        assertTrue(dupErr is IllegalArgumentException)

        val reloaded = ProfileStore(file).getProfiles().first { it.id == created.id }
        assertEquals("Mateo", reloaded.name)
        assertEquals(0xFFEC4899L, reloaded.colorHex)
    }

    @Test
    fun deleteProfile_removesProfileAndData_andProtectsLastProfile() {
        val file = File(tempFolder.root, "profiles_delete.json")
        val store = ProfileStore(file)
        val created = store.createProfile("Temporal", 0xFF9333EAL, isKids = false)
        store.toggleFavorite(created.id, sampleItem("m1"))
        assertEquals(1, store.getProfileData(created.id).favorites.size)

        assertTrue(store.canDeleteProfile(created.id))
        assertTrue(store.deleteProfile(created.id))
        assertFalse(store.getProfiles().any { it.id == created.id })
        assertTrue(store.getProfileData(created.id).favorites.isEmpty())

        // Delete down to last remaining profile
        val remaining = store.getProfiles().toMutableList()
        while (remaining.size > 1) {
            val victim = remaining.removeAt(remaining.lastIndex)
            assertTrue(store.canDeleteProfile(victim.id))
            assertTrue(store.deleteProfile(victim.id))
        }

        val last = store.getProfiles().single()
        assertFalse(store.canDeleteProfile(last.id))
        assertFalse(store.deleteProfile(last.id))
        assertEquals(1, ProfileStore(file).getProfiles().size)
    }

    @Test
    fun clearHistory_clearsEpisodeProgressAndWatchedByDefault_andSupportsPreserveFlag() {
        val store = newStore()
        val pid = store.getProfiles().first().id
        val series = sampleItem("s1", "Mi Serie", isSeries = true)

        store.recordWatchProgress(
            profileId = pid,
            item = series,
            positionMs = 900_000L,
            durationMs = 1_000_000L,
            episodeLabel = "T1:E1",
            episodeContentId = "ep_101",
            seasonNumber = 1,
            episodeNumber = 1,
            episodeTitle = "Piloto"
        )
        val before = store.getProfileData(pid)
        assertEquals(1, before.history.size)
        assertTrue(before.episodeProgress.containsKey("ep_101"))
        assertTrue(before.watchedEpisodes.contains("ep_101"))

        val preserved = store.clearHistory(pid, clearEpisodeProgress = false)
        assertTrue(preserved.history.isEmpty())
        assertTrue(preserved.episodeProgress.containsKey("ep_101"))
        assertTrue(preserved.watchedEpisodes.contains("ep_101"))

        store.recordWatchProgress(
            profileId = pid,
            item = series,
            positionMs = 920_000L,
            durationMs = 1_000_000L,
            episodeLabel = "T1:E2",
            episodeContentId = "ep_102",
            seasonNumber = 1,
            episodeNumber = 2,
            episodeTitle = "Segundo"
        )

        val clearedAll = store.clearHistory(pid)
        assertTrue(clearedAll.history.isEmpty())
        assertTrue(clearedAll.episodeProgress.isEmpty())
        assertTrue(clearedAll.watchedEpisodes.isEmpty())
    }

    @Test
    fun mergeFromRemoteJson_mergesMissingChannelsM3uSearchesAndPrefs() {
        val file = File(tempFolder.root, "profiles_merge.json")
        val store = ProfileStore(file)
        val pid = store.getProfiles().first().id

        val remoteJson = JSONObject().apply {
            put("profiles", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", pid)
                    put("name", "Principal")
                    put("colorHex", 0xFFE50914L)
                })
            })
            put("data", JSONObject().apply {
                put(pid, JSONObject().apply {
                    put("favoriteChannels", JSONArray().apply {
                        put(JSONObject().apply {
                            put("channelCode", "espn_co")
                            put("channelNumber", 10)
                            put("name", "ESPN Colombia")
                            put("categoryName", "Deportes")
                        })
                    })
                    put("customM3uSources", JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "m3u_custom")
                            put("name", "Mi Lista")
                            put("url", "https://example.com/list.m3u")
                        })
                    })
                    put("recentSearches", JSONArray().apply {
                        put("matrix")
                        put("inception")
                    })
                    put("themePresetId", "CYBER")
                    put("subtitleSize", "LARGE")
                    put("subtitleColor", "YELLOW")
                    put("preferredAudioLang", "en")
                    put("uiSoundsEnabled", false)
                    put("heroAutoPreview", false)
                })
            })
        }

        val mergedCount = store.mergeFromRemoteJson(remoteJson.toString())
        assertEquals(1, mergedCount)

        val reloaded = ProfileStore(file).getProfileData(pid)
        assertEquals(listOf("espn_co"), reloaded.favoriteChannels.map { it.channelCode })
        assertEquals(listOf("https://example.com/list.m3u"), reloaded.customM3uSources.map { it.url })
        assertEquals(listOf("matrix", "inception"), reloaded.recentSearches)
        assertEquals("CYBER", reloaded.themePresetId)
        assertEquals("LARGE", reloaded.subtitleSize)
        assertEquals("YELLOW", reloaded.subtitleColor)
        assertEquals("en", reloaded.preferredAudioLang)
        assertFalse(reloaded.uiSoundsEnabled)
        assertFalse(reloaded.heroAutoPreview)
    }

    @Test
    fun exportAndImportBackup_workWithoutAndroidEnvironment() {
        val storageDir = File(tempFolder.root, "storage").apply { mkdirs() }
        val backupDir = File(tempFolder.root, "backup").apply { mkdirs() }
        val storageFile = File(storageDir, "profiles.json")

        val store = ProfileStore(storageFile, backupDir)
        val created = store.createProfile("Familia", 0xFF10B981L, isKids = false)
        store.toggleFavoriteChannel(
            created.id,
            LiveChannel(channelCode = "caracol", channelNumber = 1, name = "Caracol")
        )

        val exportedPath = store.exportBackup()
        assertTrue(File(exportedPath).exists())

        // Wipe storage file and re-initialize fresh store
        assertTrue(storageFile.delete())
        val freshStore = ProfileStore(storageFile, backupDir)
        assertFalse(freshStore.getProfiles().any { it.name == "Familia" })

        val msg = freshStore.importBackup()
        assertTrue(msg.contains("Restaurado", ignoreCase = true))
        val restored = freshStore.getProfiles().firstOrNull { it.name == "Familia" }
        assertNotNull(restored)
        assertEquals("caracol", freshStore.getProfileData(restored!!.id).favoriteChannels.single().channelCode)
    }

    @Test
    fun legacyDeathMainJson_loadsBackwardCompatibly() {
        val storageFile = File(tempFolder.root, "legacy.json")
        val legacyPayload = JSONObject().apply {
            put("profiles", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "death_main")
                    put("name", "Death")
                    put("colorHex", 0xFFE50914L)
                    put("isKids", false)
                    put("pin", "1122")
                    put("avatarStyle", "CROWN")
                })
            })
            put("data", JSONObject().apply {
                put("death_main", JSONObject().apply {
                    put("favorites", JSONArray().apply {
                        put(JSONObject().apply {
                            put("contentId", "m_legacy")
                            put("title", "Legacy Movie")
                            put("posterUrl", "https://example.com/poster.jpg")
                        })
                    })
                })
            })
        }
        storageFile.writeText(legacyPayload.toString(), Charsets.UTF_8)

        val store = ProfileStore(storageFile)
        val profiles = store.getProfiles()
        assertEquals(1, profiles.size)
        assertEquals("death_main", profiles.first().id)
        assertEquals("Death", profiles.first().name)
        assertEquals("m_legacy", store.getProfileData("death_main").favorites.single().contentId)
    }

    @Test
    fun createProfile_trimsTrailingSpacesAfterTruncation_andRejectsDuplicate() {
        val file = File(tempFolder.root, "profiles_trunc.json")
        val store = ProfileStore(file)

        val dupTruncatedError = runCatching {
            store.createProfile("Principal         EXTRA", 0xFFE50914L, isKids = false)
        }.exceptionOrNull()
        assertTrue(dupTruncatedError is IllegalArgumentException)

        val trimmed = store.createProfile("Familia           EXTRA", 0xFF10B981L, isKids = false)
        assertEquals("Familia", trimmed.name)

        val capped = store.createProfile("12345678901234567890123", 0xFF2563EBL, isKids = false)
        assertEquals("123456789012345678", capped.name)

        val updateDupError = runCatching {
            store.updateProfile(trimmed.id, "Invitado          EXTRA", 0xFF10B981L, isKids = false, pin = "", avatarStyle = "CLASSIC")
        }.exceptionOrNull()
        assertTrue(updateDupError is IllegalArgumentException)

        val updated = store.updateProfile(trimmed.id, "Cine              EXTRA", 0xFF10B981L, isKids = false, pin = "", avatarStyle = "CLASSIC")
        assertEquals("Cine", updated.first { it.id == trimmed.id }.name)
        assertEquals("Cine", ProfileStore(file).getProfiles().first { it.id == trimmed.id }.name)
    }

    @Test
    fun mergeFromRemoteJson_persistsAddedProfilesWhenDataEmpty_andSkipsDuplicateNames() {
        val file = File(tempFolder.root, "profiles_merge_remote_only.json")
        val store = ProfileStore(file)

        val mergedRemoteOnly = store.mergeFromRemoteJson(
            """{"profiles":[{"id":"p_remote_only","name":"Remoto"}]}"""
        )
        assertTrue(mergedRemoteOnly > 0)

        val reloadedAfterRemoteOnly = ProfileStore(file).getProfiles()
        assertTrue(reloadedAfterRemoteOnly.any { it.id == "p_remote_only" && it.name == "Remoto" })

        val mergedDuplicates = store.mergeFromRemoteJson(
            """{"profiles":[{"id":"p_dup_name","name":"Principal"},{"id":"p_dup_trunc","name":"Remoto            EXTRA"}],"data":{"p_dup_name":{"favorites":[{"contentId":"m_orphan","title":"Orphan","posterUrl":"https://example.com/o.jpg"}]}}}"""
        )
        assertEquals(0, mergedDuplicates)

        val reloadedAfterDup = ProfileStore(file)
        val profilesAfterDup = reloadedAfterDup.getProfiles()
        assertEquals(1, profilesAfterDup.count { it.name.equals("Principal", ignoreCase = true) })
        assertEquals(1, profilesAfterDup.count { it.name.equals("Remoto", ignoreCase = true) })
        assertTrue(reloadedAfterDup.getProfileData("p_dup_name").favorites.isEmpty())
    }
}

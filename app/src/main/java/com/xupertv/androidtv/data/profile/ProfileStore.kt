package com.xupertv.androidtv.data.profile

import android.content.Context
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class UserProfile(
    val id: String,
    val name: String,
    val colorHex: Long,
    val isKids: Boolean = false,
    val pin: String = "",
    val avatarStyle: String = "CLASSIC"
)

data class CustomM3uSource(
    val id: String,
    val name: String,
    val url: String
)

data class EpisodeProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val remainingMinutes: Int
        get() = if (durationMs > positionMs) (((durationMs - positionMs) + 59_999L) / 60_000L).toInt().coerceAtLeast(1) else 0
}

data class WatchHistoryEntry(
    val item: MediaItem,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val episodeLabel: String = "",
    val episodeContentId: String = "",
    val seasonNumber: Int = 1,
    val episodeNumber: Int = 0,
    val episodeTitle: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val remainingMinutes: Int
        get() = if (durationMs > positionMs) (((durationMs - positionMs) + 59_999L) / 60_000L).toInt().coerceAtLeast(1) else 0
}

data class ProfileData(
    val history: List<WatchHistoryEntry> = emptyList(),
    val favorites: List<MediaItem> = emptyList(),
    val favoriteChannels: List<LiveChannel> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val customM3uSources: List<CustomM3uSource> = emptyList(),
    val uiSoundsEnabled: Boolean = true,
    val themePresetId: String = "CRIMSON",
    val watchedEpisodes: Set<String> = emptySet(),
    val episodeProgress: Map<String, EpisodeProgress> = emptyMap(),
    val ratings: Map<String, Int> = emptyMap(), // contentId -> +1 (like) | -1 (dislike)
    val heroAutoPreview: Boolean = true,
    val subtitleSize: String = "MEDIUM",
    val subtitleColor: String = "WHITE",
    val preferredAudioLang: String = "es"
)

data class CloudSyncConfig(
    val githubToken: String = "",
    val gistId: String = "",
    val lastSyncedAt: Long = 0L,
    val firebaseSyncCode: String = ""
)

class ProfileStore(
    private val storageFile: File,
    private val externalBackupDir: File? = null
) {

    private var appContext: Context? = null

    constructor(context: Context) : this(
        storageFile = File(context.applicationContext.filesDir, "death_tv_profiles_v1.json"),
        externalBackupDir = context.applicationContext.getExternalFilesDir(null)
    ) {
        appContext = context.applicationContext
    }

    companion object {
        val AVATAR_COLORS = listOf(
            0xFFE50914L, // Crimson Red
            0xFF2563EBL, // Royal Blue
            0xFF10B981L, // Emerald Green
            0xFF9333EAL, // Electric Purple
            0xFFF59E0BL, // Amber Gold
            0xFFEC4899L  // Neon Pink
        )

        val AVATAR_STYLES = listOf(
            "CLASSIC" to "Clásico",
            "COOL" to "Gafas",
            "STAR" to "Estrella",
            "ROBOT" to "Robot",
            "CAT" to "Gato",
            "CROWN" to "Corona"
        )

        private fun defaultProfiles(): List<UserProfile> = listOf(
            UserProfile("main_profile", "Principal", 0xFFE50914L, isKids = false, pin = "", avatarStyle = "CROWN"),
            UserProfile("guest", "Invitado", 0xFF2563EBL, isKids = false, pin = "", avatarStyle = "COOL"),
            UserProfile("kids", "Kids", 0xFF10B981L, isKids = true, pin = "", avatarStyle = "STAR")
        )
    }

    private var rootJson: JSONObject = loadOrInit()

    private fun loadOrInit(): JSONObject {
        if (storageFile.exists()) {
            try {
                val parsed = JSONObject(storageFile.readText(Charsets.UTF_8))
                if (parsed.optJSONArray("profiles")?.length() ?: 0 > 0) {
                    return parsed
                }
            } catch (_: Exception) {}
        }
        val fresh = JSONObject()
        val arr = JSONArray()
        defaultProfiles().forEach { p -> arr.put(profileToJson(p)) }
        fresh.put("profiles", arr)
        fresh.put("data", JSONObject())
        save(fresh)
        return fresh
    }

    @Synchronized
    private fun save(obj: JSONObject = rootJson) {
        try {
            val parent = storageFile.parentFile
            parent?.mkdirs()
            val payload = obj.toString()
            val tmpFile = File(parent, "${storageFile.name}.tmp")
            tmpFile.writeText(payload, Charsets.UTF_8)
            if (storageFile.exists()) {
                if (!tmpFile.renameTo(storageFile)) {
                    storageFile.delete()
                    if (!tmpFile.renameTo(storageFile)) {
                        storageFile.writeText(payload, Charsets.UTF_8)
                        tmpFile.delete()
                    }
                }
            } else if (!tmpFile.renameTo(storageFile)) {
                storageFile.writeText(payload, Charsets.UTF_8)
                tmpFile.delete()
            }
        } catch (_: Exception) {}
    }

    @Synchronized
    fun getProfiles(): List<UserProfile> {
        val arr = rootJson.optJSONArray("profiles") ?: return defaultProfiles()
        val list = mutableListOf<UserProfile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                UserProfile(
                    id = o.optString("id", "p_$i"),
                    name = o.optString("name", "Perfil"),
                    colorHex = o.optLong("colorHex", 0xFFE50914L),
                    isKids = o.optBoolean("isKids", false),
                    pin = o.optString("pin", ""),
                    avatarStyle = o.optString("avatarStyle", "CLASSIC")
                )
            )
        }
        return list.ifEmpty { defaultProfiles() }
    }

    @Synchronized
    fun createProfile(
        name: String,
        colorHex: Long,
        isKids: Boolean,
        pin: String = "",
        avatarStyle: String = "CLASSIC"
    ): UserProfile {
        val cleanName = name.trim().take(18).trim()
        require(cleanName.isNotBlank()) { "El nombre del perfil no puede estar vacío" }
        require(getProfiles().none { it.name.equals(cleanName, ignoreCase = true) }) {
            "Ya existe un perfil con ese nombre"
        }
        val cleanPin = pin.filter { it.isDigit() }.take(4)
        val profile = UserProfile(
            id = "p_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            colorHex = colorHex,
            isKids = isKids,
            pin = if (cleanPin.length == 4) cleanPin else "",
            avatarStyle = avatarStyle
        )
        val arr = rootJson.optJSONArray("profiles") ?: JSONArray().also { rootJson.put("profiles", it) }
        arr.put(profileToJson(profile))
        save()
        return profile
    }

    @Synchronized
    fun updateProfile(
        profileId: String,
        name: String,
        colorHex: Long,
        isKids: Boolean,
        pin: String,
        avatarStyle: String
    ): List<UserProfile> {
        val cleanName = name.trim().take(18).trim()
        require(cleanName.isNotBlank()) { "El nombre del perfil no puede estar vacío" }
        val current = getProfiles()
        require(current.any { it.id == profileId }) { "Perfil no encontrado" }
        require(current.none { it.id != profileId && it.name.equals(cleanName, ignoreCase = true) }) {
            "Ya existe un perfil con ese nombre"
        }
        val cleanPin = pin.filter { it.isDigit() }.take(4)
        val updated = current.map {
            if (it.id == profileId) {
                it.copy(
                    name = cleanName,
                    colorHex = colorHex,
                    isKids = isKids,
                    pin = if (cleanPin.length == 4) cleanPin else "",
                    avatarStyle = avatarStyle
                )
            } else it
        }
        val arr = JSONArray()
        updated.forEach { arr.put(profileToJson(it)) }
        rootJson.put("profiles", arr)
        save()
        return updated
    }

    @Synchronized
    fun updateProfilePin(profileId: String, newPin: String): List<UserProfile> {
        val cleanPin = newPin.filter { it.isDigit() }.take(4)
        val updated = getProfiles().map {
            if (it.id == profileId) it.copy(pin = if (cleanPin.length == 4) cleanPin else "") else it
        }
        val arr = JSONArray()
        updated.forEach { arr.put(profileToJson(it)) }
        rootJson.put("profiles", arr)
        save()
        return updated
    }

    @Synchronized
    fun canDeleteProfile(profileId: String): Boolean {
        val current = getProfiles()
        return current.size > 1 && current.any { it.id == profileId }
    }

    @Synchronized
    fun deleteProfile(profileId: String): Boolean {
        if (!canDeleteProfile(profileId)) return false
        val filtered = getProfiles().filter { it.id != profileId }
        val arr = JSONArray()
        filtered.forEach { arr.put(profileToJson(it)) }
        rootJson.put("profiles", arr)
        rootJson.optJSONObject("data")?.remove(profileId)
        save()
        return true
    }

    @Synchronized
    fun getProfileData(profileId: String): ProfileData {
        val dataRoot = rootJson.optJSONObject("data") ?: return ProfileData()
        val pObj = dataRoot.optJSONObject(profileId) ?: return ProfileData()

        val history = mutableListOf<WatchHistoryEntry>()
        val hArr = pObj.optJSONArray("history")
        if (hArr != null) {
            for (i in 0 until hArr.length()) {
                val ho = hArr.optJSONObject(i) ?: continue
                val item = jsonToMediaItem(ho.optJSONObject("item") ?: continue) ?: continue
                history.add(
                    WatchHistoryEntry(
                        item = item,
                        positionMs = ho.optLong("positionMs", 0L),
                        durationMs = ho.optLong("durationMs", 0L),
                        episodeLabel = ho.optString("episodeLabel", ""),
                        episodeContentId = ho.optString("episodeContentId", ""),
                        seasonNumber = ho.optInt("seasonNumber", 1),
                        episodeNumber = ho.optInt("episodeNumber", 0),
                        episodeTitle = ho.optString("episodeTitle", ""),
                        updatedAt = ho.optLong("updatedAt", 0L)
                    )
                )
            }
        }

        val favorites = mutableListOf<MediaItem>()
        val fArr = pObj.optJSONArray("favorites")
        if (fArr != null) {
            for (i in 0 until fArr.length()) {
                val item = fArr.optJSONObject(i)?.let { jsonToMediaItem(it) }
                if (item != null) favorites.add(item)
            }
        }

        val favChannels = mutableListOf<LiveChannel>()
        val cArr = pObj.optJSONArray("favoriteChannels")
        if (cArr != null) {
            for (i in 0 until cArr.length()) {
                val co = cArr.optJSONObject(i) ?: continue
                val code = co.optString("channelCode", "")
                if (code.isBlank()) continue
                favChannels.add(
                    LiveChannel(
                        channelCode = code,
                        channelNumber = co.optInt("channelNumber", i + 1),
                        name = co.optString("name", "Canal"),
                        logoUrl = co.optString("logoUrl", ""),
                        streamUrl = co.optString("streamUrl", ""),
                        categoryName = co.optString("categoryName", "Favoritos")
                    )
                )
            }
        }

        val searches = mutableListOf<String>()
        val sArr = pObj.optJSONArray("recentSearches")
        if (sArr != null) {
            for (i in 0 until sArr.length()) {
                val s = sArr.optString(i, "")
                if (s.isNotBlank()) searches.add(s)
            }
        }

        val customM3us = mutableListOf<CustomM3uSource>()
        val mArr = pObj.optJSONArray("customM3uSources")
        if (mArr != null) {
            for (i in 0 until mArr.length()) {
                val mo = mArr.optJSONObject(i) ?: continue
                val url = mo.optString("url", "")
                if (url.isBlank()) continue
                customM3us.add(
                    CustomM3uSource(
                        id = mo.optString("id", "m3u_$i"),
                        name = mo.optString("name", "Lista M3U"),
                        url = url
                    )
                )
            }
        }

        val watched = mutableSetOf<String>()
        val wArr = pObj.optJSONArray("watchedEpisodes")
        if (wArr != null) {
            for (i in 0 until wArr.length()) {
                val wid = wArr.optString(i, "")
                if (wid.isNotBlank()) watched.add(wid)
            }
        }

        val epProgMap = HashMap<String, EpisodeProgress>()
        val epObj = pObj.optJSONObject("episodeProgress")
        if (epObj != null) {
            val keys = epObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = epObj.optJSONObject(k) ?: continue
                epProgMap[k] = EpisodeProgress(
                    positionMs = v.optLong("pos", 0L),
                    durationMs = v.optLong("dur", 0L)
                )
            }
        }

        val ratingsMap = HashMap<String, Int>()
        val rObj = pObj.optJSONObject("ratings")
        if (rObj != null) {
            val keys = rObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = rObj.optInt(k, 0)
                if (v != 0) ratingsMap[k] = v
            }
        }

        return ProfileData(
            history = history.sortedByDescending { it.updatedAt },
            favorites = favorites,
            favoriteChannels = favChannels,
            recentSearches = searches,
            customM3uSources = customM3us,
            uiSoundsEnabled = pObj.optBoolean("uiSoundsEnabled", true),
            themePresetId = pObj.optString("themePresetId", "CRIMSON"),
            watchedEpisodes = watched,
            episodeProgress = epProgMap,
            ratings = ratingsMap,
            heroAutoPreview = pObj.optBoolean("heroAutoPreview", true),
            subtitleSize = pObj.optString("subtitleSize", "MEDIUM"),
            subtitleColor = pObj.optString("subtitleColor", "WHITE"),
            preferredAudioLang = pObj.optString("preferredAudioLang", "es")
        )
    }

    @Synchronized
    private fun saveProfileData(profileId: String, data: ProfileData) {
        val dataRoot = rootJson.optJSONObject("data") ?: JSONObject().also { rootJson.put("data", it) }
        val pObj = JSONObject()

        val hArr = JSONArray()
        data.history.take(30).forEach { h ->
            hArr.put(
                JSONObject().apply {
                    put("item", mediaItemToJson(h.item))
                    put("positionMs", h.positionMs)
                    put("durationMs", h.durationMs)
                    put("episodeLabel", h.episodeLabel)
                    put("episodeContentId", h.episodeContentId)
                    put("seasonNumber", h.seasonNumber)
                    put("episodeNumber", h.episodeNumber)
                    put("episodeTitle", h.episodeTitle)
                    put("updatedAt", h.updatedAt)
                }
            )
        }
        pObj.put("history", hArr)

        val fArr = JSONArray()
        data.favorites.take(100).forEach { fArr.put(mediaItemToJson(it)) }
        pObj.put("favorites", fArr)

        val cArr = JSONArray()
        data.favoriteChannels.take(100).forEach { ch ->
            cArr.put(
                JSONObject().apply {
                    put("channelCode", ch.channelCode)
                    put("channelNumber", ch.channelNumber)
                    put("name", ch.name)
                    put("logoUrl", ch.logoUrl)
                    put("streamUrl", ch.streamUrl)
                    put("categoryName", ch.categoryName)
                }
            )
        }
        pObj.put("favoriteChannels", cArr)

        val sArr = JSONArray()
        data.recentSearches.take(10).forEach { sArr.put(it) }
        pObj.put("recentSearches", sArr)

        val mArr = JSONArray()
        data.customM3uSources.take(15).forEach { m ->
            mArr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("url", m.url)
                }
            )
        }
        pObj.put("customM3uSources", mArr)
        pObj.put("uiSoundsEnabled", data.uiSoundsEnabled)
        pObj.put("themePresetId", data.themePresetId)
        val wArr = JSONArray()
        data.watchedEpisodes.take(500).forEach { wArr.put(it) }
        pObj.put("watchedEpisodes", wArr)
        val epProgJson = JSONObject()
        data.episodeProgress.entries.take(300).forEach { (k, v) ->
            epProgJson.put(k, JSONObject().put("pos", v.positionMs).put("dur", v.durationMs))
        }
        pObj.put("episodeProgress", epProgJson)
        val ratingsJson = JSONObject()
        data.ratings.entries.take(500).forEach { (k, v) -> ratingsJson.put(k, v) }
        pObj.put("ratings", ratingsJson)
        pObj.put("heroAutoPreview", data.heroAutoPreview)
        pObj.put("subtitleSize", data.subtitleSize)
        pObj.put("subtitleColor", data.subtitleColor)
        pObj.put("preferredAudioLang", data.preferredAudioLang)

        dataRoot.put(profileId, pObj)
        save()
    }

    @Synchronized
    fun setRating(profileId: String, contentId: String, rating: Int): ProfileData {
        val current = getProfileData(profileId)
        val next = current.ratings.toMutableMap()
        if (next[contentId] == rating || rating == 0) {
            next.remove(contentId)
        } else {
            next[contentId] = rating
        }
        val updated = current.copy(ratings = next)
        saveProfileData(profileId, updated)
        return updated
    }

    @Synchronized
    fun setHeroAutoPreview(profileId: String, enabled: Boolean): ProfileData {
        val current = getProfileData(profileId)
        val updated = current.copy(heroAutoPreview = enabled)
        saveProfileData(profileId, updated)
        return updated
    }

    @Synchronized
    fun getCloudSyncConfig(): CloudSyncConfig {
        val c = rootJson.optJSONObject("cloudSync") ?: return CloudSyncConfig()
        return CloudSyncConfig(
            githubToken = c.optString("githubToken", ""),
            gistId = c.optString("gistId", ""),
            lastSyncedAt = c.optLong("lastSyncedAt", 0L),
            firebaseSyncCode = c.optString("firebaseSyncCode", "")
        )
    }

    @Synchronized
    fun saveCloudSyncConfig(config: CloudSyncConfig) {
        val c = JSONObject().apply {
            put("githubToken", config.githubToken.trim())
            put("gistId", config.gistId.trim())
            put("lastSyncedAt", config.lastSyncedAt)
            put("firebaseSyncCode", config.firebaseSyncCode.trim().uppercase())
        }
        rootJson.put("cloudSync", c)
        save()
    }

    @Synchronized
    fun exportRawJson(): String {
        val copy = JSONObject(rootJson.toString())
        // Never export sensitive GitHub token inside synced payload
        copy.remove("cloudSync")
        return copy.toString()
    }

    @Synchronized
    fun mergeFromRemoteJson(rawJson: String): Int {
        val remote = JSONObject(rawJson)
        val remoteProfiles = remote.optJSONArray("profiles") ?: return 0
        val localProfiles = getProfiles().associateBy { it.id }.toMutableMap()
        val existingNamesLower = localProfiles.values.map { it.name.trim().lowercase() }.toMutableSet()
        var profilesChanged = false
        val touchedProfileIds = mutableSetOf<String>()
        for (i in 0 until remoteProfiles.length()) {
            val po = remoteProfiles.optJSONObject(i) ?: continue
            val id = po.optString("id", "").trim()
            if (id.isBlank() || localProfiles.containsKey(id)) continue
            val cleanName = po.optString("name", "").trim().take(18).trim()
            if (cleanName.isBlank()) continue
            if (!existingNamesLower.add(cleanName.lowercase())) continue
            val cleanPin = po.optString("pin", "").filter { it.isDigit() }.take(4)
            localProfiles[id] = UserProfile(
                id = id,
                name = cleanName,
                colorHex = po.optLong("colorHex", AVATAR_COLORS.first()),
                isKids = po.optBoolean("isKids", false),
                pin = if (cleanPin.length == 4) cleanPin else "",
                avatarStyle = po.optString("avatarStyle", "CLASSIC")
            )
            profilesChanged = true
            touchedProfileIds.add(id)
        }
        if (profilesChanged) {
            val pArr = JSONArray()
            localProfiles.values.forEach { pArr.put(profileToJson(it)) }
            rootJson.put("profiles", pArr)
        }

        val remoteDataRoot = remote.optJSONObject("data") ?: JSONObject()
        val rKeys = remoteDataRoot.keys()
        var mergedDataCount = 0
        while (rKeys.hasNext()) {
            val pid = rKeys.next()
            if (!localProfiles.containsKey(pid)) continue
            val remoteObj = remoteDataRoot.optJSONObject(pid) ?: continue
            val localData = getProfileData(pid)

            // Parse remote history and merge by newest updatedAt
            val mergedHistoryMap = localData.history.associateBy { it.item.contentId }.toMutableMap()
            val rhArr = remoteObj.optJSONArray("history")
            if (rhArr != null) {
                for (i in 0 until rhArr.length()) {
                    val ho = rhArr.optJSONObject(i) ?: continue
                    val item = jsonToMediaItem(ho.optJSONObject("item") ?: continue) ?: continue
                    val entry = WatchHistoryEntry(
                        item = item,
                        positionMs = ho.optLong("positionMs", 0L),
                        durationMs = ho.optLong("durationMs", 0L),
                        episodeLabel = ho.optString("episodeLabel", ""),
                        episodeContentId = ho.optString("episodeContentId", ""),
                        seasonNumber = ho.optInt("seasonNumber", 1),
                        episodeNumber = ho.optInt("episodeNumber", 0),
                        episodeTitle = ho.optString("episodeTitle", ""),
                        updatedAt = ho.optLong("updatedAt", 0L)
                    )
                    val existing = mergedHistoryMap[item.contentId]
                    if (existing == null || entry.updatedAt > existing.updatedAt) {
                        mergedHistoryMap[item.contentId] = entry
                    }
                }
            }

            // Merge favorites (union)
            val mergedFavs = localData.favorites.associateBy { it.contentId }.toMutableMap()
            val rfArr = remoteObj.optJSONArray("favorites")
            if (rfArr != null) {
                for (i in 0 until rfArr.length()) {
                    val item = rfArr.optJSONObject(i)?.let { jsonToMediaItem(it) } ?: continue
                    mergedFavs.putIfAbsent(item.contentId, item)
                }
            }

            // Merge watchedEpisodes (union)
            val mergedWatched = localData.watchedEpisodes.toMutableSet()
            val rwArr = remoteObj.optJSONArray("watchedEpisodes")
            if (rwArr != null) {
                for (i in 0 until rwArr.length()) {
                    val wid = rwArr.optString(i, "")
                    if (wid.isNotBlank()) mergedWatched.add(wid)
                }
            }

            // Merge episodeProgress (keep furthest progress)
            val mergedEpProg = localData.episodeProgress.toMutableMap()
            val repObj = remoteObj.optJSONObject("episodeProgress")
            if (repObj != null) {
                val epKeys = repObj.keys()
                while (epKeys.hasNext()) {
                    val ek = epKeys.next()
                    val ev = repObj.optJSONObject(ek) ?: continue
                    val remoteEp = EpisodeProgress(ev.optLong("pos", 0L), ev.optLong("dur", 0L))
                    val localEp = mergedEpProg[ek]
                    if (localEp == null || remoteEp.positionMs > localEp.positionMs) {
                        mergedEpProg[ek] = remoteEp
                    }
                }
            }

            // Merge ratings
            val mergedRatings = localData.ratings.toMutableMap()
            val rrObj = remoteObj.optJSONObject("ratings")
            if (rrObj != null) {
                val rk = rrObj.keys()
                while (rk.hasNext()) {
                    val k = rk.next()
                    val v = rrObj.optInt(k, 0)
                    if (v != 0) mergedRatings.putIfAbsent(k, v)
                }
            }

            // Merge favoriteChannels (union by channelCode)
            val mergedFavChannels = localData.favoriteChannels.associateBy { it.channelCode }.toMutableMap()
            val rcArr = remoteObj.optJSONArray("favoriteChannels")
            if (rcArr != null) {
                for (i in 0 until rcArr.length()) {
                    val co = rcArr.optJSONObject(i) ?: continue
                    val code = co.optString("channelCode", "")
                    if (code.isBlank()) continue
                    mergedFavChannels.putIfAbsent(
                        code,
                        LiveChannel(
                            channelCode = code,
                            channelNumber = co.optInt("channelNumber", i + 1),
                            name = co.optString("name", "Canal"),
                            logoUrl = co.optString("logoUrl", ""),
                            streamUrl = co.optString("streamUrl", ""),
                            categoryName = co.optString("categoryName", "Favoritos")
                        )
                    )
                }
            }

            // Merge customM3uSources (union by url)
            val mergedM3uSources = localData.customM3uSources.toMutableList()
            val seenM3uUrls = mergedM3uSources.mapTo(mutableSetOf()) { it.url }
            val rmArr = remoteObj.optJSONArray("customM3uSources")
            if (rmArr != null) {
                for (i in 0 until rmArr.length()) {
                    val mo = rmArr.optJSONObject(i) ?: continue
                    val url = mo.optString("url", "")
                    if (url.isNotBlank() && seenM3uUrls.add(url)) {
                        mergedM3uSources.add(
                            CustomM3uSource(
                                id = mo.optString("id", "m3u_$i"),
                                name = mo.optString("name", "Lista M3U"),
                                url = url
                            )
                        )
                    }
                }
            }

            // Merge recentSearches
            val remoteSearches = mutableListOf<String>()
            val rsArr = remoteObj.optJSONArray("recentSearches")
            if (rsArr != null) {
                for (i in 0 until rsArr.length()) {
                    val s = rsArr.optString(i, "")
                    if (s.isNotBlank()) remoteSearches.add(s)
                }
            }
            val mergedSearches = (localData.recentSearches + remoteSearches)
                .distinctBy { it.lowercase() }
                .take(10)

            // Merge preferences (adopt remote non-default values when local is still at default)
            val remoteTheme = remoteObj.optString("themePresetId", "").takeIf { it.isNotBlank() }
            val mergedTheme = if (localData.themePresetId == "CRIMSON" && remoteTheme != null) remoteTheme else localData.themePresetId
            val remoteSubSize = remoteObj.optString("subtitleSize", "").takeIf { it.isNotBlank() }
            val mergedSubSize = if (localData.subtitleSize == "MEDIUM" && remoteSubSize != null) remoteSubSize else localData.subtitleSize
            val remoteSubColor = remoteObj.optString("subtitleColor", "").takeIf { it.isNotBlank() }
            val mergedSubColor = if (localData.subtitleColor == "WHITE" && remoteSubColor != null) remoteSubColor else localData.subtitleColor
            val remoteAudioLang = remoteObj.optString("preferredAudioLang", "").takeIf { it.isNotBlank() }
            val mergedAudioLang = if (localData.preferredAudioLang == "es" && remoteAudioLang != null) remoteAudioLang else localData.preferredAudioLang
            val mergedUiSounds = if (remoteObj.has("uiSoundsEnabled") && localData.uiSoundsEnabled) {
                remoteObj.optBoolean("uiSoundsEnabled", true)
            } else {
                localData.uiSoundsEnabled
            }
            val mergedHeroAutoPreview = if (remoteObj.has("heroAutoPreview") && localData.heroAutoPreview) {
                remoteObj.optBoolean("heroAutoPreview", true)
            } else {
                localData.heroAutoPreview
            }

            saveProfileData(
                pid,
                localData.copy(
                    history = mergedHistoryMap.values.sortedByDescending { it.updatedAt }.take(30),
                    favorites = mergedFavs.values.toList(),
                    favoriteChannels = mergedFavChannels.values.toList(),
                    recentSearches = mergedSearches,
                    customM3uSources = mergedM3uSources,
                    uiSoundsEnabled = mergedUiSounds,
                    themePresetId = mergedTheme,
                    watchedEpisodes = mergedWatched,
                    episodeProgress = mergedEpProg,
                    ratings = mergedRatings,
                    heroAutoPreview = mergedHeroAutoPreview,
                    subtitleSize = mergedSubSize,
                    subtitleColor = mergedSubColor,
                    preferredAudioLang = mergedAudioLang
                )
            )
            mergedDataCount++
            touchedProfileIds.add(pid)
        }
        if (profilesChanged && mergedDataCount == 0) {
            save()
        }
        return touchedProfileIds.size
    }

    @Synchronized
    fun recordWatchProgress(
        profileId: String,
        item: MediaItem,
        positionMs: Long,
        durationMs: Long,
        episodeLabel: String = "",
        episodeContentId: String = "",
        seasonNumber: Int = 1,
        episodeNumber: Int = 0,
        episodeTitle: String = ""
    ): ProfileData {
        val current = getProfileData(profileId)
        val existingHist = current.history.firstOrNull { it.item.contentId == item.contentId }
        val existingEp = if (episodeContentId.isNotBlank()) current.episodeProgress[episodeContentId] else null

        val rawPos = positionMs.coerceAtLeast(0L)
        val rawDur = durationMs.coerceAtLeast(0L)
        // Never wipe a known valid duration with 0L (happens when ExoPlayer reports TIME_UNSET on close)
        val safeDur = when {
            rawDur > 0L -> rawDur
            existingEp != null && existingEp.durationMs > 0L -> existingEp.durationMs
            existingHist != null && existingHist.episodeContentId == episodeContentId && existingHist.durationMs > 0L -> existingHist.durationMs
            else -> 0L
        }
        // If player closed before loading (rawPos == 0) on the SAME episode, keep previous progress instead of wiping it
        val safePos = if (rawPos == 0L && existingEp != null && existingEp.positionMs > 3_000L) {
            existingEp.positionMs
        } else {
            rawPos
        }

        val entry = WatchHistoryEntry(
            item = item,
            positionMs = safePos,
            durationMs = safeDur,
            episodeLabel = episodeLabel,
            episodeContentId = episodeContentId,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            episodeTitle = episodeTitle,
            updatedAt = System.currentTimeMillis()
        )
        val updatedHistory = listOf(entry) + current.history.filter { it.item.contentId != item.contentId }
        val updatedEpProgress = if (episodeContentId.isNotBlank()) {
            current.episodeProgress + (episodeContentId to EpisodeProgress(safePos, safeDur))
        } else {
            current.episodeProgress
        }
        val updatedWatched = if (episodeContentId.isNotBlank() && safeDur > 0L && safePos.toFloat() / safeDur >= 0.85f) {
            current.watchedEpisodes + episodeContentId
        } else {
            current.watchedEpisodes
        }
        val next = current.copy(
            history = updatedHistory.take(30),
            episodeProgress = updatedEpProgress,
            watchedEpisodes = updatedWatched
        )
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun removeFromHistory(profileId: String, contentId: String): ProfileData {
        val current = getProfileData(profileId)
        val next = current.copy(history = current.history.filterNot { it.item.contentId == contentId })
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun clearHistory(profileId: String, clearEpisodeProgress: Boolean = true): ProfileData {
        val current = getProfileData(profileId)
        val next = current.copy(
            history = emptyList(),
            episodeProgress = if (clearEpisodeProgress) emptyMap() else current.episodeProgress,
            watchedEpisodes = if (clearEpisodeProgress) emptySet() else current.watchedEpisodes
        )
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun toggleFavorite(profileId: String, item: MediaItem): ProfileData {
        val current = getProfileData(profileId)
        val exists = current.favorites.any { it.contentId == item.contentId }
        val updated = if (exists) {
            current.favorites.filter { it.contentId != item.contentId }
        } else {
            listOf(item) + current.favorites
        }
        val next = current.copy(favorites = updated)
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun toggleFavoriteChannel(profileId: String, channel: LiveChannel): ProfileData {
        val current = getProfileData(profileId)
        val exists = current.favoriteChannels.any { it.channelCode == channel.channelCode }
        val updated = if (exists) {
            current.favoriteChannels.filter { it.channelCode != channel.channelCode }
        } else {
            listOf(channel) + current.favoriteChannels
        }
        val next = current.copy(favoriteChannels = updated)
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun addRecentSearch(profileId: String, query: String): ProfileData {
        val q = query.trim()
        if (q.isBlank()) return getProfileData(profileId)
        val current = getProfileData(profileId)
        val updated = listOf(q) + current.recentSearches.filter { !it.equals(q, ignoreCase = true) }
        val next = current.copy(recentSearches = updated.take(10))
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun addCustomM3u(profileId: String, name: String, url: String): ProfileData {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("http", ignoreCase = true)) return getProfileData(profileId)
        val cleanName = name.trim().ifBlank { "IPTV Personal" }.take(24)
        val current = getProfileData(profileId)
        val src = CustomM3uSource(
            id = "m3u_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            url = cleanUrl
        )
        val next = current.copy(customM3uSources = listOf(src) + current.customM3uSources)
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun removeCustomM3u(profileId: String, m3uId: String): ProfileData {
        val current = getProfileData(profileId)
        val next = current.copy(customM3uSources = current.customM3uSources.filter { it.id != m3uId })
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun setUiSoundsEnabled(profileId: String, enabled: Boolean): ProfileData {
        val current = getProfileData(profileId)
        val next = current.copy(uiSoundsEnabled = enabled)
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun setThemePreset(profileId: String, presetId: String): ProfileData {
        val current = getProfileData(profileId)
        val next = current.copy(themePresetId = presetId)
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun markEpisodeWatched(profileId: String, episodeContentId: String): ProfileData {
        val current = getProfileData(profileId)
        if (episodeContentId.isBlank() || current.watchedEpisodes.contains(episodeContentId)) return current
        val next = current.copy(watchedEpisodes = current.watchedEpisodes + episodeContentId)
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun setSubtitlePrefs(
        profileId: String,
        size: String? = null,
        color: String? = null,
        audioLang: String? = null
    ): ProfileData {
        val current = getProfileData(profileId)
        val next = current.copy(
            subtitleSize = size ?: current.subtitleSize,
            subtitleColor = color ?: current.subtitleColor,
            preferredAudioLang = audioLang ?: current.preferredAudioLang
        )
        saveProfileData(profileId, next)
        return next
    }

    @Synchronized
    fun exportBackup(): String {
        val jsonText = rootJson.toString(2)
        val downloadsDir = if (appContext != null) {
            try {
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            } catch (_: Exception) { null }
        } else null
        val targets = listOfNotNull(
            downloadsDir?.let { File(it, "xuper-tv-backup.json") },
            externalBackupDir?.let { File(it, "xuper-tv-backup.json") },
            storageFile.parentFile?.let { File(it, "xuper-tv-backup.json") }
        )
        for (target in targets) {
            try {
                target.parentFile?.mkdirs()
                target.writeText(jsonText, Charsets.UTF_8)
                return target.absolutePath
            } catch (_: Exception) {}
        }
        throw Exception("No se pudo guardar el archivo de respaldo")
    }

    @Synchronized
    fun importBackup(): String {
        val downloadsDir = if (appContext != null) {
            try {
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            } catch (_: Exception) { null }
        } else null
        val fileNames = listOf("xuper-tv-backup.json", "DEATH-TV-backup.json")
        val candidates = buildList {
            downloadsDir?.let { dir -> fileNames.forEach { add(File(dir, it)) } }
            externalBackupDir?.let { dir -> fileNames.forEach { add(File(dir, it)) } }
            storageFile.parentFile?.let { dir -> fileNames.forEach { add(File(dir, it)) } }
        }
        val found = candidates.firstOrNull { it.exists() && it.length() > 10L }
            ?: throw Exception("No se encontró respaldo xuper-tv-backup.json en Descargas")
        val parsed = JSONObject(found.readText(Charsets.UTF_8))
        val profiles = parsed.optJSONArray("profiles")
        if (profiles == null || profiles.length() == 0) {
            throw Exception("El archivo de respaldo no contiene perfiles válidos")
        }
        rootJson = parsed
        save(rootJson)
        return "Respaldo restaurado (${profiles.length()} perfiles) desde ${found.name}"
    }

    private fun profileToJson(p: UserProfile) = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("colorHex", p.colorHex)
        put("isKids", p.isKids)
        put("pin", p.pin)
        put("avatarStyle", p.avatarStyle)
    }

    private fun mediaItemToJson(item: MediaItem) = JSONObject().apply {
        put("contentId", item.contentId)
        put("title", item.title)
        put("posterUrl", item.posterUrl)
        put("backdropUrl", item.backdropUrl)
        put("isSeries", item.isSeries)
        put("score", item.score)
        put("year", item.year)
        put("quality", item.quality)
        put("source", item.source)
    }

    private fun jsonToMediaItem(o: JSONObject): MediaItem? {
        val id = o.optString("contentId", "")
        if (id.isBlank()) return null
        return MediaItem(
            contentId = id,
            title = o.optString("title", "Sin título"),
            posterUrl = o.optString("posterUrl", ""),
            backdropUrl = o.optString("backdropUrl", ""),
            isSeries = o.optBoolean("isSeries", false),
            score = o.optString("score", ""),
            year = o.optString("year", ""),
            quality = o.optString("quality", ""),
            source = o.optString("source", "magis")
        )
    }
}

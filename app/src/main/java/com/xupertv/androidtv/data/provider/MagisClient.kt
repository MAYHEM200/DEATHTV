package com.xupertv.androidtv.data.provider

import android.content.Context
import com.xupertv.androidtv.data.crypto.MagisCrypto
import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.LiveCategory
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.model.SeasonItem
import com.xupertv.androidtv.data.model.SubtitleTrack
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class MagisClient(private val context: Context) {

    companion object {
        private val HOSTS = listOf(
            "edastu.udigkkrc.com",
            "brkhzs.udigkkrc.com",
            "mptec.dhkrxuzcy.com",
            "ftmrmy.jdfey0cd.com",
            "fuxok.nguvmqhpk.com",
            "eajmnp.hcgv1dt8.com",
            "hinumz.a878kkoyc.com",
            "krdwvd.swcaw7qx.com",
            "osuhk.m3x8o50te.com",
            "oogoy.f30c96w8.com"
        )

        private val DEAD_SESSION_CODES = setOf(
            "aaa100027", "aaa100028", "aaa100080", "aaa100082", "aaa100083", "portal200001"
        )

        private const val FIXED_RESERVE1 = "583442714b345572434a4d5769637461545a735936413d3d"
        private const val FIXED_DRM_ID = "0iSGEyv2EqiS/nqI/I3hqdu12irw5Q3/uqrWvRFx9bM="
        private const val JSON_MEDIA = "application/json;charset=utf-8"
        private const val SLB_CACHE_TTL_MS = 5 * 60 * 1000L

        @Volatile
        var preferredVodHost: String = ""

        fun markFastVodHost(url: String) {
            if (!url.contains("/vod/")) return
            val host = url.removePrefix("https://").removePrefix("http://").substringBefore('/').trim()
            if (host.isNotBlank()) preferredVodHost = host
        }

        val ROOT_CODES = mapOf(
            "featured" to "masnew_featured",
            "movies" to "masnew_movies",
            "series" to "masnew_series",
            "anime" to "masnew_anime",
            "kids" to "masnew_kids",
            "free" to "masnew_free"
        )
    }

    @Volatile
    private var cachedSlb: JSONObject? = null
    @Volatile
    private var cachedSlbAt: Long = 0L

    suspend fun warmUp() {
        try {
            ensureSession()
            getSlbInfo()
        } catch (_: Exception) {}
    }

    private data class SessionState(
        val ready: Boolean = false,
        val sn: String = "",
        val snToken: String = "",
        val userId: String = "",
        val userToken: String = "",
        val updatedAt: Long = 0L
    )

    @Volatile
    private var session = SessionState()
    private val sessionMutex = Mutex()
    private val random = SecureRandom()
    @Volatile
    private var preferredHostIndex = 0
    private val deadSeeds: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private fun randomHex(len: Int): String {
        val bytes = ByteArray((len + 1) / 2)
        random.nextBytes(bytes)
        return MagisCrypto.bytesToHex(bytes).take(len)
    }

    private fun randomMac(): String {
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        bytes[0] = (bytes[0].toInt() and 0xFE or 0x02).toByte()
        return bytes.joinToString(":") { "%02x".format(it.toInt() and 0xFF) }
    }

    private fun putDeviceDictFields(target: JSONObject, snValue: String) {
        target.put("loginType", "2")
        target.put("appLanguage", "en")
        target.put("hardwareInfo", "ranchu")
        target.put("model", "sdk_gphone64_arm64")
        target.put("product", "sdk_gphone64_arm64")
        target.put("cpu", "arm64-v8a")
        target.put("B29", "")
        target.put("reserve1", FIXED_RESERVE1)
        target.put("deviceToken", "")
        target.put("drmId", FIXED_DRM_ID)
        target.put("sdkVer", 33)
        target.put("apkVersion", "49920")
        target.put("sysVersion", "2024-12-06 10:43:45_33_13_")
        target.put("appId", "com.android.msandroid")
        target.put("sn", snValue)
    }

    private suspend fun postEncrypted(
        endpoint: String,
        payload: JSONObject,
        includeBaseFields: Boolean = true
    ): JSONObject = withContext(Dispatchers.IO) {
        // Match magis.js call(): baseFields + flattened deviceDict + payload keys at top-level
        val snap = session
        val bodyObj = JSONObject()
        if (includeBaseFields) {
            bodyObj.put("portalCode", "masnew")
            bodyObj.put("userId", snap.userId)
            bodyObj.put("userToken", snap.userToken)
        }
        putDeviceDictFields(bodyObj, snap.sn)
        val keys = payload.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            bodyObj.put(k, payload.get(k))
        }

        val encrypted = MagisCrypto.encryptBody(bodyObj.toString())
        val traceUuid = UUID.randomUUID().toString().lowercase()
        val clientMeta = MagisCrypto.md5Hex(traceUuid + MagisCrypto.CLIENT_META_SALT)

        var lastError: Exception? = null
        val baseHostIndex = preferredHostIndex
        val orderedHosts = (0 until HOSTS.size).map { HOSTS[(baseHostIndex + it) % HOSTS.size] }

        for ((idx, host) in orderedHosts.withIndex()) {
            for (scheme in listOf("https", "http")) {
                val url = "$scheme://$host/api/portalCore/$endpoint"
                val req = Request.Builder()
                    .url(url)
                    .post(encrypted.toRequestBody(JSON_MEDIA.toMediaType()))
                    .header("apk", "com.android.msandroid")
                    .header("apkVer", "49920")
                    .header("spkgVer", "2024-12-06 10:43:45_33_13_")
                    .header("X-Request-Trace", traceUuid)
                    .header("X-Client-Meta", clientMeta)
                    .header("User-Agent", "okhttp/3.12.12")
                    .header("Content-Type", JSON_MEDIA)
                    .build()

                try {
                    XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
                        val raw = resp.body?.string().orEmpty()
                        if (!resp.isSuccessful || raw.isBlank()) {
                            lastError = Exception("HTTP ${resp.code} en $host")
                            continue
                        }
                        val outer = JSONObject(raw)
                        val returnCode = outer.optString("returnCode", "")
                        if (returnCode.isNotEmpty() && returnCode != "0") {
                            val msg = outer.optString("errorMessage", returnCode)
                            throw PortalException(returnCode, msg)
                        }
                        preferredHostIndex = (baseHostIndex + idx) % HOSTS.size
                        val dataHex = outer.optString("data", "")
                        if (dataHex.isBlank()) return@withContext JSONObject()
                        val decrypted = MagisCrypto.decryptBlob(dataHex)
                        return@withContext if (decrypted.trim().startsWith("{")) {
                            JSONObject(decrypted)
                        } else {
                            JSONObject().put("raw", decrypted)
                        }
                    }
                } catch (pe: PortalException) {
                    throw pe
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        throw lastError ?: Exception("No se pudo conectar a ningún servidor de XuperTV")
    }

    class PortalException(val code: String, message: String) : Exception("$code: $message")

    suspend fun ensureSession(force: Boolean = false) = sessionMutex.withLock {
        val now = System.currentTimeMillis()
        val cur = session
        if (!force && cur.ready && (now - cur.updatedAt) < 5 * 60 * 60 * 1000L) {
            return@withLock
        }

        // 1. Try anonymous activation
        try {
            val fp = JSONObject().apply {
                put("board", "goldfish_arm64")
                put("brand", "google")
                put("cpuAbi", "arm64-v8a")
                put("device", "emu64a")
                put("diskInfo", "8GB")
                put("display", "sdk_gphone64_arm64")
                put("fingerprint", "google/sdk_gphone64_arm64/emu64a:14/UE1A.230829.036/11228894:user/release-keys")
                put("hardware", "ranchu")
                put("host", "abfarm")
                put("manufacturer", "Google")
                put("ramSize", "4GB")
                put("romSize", "8GB")
                put("tags", "release-keys")
                put("verId", "")
                put("androidId", randomHex(16))
                put("cpuId", randomHex(16))
                put("serialNumber", randomHex(16))
                put("etheMac", randomMac())
                put("gatewayMac", randomMac())
                put("wifiMac", randomMac())
            }
            val snRes = postEncrypted("v3/snToken", fp, includeBaseFields = false)
            val snToken = snRes.optString("snToken", "")
            if (snToken.isNotBlank()) {
                val sn = snRes.optString("sn", "").ifBlank {
                    MagisCrypto.md5Hex(snToken + MagisCrypto.SN_SALT)
                }
                session = session.copy(sn = sn, snToken = snToken)
                val activePayload = JSONObject().apply {
                    put("snToken", snToken)
                    put("authVersion", "")
                    put("authCode", "")
                    put("preCode", "")
                    put("macAddr", "02:00:00:00:00:00")
                    put("reserve1", "")
                    put("openNum", 4)
                    put("channel", "default")
                    put("matadata", "")
                    put("signdata", "")
                }
                val activeRes = postEncrypted("v8/active", activePayload, includeBaseFields = false)
                val uid = activeRes.optString("userId", "")
                val tok = activeRes.optString("userToken", "")
                if (uid.isNotBlank() && tok.isNotBlank()) {
                    session = session.copy(
                        userId = uid,
                        userToken = tok,
                        ready = true,
                        updatedAt = now
                    )
                    return@withLock
                }
            }
        } catch (_: Exception) {
            // Fall through to shared account / seeds
        }

        // 2. Fallback: shared account login
        if (trySharedLogin()) {
            session = session.copy(updatedAt = now)
            return@withLock
        }

        // 3. Fallback: seeds pool (remote + bundled assets/seeds-fallback.json)
        if (tryRescueSeed()) {
            session = session.copy(updatedAt = now)
            return@withLock
        }

        throw Exception("No se pudo iniciar sesión en el portal XuperTV")
    }

    private suspend fun trySharedLogin(): Boolean {
        return try {
            val payload = JSONObject().apply {
                put("accountType", "2")
                put("userName", "kinoplayer@outlook.es")
                put("password", MagisCrypto.md5Hex("Cris2337677cloudstream"))
                put("type", "1")
                put("macAddr", "02:00:00:00:00:00")
                put("areaCode", "")
                put("verificationCode", "")
                put("verificationToken", "")
                put("matadata", "")
                put("signdata", "")
                put("channel", "default")
            }
            val res = postEncrypted("v8/login", payload, includeBaseFields = false)
            val uid = res.optString("userId", "")
            val tok = res.optString("userToken", "")
            if (uid.isNotBlank() && tok.isNotBlank()) {
                val curSn = session.sn.ifBlank { randomHex(32) }
                session = session.copy(
                    sn = curSn,
                    userId = uid,
                    userToken = tok,
                    ready = true
                )
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private suspend fun tryRescueSeed(): Boolean = withContext(Dispatchers.IO) {
        // Source 1: x.xkplugins.site/seed
        try {
            val req = Request.Builder()
                .url("https://x.xkplugins.site/seed")
                .header("Authorization", "Bearer UPdTgzYTsjit9K1MvT_KbCMnXOLOXeeWn3fYzluESfY")
                .header("X-Plugin-Version", "3.1.1")
                .header("User-Agent", "okhttp/4.12.0")
                .build()
            XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val seed = json.optJSONObject("seed")
                    if (seed != null && applySeed(seed)) return@withContext true
                }
            }
        } catch (_: Exception) {}

        // Source 2: GitHub seeds.json
        try {
            val req = Request.Builder()
                .url("https://raw.githubusercontent.com/cristianco7/XUPER-HYDRA-PORT-WEBOS/seeds/seeds.json?_t=${System.currentTimeMillis()}")
                .header("User-Agent", "XuperTV/webOS")
                .build()
            XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val arr = json.optJSONArray("seeds")
                    if (arr != null && applySeedArray(arr)) return@withContext true
                }
            }
        } catch (_: Exception) {}

        // Source 3: Bundled assets/seeds-fallback.json
        try {
            val raw = context.assets.open("seeds-fallback.json").bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            val arr = json.optJSONArray("seeds")
            if (arr != null && applySeedArray(arr)) return@withContext true
        } catch (_: Exception) {}

        false
    }

    private fun applySeedArray(arr: JSONArray): Boolean {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (applySeed(obj)) return true
        }
        return false
    }

    private fun applySeed(obj: JSONObject): Boolean {
        val sn = obj.optString("sn", "")
        val uid = obj.optString("userId", "")
        val tok = obj.optString("userToken", "")
        if (sn.isBlank() || uid.isBlank() || tok.isBlank()) return false
        val id = "$sn|${tok.takeLast(6)}"
        if (deadSeeds.contains(id)) return false
        session = session.copy(
            sn = sn,
            userId = uid,
            userToken = tok,
            ready = true
        )
        return true
    }

    private suspend fun callWithSession(endpoint: String, payload: JSONObject): JSONObject {
        ensureSession(false)
        return try {
            postEncrypted(endpoint, payload, includeBaseFields = true)
        } catch (pe: PortalException) {
            val msg = pe.message.orEmpty()
            val shouldRefresh = DEAD_SESSION_CODES.contains(pe.code) ||
                pe.code == "portal100024" ||
                msg.contains("login", ignoreCase = true) ||
                msg.contains("token", ignoreCase = true) ||
                msg.contains("未登录")
            if (shouldRefresh) {
                val snap = session
                deadSeeds.add("${snap.sn}|${snap.userToken.takeLast(6)}")
                ensureSession(true)
                postEncrypted(endpoint, payload, includeBaseFields = true)
            } else {
                throw pe
            }
        }
    }

    private fun extractPoster(asset: JSONObject): Pair<String, String> {
        var poster = asset.optString("posterUrl", "")
        var backdrop = ""
        val list = asset.optJSONArray("posterList")
        if (list != null) {
            for (i in 0 until list.length()) {
                val p = list.optJSONObject(i) ?: continue
                val url = p.optString("fileUrl", "")
                val type = p.optString("fileType", "").lowercase()
                if (url.isBlank()) continue
                if (type == "poster" || type == "icon") {
                    if (poster.isBlank()) poster = url
                } else if (type == "stage") {
                    if (backdrop.isBlank()) backdrop = url
                } else if (poster.isBlank()) {
                    poster = url
                }
            }
        }
        return Pair(poster, backdrop.ifBlank { poster })
    }

    private fun parseAsset(asset: JSONObject): MediaItem? {
        val id = asset.optString("contentId", "")
        if (id.isBlank()) return null
        val title = asset.optString("name", "").ifBlank { asset.optString("title", "Sin título") }
        val (poster, backdrop) = extractPoster(asset)
        val programType = asset.optString("programType", "").lowercase()
        val volCount = asset.optInt("volumnCount", 1)
        val isSeries = programType == "teleplay" || programType == "series" || volCount > 1
        val year = asset.optString("releaseTime", "").ifBlank { asset.optString("releaseDate", "") }.take(4)
        return MediaItem(
            contentId = id,
            title = title,
            posterUrl = poster,
            backdropUrl = backdrop,
            isSeries = isSeries,
            score = asset.optString("score", ""),
            year = year,
            quality = asset.optString("quality", ""),
            source = "magis"
        )
    }

    suspend fun home(root: String = "movies", pageNum: Int = 1): List<CatalogSection> {
        val columnCode = ROOT_CODES[root] ?: "masnew_movies"
        val payload = JSONObject().apply {
            put("columnCode", columnCode)
            put("pageNum", pageNum)
            put("pageSize", 60)
            put("version", "")
        }
        val res = callWithSession("getNextColumns", payload)
        val recList = res.optJSONArray("recommendList") ?: return emptyList()
        val sections = mutableListOf<CatalogSection>()
        for (i in 0 until recList.length()) {
            val rec = recList.optJSONObject(i) ?: continue
            val secTitle = rec.optString("name", "Destacados")
            val assets = rec.optJSONArray("assetList") ?: continue
            val items = mutableListOf<MediaItem>()
            for (j in 0 until assets.length()) {
                val item = assets.optJSONObject(j)?.let { parseAsset(it) }
                if (item != null) items.add(item)
            }
            if (items.isNotEmpty()) {
                sections.add(CatalogSection(secTitle, items))
            }
        }
        return sections
    }

    suspend fun search(query: String, pageNum: Int = 1): List<MediaItem> {
        val payload = JSONObject().apply {
            put("value", query)
            put("type", "1")
            put("columnId", "")
            put("filter", "")
            put("pageNum", pageNum)
            put("pageSize", 50)
        }
        val res = callWithSession("v3/searchByName", payload)
        val groups = res.optJSONArray("searchItemList") ?: return emptyList()
        val out = mutableListOf<MediaItem>()
        val seen = HashSet<String>()
        for (i in 0 until groups.length()) {
            val items = groups.optJSONObject(i)?.optJSONArray("itemList") ?: continue
            for (j in 0 until items.length()) {
                val parsed = items.optJSONObject(j)?.let { parseAsset(it) } ?: continue
                if (seen.add(parsed.contentId)) out.add(parsed)
            }
        }
        return out
    }

    suspend fun detail(contentId: String, isSeriesHint: Boolean): MediaDetail {
        val firstType = if (isSeriesHint) "0" else "1"
        val altType = if (isSeriesHint) "1" else "0"
        val res = try {
            fetchItemData(contentId, firstType)
        } catch (_: Exception) {
            fetchItemData(contentId, altType)
        }
        val asset = res.optJSONObject("assetData") ?: throw Exception("Detalle vacío")
        val (poster, backdrop) = extractPoster(asset)
        val programType = asset.optString("programType", "").lowercase()
        val episodes = mutableListOf<EpisodeItem>()
        val epArr = asset.optJSONArray("simpleProgramList")
        if (epArr != null) {
            for (i in 0 until epArr.length()) {
                val ep = epArr.optJSONObject(i) ?: continue
                val epId = ep.optString("contentId", "")
                if (epId.isBlank()) continue
                val epImg = listOf("picture", "pic", "image", "cover", "posterUrl", "poster")
                    .firstNotNullOfOrNull { k -> ep.optString(k, "").takeIf { it.isNotBlank() } } ?: poster
                episodes.add(
                    EpisodeItem(
                        contentId = epId,
                        seriesContentId = contentId,
                        number = ep.optInt("seriesNumber", i + 1),
                        title = ep.optString("name", "Episodio ${i + 1}"),
                        posterUrl = epImg,
                        description = ep.optString("description", "").ifBlank { ep.optString("desc", "") },
                        duration = ep.optString("duration", "")
                    )
                )
            }
        }
        val seasons = mutableListOf<SeasonItem>()
        val sArr = asset.optJSONArray("sameSeasonSeriesList")
        if (sArr != null) {
            for (i in 0 until sArr.length()) {
                val s = sArr.optJSONObject(i) ?: continue
                val sid = s.optString("contentId", "")
                if (sid.isNotBlank()) {
                    seasons.add(SeasonItem(s.optInt("seasonNumber", i + 1), sid))
                }
            }
        }
        val isSeries = programType == "teleplay" || programType == "series" || episodes.size > 1
        return MediaDetail(
            contentId = contentId,
            title = asset.optString("name", "").ifBlank { asset.optString("title", "Sin título") },
            posterUrl = poster,
            backdropUrl = backdrop,
            description = asset.optString("description", "").ifBlank { asset.optString("synopsis", "") },
            score = asset.optString("score", ""),
            year = asset.optString("releaseTime", "").ifBlank { asset.optString("releaseDate", "") }.take(4),
            duration = asset.optString("duration", ""),
            genres = asset.optString("tags", ""),
            cast = asset.optString("actorDisplay", "").ifBlank { asset.optString("actors", "") },
            isSeries = isSeries,
            episodes = episodes,
            seasons = seasons,
            source = "magis"
        )
    }

    private suspend fun fetchItemData(contentId: String, type: String): JSONObject {
        val payload = JSONObject().apply {
            put("contentId", contentId)
            put("type", type)
            put("sortType", "0")
            put("language", "en")
            put("macAddr", "02:00:00:00:00:00")
        }
        return callWithSession("v4/getItemData", payload)
    }

    private suspend fun getSlbInfo(forceRefresh: Boolean = false): JSONObject {
        val now = System.currentTimeMillis()
        val cached = cachedSlb
        if (!forceRefresh && cached != null && (now - cachedSlbAt) < SLB_CACHE_TTL_MS) {
            return cached
        }
        val payload = JSONObject().apply {
            put("hasPay", "0")
            put("userIdentity", "1")
            put("type", "merge")
            put("appVer", "49920")
            put("lang", "es")
            put("encMediaSupported", 1)
            put("liveCodeList", JSONArray().put("masnew_live"))
            put("appParams", "")
            put("reserve1", FIXED_RESERVE1)
            put("pipFlag", "0")
        }
        val fresh = try {
            callWithSession("v15/getSlbInfo", payload)
        } catch (_: Exception) {
            callWithSession("v14/getSlbInfo", payload)
        }
        cachedSlb = fresh
        cachedSlbAt = System.currentTimeMillis()
        return fresh
    }

    private fun bareHost(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("https://")) s = s.removePrefix("https://")
        if (s.startsWith("http://")) s = s.removePrefix("http://")
        val slash = s.indexOf('/')
        return if (slash >= 0) s.substring(0, slash) else s
    }

    suspend fun resolveVod(contentId: String, seriesContentId: String = "", title: String = ""): ResolvedStream = coroutineScope {
        val payload = JSONObject().apply {
            put("contentId", contentId)
            put("seriesContentId", seriesContentId)
            put("startTime", 0)
            put("type", "1")
            put("columnId", 0)
            put("authType", "")
        }
        // Fetch play metadata and SLB CDN hosts in parallel (SLB is 0ms when cached)
        val vodDeferred = async { callWithSession("v10/startPlayVOD", payload) }
        val slbDeferred = async { getSlbInfo() }
        val vodRes = vodDeferred.await()
        val slb = slbDeferred.await()
        val epList = vodRes.optJSONArray("episodeList") ?: throw Exception("Sin pistas VOD disponibles")
        val firstEp = epList.optJSONObject(0) ?: throw Exception("Episodio vacío")

        // Collect subtitles
        val subtitles = mutableListOf<SubtitleTrack>()
        val subList = firstEp.optJSONArray("subtitleList")
        if (subList != null) {
            for (i in 0 until subList.length()) {
                val s = subList.optJSONObject(i) ?: continue
                val lang = s.optString("language", "es")
                val files = s.optJSONArray("file") ?: continue
                for (j in 0 until files.length()) {
                    val f = files.optJSONObject(j) ?: continue
                    val u = f.optString("url", "")
                    if (u.isNotBlank()) {
                        subtitles.add(SubtitleTrack(lang, f.optString("fileType", "srt"), u))
                    }
                }
            }
        }

        // Pick best track (prefer 1080p MP4/TS)
        val tracks = mutableListOf<JSONObject>()
        val totalList = firstEp.optJSONArray("totalMovieList")
        if (totalList != null) {
            for (i in 0 until totalList.length()) {
                val movies = totalList.optJSONObject(i)?.optJSONArray("movieList") ?: continue
                for (j in 0 until movies.length()) {
                    movies.optJSONObject(j)?.let { tracks.add(it) }
                }
            }
        }
        val bestTrack = tracks.firstOrNull { it.optString("videoFormat", "").equals("mp4", true) }
            ?: tracks.firstOrNull()
            ?: throw Exception("No se encontraron flujos de video")

        val trackId = bestTrack.optString("contentId", "")
        val fmt = bestTrack.optString("videoFormat", "mp4").lowercase().ifBlank { "mp4" }
        val license = bestTrack.optJSONArray("licenseList")?.optJSONObject(0)?.optString("license", "").orEmpty()

        val cdnList = slb.optJSONArray("cdn_list") ?: throw Exception("Sin CDNs VOD")
        var authUrl = ""
        val hosts = mutableListOf<String>()

        for (i in 0 until cdnList.length()) {
            val cdn = cdnList.optJSONObject(i) ?: continue
            if (!cdn.optString("tag", "").equals("vod", true)) continue
            val main = bareHost(cdn.optString("main_addr", ""))
            val spared = bareHost(cdn.optString("spared_addr", ""))
            if (main.isNotBlank()) hosts.add(main)
            if (spared.isNotBlank()) hosts.add(spared)
            if (authUrl.isBlank()) {
                val urls = cdn.optJSONArray("url_list")
                if (urls != null) {
                    for (j in 0 until urls.length()) {
                        val u = urls.optJSONObject(j) ?: continue
                        val st = u.optString("sign_type", "")
                        val tg = u.optString("tag", "")
                        val urlVal = u.optString("url", "")
                        if (tg == "free" && (st == "cfl" || urlVal.contains("sign_type=cfl"))) {
                            authUrl = urlVal
                            break
                        }
                    }
                    if (authUrl.isBlank()) {
                        for (j in 0 until urls.length()) {
                            val u = urls.optJSONObject(j) ?: continue
                            val urlVal = u.optString("url", "")
                            if (u.optString("tag", "") == "free" || urlVal.contains("tag=free")) {
                                authUrl = urlVal
                                break
                            }
                        }
                    }
                }
            }
        }

        if (hosts.isEmpty()) throw Exception("Sin host CDN VOD")
        // Prioritize the fastest CDN host observed in this session
        val fastHost = preferredVodHost
        val orderedHosts = if (fastHost.isNotBlank() && hosts.contains(fastHost)) {
            listOf(fastHost) + hosts.filter { it != fastHost }.distinct()
        } else {
            hosts.distinct()
        }
        val primaryUrl = "https://${orderedHosts.first()}/vod/${trackId}_media.$fmt"
        val backups = orderedHosts.drop(1).map { "https://$it/vod/${trackId}_media.$fmt" }

        val headers = linkedMapOf(
            "Content-Auth" to authUrl,
            "Content-License" to license,
            "User-Agent" to "Ranger/4.9.4-17294ac0",
            "App" to "com.android.msandroid",
            "App-Version" to "49920",
            "Accept-Encoding" to "identity"
        )

        ResolvedStream(
            title = title.ifBlank { vodRes.optString("name", "Video") },
            url = primaryUrl,
            backupUrls = backups,
            headers = headers,
            isLive = false,
            isHls = fmt == "m3u8",
            mimeType = if (fmt == "ts") "video/mp2t" else "video/mp4",
            subtitles = subtitles
        )
    }

    suspend fun getLiveCategories(): List<LiveCategory> {
        val payload = JSONObject().apply {
            put("columnCode", "masnew_live")
            put("pageNum", 1)
            put("pageSize", 200)
            put("version", "")
        }
        val res = callWithSession("getNextColumns", payload)
        val recList = res.optJSONArray("recommendList") ?: return emptyList()
        val out = mutableListOf<LiveCategory>()
        for (i in 0 until recList.length()) {
            val c = recList.optJSONObject(i) ?: continue
            val id = c.optString("columnId", "").ifBlank { c.optString("code", "") }
            val name = c.optString("name", "").ifBlank { c.optString("title", c.optString("alias", "")) }
            if (id.isNotBlank() && name.isNotBlank()) {
                out.add(LiveCategory(id, name))
            }
        }
        return out
    }

    suspend fun getLiveChannels(columnId: String, pageNum: Int = 1, pageSize: Int = 120): List<LiveChannel> {
        val colNumeric = columnId.toIntOrNull() ?: 76182
        val payload = JSONObject().apply {
            put("columnId", colNumeric)
            put("dataVersion", "")
            put("pageSize", pageSize)
            put("pageNum", pageNum)
            put("expireTimeStr", "")
        }
        val res = callWithSession("v6/getLiveData", payload)
        val arr = res.optJSONArray("channelList") ?: return emptyList()
        val out = mutableListOf<LiveChannel>()
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val ch = arr.optJSONObject(i) ?: continue
            val code = ch.optString("channelCode", "")
            if (code.isBlank() || !seen.add(code)) continue
            var logo = ch.optString("posterUrl", "")
            if (logo.isBlank()) {
                logo = ch.optJSONArray("posterList")?.optJSONObject(0)?.optString("fileUrl", "").orEmpty()
            }
            out.add(
                LiveChannel(
                    channelCode = code,
                    channelNumber = ch.optInt("channelNumber", out.size + 1),
                    name = ch.optString("name", "").ifBlank { ch.optString("alias", "Canal ${out.size + 1}") },
                    logoUrl = logo,
                    isUhd = ch.optString("quality", "") == "3"
                )
            )
        }
        return out
    }

    suspend fun resolveLive(channelCode: String, channelName: String = ""): ResolvedStream {
        val attempts = listOf(
            JSONObject().apply { put("channelCode", channelCode); put("type", "1") },
            JSONObject().apply { put("channelCode", channelCode); put("columnId", "76182"); put("type", "1") },
            JSONObject().apply { put("channelCode", channelCode); put("columnId", 0); put("type", "1") }
        )
        var liveRes: JSONObject? = null
        var lastErr: Exception? = null
        for (p in attempts) {
            try {
                liveRes = callWithSession("v4/startPlayLive", p)
                if (liveRes.optJSONArray("liveAddressList")?.length() ?: 0 > 0) break
            } catch (e: Exception) {
                lastErr = e
            }
        }
        val addr = liveRes?.optJSONArray("liveAddressList")?.optJSONObject(0)
            ?: throw (lastErr ?: Exception("Canal no disponible"))

        val playCode = addr.optString("playCode", "").ifBlank { channelCode }
        val license = addr.optString("license", "")

        val slb = getSlbInfo()
        val cdnList = slb.optJSONArray("cdn_list") ?: throw Exception("Sin CDNs Live")
        var authBase = ""
        val hosts = mutableListOf<String>()

        for (i in 0 until cdnList.length()) {
            val cdn = cdnList.optJSONObject(i) ?: continue
            if (!cdn.optString("tag", "").equals("live", true)) continue
            val main = bareHost(cdn.optString("main_addr", ""))
            val spared = bareHost(cdn.optString("spared_addr", ""))
            if (main.isNotBlank()) hosts.add(main)
            if (spared.isNotBlank()) hosts.add(spared)
            if (authBase.isBlank()) {
                val urls = cdn.optJSONArray("url_list")
                if (urls != null) {
                    for (j in 0 until urls.length()) {
                        val u = urls.optJSONObject(j) ?: continue
                        val urlVal = u.optString("url", "")
                        if (u.optString("sign_type", "") == "cfl" || urlVal.contains("token=")) {
                            authBase = urlVal
                            break
                        }
                    }
                }
            }
        }

        if (hosts.isEmpty()) throw Exception("Sin host CDN Live")
        val tokenMatch = Regex("token=([a-fA-F0-9]{16,64})").find(authBase)
        val tokenHex = tokenMatch?.groupValues?.getOrNull(1).orEmpty()
        val nowMs = System.currentTimeMillis()
        val signedAuth = if (tokenHex.isNotBlank()) {
            val sig = MagisCrypto.signO3(tokenHex, nowMs)
            "$authBase&sign2_method=sign_o3&instance=0&start_moment=$nowMs&sign2=$sig"
        } else {
            authBase
        }

        val primaryUrl = "http://${hosts.first()}/live/$playCode.m3u8"
        val backups = hosts.drop(1).map { "http://$it/live/$playCode.m3u8" }
        val headers = linkedMapOf(
            "Content-Auth" to signedAuth,
            "Content-License" to license,
            "User-Agent" to "Ranger/4.9.4-17294ac0",
            "App" to "com.android.msandroid",
            "App-Version" to "49902",
            "X-Buffer" to "0"
        )

        return ResolvedStream(
            title = channelName.ifBlank { addr.optString("name", channelCode) },
            url = primaryUrl,
            backupUrls = backups,
            headers = headers,
            isLive = true,
            isHls = true,
            mimeType = "application/x-mpegURL"
        )
    }
}

package com.xupertv.androidtv.data.sync

import com.xupertv.androidtv.data.jam.JamSessionManager
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CommunityTrendingItem(
    val id: String,
    val title: String,
    val posterUrl: String,
    val isSeries: Boolean,
    val source: String,
    val count: Int
)

/**
 * Anonymous community pulse backed by Firebase RTDB:
 * - Active user presence count (random ephemeral session ID, no personal data)
 * - Daily community top watched titles
 * - User requests & broken link reports
 */
class CommunityPulseManager {

    companion object {
        const val WHATSAPP_COMMUNITY_URL = "https://chat.whatsapp.com/CkEyhwsVqs6JLiNiMzD3nX"
        const val NU_DONATION_KEY = "@BPA301"
        private const val PRESENCE_TTL_MS = 120_000L
        private const val HEARTBEAT_INTERVAL_MS = 45_000L
    }

    private val client = XuperHttpClient.apiClient
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionId = UUID.randomUUID().toString().replace("-", "").take(12)
    private val baseUrl = JamSessionManager.DEFAULT_RTDB_URL.trimEnd('/')

    private var heartbeatJob: Job? = null

    private val _onlineCount = MutableStateFlow(0)
    val onlineCount: StateFlow<Int> = _onlineCount.asStateFlow()

    private val _trendingToday = MutableStateFlow<List<CommunityTrendingItem>>(emptyList())
    val trendingToday: StateFlow<List<CommunityTrendingItem>> = _trendingToday.asStateFlow()

    fun start(platform: String) {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = scope.launch {
            var tick = 0
            while (isActive) {
                runCatching {
                    sendPresenceHeartbeat(platform)
                    syncOnlineCountAndPrune()
                    if (tick % 3 == 0) {
                        refreshTrendingTodayInternal()
                    }
                }
                tick++
                delay(HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        scope.launch {
            runCatching {
                val req = Request.Builder()
                    .url("$baseUrl/presence/$sessionId.json")
                    .delete()
                    .build()
                client.newCall(req).execute().close()
            }
        }
    }

    fun refreshTrendingToday() {
        scope.launch {
            runCatching { refreshTrendingTodayInternal() }
        }
    }

    fun recordPlay(
        id: String,
        title: String,
        posterUrl: String,
        isSeries: Boolean,
        source: String
    ) {
        if (id.isBlank() || title.isBlank()) return
        scope.launch {
            runCatching {
                val day = todayKey()
                val safeKey = id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(56)
                val url = "$baseUrl/trending_today/$day/$safeKey.json"
                var currentCount = 0
                client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && raw.isNotBlank() && raw != "null") {
                        currentCount = JSONObject(raw).optInt("count", 0)
                    }
                }
                val payload = JSONObject().apply {
                    put("id", id)
                    put("title", title)
                    put("posterUrl", posterUrl)
                    put("isSeries", isSeries)
                    put("source", source)
                    put("count", currentCount + 1)
                    put("updatedAt", System.currentTimeMillis())
                }.toString()
                val putReq = Request.Builder()
                    .url(url)
                    .put(payload.toRequestBody(jsonMedia))
                    .build()
                client.newCall(putReq).execute().close()
                refreshTrendingTodayInternal()
            }
        }
    }

    suspend fun submitRequest(
        type: String,
        title: String,
        note: String,
        platform: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTitle = title.trim().take(120)
            val cleanNote = note.trim().take(300)
            require(cleanTitle.isNotBlank()) { "Escribe un título" }
            val key = "${System.currentTimeMillis()}_${sessionId.take(4)}"
            val payload = JSONObject().apply {
                put("type", type)
                put("title", cleanTitle)
                put("note", cleanNote)
                put("platform", platform)
                put("createdAt", System.currentTimeMillis())
            }.toString()
            val req = Request.Builder()
                .url("$baseUrl/requests/$key.json")
                .put(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
        }
    }

    private fun sendPresenceHeartbeat(platform: String) {
        val payload = JSONObject().apply {
            put("ts", System.currentTimeMillis())
            put("p", platform)
        }.toString()
        val req = Request.Builder()
            .url("$baseUrl/presence/$sessionId.json")
            .put(payload.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().close()
    }

    private fun syncOnlineCountAndPrune() {
        val now = System.currentTimeMillis()
        val req = Request.Builder().url("$baseUrl/presence.json").get().build()
        val staleKeys = mutableListOf<String>()
        var active = 0
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful || raw.isBlank() || raw == "null") return
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val node = obj.optJSONObject(key)
                val ts = node?.optLong("ts", 0L) ?: 0L
                if (now - ts <= PRESENCE_TTL_MS) {
                    active++
                } else if (staleKeys.size < 10) {
                    staleKeys += key
                }
            }
        }
        _onlineCount.value = maxOf(active, 1)
        staleKeys.forEach { staleKey ->
            runCatching {
                val del = Request.Builder().url("$baseUrl/presence/$staleKey.json").delete().build()
                client.newCall(del).execute().close()
            }
        }
    }

    private fun refreshTrendingTodayInternal() {
        val day = todayKey()
        val req = Request.Builder().url("$baseUrl/trending_today/$day.json").get().build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful || raw.isBlank() || raw == "null") {
                _trendingToday.value = emptyList()
                return
            }
            val obj = JSONObject(raw)
            val list = mutableListOf<CommunityTrendingItem>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val node = obj.optJSONObject(k) ?: continue
                val id = node.optString("id")
                val title = node.optString("title")
                if (id.isNotBlank() && title.isNotBlank()) {
                    list += CommunityTrendingItem(
                        id = id,
                        title = title,
                        posterUrl = node.optString("posterUrl"),
                        isSeries = node.optBoolean("isSeries", false),
                        source = node.optString("source", "magis"),
                        count = node.optInt("count", 1)
                    )
                }
            }
            _trendingToday.value = list.sortedByDescending { it.count }.take(10)
        }
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}

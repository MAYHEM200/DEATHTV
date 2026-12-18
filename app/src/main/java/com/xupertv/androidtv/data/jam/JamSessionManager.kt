package com.xupertv.androidtv.data.jam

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
import java.util.UUID
import kotlin.random.Random

data class JamChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val isReaction: Boolean = false,
    val timestamp: Long = 0L
)

data class JamRoomState(
    val code: String,
    val hostId: String,
    val hostName: String,
    val isHost: Boolean,
    val contentId: String,
    val title: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val isSeries: Boolean = false,
    val source: String = "magis",
    val episodeContentId: String = "",
    val seasonNumber: Int = 1,
    val episodeNumber: Int = 0,
    val episodeTitle: String = "",
    val streamUrl: String = "",
    val isHls: Boolean = false,
    val isPlaying: Boolean = true,
    val positionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val updatedAt: Long = System.currentTimeMillis(),
    val memberCount: Int = 1,
    val isPublic: Boolean = false,
    val messages: List<JamChatMessage> = emptyList()
)

class JamSessionManager {

    companion object {
        const val DEFAULT_RTDB_URL = "https://jam-death-tv-default-rtdb.firebaseio.com"
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val ROOM_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
    }

    private val client = XuperHttpClient.apiClient
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val deviceId: String = UUID.randomUUID().toString().take(10)

    private val _roomState = MutableStateFlow<JamRoomState?>(null)
    val roomState: StateFlow<JamRoomState?> = _roomState.asStateFlow()

    private var pollJob: Job? = null
    private var activeCode: String? = null
    private var activeUserName: String = "Usuario"
    private var isLocalHost: Boolean = false
    private var lastHeartbeatMs: Long = 0L

    private fun generateRoomCode(): String {
        return buildString(6) {
            repeat(6) { append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)]) }
        }
    }

    suspend fun createRoom(
        hostName: String,
        contentId: String,
        title: String,
        posterUrl: String,
        backdropUrl: String,
        isSeries: Boolean,
        source: String,
        episodeContentId: String = "",
        seasonNumber: Int = 1,
        episodeNumber: Int = 0,
        episodeTitle: String = "",
        streamUrl: String = "",
        isHls: Boolean = false,
        startPositionMs: Long = 0L,
        isPublic: Boolean = false
    ): Result<JamRoomState> = withContext(Dispatchers.IO) {
        try {
            leaveRoom()
            val code = generateRoomCode()
            val now = System.currentTimeMillis()
            val payload = JSONObject().apply {
                put("code", code)
                put("hostId", deviceId)
                put("hostName", hostName)
                put("contentId", contentId)
                put("title", title)
                put("posterUrl", posterUrl)
                put("backdropUrl", backdropUrl)
                put("isSeries", isSeries)
                put("source", source)
                put("episodeContentId", episodeContentId)
                put("seasonNumber", seasonNumber)
                put("episodeNumber", episodeNumber)
                put("episodeTitle", episodeTitle)
                put("streamUrl", streamUrl)
                put("isHls", isHls)
                put("isPlaying", true)
                put("positionMs", startPositionMs)
                put("playbackSpeed", 1.0)
                put("updatedAt", now)
                put("isPublic", isPublic)
                put("members", JSONObject().apply {
                    put(deviceId, JSONObject().put("name", hostName).put("lastSeen", now))
                })
            }.toString()

            val req = Request.Builder()
                .url("$DEFAULT_RTDB_URL/rooms/$code.json")
                .put(payload.toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("Firebase HTTP ${resp.code}"))
                }
            }

            val state = JamRoomState(
                code = code,
                hostId = deviceId,
                hostName = hostName,
                isHost = true,
                contentId = contentId,
                title = title,
                posterUrl = posterUrl,
                backdropUrl = backdropUrl,
                isSeries = isSeries,
                source = source,
                episodeContentId = episodeContentId,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                episodeTitle = episodeTitle,
                isPlaying = true,
                positionMs = startPositionMs,
                playbackSpeed = 1.0f,
                updatedAt = now,
                memberCount = 1,
                isPublic = isPublic
            )
            activeCode = code
            activeUserName = hostName
            isLocalHost = true
            _roomState.value = state
            startPolling(code)
            pruneExpiredRoomsAsync()
            Result.success(state)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, userName: String): Result<JamRoomState> = withContext(Dispatchers.IO) {
        val code = rawCode.trim().uppercase().replace("-", "").replace(" ", "")
        if (code.length < 4) return@withContext Result.failure(Exception("Código de sala inválido"))
        try {
            leaveRoom()
            val fetched = fetchRoomSnapshot(code, localHost = false)
                ?: return@withContext Result.failure(Exception("Sala $code no encontrada o cerrada"))

            // Register presence
            val now = System.currentTimeMillis()
            val memberBody = JSONObject().put("name", userName).put("lastSeen", now).toString()
            val putMember = Request.Builder()
                .url("$DEFAULT_RTDB_URL/rooms/$code/members/$deviceId.json")
                .put(memberBody.toRequestBody(jsonMedia))
                .build()
            runCatching { client.newCall(putMember).execute().close() }

            activeCode = code
            activeUserName = userName
            isLocalHost = fetched.hostId == deviceId
            val joined = fetched.copy(isHost = isLocalHost)
            _roomState.value = joined
            startPolling(code)
            sendChatMessage(userName, "se unió a la sala 🎉", isReaction = false)
            Result.success(joined)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun pushHostPlaybackState(
        isPlaying: Boolean,
        positionMs: Long,
        playbackSpeed: Float = 1.0f,
        force: Boolean = false
    ) {
        val code = activeCode ?: return
        if (!isLocalHost) return
        val now = System.currentTimeMillis()
        if (!force && now - lastHeartbeatMs < 2_200L) return
        lastHeartbeatMs = now

        scope.launch {
            try {
                val patch = JSONObject().apply {
                    put("isPlaying", isPlaying)
                    put("positionMs", positionMs.coerceAtLeast(0L))
                    put("playbackSpeed", playbackSpeed.toDouble())
                    put("updatedAt", System.currentTimeMillis())
                }.toString()
                val req = Request.Builder()
                    .url("$DEFAULT_RTDB_URL/rooms/$code.json")
                    .patch(patch.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun pushHostEpisodeChange(
        episodeContentId: String,
        seasonNumber: Int,
        episodeNumber: Int,
        episodeTitle: String
    ) {
        val code = activeCode ?: return
        if (!isLocalHost) return
        scope.launch {
            try {
                val patch = JSONObject().apply {
                    put("episodeContentId", episodeContentId)
                    put("seasonNumber", seasonNumber)
                    put("episodeNumber", episodeNumber)
                    put("episodeTitle", episodeTitle)
                    put("positionMs", 0L)
                    put("isPlaying", true)
                    put("updatedAt", System.currentTimeMillis())
                }.toString()
                val req = Request.Builder()
                    .url("$DEFAULT_RTDB_URL/rooms/$code.json")
                    .patch(patch.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun sendChatMessage(sender: String, text: String, isReaction: Boolean = false) {
        val code = activeCode ?: return
        val clean = text.trim()
        if (clean.isBlank()) return
        scope.launch {
            try {
                val msg = JSONObject().apply {
                    put("sender", sender)
                    put("text", clean)
                    put("isReaction", isReaction)
                    put("ts", System.currentTimeMillis())
                }.toString()
                val req = Request.Builder()
                    .url("$DEFAULT_RTDB_URL/rooms/$code/chat.json")
                    .post(msg.toRequestBody(jsonMedia))
                    .build()
                client.newCall(req).execute().close()
            } catch (_: Exception) {}
        }
    }

    fun leaveRoom() {
        pollJob?.cancel()
        pollJob = null
        val code = activeCode
        val wasHost = isLocalHost
        activeCode = null
        isLocalHost = false
        _roomState.value = null
        if (code != null) {
            scope.launch {
                runCatching {
                    val del = Request.Builder()
                        .url("$DEFAULT_RTDB_URL/rooms/$code/members/$deviceId.json")
                        .delete()
                        .build()
                    client.newCall(del).execute().close()

                    // If host left or no members remain, delete the room node cleanly
                    val checkReq = Request.Builder()
                        .url("$DEFAULT_RTDB_URL/rooms/$code/members.json?shallow=true")
                        .get()
                        .build()
                    val empty = client.newCall(checkReq).execute().use { resp ->
                        val body = resp.body?.string()?.trim().orEmpty()
                        body.isBlank() || body == "null" || body == "{}"
                    }
                    if (wasHost && empty) {
                        client.newCall(
                            Request.Builder().url("$DEFAULT_RTDB_URL/rooms/$code.json").delete().build()
                        ).execute().close()
                    }
                }
            }
        }
    }

    private fun pruneExpiredRoomsAsync() {
        scope.launch {
            runCatching {
                val cutoff = System.currentTimeMillis() - ROOM_TTL_MS
                val keysReq = Request.Builder()
                    .url("$DEFAULT_RTDB_URL/rooms.json?shallow=true")
                    .get()
                    .build()
                val roomKeys = client.newCall(keysReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching
                    val raw = resp.body?.string()?.trim().orEmpty()
                    if (raw.isBlank() || raw == "null") return@runCatching
                    val obj = JSONObject(raw)
                    obj.keys().asSequence().take(20).toList()
                }
                for (rk in roomKeys) {
                    val tsReq = Request.Builder()
                        .url("$DEFAULT_RTDB_URL/rooms/$rk/updatedAt.json")
                        .get()
                        .build()
                    val updatedAt = client.newCall(tsReq).execute().use { r ->
                        r.body?.string()?.trim()?.toLongOrNull() ?: 0L
                    }
                    if (updatedAt in 1 until cutoff || updatedAt == 0L) {
                        client.newCall(
                            Request.Builder().url("$DEFAULT_RTDB_URL/rooms/$rk.json").delete().build()
                        ).execute().close()
                    }
                }
            }
        }
    }

    private fun startPolling(code: String) {
        pollJob?.cancel()
        pollJob = scope.launch {
            var tick = 0
            while (isActive && activeCode == code) {
                try {
                    val snapshot = fetchRoomSnapshot(code, localHost = isLocalHost)
                    if (snapshot != null) {
                        _roomState.value = snapshot
                    }
                    // Update member presence every ~10 seconds
                    if (tick % 8 == 0) {
                        val memberBody = JSONObject()
                            .put("name", activeUserName)
                            .put("lastSeen", System.currentTimeMillis())
                            .toString()
                        val putMember = Request.Builder()
                            .url("$DEFAULT_RTDB_URL/rooms/$code/members/$deviceId.json")
                            .put(memberBody.toRequestBody(jsonMedia))
                            .build()
                        runCatching { client.newCall(putMember).execute().close() }
                    }
                    tick++
                } catch (_: Exception) {}
                delay(1_250L)
            }
        }
    }

    private fun fetchRoomSnapshot(code: String, localHost: Boolean): JamRoomState? {
        val req = Request.Builder()
            .url("$DEFAULT_RTDB_URL/rooms/$code.json")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string()?.trim().orEmpty()
            if (body.isBlank() || body == "null") return null
            val o = JSONObject(body)
            val cid = o.optString("contentId", "")
            if (cid.isBlank()) return null

            // Active members seen in last 35s
            val now = System.currentTimeMillis()
            var activeMembers = 0
            val mObj = o.optJSONObject("members")
            if (mObj != null) {
                val keys = mObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val lastSeen = mObj.optJSONObject(k)?.optLong("lastSeen", 0L) ?: 0L
                    if (now - lastSeen <= 35_000L) activeMembers++
                }
            }

            // Parse last 30 chat messages
            val msgs = mutableListOf<JamChatMessage>()
            val cObj = o.optJSONObject("chat")
            if (cObj != null) {
                val keys = cObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val co = cObj.optJSONObject(k) ?: continue
                    msgs.add(
                        JamChatMessage(
                            id = k,
                            sender = co.optString("sender", "Amigo"),
                            text = co.optString("text", ""),
                            isReaction = co.optBoolean("isReaction", false),
                            timestamp = co.optLong("ts", 0L)
                        )
                    )
                }
            }

            return JamRoomState(
                code = o.optString("code", code),
                hostId = o.optString("hostId", ""),
                hostName = o.optString("hostName", "Host"),
                isHost = localHost,
                contentId = cid,
                title = o.optString("title", "DEATH TV Jam"),
                posterUrl = o.optString("posterUrl", ""),
                backdropUrl = o.optString("backdropUrl", ""),
                isSeries = o.optBoolean("isSeries", false),
                source = o.optString("source", "magis"),
                episodeContentId = o.optString("episodeContentId", ""),
                seasonNumber = o.optInt("seasonNumber", 1),
                episodeNumber = o.optInt("episodeNumber", 0),
                episodeTitle = o.optString("episodeTitle", ""),
                streamUrl = o.optString("streamUrl", ""),
                isHls = o.optBoolean("isHls", false),
                isPlaying = o.optBoolean("isPlaying", true),
                positionMs = o.optLong("positionMs", 0L),
                playbackSpeed = o.optDouble("playbackSpeed", 1.0).toFloat(),
                updatedAt = o.optLong("updatedAt", now),
                memberCount = activeMembers.coerceAtLeast(1),
                isPublic = o.optBoolean("isPublic", false),
                messages = msgs.sortedBy { it.timestamp }.takeLast(30)
            )
        }
    }

    suspend fun fetchPublicRooms(): List<JamRoomState> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$DEFAULT_RTDB_URL/rooms.json?shallow=true")
                .get()
                .build()
            val codes = client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || raw.isBlank() || raw == "null") return@use emptyList<String>()
                JSONObject(raw).keys().asSequence().toList().take(25)
            }
            val now = System.currentTimeMillis()
            codes.mapNotNull { code ->
                runCatching { fetchRoomSnapshot(code, localHost = false) }.getOrNull()
            }.filter { room ->
                room.isPublic && (now - room.updatedAt) <= ROOM_TTL_MS
            }.sortedByDescending { it.memberCount }
        }.getOrDefault(emptyList())
    }
}

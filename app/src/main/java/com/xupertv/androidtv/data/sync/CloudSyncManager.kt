package com.xupertv.androidtv.data.sync

import com.xupertv.androidtv.data.jam.JamSessionManager
import com.xupertv.androidtv.data.network.XuperHttpClient
import com.xupertv.androidtv.data.profile.CloudSyncConfig
import com.xupertv.androidtv.data.profile.ProfileStore
import java.security.MessageDigest
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean

data class SyncResult(
    val success: Boolean,
    val message: String,
    val gistId: String = ""
)

class CloudSyncManager(private val profileStore: ProfileStore) {

    private val client = XuperHttpClient.apiClient
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val lanServerRunning = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null

    /**
     * Bidirectional Cloud Sync via Private GitHub Gist.
     * - Pulls remote Gist if gistId is configured and merges newer watch progress/favorites/ratings.
     * - Pushes merged snapshot back (or creates a new secret Gist if gistId is empty).
     */
    suspend fun syncWithCloud(config: CloudSyncConfig): SyncResult = withContext(Dispatchers.IO) {
        val token = config.githubToken.trim()
        if (token.isBlank()) {
            return@withContext SyncResult(false, "Configura tu Token de GitHub para activar Nube.")
        }
        try {
            var gistId = config.gistId.trim()
            var pulledProfiles = 0

            // 1. Pull & Merge if Gist already exists
            if (gistId.isNotBlank()) {
                val getReq = Request.Builder()
                    .url("https://api.github.com/gists/$gistId")
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "application/vnd.github+json")
                    .get()
                    .build()
                client.newCall(getReq).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val files = JSONObject(body).optJSONObject("files")
                        val content = files?.optJSONObject("death_tv_sync.json")?.optString("content", "").orEmpty()
                        if (content.isNotBlank()) {
                            pulledProfiles = profileStore.mergeFromRemoteJson(content)
                        }
                    } else if (resp.code == 404) {
                        gistId = ""
                    } else {
                        return@withContext SyncResult(false, "Error leyendo Nube (HTTP ${resp.code}). Verifica tu Token.")
                    }
                }
            }

            // 2. Push merged snapshot to Gist (PATCH existing or POST new secret Gist)
            val payload = JSONObject().apply {
                put("description", "DEATH TV Cloud Sync (Perfiles, Progreso, Mi Lista)")
                put("public", false)
                put("files", JSONObject().apply {
                    put("death_tv_sync.json", JSONObject().apply {
                        put("content", profileStore.exportRawJson())
                    })
                })
            }.toString()

            val pushReq = if (gistId.isNotBlank()) {
                Request.Builder()
                    .url("https://api.github.com/gists/$gistId")
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "application/vnd.github+json")
                    .patch(payload.toRequestBody(jsonMedia))
                    .build()
            } else {
                Request.Builder()
                    .url("https://api.github.com/gists")
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "application/vnd.github+json")
                    .post(payload.toRequestBody(jsonMedia))
                    .build()
            }

            client.newCall(pushReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult(false, "Error subiendo a Nube (HTTP ${resp.code}).")
                }
                val respJson = JSONObject(resp.body?.string().orEmpty())
                val finalGistId = respJson.optString("id", gistId)
                profileStore.saveCloudSyncConfig(
                    config.copy(gistId = finalGistId, lastSyncedAt = System.currentTimeMillis())
                )
                val msg = if (pulledProfiles > 0) {
                    "Sincronizado con Nube ($pulledProfiles perfiles fusionados)"
                } else {
                    "Nube actualizada • ID: ${finalGistId.take(10)}..."
                }
                SyncResult(true, msg, finalGistId)
            }
        } catch (e: Exception) {
            SyncResult(false, "Sin conexión a Nube: ${e.message ?: "error de red"}")
        }
    }

    /**
     * Starts a lightweight HTTP server on local Wi-Fi (port 8765) so another TV/Phone
     * on the same network can sync bidirectionally without any cloud account.
     */
    fun startLanSyncServer(port: Int = 8765): String? {
        if (lanServerRunning.get()) return getLocalIpAddress()?.let { "$it:$port" }
        val ip = getLocalIpAddress() ?: return null
        lanServerRunning.set(true)
        Thread {
            try {
                val ss = ServerSocket(port)
                serverSocket = ss
                while (lanServerRunning.get() && !ss.isClosed) {
                    val sock = try { ss.accept() } catch (_: Exception) { break }
                    Thread {
                        try {
                            sock.soTimeout = 6000
                            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                            val reqLine = reader.readLine().orEmpty()
                            var contentLength = 0
                            var line: String?
                            while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {
                                if (line!!.startsWith("Content-Length:", ignoreCase = true)) {
                                    contentLength = line!!.substringAfter(":").trim().toIntOrNull() ?: 0
                                }
                            }
                            if (reqLine.startsWith("POST") && contentLength > 0) {
                                val buf = CharArray(contentLength)
                                var read = 0
                                while (read < contentLength) {
                                    val n = reader.read(buf, read, contentLength - read)
                                    if (n <= 0) break
                                    read += n
                                }
                                val body = String(buf, 0, read)
                                if (body.isNotBlank()) {
                                    runCatching { profileStore.mergeFromRemoteJson(body) }
                                }
                            }
                            val respBody = profileStore.exportRawJson().toByteArray(Charsets.UTF_8)
                            val out = sock.getOutputStream()
                            val header = "HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${respBody.size}\r\nConnection: close\r\n\r\n"
                            out.write(header.toByteArray(Charsets.UTF_8))
                            out.write(respBody)
                            out.flush()
                        } catch (_: Exception) {
                        } finally {
                            runCatching { sock.close() }
                        }
                    }.start()
                }
            } catch (_: Exception) {
            } finally {
                lanServerRunning.set(false)
            }
        }.start()
        return "$ip:$port"
    }

    fun stopLanSyncServer() {
        lanServerRunning.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    /**
     * Bidirectional Wi-Fi LAN Sync with another DEATH TV device (e.g. "192.168.1.15" or "192.168.1.15:8765").
     */
    suspend fun syncWithLanPeer(peerAddress: String): SyncResult = withContext(Dispatchers.IO) {
        val clean = peerAddress.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        if (clean.isBlank()) return@withContext SyncResult(false, "Ingresa la IP del otro dispositivo (ej. 192.168.1.15)")
        val hostPort = if (clean.contains(":")) clean else "$clean:8765"
        try {
            val req = Request.Builder()
                .url("http://$hostPort/sync")
                .post(profileStore.exportRawJson().toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult(false, "No se pudo sincronizar con $hostPort (HTTP ${resp.code})")
                }
                val remoteJson = resp.body?.string().orEmpty()
                val merged = if (remoteJson.isNotBlank()) profileStore.mergeFromRemoteJson(remoteJson) else 0
                SyncResult(true, "Wi-Fi Sync exitoso con $hostPort ($merged perfiles fusionados)")
            }
        } catch (e: Exception) {
            SyncResult(false, "No se encontró DEATH TV en $hostPort (${e.message ?: "tiempo agotado"})")
        }
    }

    fun getLocalIpAddress(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress
                        if (!ip.isNullOrBlank()) return ip
                    }
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun sha256Hex(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun generateSyncCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return "DTV" + buildString(4) { repeat(4) { append(chars[Random.nextInt(chars.length)]) } }
    }

    /**
     * Firebase Realtime DB Cloud Sync using a short Code + 4-digit PIN (zero accounts required).
     * - If codeInput is blank, generates a new short code (e.g. DTV4829) and uploads all profiles.
     * - If codeInput is provided, verifies the PIN hash, merges remote profiles/favorites/history,
     *   and pushes the unified snapshot back to Firebase.
     */
    suspend fun syncWithFirebaseCode(codeInput: String, pinInput: String): SyncResult = withContext(Dispatchers.IO) {
        val pin = pinInput.trim()
        if (pin.length < 4) {
            return@withContext SyncResult(false, "Ingresa un PIN de al menos 4 dígitos para proteger tu nube.")
        }
        val cleanCode = codeInput.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
        val code = cleanCode.ifBlank { generateSyncCode() }
        val pinHash = sha256Hex("dtv_sync:$code:$pin")
        val url = "${JamSessionManager.DEFAULT_RTDB_URL}/cloud_sync/$code.json"

        try {
            var pulledProfiles = 0
            val getReq = Request.Builder().url(url).get().build()
            client.newCall(getReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult(false, "Error conectando con Firebase Nube (HTTP ${resp.code}).")
                }
                val body = resp.body?.string()?.trim().orEmpty()
                if (body.isNotBlank() && body != "null") {
                    val obj = JSONObject(body)
                    val remotePinHash = obj.optString("pinHash", "")
                    if (remotePinHash.isNotBlank() && remotePinHash != pinHash) {
                        return@withContext SyncResult(false, "PIN incorrecto para el código $code.")
                    }
                    val payload = obj.optString("payload", "")
                    if (payload.isNotBlank()) {
                        pulledProfiles = profileStore.mergeFromRemoteJson(payload)
                    }
                } else if (cleanCode.isNotBlank()) {
                    // New code chosen by user or not found yet — we will create it below on push
                }
            }

            val pushObj = JSONObject().apply {
                put("pinHash", pinHash)
                put("updatedAt", System.currentTimeMillis())
                put("payload", profileStore.exportRawJson())
            }.toString()

            val putReq = Request.Builder()
                .url(url)
                .put(pushObj.toRequestBody(jsonMedia))
                .build()
            client.newCall(putReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SyncResult(false, "No se pudo guardar en Firebase Nube (HTTP ${resp.code}).")
                }
            }

            val cur = profileStore.getCloudSyncConfig()
            profileStore.saveCloudSyncConfig(
                cur.copy(
                    firebaseSyncCode = code,
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
            val msg = if (pulledProfiles > 0) {
                "✓ Nube Firebase sincronizada ($code • $pulledProfiles perfiles fusionados)"
            } else {
                "✓ Nube Firebase activa • Tu código es: $code"
            }
            SyncResult(true, msg, gistId = code)
        } catch (e: Exception) {
            SyncResult(false, "Error de red en Firebase Nube: ${e.message ?: "desconocido"}")
        }
    }
}

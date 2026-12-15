package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Request

class TigreArgentinaClient {

    companion object {
        private const val TIGRE_URL =
            "https://raw.githubusercontent.com/compunilla/Tigre/refs/heads/main/lista.txt"
        private const val IPTV_ORG_AR_URL =
            "https://iptv-org.github.io/iptv/countries/ar.m3u"
        private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) XuperTigrePC/1.0"
        private const val DEFAULT_PLAY_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    }

    @Volatile
    private var cachedChannels: List<LiveChannel> = emptyList()
    @Volatile
    private var cachedAt: Long = 0L
    private val refreshMutex = Mutex()

    private fun downloadText(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .build()
        XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    suspend fun getArgentinaChannels(force: Boolean = false): List<LiveChannel> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && cachedChannels.isNotEmpty() && (now - cachedAt) < 15 * 60 * 1000L) {
            return@withContext cachedChannels
        }
        refreshMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            if (!force && cachedChannels.isNotEmpty() && (lockedNow - cachedAt) < 15 * 60 * 1000L) {
                return@withLock cachedChannels
            }

            val sources = mutableListOf<String>()
            try {
                val primary = downloadText("$TIGRE_URL?t=$lockedNow")
                if (primary.contains("#EXTINF", ignoreCase = true)) {
                    sources.add(primary)
                } else {
                    // lista.txt might contain sub-M3U URLs
                    primary.lines().map { it.trim() }.filter { it.startsWith("http") }.take(4).forEach { subUrl ->
                        try {
                            val sub = downloadText(subUrl)
                            if (sub.contains("#EXTINF", ignoreCase = true)) sources.add(sub)
                        } catch (_: Exception) {}
                    }
                }
            } catch (_: Exception) {}

            if (sources.isEmpty()) {
                try {
                    sources.add(downloadText(IPTV_ORG_AR_URL))
                } catch (_: Exception) {}
            }

            val parsed = sources.flatMap { parseM3u(it) }
                .distinctBy { it.streamUrl }
                .mapIndexed { index, ch -> ch.copy(channelNumber = index + 1) }

            if (parsed.isNotEmpty()) {
                cachedChannels = parsed
                cachedAt = lockedNow
            }
            parsed
        }
    }

    suspend fun fetchCustomM3u(url: String): List<LiveChannel> = withContext(Dispatchers.IO) {
        val content = downloadText(url)
        parseM3u(content)
            .distinctBy { it.streamUrl }
            .mapIndexed { idx, ch -> ch.copy(channelCode = "m3u_${url.hashCode()}_$idx", channelNumber = idx + 1) }
    }

    private fun parseM3u(content: String): List<LiveChannel> {
        val lines = content.lines()
        val out = mutableListOf<LiveChannel>()
        var currentName = ""
        var currentLogo = ""
        var currentGroup = "Argentina"
        val currentHeaders = linkedMapOf<String, String>()

        val logoRegex = Regex("""tvg-logo="([^"]*)"""")
        val groupRegex = Regex("""group-title="([^"]*)"""")

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    currentHeaders.clear()
                    currentLogo = logoRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
                    currentGroup = groupRegex.find(line)?.groupValues?.getOrNull(1).orEmpty().ifBlank { "Argentina" }
                    currentName = line.substringAfterLast(',').trim().ifBlank { "Canal" }
                }
                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    currentHeaders["User-Agent"] = line.substringAfter('=').trim()
                }
                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> {
                    currentHeaders["Referer"] = line.substringAfter('=').trim()
                }
                !line.startsWith("#") && line.startsWith("http", ignoreCase = true) -> {
                    val parts = line.split("|", limit = 2)
                    val cleanUrl = parts[0].trim()
                    val headers = LinkedHashMap(currentHeaders)
                    if (parts.size == 2) {
                        parts[1].split("&").forEach { kv ->
                            val idx = kv.indexOf('=')
                            if (idx > 0) {
                                headers[kv.substring(0, idx).trim()] = kv.substring(idx + 1).trim()
                            }
                        }
                    }
                    if (!headers.containsKey("User-Agent")) {
                        headers["User-Agent"] = DEFAULT_PLAY_UA
                    }
                    // Redirect known dead ESPN Premium IP to TvPlus
                    if (cleanUrl.contains("45.134.141.161")) {
                        out.add(
                            LiveChannel(
                                channelCode = "tvplus:espnpremiumlat",
                                channelNumber = out.size + 1,
                                name = currentName,
                                logoUrl = currentLogo,
                                categoryName = currentGroup
                            )
                        )
                    } else {
                        out.add(
                            LiveChannel(
                                channelCode = "ar_${out.size + 1}",
                                channelNumber = out.size + 1,
                                name = currentName,
                                logoUrl = currentLogo,
                                streamUrl = cleanUrl,
                                headers = headers,
                                categoryName = currentGroup
                            )
                        )
                    }
                }
            }
        }
        return out
    }
}

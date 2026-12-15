package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

class TvPlusClient {

    companion object {
        private val BRIDGES = listOf("live", "live2", "live3", "live4")
        private const val UA = "Mozilla/5.0"

        val CHANNELS: List<LiveChannel> = listOf(
            LiveChannel("tvplus:espnpremiumlat", 1, "ESPN Premium Argentina", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:tntsportsar", 2, "TNT Sports Argentina", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:tycsports", 3, "TyC Sports", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn", 4, "ESPN", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn2", 5, "ESPN 2", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn3", 6, "ESPN 3", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn4", 7, "ESPN 4", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:foxsports", 8, "Fox Sports", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:foxsports2", 9, "Fox Sports 2", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:foxsports3", 10, "Fox Sports 3", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:dsports", 11, "DSports", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:dsports2", 12, "DSports 2", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:dsportsplus", 13, "DSports+", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:tudn", 14, "TUDN", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:goltv", 15, "GolTV", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:winsportsplus", 16, "Win Sports+", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:daznlaliga", 17, "DAZN LaLiga", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:mlaliga", 18, "Movistar LaLiga", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:mcampeones", 19, "Movistar Liga de Campeones", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn5", 20, "ESPN 5", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn6", 21, "ESPN 6", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espn7", 22, "ESPN 7", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:foxsportsar", 23, "Fox Sports Argentina", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:tntsportscl", 24, "TNT Sports Chile", categoryName = "Deportes TvPlus"),
            LiveChannel("tvplus:espnmx", 25, "ESPN México", categoryName = "Deportes TvPlus")
        )
    }

    @Volatile
    private var bestBridge: String = "live"

    private fun decodeEscapes(raw: String): String {
        return raw
            .replace("\\/", "/")
            .replace("\\x2F", "/")
            .replace("\\x2f", "/")
            .replace("&amp;", "&")
    }

    private fun fetchText(url: String, referer: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", referer)
            .build()
        XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    suspend fun resolve(rawCode: String, title: String = ""): ResolvedStream = withContext(Dispatchers.IO) {
        val code = rawCode.removePrefix("tvplus:")
        val ordered = listOf(bestBridge) + BRIDGES.filter { it != bestBridge }
        val pageRef = "https://www.tvplusgratis.org/$code-en-vivo.php"
        val m3u8Regex = Regex("""https?://[^\s'"<>\\]+/playlist/[0-9]+/index\.m3u8\?token=[a-zA-Z0-9_-]+""")
        val streamPhpRegex = Regex("""https?://[^\s'"<>\\]+/stream\.php\?[^\s'"<>\\]+""")

        for (bridge in ordered) {
            try {
                val coreUrl = "https://www.tvplusgratis.org/$bridge/core.php?canal=$code"
                val coreHtml = decodeEscapes(fetchText(coreUrl, pageRef))

                val directM3u8 = m3u8Regex.find(coreHtml)?.value
                if (!directM3u8.isNullOrBlank()) {
                    bestBridge = bridge
                    return@withContext ResolvedStream(
                        title = title.ifBlank { code },
                        url = directM3u8,
                        headers = mapOf("Referer" to coreUrl, "User-Agent" to UA),
                        isLive = true,
                        isHls = true,
                        mimeType = "application/x-mpegURL"
                    )
                }

                val streamPhp = streamPhpRegex.find(coreHtml)?.value
                if (!streamPhp.isNullOrBlank()) {
                    val streamHtml = decodeEscapes(fetchText(streamPhp, coreUrl))
                    val m3u8 = m3u8Regex.find(streamHtml)?.value
                        ?: Regex("""https?://[^\s'"<>\\]+\.m3u8[^\s'"<>\\]*""").find(streamHtml)?.value
                    if (!m3u8.isNullOrBlank()) {
                        bestBridge = bridge
                        return@withContext ResolvedStream(
                            title = title.ifBlank { code },
                            url = m3u8,
                            headers = mapOf("Referer" to streamPhp, "User-Agent" to UA),
                            isLive = true,
                            isHls = true,
                            mimeType = "application/x-mpegURL"
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        throw Exception("Señal TvPlus no disponible para $code")
    }
}

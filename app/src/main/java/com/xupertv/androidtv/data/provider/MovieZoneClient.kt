package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.model.SeasonItem
import com.xupertv.androidtv.data.model.SubtitleTrack
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

class MovieZoneClient {

    companion object {
        private const val BASE_API = "https://lamovie.org/wp-api/v1"
        private const val IMG_BASE = "https://lamovie.org/wp-content/uploads"
        private const val CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
    }

    private fun resolveImg(path: String): String {
        val clean = path.trim()
        if (clean.isBlank()) return ""
        return if (clean.startsWith("http")) clean else "$IMG_BASE/${clean.trimStart('/')}"
    }

    private fun getString(url: String, referer: String? = null): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", CHROME_UA)
            .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
            .apply { if (!referer.isNullOrBlank()) header("Referer", referer) }
            .build()
        XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("MovieZone HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun parsePost(obj: JSONObject, postType: String): MediaItem? {
        val id = obj.optString("_id", "").ifBlank { obj.optString("id", "") }
        if (id.isBlank()) return null
        val isSeries = postType == "tvshows" || postType == "animes" || postType == "novels"
        val imgs = obj.optJSONObject("images")
        val poster = resolveImg(imgs?.optString("poster", "").orEmpty().ifBlank { obj.optString("poster", "") })
        val backdrop = resolveImg(imgs?.optString("backdrop", "").orEmpty())
        return MediaItem(
            contentId = "mz_${postType}_$id",
            title = obj.optString("title", "Sin título"),
            posterUrl = poster,
            backdropUrl = backdrop.ifBlank { poster },
            isSeries = isSeries,
            score = obj.optString("rating", ""),
            year = obj.optString("release_date", "").take(4),
            source = "moviezone"
        )
    }

    suspend fun browse(root: String = "movies", page: Int = 1): List<CatalogSection> = withContext(Dispatchers.IO) {
        if (root == "kids") {
            // Never mix adult movies into Kids: fetch specifically animation/kids queries
            val kidsQueries = listOf("Disney", "Pixar", "Minions", "Shrek", "Frozen")
            val kidsItems = mutableListOf<MediaItem>()
            val seen = HashSet<String>()
            for (q in kidsQueries) {
                try {
                    val encoded = URLEncoder.encode(q, "UTF-8")
                    val json = JSONObject(getString("$BASE_API/search?q=$encoded&postType=movies"))
                    val posts = json.optJSONObject("data")?.optJSONArray("posts") ?: continue
                    for (i in 0 until posts.length()) {
                        val parsed = posts.optJSONObject(i)?.let { parsePost(it, "movies") } ?: continue
                        if (seen.add(parsed.contentId)) kidsItems.add(parsed)
                    }
                } catch (_: Exception) {}
            }
            return@withContext if (kidsItems.isEmpty()) emptyList() else listOf(CatalogSection("Infantil y Animación", kidsItems))
        }
        val postType = when (root) {
            "series" -> "tvshows"
            "anime" -> "animes"
            else -> "movies"
        }
        val url = "$BASE_API/listing/movies?page=$page&orderBy=ID&order=desc&postType=$postType&postsPerPage=36"
        val json = JSONObject(getString(url))
        val posts = json.optJSONObject("data")?.optJSONArray("posts") ?: return@withContext emptyList()
        val items = mutableListOf<MediaItem>()
        for (i in 0 until posts.length()) {
            posts.optJSONObject(i)?.let { parsePost(it, postType) }?.let { items.add(it) }
        }
        if (items.isEmpty()) emptyList() else listOf(CatalogSection("Catálogo MovieZone", items))
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val out = mutableListOf<MediaItem>()
        for (pt in listOf("movies", "tvshows", "animes")) {
            try {
                val url = "$BASE_API/search?q=$encoded&postType=$pt"
                val json = JSONObject(getString(url))
                val posts = json.optJSONObject("data")?.optJSONArray("posts") ?: continue
                for (i in 0 until posts.length()) {
                    posts.optJSONObject(i)?.let { parsePost(it, pt) }?.let { out.add(it) }
                }
            } catch (_: Exception) {}
        }
        out
    }

    suspend fun rescueByTitle(
        rawTitle: String,
        isSeriesHint: Boolean,
        episodeNumber: Int = 1
    ): ResolvedStream? {
        val cleanTitle = rawTitle
            .replace(Regex("""\s*\(\d{4}\)\s*"""), " ")
            .replace(Regex("""\s+T\d+.*$"""), "")
            .trim()
        if (cleanTitle.isBlank()) return null

        val candidates = search(cleanTitle)
        if (candidates.isEmpty()) return null
        val preferred = candidates.firstOrNull { it.isSeries == isSeriesHint } ?: candidates.first()

        return try {
            if (preferred.isSeries) {
                val det = detail(preferred)
                val ep = det.episodes.firstOrNull { it.number == episodeNumber }
                    ?: det.episodes.firstOrNull()
                if (ep != null) {
                    resolve(ep.contentId, "$cleanTitle - E${ep.number}")
                } else {
                    resolve(preferred.contentId, cleanTitle)
                }
            } else {
                resolve(preferred.contentId, cleanTitle)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun detail(item: MediaItem, season: Int = 1): MediaDetail = withContext(Dispatchers.IO) {
        val rawId = item.contentId.substringAfterLast('_')
        val episodes = mutableListOf<EpisodeItem>()
        val seasons = mutableListOf<SeasonItem>()
        if (item.isSeries) {
            try {
                val url = "$BASE_API/single/episodes/list?_id=$rawId&season=$season&page=1&postsPerPage=100"
                val json = JSONObject(getString(url))
                val data = json.optJSONObject("data")
                val sArr = data?.optJSONArray("seasons")
                if (sArr != null) {
                    for (i in 0 until sArr.length()) {
                        val sNum = sArr.optInt(i, i + 1)
                        seasons.add(SeasonItem(sNum, "${item.contentId}_s$sNum"))
                    }
                }
                val posts = data?.optJSONArray("posts")
                if (posts != null) {
                    for (i in 0 until posts.length()) {
                        val ep = posts.optJSONObject(i) ?: continue
                        val epId = ep.optString("_id", "").ifBlank { ep.optString("id", "") }
                        if (epId.isBlank()) continue
                        episodes.add(
                            EpisodeItem(
                                contentId = "mz_ep_$epId",
                                seriesContentId = item.contentId,
                                number = ep.optInt("episode_number", i + 1),
                                title = ep.optString("title", "Episodio ${i + 1}"),
                                posterUrl = item.posterUrl
                            )
                        )
                    }
                }
            } catch (_: Exception) {}
        }
        MediaDetail(
            contentId = item.contentId,
            title = item.title,
            posterUrl = item.posterUrl,
            backdropUrl = item.backdropUrl,
            description = if (item.isSeries) {
                "Serie disponible en alta definición con reproducción inmediata en DEATH TV."
            } else {
                "Película disponible en alta definición con reproducción inmediata en DEATH TV."
            },
            score = item.score,
            year = item.year,
            duration = "",
            genres = if (item.isSeries) "Serie • HD" else "Película • HD",
            cast = "",
            isSeries = item.isSeries,
            episodes = episodes,
            seasons = seasons,
            source = "moviezone"
        )
    }

    suspend fun resolve(contentId: String, title: String): ResolvedStream = withContext(Dispatchers.IO) {
        val rawId = contentId.substringAfterLast('_')
        val playerJson = JSONObject(getString("$BASE_API/player?postId=$rawId&demo=0"))
        val embeds = playerJson.optJSONObject("data")?.optJSONArray("embeds")
            ?: throw Exception("Sin reproductores disponibles en MovieZone")

        val urls = mutableListOf<String>()
        for (i in 0 until embeds.length()) {
            val e = embeds.optJSONObject(i) ?: continue
            val u = e.optString("url", "")
            if (u.isNotBlank() && !u.contains("embed.html?v=1")) {
                urls.add(u)
            }
        }
        val sorted = urls.sortedByDescending {
            when {
                it.contains("vimeos.net") -> 3
                it.contains("videoapp.zip") -> 2
                else -> 1
            }
        }

        // Probe top 3 embeds in parallel so the fastest working HLS stream wins immediately
        val parallelWinner = coroutineScope {
            sorted.take(3).map { embedUrl ->
                async(Dispatchers.IO) {
                    try {
                        var targetUrl = embedUrl
                        if (targetUrl.contains("videoapp.zip")) {
                            val html = getString(targetUrl, referer = "https://lamovie.org/")
                            val iframe = Regex("<iframe[^>]+src=[\"'](https?://[^\"']+)[\"']", RegexOption.IGNORE_CASE)
                                .find(html)?.groupValues?.getOrNull(1)
                            if (!iframe.isNullOrBlank()) targetUrl = iframe
                        }
                        val html = getString(targetUrl, referer = "https://lamovie.org/")
                        val unpacked = unpackDeanEdwards(html) ?: html
                        val m3u8 = Regex("file\\s*:\\s*[\"'](https?://[^\"']+\\.m3u8[^\"']*)[\"']")
                            .find(unpacked)?.groupValues?.getOrNull(1)
                            ?: Regex("(https?://[^\"'\\s<>]+\\.m3u8[^\"'\\s<>]*)")
                                .find(unpacked)?.groupValues?.getOrNull(1)
                        if (!m3u8.isNullOrBlank()) {
                            val subs = Regex("(https?://[^\"'\\s<>]+\\.vtt[^\"'\\s<>]*)")
                                .findAll(unpacked)
                                .map { SubtitleTrack("es", "vtt", it.groupValues[1]) }
                                .toList()
                            ResolvedStream(
                                title = title,
                                url = m3u8,
                                headers = mapOf("Referer" to "https://vimeos.net/", "User-Agent" to CHROME_UA),
                                isLive = false,
                                isHls = true,
                                mimeType = "application/x-mpegURL",
                                subtitles = subs
                            )
                        } else null
                    } catch (_: Exception) {
                        null
                    }
                }
            }.awaitAll().firstOrNull { it != null }
        }
        if (parallelWinner != null) return@withContext parallelWinner
        throw Exception("No se pudo extraer stream HLS desde MovieZone")
    }

    private fun unpackDeanEdwards(html: String): String? {
        val pattern = Regex(
            """eval\(function\(p,a,c,k,e,d\)\{.*?\}\('((?:\\'|[^'])*)',(\d+),(\d+),'((?:\\'|[^'])*)'\.split\('\|'\)""",
            RegexOption.DOT_MATCHES_ALL
        )
        val match = pattern.find(html) ?: return null
        val payload = match.groupValues[1].replace("\\'", "'").replace("\\\\", "\\")
        val radix = match.groupValues[2].toIntOrNull() ?: return null
        val symtab = match.groupValues[4].split('|')
        fun encodeBase(n: Int): String {
            var num = n
            val digits = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
            if (num == 0) return "0"
            val sb = StringBuilder()
            while (num > 0) {
                sb.append(digits[num % radix])
                num /= radix
            }
            return sb.reverse().toString()
        }
        val lookup = HashMap<String, String>()
        for (i in symtab.indices) {
            val replacement = symtab[i]
            if (replacement.isNotEmpty()) {
                lookup[encodeBase(i)] = replacement
            }
        }
        return Regex("\\b\\w+\\b").replace(payload) { m -> lookup[m.value] ?: m.value }
    }
}

package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Pluto TV public API client (Live FAST channels with EPG + free On-Demand VOD).
 */
class PlutoTvClient {
    private val client = XuperHttpClient.apiClient

    private fun isoUtc(offsetMs: Long = 0L): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return fmt.format(Date(System.currentTimeMillis() + offsetMs))
    }

    private fun injectPlutoSession(rawUrl: String): String {
        val devId = UUID.randomUUID().toString()
        val sid = UUID.randomUUID().toString()
        return rawUrl
            .replace("deviceId=unknown", "deviceId=$devId")
            .replace("sid=unknown", "sid=$sid")
            .replace("{deviceId}", devId)
            .replace("{sid}", sid)
            .let { u ->
                if (u.contains("deviceId=")) u
                else if (u.contains("?")) "$u&deviceId=$devId&sid=$sid&appName=web&deviceType=web"
                else "$u?deviceId=$devId&sid=$sid&appName=web&deviceType=web"
            }
    }

    suspend fun fetchLiveChannels(): List<LiveChannel> = withContext(Dispatchers.IO) {
        val start = URLEncoder.encode(isoUtc(-1800_000L), "UTF-8")
        val stop = URLEncoder.encode(isoUtc(7200_000L), "UTF-8")
        val url = "https://api.pluto.tv/v2/channels?start=$start&stop=$stop"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64)")
            .header("Accept", "application/json")
            .get()
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONArray(resp.body?.string().orEmpty())
                val out = mutableListOf<LiveChannel>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val stitched = obj.optJSONObject("stitched")
                    val urls = stitched?.optJSONArray("urls")
                    val rawStream = urls?.optJSONObject(0)?.optString("url").orEmpty()
                    if (rawStream.isBlank()) continue

                    val logo = obj.optJSONObject("colorLogoPNG")?.optString("path").orEmpty()
                        .ifBlank { obj.optJSONObject("logo")?.optString("path").orEmpty() }
                    val cat = obj.optString("category", "Pluto TV").ifBlank { "Pluto TV" }
                    val num = obj.optInt("number", i + 1)
                    val slug = obj.optString("_id", "pluto_$i")
                    val nowTitle = obj.optJSONArray("timelines")?.optJSONObject(0)?.optString("title").orEmpty()
                    val displayName = if (nowTitle.isNotBlank()) "$name • $nowTitle" else name

                    out.add(
                        LiveChannel(
                            channelCode = "pluto:$slug",
                            channelNumber = num,
                            name = displayName,
                            logoUrl = logo,
                            streamUrl = injectPlutoSession(rawStream),
                            isUhd = true,
                            categoryName = "Pluto TV • $cat"
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Internet Archive (archive.org) public domain classic films, retro anime & documentaries.
 */
class InternetArchiveClient {
    private val client = XuperHttpClient.apiClient

    suspend fun fetchClassics(query: String = "", rows: Int = 24): List<MediaItem> = withContext(Dispatchers.IO) {
        val q = if (query.isBlank()) {
            "collection:(feature_films OR moviesandfilms) AND mediatype:movies"
        } else {
            "(${query.trim()}) AND mediatype:movies AND collection:(feature_films OR moviesandfilms OR animationandcartoons)"
        }
        val encQ = URLEncoder.encode(q, "UTF-8")
        val url = "https://archive.org/advancedsearch.php?q=$encQ&fl[]=identifier,title,year,description&sort[]=downloads+desc&rows=$rows&output=json"
        val req = Request.Builder().url(url).header("User-Agent", "DEATH-TV/4.4").get().build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val docs = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("response")
                    ?.optJSONArray("docs") ?: return@withContext emptyList()
                val out = mutableListOf<MediaItem>()
                for (i in 0 until docs.length()) {
                    val d = docs.optJSONObject(i) ?: continue
                    val id = d.optString("identifier").trim()
                    val title = d.optString("title").trim()
                    if (id.isBlank() || title.isBlank()) continue
                    out.add(
                        MediaItem(
                            contentId = "ia_$id",
                            title = title,
                            posterUrl = "https://archive.org/services/img/$id",
                            backdropUrl = "https://archive.org/services/img/$id",
                            isSeries = false,
                            score = "HD",
                            year = d.optString("year").take(4),
                            quality = "MP4",
                            source = "archive"
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    suspend fun detail(item: MediaItem): MediaDetail = withContext(Dispatchers.IO) {
        val id = item.contentId.removePrefix("ia_")
        val url = "https://archive.org/metadata/$id"
        val req = Request.Builder().url(url).header("User-Agent", "DEATH-TV/4.4").get().build()
        val meta = runCatching {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) JSONObject(resp.body?.string().orEmpty()).optJSONObject("metadata") else null
            }
        }.getOrNull()
        val desc = meta?.optString("description").orEmpty()
            .replace(Regex("<[^>]+>"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Película clásica / dominio público disponible en Internet Archive." }
        MediaDetail(
            contentId = item.contentId,
            title = meta?.optString("title")?.ifBlank { item.title } ?: item.title,
            posterUrl = item.posterUrl,
            backdropUrl = item.backdropUrl,
            description = desc,
            score = "Clásico",
            year = meta?.optString("year")?.take(4)?.ifBlank { item.year } ?: item.year,
            duration = "",
            genres = "Cine Clásico • Archive.org",
            cast = meta?.optString("creator").orEmpty(),
            isSeries = false,
            source = "archive"
        )
    }

    suspend fun resolveVod(contentId: String, title: String): ResolvedStream = withContext(Dispatchers.IO) {
        val id = contentId.removePrefix("ia_")
        val url = "https://archive.org/metadata/$id"
        val req = Request.Builder().url(url).header("User-Agent", "DEATH-TV/4.4").get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("Archive.org HTTP ${resp.code}")
            val files = JSONObject(resp.body?.string().orEmpty()).optJSONArray("files") ?: JSONArray()
            val mp4s = mutableListOf<Pair<String, Long>>()
            for (i in 0 until files.length()) {
                val f = files.optJSONObject(i) ?: continue
                val name = f.optString("name")
                if (name.endsWith(".mp4", ignoreCase = true)) {
                    val size = f.optString("size").toLongOrNull() ?: 0L
                    mp4s.add(name to size)
                }
            }
            val best = mp4s.filterNot { it.first.contains("_512kb", ignoreCase = true) }
                .maxByOrNull { it.second }
                ?: mp4s.firstOrNull()
                ?: throw Exception("No se encontró MP4 en Internet Archive para $title")
            val encFile = URLEncoder.encode(best.first, "UTF-8").replace("+", "%20")
            val streamUrl = "https://archive.org/download/$id/$encFile"
            ResolvedStream(
                title = title,
                url = streamUrl,
                isLive = false,
                isHls = false,
                mimeType = "video/mp4"
            )
        }
    }
}

/**
 * AniList GraphQL client for weekly airing anime schedule & trending anime discovery.
 */
class AniListClient {
    private val client = XuperHttpClient.apiClient
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchAiringToday(limit: Int = 20): List<MediaItem> = withContext(Dispatchers.IO) {
        val nowSec = System.currentTimeMillis() / 1000L
        val endSec = nowSec + 86_400L * 2
        val query = """
            query {
              Page(page: 1, perPage: $limit) {
                airingSchedules(airingAt_greater: ${nowSec - 43_200L}, airingAt_lesser: $endSec, sort: TIME) {
                  episode
                  media {
                    id
                    title { romaji english }
                    coverImage { extraLarge large }
                    bannerImage
                    averageScore
                    seasonYear
                    isAdult
                  }
                }
              }
            }
        """.trimIndent()
        val body = JSONObject().put("query", query).toString().toRequestBody(jsonMedia)
        val req = Request.Builder().url("https://graphql.anilist.co").post(body).build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("data")
                    ?.optJSONObject("Page")
                    ?.optJSONArray("airingSchedules") ?: return@withContext emptyList()
                val out = mutableListOf<MediaItem>()
                val seen = HashSet<String>()
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    val m = row.optJSONObject("media") ?: continue
                    if (m.optBoolean("isAdult", false)) continue
                    val titleObj = m.optJSONObject("title")
                    val title = titleObj?.optString("english")?.ifBlank { titleObj.optString("romaji") }.orEmpty()
                    if (title.isBlank() || !seen.add(title.lowercase())) continue
                    val ep = row.optInt("episode", 1)
                    val cover = m.optJSONObject("coverImage")?.optString("extraLarge").orEmpty()
                        .ifBlank { m.optJSONObject("coverImage")?.optString("large").orEmpty() }
                    val banner = m.optString("bannerImage").ifBlank { cover }
                    val scoreNum = m.optInt("averageScore", 0)
                    out.add(
                        MediaItem(
                            contentId = "al_${m.optInt("id")}",
                            title = "$title (Ep $ep)",
                            posterUrl = cover,
                            backdropUrl = banner,
                            isSeries = true,
                            score = if (scoreNum > 0) String.format(Locale.US, "%.1f", scoreNum / 10.0) else "NEW",
                            year = m.optInt("seasonYear", 0).takeIf { it > 0 }?.toString().orEmpty(),
                            quality = "HOY EP $ep",
                            source = "anilist"
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * Piped (ad-free YouTube frontend API) for trailers, documentaries & video highlights.
 */
class PipedClient {
    private val client = XuperHttpClient.apiClient
    private val hosts = listOf(
        "https://pipedapi.kavin.rocks",
        "https://api.piped.private.coffee",
        "https://pipedapi.adminforge.de"
    )

    suspend fun searchVideos(query: String, limit: Int = 12): List<MediaItem> = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(query.trim(), "UTF-8")
        for (host in hosts) {
            val res = runCatching {
                val req = Request.Builder().url("$host/search?q=$enc&filter=videos").get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList()
                    val items = JSONObject(resp.body?.string().orEmpty()).optJSONArray("items") ?: return@use emptyList()
                    val out = mutableListOf<MediaItem>()
                    for (i in 0 until minOf(items.length(), limit)) {
                        val it = items.optJSONObject(i) ?: continue
                        val url = it.optString("url")
                        val vid = url.substringAfter("v=", "").substringBefore("&")
                        if (vid.isBlank()) continue
                        out.add(
                            MediaItem(
                                contentId = "piped_$vid",
                                title = it.optString("title"),
                                posterUrl = it.optString("thumbnail"),
                                backdropUrl = it.optString("thumbnail"),
                                isSeries = false,
                                score = "YT",
                                year = "",
                                quality = "HD",
                                source = "piped"
                            )
                        )
                    }
                    out
                }
            }.getOrDefault(emptyList())
            if (res.isNotEmpty()) return@withContext res
        }
        emptyList()
    }

    suspend fun resolveVideo(contentId: String, title: String): ResolvedStream = withContext(Dispatchers.IO) {
        val vid = contentId.removePrefix("piped_")
        for (host in hosts) {
            val stream = runCatching {
                val req = Request.Builder().url("$host/streams/$vid").get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val hls = obj.optString("hls")
                    if (hls.isNotBlank()) {
                        return@use ResolvedStream(
                            title = obj.optString("title").ifBlank { title },
                            url = hls,
                            isLive = false,
                            isHls = true,
                            mimeType = "application/x-mpegURL"
                        )
                    }
                    val vs = obj.optJSONArray("videoStreams") ?: return@use null
                    var bestUrl = ""
                    for (i in 0 until vs.length()) {
                        val s = vs.optJSONObject(i) ?: continue
                        if (!s.optBoolean("videoOnly", true) && s.optString("url").isNotBlank()) {
                            bestUrl = s.optString("url")
                            break
                        }
                    }
                    if (bestUrl.isNotBlank()) {
                        ResolvedStream(
                            title = obj.optString("title").ifBlank { title },
                            url = bestUrl,
                            isLive = false,
                            isHls = false,
                            mimeType = "video/mp4"
                        )
                    } else null
                }
            }.getOrNull()
            if (stream != null) return@withContext stream
        }
        throw Exception("No se pudo resolver el video/tráiler en Piped.")
    }
}

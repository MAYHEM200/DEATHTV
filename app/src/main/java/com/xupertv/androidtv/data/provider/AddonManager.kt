package com.xupertv.androidtv.data.provider

import android.content.Context
import com.xupertv.androidtv.data.model.EpisodeItem
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

data class InstalledAddon(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val catalogs: List<Pair<String, String>> // type to catalogId
)

/**
 * Stremio-compatible JSON Addon Engine (manifest.json -> catalog / meta / stream).
 * Allows users to plug in external catalog & streaming sources from Settings without updating the APK.
 */
class AddonManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("death_tv_addons_v1", Context.MODE_PRIVATE)
    private val client = XuperHttpClient.apiClient

    fun getAddons(): List<InstalledAddon> {
        val raw = prefs.getString("addons_json", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val catsArr = obj.optJSONArray("catalogs") ?: JSONArray()
                val cats = (0 until catsArr.length()).mapNotNull { j ->
                    val c = catsArr.optJSONObject(j) ?: return@mapNotNull null
                    c.optString("type") to c.optString("id")
                }
                InstalledAddon(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    description = obj.optString("description"),
                    baseUrl = obj.optString("baseUrl"),
                    catalogs = cats
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAddons(list: List<InstalledAddon>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("name", a.name)
                put("description", a.description)
                put("baseUrl", a.baseUrl)
                put("catalogs", JSONArray().apply {
                    a.catalogs.forEach { (t, cid) ->
                        put(JSONObject().put("type", t).put("id", cid))
                    }
                })
            })
        }
        prefs.edit().putString("addons_json", arr.toString()).apply()
    }

    suspend fun installAddon(manifestUrl: String): Result<InstalledAddon> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = manifestUrl.trim().let {
                if (it.endsWith("/manifest.json", ignoreCase = true)) it else "${it.trimEnd('/')}/manifest.json"
            }
            val req = Request.Builder().url(clean).header("User-Agent", "DEATH-TV/4.4").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} al leer manifest.json")
                val obj = JSONObject(resp.body?.string().orEmpty())
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (id.isBlank() || name.isBlank()) error("manifest.json inválido")
                val baseUrl = clean.removeSuffix("/manifest.json")
                val catsArr = obj.optJSONArray("catalogs") ?: JSONArray()
                val cats = (0 until catsArr.length()).mapNotNull { i ->
                    val c = catsArr.optJSONObject(i) ?: return@mapNotNull null
                    val t = c.optString("type")
                    val cid = c.optString("id")
                    if (t.isNotBlank() && cid.isNotBlank()) t to cid else null
                }
                val addon = InstalledAddon(
                    id = id,
                    name = name,
                    description = obj.optString("description"),
                    baseUrl = baseUrl,
                    catalogs = cats
                )
                val updated = getAddons().filterNot { it.id == id } + addon
                saveAddons(updated)
                addon
            }
        }
    }

    fun removeAddon(id: String) {
        saveAddons(getAddons().filterNot { it.id == id })
    }

    suspend fun fetchCatalogItems(addon: InstalledAddon, limit: Int = 20): List<MediaItem> = withContext(Dispatchers.IO) {
        val firstCat = addon.catalogs.firstOrNull() ?: return@withContext emptyList()
        fetchFromEndpoint("${addon.baseUrl}/catalog/${firstCat.first}/${firstCat.second}.json", addon.id, limit)
    }

    suspend fun searchAll(query: String): List<MediaItem> = withContext(Dispatchers.IO) {
        val enc = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        val out = mutableListOf<MediaItem>()
        for (addon in getAddons()) {
            val cat = addon.catalogs.firstOrNull() ?: continue
            out.addAll(
                fetchFromEndpoint(
                    "${addon.baseUrl}/catalog/${cat.first}/${cat.second}/search=$enc.json",
                    addon.id,
                    12
                )
            )
        }
        out
    }

    private fun fetchFromEndpoint(url: String, addonId: String, limit: Int): List<MediaItem> {
        return runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "DEATH-TV/4.4").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val metas = JSONObject(resp.body?.string().orEmpty()).optJSONArray("metas") ?: return@use emptyList()
                val out = mutableListOf<MediaItem>()
                for (i in 0 until minOf(metas.length(), limit)) {
                    val m = metas.optJSONObject(i) ?: continue
                    val id = m.optString("id")
                    val name = m.optString("name")
                    val type = m.optString("type", "movie")
                    if (id.isBlank() || name.isBlank()) continue
                    out.add(
                        MediaItem(
                            contentId = "addon_${addonId}__${type}__${id}",
                            title = name,
                            posterUrl = m.optString("poster"),
                            backdropUrl = m.optString("background").ifBlank { m.optString("poster") },
                            isSeries = type == "series",
                            score = m.optString("imdbRating"),
                            year = m.optString("releaseInfo").take(4),
                            quality = "ADDON",
                            source = "addon"
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    suspend fun detail(contentId: String, fallback: MediaItem): MediaDetail = withContext(Dispatchers.IO) {
        val parts = contentId.removePrefix("addon_").split("__", limit = 3)
        if (parts.size < 3) return@withContext MediaDetail(
            contentId = contentId, title = fallback.title, posterUrl = fallback.posterUrl,
            backdropUrl = fallback.backdropUrl, description = "", score = fallback.score,
            year = fallback.year, duration = "", genres = "", cast = "", isSeries = fallback.isSeries, source = "addon"
        )
        val (addonId, type, rawId) = parts
        val addon = getAddons().firstOrNull { it.id == addonId }
        if (addon == null) return@withContext MediaDetail(
            contentId = contentId, title = fallback.title, posterUrl = fallback.posterUrl,
            backdropUrl = fallback.backdropUrl, description = "", score = fallback.score,
            year = fallback.year, duration = "", genres = "", cast = "", isSeries = fallback.isSeries, source = "addon"
        )
        runCatching {
            val req = Request.Builder().url("${addon.baseUrl}/meta/$type/$rawId.json").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val meta = JSONObject(resp.body?.string().orEmpty()).optJSONObject("meta") ?: JSONObject()
                val videos = meta.optJSONArray("videos") ?: JSONArray()
                val episodes = (0 until videos.length()).mapNotNull { i ->
                    val v = videos.optJSONObject(i) ?: return@mapNotNull null
                    val vid = v.optString("id").ifBlank { return@mapNotNull null }
                    EpisodeItem(
                        contentId = "addon_${addonId}__${type}__${vid}",
                        seriesContentId = contentId,
                        number = v.optInt("episode", i + 1),
                        title = v.optString("title", "Episodio ${i + 1}"),
                        posterUrl = v.optString("thumbnail")
                    )
                }
                MediaDetail(
                    contentId = contentId,
                    title = meta.optString("name").ifBlank { fallback.title },
                    posterUrl = meta.optString("poster").ifBlank { fallback.posterUrl },
                    backdropUrl = meta.optString("background").ifBlank { fallback.backdropUrl },
                    description = meta.optString("description"),
                    score = meta.optString("imdbRating").ifBlank { fallback.score },
                    year = meta.optString("releaseInfo").take(4).ifBlank { fallback.year },
                    duration = meta.optString("runtime"),
                    genres = meta.optJSONArray("genres")?.let { g -> (0 until g.length()).joinToString(" • ") { g.optString(it) } }.orEmpty(),
                    cast = meta.optJSONArray("cast")?.let { c -> (0 until minOf(c.length(), 6)).joinToString(", ") { c.optString(it) } }.orEmpty(),
                    isSeries = type == "series" || episodes.isNotEmpty(),
                    episodes = episodes,
                    source = "addon"
                )
            }
        }.getOrElse {
            MediaDetail(
                contentId = contentId, title = fallback.title, posterUrl = fallback.posterUrl,
                backdropUrl = fallback.backdropUrl, description = "", score = fallback.score,
                year = fallback.year, duration = "", genres = "", cast = "", isSeries = fallback.isSeries, source = "addon"
            )
        }
    }

    suspend fun resolveStream(contentId: String, title: String): ResolvedStream = withContext(Dispatchers.IO) {
        val parts = contentId.removePrefix("addon_").split("__", limit = 3)
        if (parts.size < 3) error("ID de Addon inválido")
        val (addonId, type, rawId) = parts
        val addon = getAddons().firstOrNull { it.id == addonId } ?: error("Addon no encontrado")
        val req = Request.Builder().url("${addon.baseUrl}/stream/$type/$rawId.json").get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Addon HTTP ${resp.code}")
            val streams = JSONObject(resp.body?.string().orEmpty()).optJSONArray("streams") ?: JSONArray()
            val urls = (0 until streams.length()).mapNotNull { i ->
                streams.optJSONObject(i)?.optString("url")?.takeIf { it.startsWith("http") }
            }
            if (urls.isEmpty()) error("El addon ${addon.name} no devolvió streams reproducibles.")
            val main = urls.first()
            val isHls = main.contains(".m3u8", ignoreCase = true)
            ResolvedStream(
                title = title,
                url = main,
                backupUrls = urls.drop(1),
                isLive = false,
                isHls = isHls,
                mimeType = if (isHls) "application/x-mpegURL" else "video/mp4"
            )
        }
    }
}

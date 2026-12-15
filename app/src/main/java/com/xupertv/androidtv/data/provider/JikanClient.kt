package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.ai.SmartCuratorEngine
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class JikanAnimeMeta(
    val malId: Int,
    val synopsis: String,
    val score: String,
    val year: String,
    val duration: String,
    val genres: String,
    val studios: String,
    val posterUrl: String,
    val backdropUrl: String
)

/**
 * Free, zero-key MyAnimeList enrichment via Jikan API v4 (https://api.jikan.moe/v4).
 * Fills missing synopsis, score, duration, genres, studio/cast & HD artwork for Anime titles.
 */
class JikanClient {

    private val client = XuperHttpClient.apiClient
    private val cache = ConcurrentHashMap<String, JikanAnimeMeta>()

    private fun cleanAnimeTitle(raw: String): String {
        return raw
            .replace(Regex("\\(\\d{4}\\)"), "")
            .replace(Regex("\\s+T\\d+$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+Season\\s+\\d+$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+Temporada\\s+\\d+$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*(LAT|SUB|ESP|CAST|HD|1080p).*$", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun looksLikeAnime(detail: MediaDetail): Boolean {
        val g = detail.genres.lowercase()
        if (g.contains("anime") || g.contains("animación") || g.contains("animation")) return true
        return SmartCuratorEngine.isLikelyAnime(
            MediaItem(
                contentId = detail.contentId,
                title = detail.title,
                posterUrl = detail.posterUrl,
                backdropUrl = detail.backdropUrl,
                isSeries = detail.isSeries
            )
        )
    }

    suspend fun enrichIfNeeded(detail: MediaDetail): MediaDetail = withContext(Dispatchers.IO) {
        val needsInfo = detail.description.isBlank() ||
            detail.genres.isBlank() ||
            detail.score.isBlank() ||
            detail.duration.isBlank() ||
            detail.cast.isBlank()
        if (!needsInfo || !looksLikeAnime(detail)) return@withContext detail

        val clean = cleanAnimeTitle(detail.title)
        if (clean.length < 2) return@withContext detail

        val meta = cache[clean.lowercase()] ?: fetchAnimeMeta(clean)?.also {
            cache[clean.lowercase()] = it
        } ?: return@withContext detail

        detail.copy(
            description = detail.description.ifBlank { meta.synopsis },
            score = detail.score.ifBlank { meta.score },
            year = detail.year.ifBlank { meta.year },
            duration = detail.duration.ifBlank { meta.duration },
            genres = detail.genres.ifBlank { meta.genres },
            cast = detail.cast.ifBlank { meta.studios },
            posterUrl = detail.posterUrl.ifBlank { meta.posterUrl },
            backdropUrl = detail.backdropUrl.ifBlank { meta.backdropUrl }
        )
    }

    private fun fetchAnimeMeta(query: String): JikanAnimeMeta? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://api.jikan.moe/v4/anime?q=$encoded&limit=1&sfw=true")
                .header("Accept", "application/json")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val data = JSONObject(body).optJSONArray("data") ?: return null
                val first = data.optJSONObject(0) ?: return null

                val malId = first.optInt("mal_id", 0)
                val synopsis = first.optString("synopsis", "")
                    .replace("[Written by MAL Rewrite]", "")
                    .trim()
                val scoreNum = first.optDouble("score", 0.0)
                val scoreStr = if (scoreNum > 0.0) String.format(java.util.Locale.US, "%.1f", scoreNum) else ""
                val yearInt = first.optInt("year", 0)
                val yearStr = if (yearInt > 1950) yearInt.toString() else ""
                val duration = first.optString("duration", "")
                    .replace("per ep", "/ ep")
                    .replace("Unknown", "")
                    .trim()

                val genreNames = mutableListOf<String>()
                first.optJSONArray("genres")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { genreNames.add(it) }
                    }
                }
                first.optJSONArray("themes")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { genreNames.add(it) }
                    }
                }

                val studioNames = mutableListOf<String>()
                first.optJSONArray("studios")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { studioNames.add(it) }
                    }
                }

                val poster = first.optJSONObject("images")
                    ?.optJSONObject("jpg")
                    ?.optString("large_image_url", "")
                    .orEmpty()
                val backdrop = first.optJSONObject("trailer")
                    ?.optJSONObject("images")
                    ?.optString("maximum_image_url", "")
                    .orEmpty()
                    .ifBlank { poster }

                JikanAnimeMeta(
                    malId = malId,
                    synopsis = synopsis,
                    score = scoreStr,
                    year = yearStr,
                    duration = duration,
                    genres = genreNames.distinct().take(4).joinToString(" • "),
                    studios = studioNames.distinct().take(3).joinToString(", "),
                    posterUrl = poster,
                    backdropUrl = backdrop
                )
            }
        } catch (_: Exception) {
            null
        }
    }
}

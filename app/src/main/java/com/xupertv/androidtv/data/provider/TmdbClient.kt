package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TmdbMeta(
    val tmdbId: Int,
    val overview: String,
    val score: String,
    val year: String,
    val duration: String,
    val genres: String,
    val cast: String,
    val posterUrl: String,
    val backdropUrl: String
)

/**
 * Official TMDB v3 metadata enrichment (Spanish es-MX).
 * Fills real synopses, X-Ray cast lists, genres, runtime, ratings & HD backdrops.
 */
class TmdbClient {

    companion object {
        private const val API_KEY = "3d689adf98508c5c29c5c84d77903faa"
        private const val BASE_URL = "https://api.themoviedb.org/3"
        private const val IMG_POSTER = "https://image.tmdb.org/t/p/w500"
        private const val IMG_BACKDROP = "https://image.tmdb.org/t/p/w1280"
    }

    private val client = XuperHttpClient.apiClient
    private val cache = ConcurrentHashMap<String, TmdbMeta>()

    private fun cleanTitle(raw: String): String {
        return raw
            .replace(Regex("\\(\\d{4}\\)"), "")
            .replace(Regex("\\s+T\\d+$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+Season\\s+\\d+$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+Temporada\\s+\\d+$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*(LAT|SUB|ESP|CAST|HD|1080p|4K).*$", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    suspend fun enrichIfNeeded(detail: MediaDetail): MediaDetail = withContext(Dispatchers.IO) {
        val needsInfo = detail.description.isBlank() ||
            detail.cast.isBlank() ||
            detail.genres.isBlank() ||
            detail.duration.isBlank() ||
            detail.score.isBlank() ||
            detail.backdropUrl.isBlank()
        if (!needsInfo) return@withContext detail

        val clean = cleanTitle(detail.title)
        if (clean.length < 2) return@withContext detail

        val type = if (detail.isSeries) "tv" else "movie"
        val key = "$type:${clean.lowercase()}:${detail.year}"
        val meta = cache[key] ?: fetchMeta(clean, type, detail.year)?.also {
            cache[key] = it
        } ?: return@withContext detail

        detail.copy(
            description = detail.description.ifBlank { meta.overview },
            cast = detail.cast.ifBlank { meta.cast },
            genres = detail.genres.ifBlank { meta.genres },
            duration = detail.duration.ifBlank { meta.duration },
            score = detail.score.ifBlank { meta.score },
            year = detail.year.ifBlank { meta.year },
            posterUrl = detail.posterUrl.ifBlank { meta.posterUrl },
            backdropUrl = detail.backdropUrl.ifBlank { meta.backdropUrl }
        )
    }

    private fun fetchMeta(query: String, type: String, yearHint: String): TmdbMeta? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val yearParam = if (yearHint.length == 4 && yearHint.all { it.isDigit() }) {
                if (type == "movie") "&year=$yearHint" else "&first_air_date_year=$yearHint"
            } else ""

            val searchReq = Request.Builder()
                .url("$BASE_URL/search/$type?api_key=$API_KEY&language=es-MX&query=$encoded$yearParam")
                .get()
                .build()

            val tmdbId = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val results = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results") ?: return null
                if (results.length() == 0) return null
                results.optJSONObject(0)?.optInt("id", 0) ?: 0
            }
            if (tmdbId <= 0) return null

            val detailReq = Request.Builder()
                .url("$BASE_URL/$type/$tmdbId?api_key=$API_KEY&language=es-MX&append_to_response=credits")
                .get()
                .build()

            client.newCall(detailReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val o = JSONObject(resp.body?.string().orEmpty())

                var overview = o.optString("overview", "").trim()
                if (overview.isBlank()) {
                    // Fallback to es-ES if es-MX has no overview
                    runCatching {
                        val esReq = Request.Builder()
                            .url("$BASE_URL/$type/$tmdbId?api_key=$API_KEY&language=es-ES")
                            .get()
                            .build()
                        client.newCall(esReq).execute().use { r2 ->
                            if (r2.isSuccessful) {
                                overview = JSONObject(r2.body?.string().orEmpty()).optString("overview", "").trim()
                            }
                        }
                    }
                }

                val vote = o.optDouble("vote_average", 0.0)
                val score = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else ""

                val dateField = if (type == "movie") o.optString("release_date", "") else o.optString("first_air_date", "")
                val year = dateField.take(4).takeIf { it.length == 4 }.orEmpty()

                val runtimeMin = if (type == "movie") {
                    o.optInt("runtime", 0)
                } else {
                    val runtimes = o.optJSONArray("episode_run_time")
                    if (runtimes != null && runtimes.length() > 0) runtimes.optInt(0, 0) else 0
                }
                val duration = when {
                    runtimeMin >= 60 -> "${runtimeMin / 60}h ${runtimeMin % 60}m"
                    runtimeMin > 0 -> "$runtimeMin min"
                    else -> ""
                }

                val genresList = mutableListOf<String>()
                o.optJSONArray("genres")?.let { gArr ->
                    for (i in 0 until gArr.length()) {
                        gArr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { genresList.add(it) }
                    }
                }

                val castList = mutableListOf<String>()
                o.optJSONObject("credits")?.optJSONArray("cast")?.let { cArr ->
                    for (i in 0 until minOf(8, cArr.length())) {
                        cArr.optJSONObject(i)?.optString("name")?.takeIf { it.isNotBlank() }?.let { castList.add(it) }
                    }
                }

                val posterPath = o.optString("poster_path", "")
                val backdropPath = o.optString("backdrop_path", "")

                TmdbMeta(
                    tmdbId = tmdbId,
                    overview = overview,
                    score = score,
                    year = year,
                    duration = duration,
                    genres = genresList.distinct().take(4).joinToString(" • "),
                    cast = castList.distinct().joinToString(", "),
                    posterUrl = if (posterPath.startsWith("/")) "$IMG_POSTER$posterPath" else "",
                    backdropUrl = if (backdropPath.startsWith("/")) "$IMG_BACKDROP$backdropPath" else ""
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fetches TMDB weekly trending movies ("movie") or series ("tv") in Spanish (es-MX).
     */
    suspend fun fetchTrending(mediaType: String, limit: Int = 18): List<MediaItem> = withContext(Dispatchers.IO) {
        val type = if (mediaType == "tv") "tv" else "movie"
        val url = "$BASE_URL/trending/$type/week?api_key=$API_KEY&language=es-MX"
        val req = Request.Builder().url(url).get().build()
        runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("results")
                    ?: return@withContext emptyList()
                val out = mutableListOf<MediaItem>()
                for (i in 0 until minOf(arr.length(), limit)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optInt("id", 0)
                    val title = o.optString(if (type == "tv") "name" else "title").trim()
                    if (id == 0 || title.isBlank()) continue
                    // Skip Japanese animation from Movies/Series trending so Anime stays in Anime tab
                    val origLang = o.optString("original_language", "")
                    val genres = o.optJSONArray("genre_ids")
                    val isAnim = genres != null && (0 until genres.length()).any { genres.optInt(it) == 16 }
                    if (origLang == "ja" && isAnim) continue

                    val posterPath = o.optString("poster_path", "")
                    val backdropPath = o.optString("backdrop_path", "")
                    if (posterPath.isBlank()) continue
                    val vote = o.optDouble("vote_average", 0.0)
                    val dateStr = o.optString(if (type == "tv") "first_air_date" else "release_date")
                    out.add(
                        MediaItem(
                            contentId = "tmdb_${type}_$id",
                            title = title,
                            posterUrl = "$IMG_POSTER$posterPath",
                            backdropUrl = if (backdropPath.startsWith("/")) "$IMG_BACKDROP$backdropPath" else "$IMG_POSTER$posterPath",
                            isSeries = (type == "tv"),
                            score = if (vote > 0.0) String.format(Locale.US, "%.1f", vote) else "",
                            year = dateStr.take(4),
                            quality = "HD",
                            source = "tmdb"
                        )
                    )
                }
                out
            }
        }.getOrDefault(emptyList())
    }
}

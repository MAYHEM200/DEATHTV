package com.xupertv.androidtv.data.repository

import android.content.Context
import com.xupertv.androidtv.data.model.CatalogSection
import com.xupertv.androidtv.data.model.LiveCategory
import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.provider.AddonManager
import com.xupertv.androidtv.data.provider.AniListClient
import com.xupertv.androidtv.data.provider.DeathExclusiveCatalog
import com.xupertv.androidtv.data.provider.InstalledAddon
import com.xupertv.androidtv.data.provider.InternetArchiveClient
import com.xupertv.androidtv.data.provider.JikanClient
import com.xupertv.androidtv.data.provider.MagisClient
import com.xupertv.androidtv.data.provider.MovieZoneClient
import com.xupertv.androidtv.data.provider.PipedClient
import com.xupertv.androidtv.data.provider.PlutoTvClient
import com.xupertv.androidtv.data.provider.TigreArgentinaClient
import com.xupertv.androidtv.data.provider.TmdbClient
import com.xupertv.androidtv.data.provider.TvPlusClient
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request

data class ServiceCheckResult(
    val name: String,
    val ok: Boolean,
    val latencyMs: Long,
    val detail: String
)

class XuperRepository(context: Context) {

    private val magis = MagisClient(context.applicationContext)
    private val movieZone = MovieZoneClient()
    private val tvPlus = TvPlusClient()
    private val tigreAr = TigreArgentinaClient()
    private val tmdb = TmdbClient()
    private val jikan = JikanClient()
    private val pluto = PlutoTvClient()
    private val archive = InternetArchiveClient()
    private val aniList = AniListClient()
    private val piped = PipedClient()
    val addonManager = AddonManager(context.applicationContext)

    suspend fun getHome(root: String): List<CatalogSection> = coroutineScope {
        val raw = try {
            val sections = magis.home(root)
            if (sections.isNotEmpty()) sections else movieZone.browse(root)
        } catch (_: Exception) {
            movieZone.browse(root)
        }
        val curated = com.xupertv.androidtv.data.ai.SmartCuratorEngine.enforceTabPurity(root, raw).toMutableList()
        when (root.lowercase()) {
            "anime" -> {
                val airing = runCatching { aniList.fetchAiringToday(18) }.getOrDefault(emptyList())
                if (airing.isNotEmpty()) {
                    curated.add(0, CatalogSection("AniList • Estrenos de Hoy", airing))
                }
            }
            "movies" -> {
                val exclusive = DeathExclusiveCatalog.items
                val trending = runCatching { tmdb.fetchTrending("movie", 18) }.getOrDefault(emptyList())
                if (trending.isNotEmpty()) {
                    curated.add(0, CatalogSection("Tendencias Mundiales • Películas", trending))
                }
                if (exclusive.isNotEmpty()) {
                    curated.add(0, CatalogSection("Exclusivo DEATH TV", exclusive))
                }
                val classics = runCatching { archive.fetchClassics(rows = 16) }.getOrDefault(emptyList())
                if (classics.isNotEmpty()) {
                    curated.add(CatalogSection("Cine Clásico • Archive.org", classics))
                }
            }
            "series" -> {
                val trendingTv = runCatching { tmdb.fetchTrending("tv", 18) }.getOrDefault(emptyList())
                if (trendingTv.isNotEmpty()) {
                    curated.add(0, CatalogSection("Tendencias Mundiales • Series", trendingTv))
                }
            }
        }
        // Append installed Stremio-compatible Addon catalogs on movies/series tabs
        if (root.lowercase() in listOf("movies", "series")) {
            val installed = addonManager.getAddons()
            for (addon in installed.take(3)) {
                val items = runCatching { addonManager.fetchCatalogItems(addon, 16) }.getOrDefault(emptyList())
                if (items.isNotEmpty()) {
                    curated.add(CatalogSection("Addon • ${addon.name}", items))
                }
            }
        }
        curated
    }

    suspend fun search(query: String): List<MediaItem> = coroutineScope {
        val q = query.trim()
        if (q.isBlank()) return@coroutineScope emptyList()
        val magisJob = async { runCatching { magis.search(q) }.getOrDefault(emptyList()) }
        val mzJob = async { runCatching { movieZone.search(q) }.getOrDefault(emptyList()) }
        val archiveJob = async { runCatching { archive.fetchClassics(q, rows = 8) }.getOrDefault(emptyList()) }
        val pipedJob = async { runCatching { piped.searchVideos("$q trailer español", limit = 6) }.getOrDefault(emptyList()) }
        val addonJob = async { runCatching { addonManager.searchAll(q) }.getOrDefault(emptyList()) }
        val exRes = DeathExclusiveCatalog.search(q)
        val mRes = magisJob.await()
        val mzRes = mzJob.await()
        val aRes = archiveJob.await()
        val pRes = pipedJob.await()
        val adRes = addonJob.await()
        val seenKeys = HashSet<String>()
        val merged = mutableListOf<MediaItem>()
        for (item in exRes + mRes + mzRes + adRes + aRes + pRes) {
            val normKey = "${item.title.lowercase().replace(Regex("\\(\\d{4}\\)"), "").trim()}_${item.isSeries}"
            if (seenKeys.add(normKey)) {
                merged.add(item)
            }
        }
        merged
    }

    suspend fun searchLiveChannels(query: String): List<LiveChannel> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        val tvPlusMatches = TvPlusClient.CHANNELS.filter {
            it.name.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true)
        }
        val tigreMatches = try {
            tigreAr.getArgentinaChannels().filter {
                it.name.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true)
            }
        } catch (_: Exception) {
            emptyList()
        }
        return (tvPlusMatches + tigreMatches)
            .distinctBy { it.channelCode }
            .take(30)
    }

    suspend fun warmUp() {
        magis.warmUp()
    }

    suspend fun getDetail(item: MediaItem): MediaDetail {
        val raw = when {
            item.source == "death_exclusive" || item.contentId.startsWith("dtv_") -> DeathExclusiveCatalog.detail(item.contentId)
            item.source == "archive" || item.contentId.startsWith("ia_") -> archive.detail(item)
            item.source == "addon" || item.contentId.startsWith("addon_") -> addonManager.detail(item.contentId, item)
            item.source == "piped" || item.contentId.startsWith("piped_") -> MediaDetail(
                contentId = item.contentId,
                title = item.title,
                posterUrl = item.posterUrl,
                backdropUrl = item.backdropUrl,
                description = "Video / Tráiler vía Piped (YouTube sin anuncios).",
                score = "YT",
                year = item.year,
                duration = "",
                genres = "Tráilers & Videos",
                cast = "",
                isSeries = false,
                source = "piped"
            )
            item.source == "tmdb" || item.contentId.startsWith("tmdb_") -> {
                val magisCands = runCatching { magis.search(item.title) }.getOrDefault(emptyList())
                val mzCands = runCatching { movieZone.search(item.title) }.getOrDefault(emptyList())
                val addonCands = runCatching { addonManager.searchAll(item.title) }.getOrDefault(emptyList())
                val match = com.xupertv.androidtv.data.ai.SmartCuratorEngine.findBestMatch(
                    targetTitle = item.title,
                    targetYear = item.year,
                    targetIsSeries = item.isSeries,
                    candidates = DeathExclusiveCatalog.items + magisCands + mzCands + addonCands
                )
                if (match != null) {
                    when {
                        match.source == "death_exclusive" || match.contentId.startsWith("dtv_") -> DeathExclusiveCatalog.detail(match.contentId)
                        match.source == "addon" || match.contentId.startsWith("addon_") -> addonManager.detail(match.contentId, match)
                        match.source == "moviezone" || match.contentId.startsWith("mz_") -> movieZone.detail(match)
                        else -> magis.detail(match.contentId, match.isSeries)
                    }
                } else {
                    MediaDetail(
                        contentId = item.contentId, title = item.title, posterUrl = item.posterUrl,
                        backdropUrl = item.backdropUrl, description = "Estreno en tendencia global (TMDB). Aún no hay servidores disponibles para este título; prueba en Buscar o agrega un Addon.",
                        score = item.score, year = item.year, duration = "",
                        genres = if (item.isSeries) "Serie • Tendencia" else "Película • Tendencia",
                        cast = "", isSeries = item.isSeries, source = "tmdb"
                    )
                }
            }
            item.source == "anilist" || item.contentId.startsWith("al_") -> {
                val clean = item.title.replace(Regex("\\s*\\(Ep\\s*\\d+\\)\\s*$", RegexOption.IGNORE_CASE), "").trim()
                val match = runCatching { magis.search(clean).firstOrNull() }.getOrNull()
                    ?: runCatching { movieZone.search(clean).firstOrNull() }.getOrNull()
                if (match != null) {
                    if (match.source == "moviezone") movieZone.detail(match) else magis.detail(match.contentId, match.isSeries)
                } else {
                    MediaDetail(
                        contentId = item.contentId, title = clean, posterUrl = item.posterUrl,
                        backdropUrl = item.backdropUrl, description = "Estreno reciente en AniList.",
                        score = item.score, year = item.year, duration = "", genres = "Anime",
                        cast = "", isSeries = true, source = "anilist"
                    )
                }
            }
            item.source == "moviezone" || item.contentId.startsWith("mz_") -> movieZone.detail(item)
            else -> magis.detail(item.contentId, item.isSeries)
        }
        val withTmdb = runCatching { tmdb.enrichIfNeeded(raw) }.getOrDefault(raw)
        return runCatching { jikan.enrichIfNeeded(withTmdb) }.getOrDefault(withTmdb)
    }

    suspend fun getSeasonDetail(detail: MediaDetail, season: com.xupertv.androidtv.data.model.SeasonItem): MediaDetail {
        return if (detail.source == "moviezone" || detail.contentId.startsWith("mz_")) {
            val item = MediaItem(
                contentId = detail.contentId,
                title = detail.title,
                posterUrl = detail.posterUrl,
                backdropUrl = detail.backdropUrl,
                isSeries = true,
                score = detail.score,
                year = detail.year,
                source = "moviezone"
            )
            movieZone.detail(item, season = season.seasonNumber)
        } else {
            magis.detail(season.contentId, isSeriesHint = true)
        }
    }

    suspend fun resolveVod(
        contentId: String,
        seriesContentId: String = "",
        title: String = "",
        source: String = "magis",
        episodeNumber: Int = 1
    ): ResolvedStream {
        if (source == "death_exclusive" || contentId.startsWith("dtv_")) {
            return DeathExclusiveCatalog.resolve(contentId)
        }
        if (source == "archive" || contentId.startsWith("ia_")) {
            return archive.resolveVod(contentId, title)
        }
        if (source == "piped" || contentId.startsWith("piped_")) {
            return piped.resolveVideo(contentId, title)
        }
        if (source == "addon" || contentId.startsWith("addon_")) {
            return addonManager.resolveStream(contentId, title)
        }
        if (source == "moviezone" || contentId.startsWith("mz_")) {
            return try {
                movieZone.resolve(contentId, title)
            } catch (mzErr: Exception) {
                if (mzErr is CancellationException) throw mzErr
                android.util.Log.w("XuperRepo", "MovieZone resolve failed for '$title' ($contentId): ${mzErr.message}")
                val rescued = try {
                    val cleanTitle = title
                        .replace(Regex("\\s*•\\s*T\\d+:E\\d+.*$", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("\\(\\d{4}\\)"), "")
                        .replace(":", " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (cleanTitle.length >= 2) {
                        val candidates = magis.search(cleanTitle)
                        val isSeriesHint = seriesContentId.isNotBlank() || title.contains("T1:", ignoreCase = true) || title.contains(":E", ignoreCase = true)
                        val match = candidates.firstOrNull { it.isSeries == isSeriesHint } ?: candidates.firstOrNull()
                        if (match != null) {
                            val detail = magis.detail(match.contentId, isSeriesHint = match.isSeries)
                            val targetEp = if (detail.isSeries && detail.episodes.isNotEmpty()) {
                                detail.episodes.firstOrNull { it.number == episodeNumber } ?: detail.episodes.first()
                            } else null
                            magis.resolveVod(
                                contentId = targetEp?.contentId ?: detail.contentId,
                                seriesContentId = if (targetEp != null) detail.contentId else "",
                                title = title
                            )
                        } else null
                    } else null
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    null
                }
                rescued ?: throw mzErr
            }
        }
        return try {
            magis.resolveVod(contentId, seriesContentId, title)
        } catch (magisErr: Exception) {
            if (magisErr is CancellationException) throw magisErr
            android.util.Log.w("XuperRepo", "Magis resolveVod failed for '$title' ($contentId): ${magisErr.message}")
            val rescued = try {
                movieZone.rescueByTitle(
                    rawTitle = title,
                    isSeriesHint = seriesContentId.isNotBlank(),
                    episodeNumber = episodeNumber
                )
            } catch (mzErr: Exception) {
                if (mzErr is CancellationException) throw mzErr
                android.util.Log.w("XuperRepo", "MovieZone rescue failed for '$title': ${mzErr.message}")
                null
            }
            rescued ?: throw Exception(
                "No se pudo reproducir este título en este momento. Intenta con otro servidor o resultado."
            )
        }
    }

    private val builtInM3uCategories = linkedMapOf(
        "iptv_latam" to ("Español / Latam" to "https://iptv-org.github.io/iptv/languages/spa.m3u"),
        "iptv_co" to ("Colombia" to "https://iptv-org.github.io/iptv/countries/co.m3u"),
        "iptv_mx" to ("México" to "https://iptv-org.github.io/iptv/countries/mx.m3u"),
        "iptv_cl" to ("Chile" to "https://iptv-org.github.io/iptv/countries/cl.m3u"),
        "iptv_pe" to ("Perú" to "https://iptv-org.github.io/iptv/countries/pe.m3u"),
        "iptv_es" to ("España" to "https://iptv-org.github.io/iptv/countries/es.m3u"),
        "iptv_us" to ("USA / Inglés" to "https://iptv-org.github.io/iptv/countries/us.m3u"),
        "tdt_es" to ("TDT España" to "https://www.tdtchannels.com/lists/tv.m3u"),
        "freetv_fast" to ("Free-TV / FAST Mundial" to "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8"),
        "iptv_movies" to ("Cine y Series 24/7" to "https://iptv-org.github.io/iptv/categories/movies.m3u"),
        "iptv_sports" to ("Deportes Mundial" to "https://iptv-org.github.io/iptv/categories/sports.m3u"),
        "iptv_kids" to ("Infantil 24/7" to "https://iptv-org.github.io/iptv/categories/kids.m3u"),
        "iptv_music" to ("Música 24/7" to "https://iptv-org.github.io/iptv/categories/music.m3u"),
        "iptv_news" to ("Noticias" to "https://iptv-org.github.io/iptv/categories/news.m3u")
    )

    suspend fun getLiveCategories(): List<LiveCategory> {
        val extras = listOf(
            LiveCategory("pluto_live", "Pluto TV (Gratis HD)"),
            LiveCategory("fb_tvplus", "Deportes TvPlus"),
            LiveCategory("fb_ar_tigre_all", "Argentina (Tigre)")
        ) + builtInM3uCategories.map { (id, pair) -> LiveCategory(id, pair.first) }

        return try {
            val remote = magis.getLiveCategories()
            if (remote.isNotEmpty()) {
                listOf(remote.first()) + extras + remote.drop(1)
            } else {
                extras
            }
        } catch (_: Exception) {
            extras
        }
    }

    suspend fun getLiveChannels(categoryId: String): List<LiveChannel> {
        builtInM3uCategories[categoryId]?.let { (catLabel, url) ->
            return tigreAr.fetchCustomM3u(url)
                .take(180)
                .map { ch ->
                    if (ch.categoryName.isBlank() || ch.categoryName == "Argentina") {
                        ch.copy(categoryName = catLabel)
                    } else ch
                }
        }
        return when (categoryId) {
            "pluto_live" -> pluto.fetchLiveChannels()
            "fb_tvplus" -> TvPlusClient.CHANNELS
            "fb_ar_tigre_all" -> tigreAr.getArgentinaChannels()
            else -> try {
                val channels = magis.getLiveChannels(categoryId)
                if (channels.isNotEmpty()) channels else TvPlusClient.CHANNELS
            } catch (_: Exception) {
                if (categoryId.contains("ar", ignoreCase = true)) {
                    tigreAr.getArgentinaChannels()
                } else {
                    TvPlusClient.CHANNELS
                }
            }
        }
    }

    suspend fun resolveLive(channel: LiveChannel): ResolvedStream {
        if (channel.channelCode.startsWith("tvplus:", ignoreCase = true)) {
            return tvPlus.resolve(channel.channelCode, channel.name)
        }
        if (channel.streamUrl.isNotBlank()) {
            val isHls = channel.streamUrl.contains(".m3u8", ignoreCase = true) ||
                channel.streamUrl.contains("/hls/", ignoreCase = true)
            return ResolvedStream(
                title = channel.name,
                url = channel.streamUrl,
                headers = channel.headers,
                isLive = true,
                isHls = isHls,
                mimeType = if (isHls) "application/x-mpegURL" else null
            )
        }
        return magis.resolveLive(channel.channelCode, channel.name)
    }

    suspend fun getCustomM3uChannels(url: String): List<LiveChannel> {
        return tigreAr.fetchCustomM3u(url)
    }

    suspend fun runNetworkDiagnostics(): List<ServiceCheckResult> = withContext(Dispatchers.IO) {
        val targets = listOf(
            "Portal Magis / Hydra" to "https://edastu.udigkkrc.com/",
            "Catálogo MovieZone" to "https://lamovie.org/wp-api/v1/listing/movies?page=1&postsPerPage=1",
            "Deportes TvPlus" to "https://www.tvplusgratis.org/",
            "Listas Argentina (Tigre)" to "https://raw.githubusercontent.com/compunilla/Tigre/refs/heads/main/lista.txt"
        )
        targets.map { (name, url) ->
            val start = System.currentTimeMillis()
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0")
                    .build()
                XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
                    val ms = System.currentTimeMillis() - start
                    ServiceCheckResult(
                        name = name,
                        ok = resp.code in 200..499,
                        latencyMs = ms,
                        detail = "HTTP ${resp.code} (${ms} ms)"
                    )
                }
            } catch (e: Exception) {
                val ms = System.currentTimeMillis() - start
                ServiceCheckResult(
                    name = name,
                    ok = false,
                    latencyMs = ms,
                    detail = e.javaClass.simpleName + ": " + (e.message?.take(42) ?: "Sin conexión")
                )
            }
        }
    }
}

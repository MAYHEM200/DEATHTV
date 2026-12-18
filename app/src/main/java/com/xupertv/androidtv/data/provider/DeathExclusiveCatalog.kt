package com.xupertv.androidtv.data.provider

import com.xupertv.androidtv.data.model.MediaDetail
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream

/**
 * Exclusive self-hosted catalog entries served via authenticated range-streaming endpoint.
 */
object DeathExclusiveCatalog {

    private const val STREAM_BASE = "https://recuperarpagos.com/api/stream.php"
    private const val API_KEY = "b21b6557ee4987d7750c230317ef0398a946d0558e2f37cb"

    private data class ExclusiveEntry(
        val item: MediaItem,
        val fileName: String,
        val aliases: List<String>,
        val description: String,
        val genres: String,
        val duration: String
    )

    private val entries = listOf(
        ExclusiveEntry(
            item = MediaItem(
                contentId = "dtv_doomsday_2026",
                title = "Avengers: Doomsday",
                posterUrl = "https://image.tmdb.org/t/p/w500/3A4IzhQHCzX5nuQParZp07F5rCT.jpg",
                backdropUrl = "https://image.tmdb.org/t/p/w1280/tXNt66khUBZcusc22INKCeGRr4l.jpg",
                isSeries = false,
                score = "8.5",
                year = "2026",
                quality = "HD 720p • LAT",
                source = "death_exclusive"
            ),
            fileName = "doomsday.mp4",
            aliases = listOf("avengers", "doomsday", "vengadores"),
            description = "",
            genres = "Acción • Ciencia Ficción • Aventura",
            duration = "2h 45m"
        )
    )

    val items: List<MediaItem>
        get() = entries.map { it.item }

    fun search(query: String): List<MediaItem> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return entries
            .filter { e ->
                e.item.title.lowercase().contains(q) ||
                    e.aliases.any { it.contains(q) || q.contains(it) }
            }
            .map { it.item }
    }

    fun detail(contentId: String): MediaDetail {
        val e = entries.firstOrNull { it.item.contentId == contentId } ?: entries.first()
        return MediaDetail(
            contentId = e.item.contentId,
            title = e.item.title,
            posterUrl = e.item.posterUrl,
            backdropUrl = e.item.backdropUrl,
            description = e.description,
            score = e.item.score,
            year = e.item.year,
            duration = e.duration,
            genres = e.genres,
            cast = "",
            isSeries = false,
            source = "death_exclusive"
        )
    }

    fun resolve(contentId: String): ResolvedStream {
        val e = entries.firstOrNull { it.item.contentId == contentId } ?: entries.first()
        val url = "$STREAM_BASE?api_key=$API_KEY&file=${e.fileName}"
        return ResolvedStream(
            title = "${e.item.title} (${e.item.year})",
            url = url,
            headers = mapOf("X-API-Key" to API_KEY),
            isLive = false,
            isHls = false,
            mimeType = "video/mp4"
        )
    }
}

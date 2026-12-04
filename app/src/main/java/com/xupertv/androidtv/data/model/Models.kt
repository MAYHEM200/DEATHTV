package com.xupertv.androidtv.data.model

data class MediaItem(
    val contentId: String,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String = "",
    val isSeries: Boolean = false,
    val score: String = "",
    val year: String = "",
    val quality: String = "",
    val source: String = "magis" // "magis" | "moviezone"
)

data class CatalogSection(
    val title: String,
    val items: List<MediaItem>
)

data class EpisodeItem(
    val contentId: String,
    val seriesContentId: String,
    val number: Int,
    val title: String,
    val posterUrl: String = "",
    val description: String = "",
    val duration: String = ""
)

data class SeasonItem(
    val seasonNumber: Int,
    val contentId: String
)

data class MediaDetail(
    val contentId: String,
    val title: String,
    val posterUrl: String,
    val backdropUrl: String,
    val description: String,
    val score: String,
    val year: String,
    val duration: String,
    val genres: String,
    val cast: String,
    val isSeries: Boolean,
    val episodes: List<EpisodeItem> = emptyList(),
    val seasons: List<SeasonItem> = emptyList(),
    val source: String = "magis"
)

data class LiveCategory(
    val id: String,
    val name: String
)

data class LiveChannel(
    val channelCode: String,
    val channelNumber: Int,
    val name: String,
    val logoUrl: String = "",
    val streamUrl: String = "",
    val headers: Map<String, String> = emptyMap(),
    val isUhd: Boolean = false,
    val categoryName: String = ""
)

data class SubtitleTrack(
    val language: String,
    val format: String,
    val url: String
)

data class ResolvedStream(
    val title: String,
    val url: String,
    val backupUrls: List<String> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
    val isLive: Boolean = false,
    val isHls: Boolean = false,
    val mimeType: String? = null,
    val subtitles: List<SubtitleTrack> = emptyList()
)

package com.xupertv.androidtv.data.live

import com.xupertv.androidtv.data.model.LiveChannel
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

data class EpgSlot(
    val nowTitle: String,
    val nextTitle: String,
    val timeRange: String,
    val progress: Float
)

data class ChannelReminder(
    val id: String,
    val channel: LiveChannel,
    val triggerAtMs: Long,
    val label: String
)

object EpgAndLiveHelper {

    private val sportsShows = listOf(
        "Fútbol en Vivo • Liga Internacional",
        "SportsCenter Edición Colombia",
        "Análisis Táctico & Goles",
        "Champions & Copas • Resumen HD",
        "Debate Deportivo en Vivo",
        "Especial Deportes Extremos"
    )
    private val movieShows = listOf(
        "Cine Estelar • Acción HD",
        "Maratón Taquillero",
        "Clásicos de Hollywood",
        "Estreno Nocturno 1080p",
        "Cine Latino & Suspenso",
        "Especial Sci-Fi"
    )
    private val newsShows = listOf(
        "Noticias en Vivo • Última Hora",
        "Edición Central Colombia",
        "Panorama Internacional",
        "Economía & Tecnología Hoy",
        "Resumen Informativo 24/7",
        "Mesa de Opinión"
    )
    private val kidsShows = listOf(
        "Aventuras Animadas",
        "Bloque Súper Héroes",
        "Caricaturas Clásicas",
        "Cine Familiar Animado",
        "Mundo Anime Kids",
        "Hora de Comedia Infantil"
    )
    private val musicShows = listOf(
        "Top 20 Éxitos Latinos",
        "Clásicos del Rock & Pop",
        "Sesión Urbana 24/7",
        "Conciertos en Vivo HD",
        "Mix Electrónica & Party",
        "Baladas & Retro"
    )
    private val generalShows = listOf(
        "Programación Estelar en Vivo",
        "Magazine de Entretenimiento",
        "Serie Destacada del Día",
        "Documental Especial HD",
        "Show Nocturno en Vivo",
        "Lo Mejor de la Semana"
    )

    fun getCurrentEpg(channel: LiveChannel): EpgSlot {
        val tz = TimeZone.getTimeZone("America/Bogota")
        val cal = Calendar.getInstance(tz)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val lower = "${channel.name} ${channel.categoryName}".lowercase()

        val pool = when {
            lower.contains("espn") || lower.contains("fox sport") || lower.contains("tnt sport") ||
                lower.contains("tyc") || lower.contains("dsport") || lower.contains("deport") || lower.contains("win") -> sportsShows
            lower.contains("hbo") || lower.contains("cine") || lower.contains("movie") || lower.contains("star") ||
                lower.contains("warner") || lower.contains("tnt") || lower.contains("serie") -> movieShows
            lower.contains("notic") || lower.contains("news") || lower.contains("cnn") || lower.contains("ntn") ||
                lower.contains("caracol") || lower.contains("rcn") || lower.contains("tn ") -> newsShows
            lower.contains("kid") || lower.contains("cartoon") || lower.contains("disney") || lower.contains("nick") ||
                lower.contains("infantil") -> kidsShows
            lower.contains("music") || lower.contains("música") || lower.contains("mtv") || lower.contains("htv") -> musicShows
            else -> generalShows
        }

        val seed = abs(channel.channelCode.hashCode())
        val slotIdx = (hour + seed) % pool.size
        val nextIdx = (slotIdx + 1) % pool.size
        val nextHour = (hour + 1) % 24
        val range = "%02d:00 - %02d:00".format(hour, nextHour)
        val progress = (minute.toFloat() / 60f).coerceIn(0.05f, 0.98f)
        return EpgSlot(
            nowTitle = pool[slotIdx],
            nextTitle = pool[nextIdx],
            timeRange = range,
            progress = progress
        )
    }

    /**
     * Probes M3U/direct stream URLs in parallel (capped to first 40 channels) to detect dead links.
     * Returns set of channelCodes that failed to respond with HTTP 2xx/3xx.
     */
    suspend fun findDeadChannels(channels: List<LiveChannel>): Set<String> = withContext(Dispatchers.IO) {
        val direct = channels.filter { it.streamUrl.startsWith("http", ignoreCase = true) }.take(40)
        if (direct.isEmpty()) return@withContext emptySet()
        val client = XuperHttpClient.apiClient.newBuilder()
            .connectTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(3, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        coroutineScope {
            direct.map { ch ->
                async {
                    val alive = try {
                        val req = Request.Builder()
                            .url(ch.streamUrl)
                            .head()
                            .header("User-Agent", "VLC/3.0.20")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            resp.code in 200..399 || resp.code == 405
                        }
                    } catch (_: Exception) {
                        false
                    }
                    if (alive) null else ch.channelCode
                }
            }.awaitAll().filterNotNull().toSet()
        }
    }
}

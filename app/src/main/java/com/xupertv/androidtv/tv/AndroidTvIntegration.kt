package com.xupertv.androidtv.tv

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.BaseColumns
import androidx.core.content.FileProvider
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File

data class OtaCheckResult(
    val currentVersion: String,
    val latestVersion: String,
    val hasUpdate: Boolean,
    val message: String,
    val downloadUrl: String = "",
    val releaseNotes: String = ""
)

object AndroidTvIntegration {

    private const val PREF_NAME = "death_tv_home_channel"
    private const val KEY_CHANNEL_ID = "preview_channel_id"
    private const val CHANNEL_URI = "content://android.media.tv/channel"
    private const val PREVIEW_PROGRAM_URI = "content://android.media.tv/preview_program"

    /**
     * Publishes "DEATH TV • Destacados" row on the Android TV Home Launcher (API 26+).
     * Safely no-ops on phones or launchers without TvProvider support.
     */
    fun syncHomeChannel(context: Context, items: List<MediaItem>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || items.isEmpty()) return
        val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        if (!hasLeanback) return

        try {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            var channelId = prefs.getLong(KEY_CHANNEL_ID, -1L)
            val cr = context.contentResolver

            if (channelId <= 0L) {
                val values = ContentValues().apply {
                    put("type", "TYPE_PREVIEW")
                    put("display_name", "DEATH TV • Destacados")
                    put("description", "Películas, Series y Anime listos para ver en DEATH TV")
                    put("app_link_intent_uri", "deathtv://home")
                    put("internal_provider_id", "death_tv_featured")
                }
                val uri = cr.insert(Uri.parse(CHANNEL_URI), values) ?: return
                channelId = uri.lastPathSegment?.toLongOrNull() ?: return
                prefs.edit().putLong(KEY_CHANNEL_ID, channelId).apply()
            }

            // Clear old preview programs for this channel and insert latest 10
            cr.delete(Uri.parse(PREVIEW_PROGRAM_URI), "channel_id=?", arrayOf(channelId.toString()))
            items.take(10).forEachIndexed { idx, item ->
                val pv = ContentValues().apply {
                    put("channel_id", channelId)
                    put("type", if (item.isSeries) 1 else 0) // 0=MOVIE, 1=TV_SERIES
                    put("title", item.title)
                    put("short_description", if (item.year.isNotBlank()) "DEATH TV • ${item.year}" else "DEATH TV HD")
                    if (item.posterUrl.isNotBlank()) {
                        put("poster_art_uri", item.posterUrl)
                        put("poster_art_aspect_ratio", 3) // ASPECT_RATIO_2_3
                    }
                    put("intent_uri", "deathtv://search?q=${Uri.encode(item.title)}")
                    put("internal_provider_id", item.contentId)
                    put("weight", 100 - idx)
                    put("browsable", 1)
                }
                cr.insert(Uri.parse(PREVIEW_PROGRAM_URI), pv)
            }
        } catch (_: Exception) {
            // Silently ignore on restricted launchers / non-TV devices
        }
    }

    /**
     * Opens YouTube trailer search for the given title (works on Android TV & phones).
     */
    fun openTrailer(context: Context, title: String, year: String = "") {
        val query = Uri.encode("$title $year trailer oficial español".trim())
        val webUri = Uri.parse("https://www.youtube.com/results?search_query=$query")
        val intent = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    private const val GITHUB_RELEASES_API = "https://api.github.com/repos/MAYHEM200/DEATHTV/releases/latest"

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val rParts = remote.trim().removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val cParts = current.trim().removePrefix("v").removePrefix("V").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    /**
     * Checks GitHub Releases (MAYHEM200/DEATHTV) for a newer APK release automatically.
     */
    suspend fun checkOtaUpdate(context: Context): OtaCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "2.0"
        } catch (_: Exception) {
            "2.0"
        }

        try {
            val req = Request.Builder()
                .url(GITHUB_RELEASES_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "DEATH-TV/$currentVersion")
                .build()
            XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val tagName = json.optString("tag_name", "").trim()
                    val cleanTag = tagName.removePrefix("v").removePrefix("V")
                    val notes = json.optString("body", "").trim().take(180)
                    val assets = json.optJSONArray("assets")
                    var apkUrl = ""
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name", "")
                            val dl = asset.optString("browser_download_url", "")
                            if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                                apkUrl = dl
                                break
                            }
                        }
                    }
                    if (cleanTag.isNotBlank() && apkUrl.isNotBlank() && isNewerVersion(cleanTag, currentVersion)) {
                        return@withContext OtaCheckResult(
                            currentVersion = currentVersion,
                            latestVersion = cleanTag,
                            hasUpdate = true,
                            message = "Nueva versión v$cleanTag disponible en MAYHEM200/DEATHTV.",
                            downloadUrl = apkUrl,
                            releaseNotes = notes
                        )
                    }
                }
            }
        } catch (_: Exception) {}

        OtaCheckResult(
            currentVersion = currentVersion,
            latestVersion = currentVersion,
            hasUpdate = false,
            message = "DEATH TV v$currentVersion está actualizado (MAYHEM200/DEATHTV)."
        )
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        apkUrl: String,
        onProgress: (Int) -> Unit = {}
    ): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(apkUrl)
            .header("User-Agent", "DEATH-TV-OTA")
            .build()
        val outFile = File(context.cacheDir, "death-tv-update.apk")
        XuperHttpClient.apiClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("Error HTTP ${resp.code} al descargar actualización")
            val body = resp.body ?: throw Exception("Descarga vacía")
            val total = body.contentLength()
            var downloaded = 0L
            var lastPct = -1
            body.byteStream().use { input ->
                outFile.outputStream().use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                }
            }
        }
        onProgress(100)
        val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        "Instalador abierto para la actualización."
    }
}

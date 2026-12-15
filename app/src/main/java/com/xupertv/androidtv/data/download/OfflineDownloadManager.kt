package com.xupertv.androidtv.data.download

import android.content.Context
import android.os.Environment
import com.xupertv.androidtv.data.model.MediaItem
import com.xupertv.androidtv.data.model.ResolvedStream
import com.xupertv.androidtv.data.network.XuperHttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

enum class DownloadStatus {
    DOWNLOADING, COMPLETED, FAILED
}

data class OfflineDownloadEntry(
    val downloadId: String, // contentId or episodeContentId
    val item: MediaItem,
    val title: String,
    val subtitle: String = "",
    val localPath: String = "",
    val progressPercent: Int = 0,
    val totalBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.DOWNLOADING,
    val error: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

class OfflineDownloadManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val stateLock = Any()

    private val downloadDir: File by lazy {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: appContext.filesDir
        File(base, "DeathTV_Offline").apply { mkdirs() }
    }
    private val indexFile: File by lazy { File(downloadDir, "downloads_index.json") }

    private val _downloads = MutableStateFlow<List<OfflineDownloadEntry>>(loadIndex())
    val downloads: StateFlow<List<OfflineDownloadEntry>> = _downloads.asStateFlow()

    fun getEntry(downloadId: String): OfflineDownloadEntry? =
        _downloads.value.firstOrNull { it.downloadId == downloadId }

    fun startDownload(
        downloadId: String,
        item: MediaItem,
        title: String,
        subtitle: String,
        stream: ResolvedStream
    ) {
        if (activeJobs[downloadId]?.isActive == true) return
        val existing = getEntry(downloadId)
        if (existing != null && existing.status == DownloadStatus.COMPLETED && File(existing.localPath).exists()) {
            return
        }

        val safeName = downloadId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val ext = when {
            stream.url.contains(".mkv", ignoreCase = true) -> "mkv"
            stream.url.contains(".m3u8", ignoreCase = true) -> "m3u8"
            else -> "mp4"
        }
        val directUrl = if (ext == "m3u8") {
            stream.backupUrls.firstOrNull {
                !it.contains(".m3u8", ignoreCase = true) &&
                    (it.contains(".mp4", ignoreCase = true) || it.contains(".mkv", ignoreCase = true))
            }
        } else null
        val actualFile = when {
            ext != "m3u8" -> File(downloadDir, "${safeName}.$ext")
            directUrl != null -> {
                val directExt = if (directUrl.contains(".mkv", ignoreCase = true)) "mkv" else "mp4"
                File(downloadDir, "${safeName}.$directExt")
            }
            else -> File(downloadDir, "${safeName}.ts")
        }

        upsert(
            OfflineDownloadEntry(
                downloadId = downloadId,
                item = item,
                title = title,
                subtitle = subtitle,
                localPath = actualFile.absolutePath,
                progressPercent = 1,
                status = DownloadStatus.DOWNLOADING
            )
        )

        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                if (ext == "m3u8") {
                    if (directUrl != null) {
                        downloadFile(downloadId, directUrl, stream.headers, actualFile)
                    } else {
                        // Fallback: download manifest + playable TS segments
                        downloadHlsSegments(downloadId, stream.url, stream.headers, actualFile)
                    }
                } else {
                    downloadFile(downloadId, stream.url, stream.headers, actualFile)
                }
            } catch (e: CancellationException) {
                runCatching { actualFile.delete() }
                throw e
            } catch (e: Exception) {
                runCatching { actualFile.delete() }
                updateStatus(downloadId, DownloadStatus.FAILED, error = e.message ?: "Error de descarga")
            } finally {
                activeJobs.remove(downloadId, job)
            }
        }
        activeJobs[downloadId] = job
        job.start()
    }

    private suspend fun downloadFile(
        downloadId: String,
        url: String,
        headers: Map<String, String>,
        targetFile: File
    ) {
        val reqBuilder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        XuperHttpClient.buildMediaClient(headers).newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")
            val body = resp.body ?: throw Exception("Respuesta vacía")
            val total = body.contentLength()
            var downloaded = 0L
            var lastPct = -1

            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(1, 99) else 50
                        if (pct != lastPct) {
                            lastPct = pct
                            updateProgress(downloadId, pct, downloaded, targetFile.absolutePath)
                        }
                    }
                    output.flush()
                }
            }
            if (targetFile.length() < 10_000L) {
                throw Exception("Archivo descargado inválido")
            }
            updateStatus(downloadId, DownloadStatus.COMPLETED, totalBytes = targetFile.length(), localPath = targetFile.absolutePath)
        }
    }

    private suspend fun downloadHlsSegments(
        downloadId: String,
        m3u8Url: String,
        headers: Map<String, String>,
        targetTsFile: File
    ) {
        val baseUrl = m3u8Url.substringBeforeLast("/") + "/"
        val reqBuilder = Request.Builder().url(m3u8Url).get()
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        val manifestText = XuperHttpClient.buildMediaClient(headers).newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("HLS HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
        var lines = manifestText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        // If master playlist, pick the first variant stream
        val variant = lines.firstOrNull { !it.startsWith("#") && it.contains(".m3u8", ignoreCase = true) }
        var effectiveBase = baseUrl
        if (variant != null) {
            val variantUrl = if (variant.startsWith("http")) variant else baseUrl + variant
            effectiveBase = variantUrl.substringBeforeLast("/") + "/"
            val vReq = Request.Builder().url(variantUrl).get().apply {
                headers.forEach { (k, v) -> header(k, v) }
            }.build()
            val vText = XuperHttpClient.buildMediaClient(headers).newCall(vReq).execute().use { r ->
                if (!r.isSuccessful) throw Exception("HLS variant HTTP ${r.code}")
                r.body?.string().orEmpty()
            }
            lines = vText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }
        val segments = lines.filter { !it.startsWith("#") }
        if (segments.isEmpty()) throw Exception("Stream HLS sin segmentos descargables")

        var totalBytes = 0L
        FileOutputStream(targetTsFile).use { output ->
            segments.forEachIndexed { idx, seg ->
                currentCoroutineContext().ensureActive()
                val segUrl = if (seg.startsWith("http")) seg else effectiveBase + seg
                val sReq = Request.Builder().url(segUrl).get().apply {
                    headers.forEach { (k, v) -> header(k, v) }
                }.build()
                XuperHttpClient.buildMediaClient(headers).newCall(sReq).execute().use { sResp ->
                    if (sResp.isSuccessful) {
                        val bytes = sResp.body?.bytes()
                        if (bytes != null) {
                            output.write(bytes)
                            totalBytes += bytes.size
                        }
                    }
                }
                val pct = (((idx + 1) * 100) / segments.size).coerceIn(1, 99)
                updateProgress(downloadId, pct, totalBytes, targetTsFile.absolutePath)
            }
            output.flush()
        }
        if (totalBytes < 50_000L) throw Exception("No se pudieron descargar segmentos HLS")
        updateStatus(downloadId, DownloadStatus.COMPLETED, totalBytes = totalBytes, localPath = targetTsFile.absolutePath)
    }

    fun cancelOrDelete(downloadId: String) {
        activeJobs.remove(downloadId)?.cancel()
        synchronized(stateLock) {
            val entry = getEntry(downloadId)
            if (entry != null && entry.localPath.isNotBlank()) {
                runCatching { File(entry.localPath).delete() }
            }
            val next = _downloads.value.filterNot { it.downloadId == downloadId }
            _downloads.value = next
            saveIndex(next)
        }
    }

    private fun upsert(entry: OfflineDownloadEntry) {
        synchronized(stateLock) {
            val next = listOf(entry) + _downloads.value.filterNot { it.downloadId == entry.downloadId }
            _downloads.value = next
            saveIndex(next)
        }
    }

    private fun updateProgress(downloadId: String, pct: Int, bytes: Long, localPath: String) {
        synchronized(stateLock) {
            val next = _downloads.value.map {
                if (it.downloadId == downloadId) it.copy(progressPercent = pct, totalBytes = bytes, localPath = localPath)
                else it
            }
            _downloads.value = next
        }
    }

    private fun updateStatus(
        downloadId: String,
        status: DownloadStatus,
        totalBytes: Long? = null,
        localPath: String? = null,
        error: String = ""
    ) {
        synchronized(stateLock) {
            val next = _downloads.value.map {
                if (it.downloadId == downloadId) {
                    it.copy(
                        status = status,
                        progressPercent = if (status == DownloadStatus.COMPLETED) 100 else it.progressPercent,
                        totalBytes = totalBytes ?: it.totalBytes,
                        localPath = localPath ?: it.localPath,
                        error = error
                    )
                } else it
            }
            _downloads.value = next
            saveIndex(next)
        }
    }

    @Synchronized
    private fun loadIndex(): List<OfflineDownloadEntry> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            val out = mutableListOf<OfflineDownloadEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val io = o.optJSONObject("item") ?: continue
                val path = o.optString("localPath", "")
                val status = runCatching { DownloadStatus.valueOf(o.optString("status", "COMPLETED")) }
                    .getOrDefault(DownloadStatus.FAILED)
                if (status == DownloadStatus.COMPLETED && !File(path).exists()) continue
                out.add(
                    OfflineDownloadEntry(
                        downloadId = o.optString("downloadId", ""),
                        item = MediaItem(
                            contentId = io.optString("contentId", ""),
                            title = io.optString("title", ""),
                            posterUrl = io.optString("posterUrl", ""),
                            backdropUrl = io.optString("backdropUrl", ""),
                            isSeries = io.optBoolean("isSeries", false),
                            score = io.optString("score", ""),
                            year = io.optString("year", ""),
                            quality = io.optString("quality", ""),
                            source = io.optString("source", "magis")
                        ),
                        title = o.optString("title", ""),
                        subtitle = o.optString("subtitle", ""),
                        localPath = path,
                        progressPercent = o.optInt("progressPercent", 100),
                        totalBytes = o.optLong("totalBytes", 0L),
                        status = if (status == DownloadStatus.DOWNLOADING) DownloadStatus.FAILED else status,
                        error = o.optString("error", ""),
                        createdAt = o.optLong("createdAt", 0L)
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    private fun saveIndex(list: List<OfflineDownloadEntry>) {
        try {
            val arr = JSONArray()
            list.forEach { d ->
                arr.put(
                    JSONObject().apply {
                        put("downloadId", d.downloadId)
                        put("title", d.title)
                        put("subtitle", d.subtitle)
                        put("localPath", d.localPath)
                        put("progressPercent", d.progressPercent)
                        put("totalBytes", d.totalBytes)
                        put("status", d.status.name)
                        put("error", d.error)
                        put("createdAt", d.createdAt)
                        put("item", JSONObject().apply {
                            put("contentId", d.item.contentId)
                            put("title", d.item.title)
                            put("posterUrl", d.item.posterUrl)
                            put("backdropUrl", d.item.backdropUrl)
                            put("isSeries", d.item.isSeries)
                            put("score", d.item.score)
                            put("year", d.item.year)
                            put("quality", d.item.quality)
                            put("source", d.item.source)
                        })
                    }
                )
            }
            indexFile.writeText(arr.toString(), Charsets.UTF_8)
        } catch (_: Exception) {}
    }
}

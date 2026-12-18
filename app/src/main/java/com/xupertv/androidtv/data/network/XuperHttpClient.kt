package com.xupertv.androidtv.data.network

import android.annotation.SuppressLint
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.BufferedSource
import okio.buffer
import okio.source
import java.io.InputStream
import java.net.InetAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object XuperHttpClient {

    // Static fallback IPs for portal hosts in case ISP DNS blocks them
    private val bootstrapDns: Map<String, List<String>> = mapOf(
        "mptec.dhkrxuzcy.com" to listOf("104.21.48.1"),
        "ftmrmy.jdfey0cd.com" to listOf("104.21.48.1")
    )

    private val trustAllManager: X509TrustManager =
        @SuppressLint("CustomX509TrustManager")
        object : X509TrustManager {
            @SuppressLint("TrustAllX509TrustManager")
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            @SuppressLint("TrustAllX509TrustManager")
            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

    private val permissiveSslSocketFactory by lazy {
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustAllManager), SecureRandom())
        sslContext.socketFactory
    }

    private val customDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return try {
                Dns.SYSTEM.lookup(hostname)
            } catch (e: Exception) {
                val fallback = bootstrapDns[hostname.lowercase()]
                if (!fallback.isNullOrEmpty()) {
                    fallback.map { InetAddress.getByName(it) }
                } else {
                    throw e
                }
            }
        }
    }

    /**
     * Preserves custom streaming auth headers across 301/302/307/308 redirects even if host changes.
     */
    private class RedirectHeaderPreservingInterceptor(
        private val stickyHeaders: Map<String, String>
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val origRequest = chain.request()
            val reqBuilder = origRequest.newBuilder()
            for ((k, v) in stickyHeaders) {
                if (v.isNotBlank()) {
                    reqBuilder.header(k, v)
                }
            }
            var response = chain.proceed(reqBuilder.build())
            var redirects = 0
            while (response.isRedirect && redirects < 6) {
                val location = response.header("Location") ?: break
                val nextUrl = response.request.url.resolve(location) ?: break
                response.close()
                val nextReq = origRequest.newBuilder()
                    .url(nextUrl)
                    .apply {
                        for ((k, v) in stickyHeaders) {
                            if (v.isNotBlank()) header(k, v)
                        }
                    }
                    .build()
                response = chain.proceed(nextReq)
                redirects++
            }
            return response
        }
    }

    val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .connectionPool(ConnectionPool(16, 2, TimeUnit.MINUTES))
            .dns(customDns)
            .sslSocketFactory(permissiveSslSocketFactory, trustAllManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    private val mediaConnectionPool = ConnectionPool(12, 3, TimeUnit.MINUTES)

    /**
     * Bridges servers (like LiteSpeed PHP proxies) that return HTTP 413 on open-ended Range requests
     * by transparently streaming sequential 4 MB bounded 206 Partial Content chunks.
     */
    private class BoundedRangeStreamInterceptor : Interceptor {
        private val chunkSize = 4L * 1024L * 1024L

        override fun intercept(chain: Interceptor.Chain): Response {
            val req = chain.request()
            if (!req.url.host.contains("recuperarpagos.com", ignoreCase = true) || req.method != "GET") {
                return chain.proceed(req)
            }
            val rangeHdr = req.header("Range").orEmpty()
            val openRangeRegex = Regex("""bytes=(\d+)-(\d*)""")
            val match = openRangeRegex.find(rangeHdr)
            val start = match?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val explicitEnd = match?.groupValues?.get(2)?.toLongOrNull()
            if (explicitEnd != null && (explicitEnd - start) <= chunkSize) {
                return chain.proceed(req)
            }

            val firstEnd = explicitEnd?.let { minOf(it, start + chunkSize - 1) } ?: (start + chunkSize - 1)
            val firstReq = req.newBuilder()
                .header("Range", "bytes=$start-$firstEnd")
                .build()
            val firstResp = chain.proceed(firstReq)
            if (firstResp.code != 206) return firstResp

            val contentRange = firstResp.header("Content-Range").orEmpty()
            val totalSize = contentRange.substringAfter("/", "").toLongOrNull()
            if (totalSize == null || totalSize <= 0L) return firstResp

            val targetEnd = explicitEnd?.coerceAtMost(totalSize - 1) ?: (totalSize - 1)
            val totalRemaining = (targetEnd - start + 1).coerceAtLeast(0L)
            val mediaType = firstResp.body?.contentType() ?: "video/mp4".toMediaTypeOrNull()

            val chunkStream = object : InputStream() {
                private var currentResp: Response? = firstResp
                private var currentStream: InputStream? = firstResp.body?.byteStream()
                private var pos: Long = start
                private var closed = false

                private fun openNextChunk(): Boolean {
                    if (closed || pos > targetEnd) return false
                    runCatching { currentResp?.close() }
                    currentResp = null
                    currentStream = null
                    val nextEnd = minOf(pos + chunkSize - 1, targetEnd)
                    val nextReq = req.newBuilder()
                        .header("Range", "bytes=$pos-$nextEnd")
                        .build()
                    val r = apiClient.newCall(nextReq).execute()
                    if (!r.isSuccessful) {
                        r.close()
                        return false
                    }
                    currentResp = r
                    currentStream = r.body?.byteStream()
                    return currentStream != null
                }

                override fun read(): Int {
                    val b = ByteArray(1)
                    val n = read(b, 0, 1)
                    return if (n <= 0) -1 else (b[0].toInt() and 0xFF)
                }

                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (closed || pos > targetEnd) return -1
                    while (true) {
                        val s = currentStream
                        if (s != null) {
                            val n = s.read(b, off, len)
                            if (n > 0) {
                                pos += n
                                return n
                            }
                        }
                        if (!openNextChunk()) return -1
                    }
                }

                override fun close() {
                    closed = true
                    runCatching { currentStream?.close() }
                    runCatching { currentResp?.close() }
                    currentStream = null
                    currentResp = null
                }
            }

            val syntheticBody = object : ResponseBody() {
                override fun contentType(): MediaType? = mediaType
                override fun contentLength(): Long = totalRemaining
                override fun source(): BufferedSource = chunkStream.source().buffer()
            }

            return firstResp.newBuilder()
                .code(206)
                .message("Partial Content")
                .header("Content-Range", "bytes $start-$targetEnd/$totalSize")
                .header("Content-Length", totalRemaining.toString())
                .header("Accept-Ranges", "bytes")
                .body(syntheticBody)
                .build()
        }
    }

    fun buildMediaClient(headers: Map<String, String>): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .connectionPool(mediaConnectionPool)
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(RedirectHeaderPreservingInterceptor(headers))
            .addInterceptor(BoundedRangeStreamInterceptor())
            .dns(customDns)
            .sslSocketFactory(permissiveSslSocketFactory, trustAllManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }
}

package com.xupertv.androidtv.data.network

import android.annotation.SuppressLint
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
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
            .dns(customDns)
            .sslSocketFactory(permissiveSslSocketFactory, trustAllManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }
}

package dev.ujhhgtg.via.downloads

import android.content.Context
import android.net.ConnectivityManager
import dev.ujhhgtg.via.common.platformUserAgent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/** k5.t and l5.b.c/i5.c/a. This policy belongs only to the original download client. */
internal object DownloadNetwork {
    fun isHttp(url: String?) = url != null && (url.startsWith("http://", true) || url.startsWith("https://", true))

    fun isAvailable(context: Context): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val active = connectivity.activeNetwork ?: return false
        return connectivity.getNetworkCapabilities(active) != null
    }

    /** The download engine's own client: redirects are followed manually (cookies per hop, five-request cap). */
    val client = HttpClient(OkHttp) {
        followRedirects = false
        engine {
            config {
                followRedirects(false)
                followSslRedirects(false)
                // Original l5.b.c ignores factory-creation exceptions but always installs i5.a afterwards.
                // FIXME: verbatim from the original: downloads trust every certificate and host name, so a forged
                //  certificate is accepted silently. Review whether to keep this behavior.
                runCatching {
                    @android.annotation.SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
                    val trust = object : X509TrustManager {
                        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                    }
                    sslSocketFactory(SSLContext.getInstance("TLS").apply {
                        init(null, arrayOf<TrustManager>(trust), SecureRandom())
                    }.socketFactory, trust)
                }
                hostnameVerifier { _, _ -> true }
            }
        }
        install(HttpTimeout) { connectTimeoutMillis = 20_000; socketTimeoutMillis = 20_000 }
        install(UserAgent) { agent = platformUserAgent }
    }

    /** l5.b.f: total after '/', or the inclusive returned range when its total is '*'. */
    fun contentRangeLength(value: String?): Long {
        if (value.isNullOrBlank()) return -1
        val trimmed = value.trim()
        if (!trimmed.startsWith("bytes ", ignoreCase = true)) return -1
        val range = trimmed.substring(6).trim()
        if (range.isEmpty()) return -1
        val slash = range.indexOf('/')
        if (slash >= 0) {
            val totalPart = range.substring(slash + 1).trim()
            if (totalPart != "*") return totalPart.toLongOrNull()?.takeIf { it >= 0 } ?: -1
        }
        val span = (if (slash >= 0) range.substring(0, slash) else range).trim()
        if (span == "*") return -1
        val dash = span.indexOf('-')
        if (dash <= 0) return -1
        val first = span.substring(0, dash).trim().toLongOrNull() ?: return -1
        val last = span.substring(dash + 1).trim().toLongOrNull() ?: return -1
        return if (first >= 0 && last >= first) last - first + 1 else -1
    }
}

package dev.ujhhgtg.via.sync

import dev.ujhhgtg.via.common.basicAuthorization
import dev.ujhhgtg.via.common.platformUserAgent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import okhttp3.Interceptor
import java.io.Closeable
import java.io.IOException
import java.net.ProtocolException
import java.net.URI
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader

/**
 * Upgraded WebDAV transport aligned with Via 7.7.0 wormhole:
 * - Same-origin credential guard & redirect policy (no cross-origin auth leaks)
 * - Optional self-signed TLS trust scoped strictly to the configured host
 * - HTTP 407 proxy auth detection & 20-category WebDavException diagnostics
 * - Strong ETag validation, conditional GET (`If-None-Match` -> 304), conditional PUT (`If-Match` / `If-None-Match: *`)
 * - Jianguoyun (`dav.jianguoyun.com`) unquoted ETag + atomic `MOVE Overwrite: F` workarounds
 * - XXE-safe PROPFIND XML parsing and 8-format HTTP/ISO date parsing
 */
class WebDavClient(private val configuration: SyncConfiguration) : Closeable {
    data class Resource(val path: String, val modified: Long, val etag: String? = null)

    data class RemoteFile(
        val exists: Boolean,
        val bytes: ByteArray = ByteArray(0),
        val etag: String? = null,
        val lastModifiedHeader: String? = null,
        val modifiedMillis: Long = 0L,
        val notModified: Boolean = false,
    ) {
        val hasVersion: Boolean get() = !exists || etag != null || !lastModifiedHeader.isNullOrEmpty()
    }

    sealed interface Condition {
        data object Unconditional : Condition
        data object IfNotExists : Condition
        data class IfMatch(val etag: String) : Condition
        data class IfUnmodifiedSince(val httpDate: String) : Condition
    }

    private class ProxyAuthenticationRequired : ProtocolException("Proxy authentication required")

    private val baseUri: URI = runCatching { URI(configuration.baseUrl) }.getOrElse {
        throw WebDavException("Invalid WebDAV base URL")
    }

    val isJianguoyun: Boolean = baseUri.host.equals("dav.jianguoyun.com", ignoreCase = true)

    private var lastNonce: String? = null
    private var nonceCount = 0
    private var clientNonce: String? = null

    private val ownedClient: HttpClient? = if (configuration.trustSelfSigned && baseUri.scheme.equals("https", ignoreCase = true)) {
        buildHttpClient(trustHost = dev.ujhhgtg.via.common.IpAddress.canonicalHostForCompare(baseUri.host))
    } else null

    private val client: HttpClient get() = ownedClient ?: sharedNoRedirectClient

    override fun close() {
        ownedClient?.close()
    }

    private fun authenticate(
        method: String,
        targetPath: String,
        previous: String?,
        hasBody: Boolean,
        credentialCharset: String?,
        response: HttpResponse,
    ): String? {
        if (!configuration.digestAuth) {
            if (previous?.startsWith("Basic") == true) return null
            return basicAuthorization(configuration.username, configuration.password)
        }
        val challenges = response.headers.getAll("WWW-Authenticate").orEmpty()
        val challenge = challenges.firstOrNull { it.startsWith("Digest", ignoreCase = true) }
            ?: return null
        val parts = runCatching { WebDavAuthentication.challenge(challenge) }.getOrNull()?.toMutableMap()
            ?: return null
        response.headers.forEach { name, values -> values.forEach { parts[name] = it } }
        val nonce = parts["nonce"] ?: return null
        if (parts["realm"] == null) return null
        if (previous?.startsWith("Digest", ignoreCase = true) == true && !parts["stale"].equals("true", true)) return null
        if (lastNonce == nonce) nonceCount++ else {
            nonceCount = 1; lastNonce = nonce; clientNonce = WebDavAuthentication.randomNonce()
        }
        return runCatching {
            WebDavAuthentication.digestHeader(
                method, targetPath, configuration.username, configuration.password,
                parts, nonceCount, requireNotNull(clientNonce), credentialCharset, hasBody,
            )
        }.getOrNull()
    }

    private fun endpoint(path: String): String {
        val clean = path.trimStart('/')
        for (segment in clean.split('/')) {
            if (segment == "." || segment == ".." || segment.equals("%2e", true) || segment.equals("%2e%2e", true)) {
                throw WebDavException("Invalid WebDAV resource path")
            }
        }
        return configuration.baseUrl + clean
    }

    private fun sameOrigin(a: URI, b: URI): Boolean {
        val hostA = dev.ujhhgtg.via.common.IpAddress.canonicalHostForCompare(a.host)
        val hostB = dev.ujhhgtg.via.common.IpAddress.canonicalHostForCompare(b.host)
        return a.scheme.equals(b.scheme, ignoreCase = true) &&
            hostA != null && hostA == hostB &&
            effectivePort(a) == effectivePort(b)
    }

    private fun effectivePort(uri: URI): Int = when {
        uri.port > 0 -> uri.port
        uri.scheme.equals("https", ignoreCase = true) -> 443
        else -> 80
    }

    private fun canSendCredentials(target: URI): Boolean {
        if (!sameOrigin(baseUri, target)) return false
        val basePath = baseUri.rawPath.orEmpty()
        val targetPath = target.rawPath.orEmpty()
        return basePath.isEmpty() || targetPath.startsWith(basePath)
    }

    private suspend fun request(
        method: String,
        path: String,
        body: ByteArray? = null,
        type: String? = null,
        headers: Map<String, String> = emptyMap(),
    ): HttpResponse {
        var currentUrl = endpoint(path)
        var currentUri = runCatching { URI(currentUrl) }.getOrElse { throw WebDavException("Invalid WebDAV request") }
        var authorization: String? = if (!configuration.digestAuth && canSendCredentials(currentUri)) {
            basicAuthorization(configuration.username, configuration.password)
        } else null
        var redirects = 0
        var authRetries = 0
        while (true) {
            val response = try {
                client.request {
                    url(currentUrl)
                    this.method = HttpMethod.parse(method)
                    headers.forEach { (key, value) -> header(key, value) }
                    if (authorization != null && canSendCredentials(currentUri)) {
                        header("Authorization", authorization)
                    }
                    if (body != null) {
                        setBody(ByteArrayContent(body, type?.let { runCatching { ContentType.parse(it) }.getOrNull() }))
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: ProxyAuthenticationRequired) {
                throw WebDavException.fromHttp(method, 407, "Proxy Authentication Required")
            } catch (error: IOException) {
                throw WebDavException.fromIo(method, error)
            } catch (_: IllegalArgumentException) {
                throw WebDavException("Invalid WebDAV request")
            } catch (_: SecurityException) {
                throw WebDavException("WebDAV file access denied")
            }

            val code = response.status.value
            if (code == 407) {
                throw WebDavException.fromHttp(method, 407, "Proxy Authentication Required")
            }
            if (code == 401 && canSendCredentials(currentUri) && authRetries < 3) {
                authRetries++
                val parsed = Url(currentUrl)
                val target = parsed.encodedPath + (parsed.encodedQuery.takeIf(String::isNotEmpty)?.let { "?$it" } ?: "")
                val nextAuth = authenticate(method, target, authorization, body != null, headers["http.auth.credential-charset"], response)
                if (nextAuth != null) {
                    authorization = nextAuth
                    continue
                }
            }
            val allowRedirect = when (code) {
                307, 308 -> true
                301, 302 -> method == "GET" || method == "HEAD" || method == "PROPFIND"
                303 -> method == "GET" || method == "HEAD"
                else -> false
            }
            if (allowRedirect && redirects < 20) {
                val location = response.headers["Location"]
                val resolved = location?.let { runCatching { currentUri.resolve(it) }.getOrNull() }
                if (resolved != null && sameOrigin(currentUri, resolved)) {
                    redirects++
                    currentUri = resolved
                    currentUrl = resolved.toString()
                    continue
                }
            }
            return response
        }
    }

    /** Validates strong ETags per RFC 7232 (plus Jianguoyun's unquoted alphanumeric ETags). */
    fun strongEtag(raw: String?): String? {
        if (raw.isNullOrEmpty()) return null
        val value = raw.trim()
        if (value.length >= 2 && value.first() == '"' && value.last() == '"') {
            val inner = value.substring(1, value.length - 1)
            if (inner.all { it == '!' || (it in '#'..'~') }) return value
            return null
        }
        if (isJianguoyun && !value.startsWith("W/", ignoreCase = true)) {
            if (value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "_+/=-" }) return value
        }
        return null
    }

    suspend fun exists(path: String, directory: Boolean = false): Boolean {
        val response = request("HEAD", path)
        return when (response.status.value) {
            404 -> false
            403 -> true
            405 -> if (directory) true else { requireSuccess("HEAD", response); true }
            else -> { requireSuccess("HEAD", response); true }
        }
    }

    suspend fun getConditional(path: String, ifNoneMatch: String? = null, allowMissing: Boolean = true): RemoteFile {
        val etagToken = strongEtag(ifNoneMatch)
        var response = request(
            method = "GET",
            path = path,
            headers = if (etagToken != null) mapOf("If-None-Match" to etagToken) else emptyMap(),
        )
        if (etagToken != null) {
            if (response.status.value == 304) {
                val respEtag = strongEtag(response.headers["ETag"])
                if (respEtag == null || respEtag == etagToken) {
                    val lastMod = response.headers["Last-Modified"]
                    return RemoteFile(
                        exists = true,
                        etag = etagToken,
                        lastModifiedHeader = lastMod,
                        modifiedMillis = parseDate(lastMod) ?: 0L,
                        notModified = true,
                    )
                }
            }
            if (response.status.value in setOf(304, 400, 405, 412, 501)) {
                response = request("GET", path)
            }
        }
        if (allowMissing && response.status.value == 409) {
            val parent = path.substringBeforeLast('/', "")
            if (parent.isNotEmpty() && !exists("$parent/", directory = true)) {
                return RemoteFile(exists = false)
            }
        }
        if (allowMissing && response.status.value == 404) {
            return RemoteFile(exists = false)
        }
        requireSuccess("GET", response)
        val lastMod = response.headers["Last-Modified"]
        return RemoteFile(
            exists = true,
            bytes = response.bodyAsBytes(),
            etag = strongEtag(response.headers["ETag"]),
            lastModifiedHeader = lastMod,
            modifiedMillis = parseDate(lastMod) ?: 0L,
            notModified = false,
        )
    }

    suspend fun get(path: String): ByteArray {
        val file = getConditional(path, allowMissing = false)
        return file.bytes
    }

    suspend fun propfind(path: String, depth: String = "1"): List<Resource> {
        val response = request(
            method = "PROPFIND",
            path = path,
            body = "<D:propfind xmlns:D=\"DAV:\"><D:allprop/></D:propfind>".toByteArray(Charsets.UTF_8),
            type = "text/xml; charset=utf-8",
            headers = mapOf("Depth" to depth),
        )
        requireSuccess("PROPFIND", response)
        return parseResources(response.bodyAsBytes(), configuration.baseUrl)
    }

    suspend fun list(path: String): List<Resource> = propfind(path, depth = "1")

    suspend fun stat(path: String): Resource? = runCatching { propfind(path, depth = "0").firstOrNull() }.getOrNull()

    suspend fun modified(path: String): Long = list(path).firstOrNull { it.path == path }?.modified ?: 0L

    suspend fun ensureDirectories(parentPath: String): Boolean {
        if (parentPath.isEmpty()) return false
        var created = false
        var prefix = ""
        for (segment in parentPath.split('/')) {
            if (segment.isEmpty()) continue
            val dir = "$prefix$segment/"
            try {
                if (!exists(dir, directory = true)) {
                    val resp = request("MKCOL", dir)
                    if (resp.status.value != 405) requireSuccess("MKCOL", resp)
                    created = true
                }
                prefix = dir
            } catch (error: WebDavException) {
                if (error.httpStatus != 405) throw error
                prefix = dir
            }
        }
        return created
    }

    suspend fun putConditional(
        path: String,
        bytes: ByteArray,
        mime: String,
        condition: Condition = Condition.Unconditional,
        createParents: Boolean = true,
    ): String? {
        // Jianguoyun ignores `If-None-Match: *` on PUT; emulate atomic create via temp PUT + MOVE Overwrite: F.
        if (isJianguoyun && condition is Condition.IfNotExists) {
            val tempPath = "$path.${UUID.randomUUID()}.tmp"
            try {
                putConditional(tempPath, bytes, mime, Condition.Unconditional, createParents)
                val move = request(
                    method = "MOVE",
                    path = tempPath,
                    headers = mapOf(
                        "Destination" to endpoint(path),
                        "Overwrite" to "F",
                    ),
                )
                if (move.status.value == 409 && exists(path)) {
                    throw WebDavException.fromHttp("MOVE", 409, move.status.description, mappedStatus = 412)
                }
                requireSuccess("MOVE", move)
                return null
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                if (error !is WebDavException || !error.isFatal) {
                    runCatching { delete(tempPath) }
                }
                throw error
            }
        }

        val headers = LinkedHashMap<String, String>()
        conditionHeader(condition)?.let { (k, v) -> headers[k] = v }
        var response = request("PUT", path, bytes, mime, headers)
        if (createParents && (response.status.value == 404 || response.status.value == 409)) {
            val parent = path.substringBeforeLast('/', "")
            if (ensureDirectories(parent)) {
                response = request("PUT", path, bytes, mime, headers)
            }
        }
        requireSuccess("PUT", response)
        return strongEtag(response.headers["ETag"])
    }

    suspend fun put(path: String, bytes: ByteArray, mime: String): String? =
        putConditional(path, bytes, mime, Condition.Unconditional, createParents = true)

    suspend fun delete(path: String, condition: Condition = Condition.Unconditional) {
        val headers = conditionHeader(condition)?.let { (k, v) -> mapOf(k to v) } ?: emptyMap()
        val response = request("DELETE", path, headers = headers)
        if (response.status.value == 404) return
        requireSuccess("DELETE", response)
    }

    private fun conditionHeader(condition: Condition): Pair<String, String>? = when (condition) {
        Condition.Unconditional -> null
        Condition.IfNotExists -> "If-None-Match" to "*"
        is Condition.IfMatch -> "If-Match" to condition.etag
        is Condition.IfUnmodifiedSince -> "If-Unmodified-Since" to condition.httpDate
    }

    private fun requireSuccess(method: String, response: HttpResponse) {
        if (!response.status.isSuccess()) {
            throw WebDavException.fromHttp(method, response.status.value, response.status.description)
        }
    }

    companion object {
        private val proxyAuthInterceptor = Interceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.code == 407) {
                response.close()
                throw ProxyAuthenticationRequired()
            }
            response
        }

        private val sharedNoRedirectClient: HttpClient by lazy { buildHttpClient(trustHost = null) }

        private fun buildHttpClient(trustHost: String?): HttpClient = HttpClient(OkHttp) {
            followRedirects = false
            engine {
                config {
                    followRedirects(false)
                    followSslRedirects(false)
                    addNetworkInterceptor(proxyAuthInterceptor)
                    if (trustHost != null) {
                        val trustManager = object : X509TrustManager {
                            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) {
                                throw CertificateException("Client certificates not accepted")
                            }
                            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) = Unit
                            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                        }
                        val sslContext = SSLContext.getInstance("TLS").apply {
                            init(null, arrayOf(trustManager), SecureRandom())
                        }
                        sslSocketFactory(sslContext.socketFactory, trustManager)
                        hostnameVerifier(HostnameVerifier { hostname, _ ->
                            dev.ujhhgtg.via.common.IpAddress.canonicalHostForCompare(hostname) == trustHost
                        })
                    }
                }
            }
            install(HttpTimeout)
            install(UserAgent) { agent = platformUserAgent }
        }

        private val DATE_PATTERNS = listOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "EEE MMM dd HH:mm:ss zzz yyyy",
            "EEEE, dd-MMM-yy HH:mm:ss zzz",
            "EEE MMMM d HH:mm:ss yyyy",
        )

        fun parseDate(raw: String?): Long? {
            if (raw.isNullOrBlank()) return null
            var value = raw.trim()
            if (value.length > 10 && value[10] == 'T') {
                if (value.endsWith('Z')) {
                    value = value.dropLast(1) + "+0000"
                }
                val tzIdx = value.length - 6
                if (tzIdx > 0 && (value[tzIdx] == '+' || value[tzIdx] == '-') && value[value.length - 3] == ':') {
                    value = value.removeRange(value.length - 3, value.length - 2)
                }
                if (value.length > 19 && value[19] == '.') {
                    var end = 20
                    while (end < value.length && value[end] in '0'..'9') end++
                    if (end == 20) return null
                    val millis = value.substring(20, end).take(3).padEnd(3, '0')
                    value = value.replaceRange(20, end, millis)
                }
            }
            for (pattern in DATE_PATTERNS) {
                val fmt = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("GMT")
                    isLenient = false
                }
                val pos = ParsePosition(0)
                val parsed = fmt.parse(value, pos)
                if (parsed != null && pos.index == value.length) return parsed.time
            }
            return null
        }

        fun parseResources(bytes: ByteArray, baseUrl: String): List<Resource> {
            if (bytes.isEmpty()) return emptyList()
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val parser = factory.newDocumentBuilder().apply { setEntityResolver { _, _ -> InputSource(StringReader("")) } }
            val document = try {
                parser.parse(bytes.inputStream())
            } catch (_: Exception) {
                throw WebDavException("Invalid WebDAV XML")
            }
            val responses = document.getElementsByTagNameNS("*", "response")
            val basePath = URI(baseUrl).path.orEmpty()
            return buildList {
                for (index in 0 until responses.length) {
                    val response = responses.item(index) as? Element ?: continue
                    fun value(name: String): String? = response.getElementsByTagNameNS("*", name).item(0)?.textContent?.trim()
                    val href = value("href") ?: continue
                    val path = runCatching { URI(href).path }.getOrNull() ?: continue
                    val relative = if (path.startsWith(basePath)) path.substring(basePath.length) else path
                    val modified = parseDate(value("getlastmodified")) ?: parseDate(value("creationdate")) ?: 0L
                    val etag = value("getetag")
                    add(Resource(relative, modified, etag))
                }
            }
        }
    }
}

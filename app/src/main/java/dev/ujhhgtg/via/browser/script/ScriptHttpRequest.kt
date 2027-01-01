package dev.ujhhgtg.via.browser.script

import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import dev.ujhhgtg.via.common.FINAL_URL_HEADER
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.common.finalUrl
import dev.ujhhgtg.via.common.httpClient
import dev.ujhhgtg.via.engine.EnginePage
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.prepareRequest
import io.ktor.client.request.setBody
import io.ktor.client.request.url
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.content.ByteArrayContent
import io.ktor.utils.io.jvm.javaio.toInputStream
import io.ktor.utils.io.readAvailable
import java.lang.ref.WeakReference
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore as SuspendSemaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject

/**
 * Hardened GM_xmlhttpRequest transport:
 * - Holds [EnginePage] via [WeakReference] to avoid leaking destroyed tabs.
 * - Bounds concurrency (max 8 active, max 64 queued) to protect against runaway scripts.
 * - Streams binary payloads in 24KiB (3-byte-aligned) Base64 chunks with placeholder splicing
 *   and serializes large payload evaluations on the main thread to avoid OOM spikes.
 * - Cleans up registered window callbacks once a request reaches a terminal state.
 */
class ScriptHttpRequest(view: EnginePage, details: String, private val reply: ((String) -> Unit)? = null) {
    private val pageRef = WeakReference(view)
    private val request = runCatching { JSONObject(details) }.getOrNull()
    private val defaultAgent = dev.ujhhgtg.via.engine.Engines.backend.defaultUserAgent(view.view.context)

    fun start() {
        val details = request ?: run {
            Log.w(TAG, "Invalid GM XHR request JSON")
            return
        }
        if (!details.has("url")) return
        val synchronous = details.optBoolean("synchronous", false)
        if (synchronous && dev.ujhhgtg.via.engine.Engines.backend.capabilities.syncScriptBridge) {
            if (!syncPermit.tryAcquire()) {
                failImmediate(details, "GM XHR queue is full")
                return
            }
            try {
                runBlocking { execute(details) }
            } finally {
                syncPermit.release()
            }
            return
        }
        if (synchronous) Log.w(TAG, "This engine runs synchronous GM XHR asynchronously")
        if (queuedCount.incrementAndGet() > MAX_QUEUED) {
            queuedCount.decrementAndGet()
            failImmediate(details, "GM XHR queue is full")
            return
        }
        applicationIoScope.launch {
            try {
                asyncConcurrency.withPermit { execute(details) }
            } finally {
                queuedCount.decrementAndGet()
            }
        }
    }

    private fun failImmediate(details: JSONObject, reason: String) {
        Log.w(TAG, reason)
        val response = JSONObject().put("readyState", 4)
        details.optJSONObject("context")?.let { response.put("context", it) }
        dispatch(details, "onerror", response, readyState = true, terminal = true)
    }

    private suspend fun execute(details: JSONObject) {
        val response = JSONObject()
        details.optJSONObject("context")?.let { response.put("context", it) }
        try {
            val data = details.optString("data").takeIf(String::isNotEmpty)?.toByteArray(Charsets.UTF_8)
            val method = details.optString("method", "GET").uppercase(Locale.ROOT).let { if (data != null && it == "GET") "POST" else it }
            val target = details.getString("url")
            response.put("readyState", 1)
            dispatch(details, "onloadstart", response, readyState = true)
            val timeoutMillis = details.optInt("timeout", 0).toLong().takeIf { it > 0 } ?: HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            val statement = httpClient.prepareRequest {
                url(target)
                this.method = HttpMethod.parse(method)
                timeout { connectTimeoutMillis = timeoutMillis; socketTimeoutMillis = timeoutMillis }
                val user = details.optString("user")
                val password = details.optString("password")
                if (user.isNotEmpty() && password.isNotEmpty()) {
                    header("Authorization", "Basic " + Base64.encodeToString("$user:$password".toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
                }
                var cookie: String? = null
                var agent: String? = null
                var contentType: String? = if (data == null) null
                else if (details.optString("data").indexOf('=') > 0) "application/x-www-form-urlencoded;charset=UTF-8" else "text/plain;charset=UTF-8"
                details.optJSONObject("headers")?.let { headers ->
                    headers.keys().forEach { key ->
                        when {
                            key.equals("cookie", true) -> cookie = headers.getString(key)
                            key.equals("user-agent", true) -> agent = headers.getString(key)
                            key.equals("content-type", true) -> contentType = headers.getString(key)
                            key.equals("content-length", true) -> Unit
                            else -> header(key, headers.getString(key))
                        }
                    }
                }
                header("User-Agent", agent ?: defaultAgent)
                if (!details.optBoolean("anonymous", false)) {
                    val cookies = listOfNotNull(cookie, details.optString("cookie").takeIf(String::isNotEmpty)).filter(String::isNotEmpty)
                    if (cookies.isNotEmpty()) header("Cookie", cookies.joinToString(";"))
                }
                details.optString("overrideMimeType").takeIf(String::isNotEmpty)?.let { contentType = it }
                val type = contentType?.let { runCatching { ContentType.parse(it) }.getOrNull() }
                if (data != null) setBody(ByteArrayContent(data, type))
                else contentType?.let { header("Content-Type", it) }
            }
            statement.execute { http ->
                if (data != null) {
                    details.optJSONObject("upload")?.optString("onprogress")?.takeIf(String::isNotEmpty)?.let { callback ->
                        deliver(
                            details = details,
                            callbacks = arrayOf(callback),
                            response = JSONObject().put("lengthComputable", true).put("loaded", data.size).put("total", data.size),
                        )
                    }
                }
                val status = http.status.value
                response.put("status", status).put("statusText", http.status.description).put("finalUrl", http.finalUrl).put("readyState", 2)
                dispatch(details, "onreadystatechange", response)
                if (status !in 200..299) {
                    dispatch(details, "onerror", response, readyState = true, terminal = true)
                    return@execute
                }
                response.put("responseHeaders", buildString {
                    http.headers.forEach { name, values ->
                        if (!name.equals(FINAL_URL_HEADER, true)) append(name.lowercase(Locale.ROOT)).append(": ").append(values.joinToString("; ")).append("\r\n")
                    }
                })
                val length = http.headers["Content-Length"]?.toIntOrNull() ?: -1
                response.put("readyState", 3)
                dispatch(details, "onreadystatechange", response)
                val responseType = details.optString("responseType")
                var binaryChunks: List<String>? = null
                var binaryPrefix: String? = null
                if (method != "HEAD") {
                    val binary = responseType in setOf("blob", "stream", "arraybuffer")
                    var loaded = 0
                    var lastProgress = 0
                    fun progress() {
                        val event = JSONObject().put("lengthComputable", length > 0).put("loaded", loaded).put("total", if (length > 0) length else -1)
                        arrayOf("finalUrl", "readyState", "status", "statusText", "responseHeaders").forEach { key ->
                            if (response.has(key)) event.put(key, response.get(key))
                        }
                        dispatch(details, "onprogress", event)
                    }
                    val contentType = http.headers["Content-Type"]
                    val channel = http.bodyAsChannel()
                    if (binary) {
                        val chunks = ArrayList<String>()
                        val chunkBuffer = ByteArray(BASE64_CHUNK_BYTES)
                        var filled = 0
                        while (true) {
                            val count = channel.readAvailable(chunkBuffer, filled, BASE64_CHUNK_BYTES - filled)
                            if (count <= 0) {
                                channel.closedCause?.let { throw it }
                                break
                            }
                            loaded += count
                            if (loaded > MAX_RESPONSE) throw ResponseTooLarge()
                            filled += count
                            if (filled == BASE64_CHUNK_BYTES) {
                                chunks.add(Base64.encodeToString(chunkBuffer, Base64.NO_WRAP))
                                filled = 0
                            }
                            if (length > 0 && loaded - lastProgress > 32768) {
                                progress()
                                lastProgress = loaded
                            }
                        }
                        if (filled > 0) {
                            chunks.add(Base64.encodeToString(chunkBuffer, 0, filled, Base64.NO_WRAP))
                        }
                        val type = contentType?.substringBefore(';') ?: "text/plain"
                        binaryPrefix = "data:$type;base64,"
                        binaryChunks = chunks
                    } else {
                        val encoding = http.headers["Content-Encoding"]
                            ?: Regex("charset=([^;]+)", RegexOption.IGNORE_CASE).find(contentType.orEmpty())?.groupValues?.get(1)
                        val output = StringBuilder()
                        ScriptResources.bomReader(channel.toInputStream(currentCoroutineContext().job), encoding).use { reader ->
                            val buffer = CharArray(4096)
                            while (true) {
                                val count = reader.read(buffer)
                                if (count <= 0) break
                                loaded += count
                                if (loaded > MAX_RESPONSE) throw ResponseTooLarge()
                                output.appendRange(buffer, 0, count)
                                if (loaded - lastProgress > 32768) {
                                    progress()
                                    lastProgress = loaded
                                }
                            }
                        }
                        response.put("responseText", output.toString())
                    }
                    progress()
                    response.put("responseType", responseType.ifEmpty { "undefined" })
                }
                response.put("readyState", 4)
                dispatch(
                    details = details,
                    callback = "onload",
                    response = response,
                    readyState = true,
                    terminal = true,
                    binaryPrefix = binaryPrefix,
                    binaryChunks = binaryChunks,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: SocketTimeoutException) {
            dispatch(details, "ontimeout", null, terminal = true)
        } catch (_: ConnectTimeoutException) {
            dispatch(details, "ontimeout", null, terminal = true)
        } catch (_: HttpRequestTimeoutException) {
            dispatch(details, "ontimeout", null, terminal = true)
        } catch (_: Exception) {
            response.put("readyState", 4)
            dispatch(details, "onerror", response, readyState = true, terminal = true)
        }
    }

    private fun dispatch(
        details: JSONObject,
        callback: String,
        response: JSONObject?,
        readyState: Boolean = false,
        terminal: Boolean = false,
        binaryPrefix: String? = null,
        binaryChunks: List<String>? = null,
    ) {
        val callbacks = if (readyState) arrayOf(details.optString("onreadystatechange"), details.optString(callback))
        else arrayOf(details.optString(callback))
        deliver(
            details = details,
            callbacks = callbacks.filter(String::isNotEmpty).toTypedArray(),
            response = response,
            terminal = terminal,
            binaryPrefix = binaryPrefix,
            binaryChunks = binaryChunks,
        )
    }

    private fun deliver(
        details: JSONObject,
        callbacks: Array<String>,
        response: JSONObject?,
        terminal: Boolean = false,
        binaryPrefix: String? = null,
        binaryChunks: List<String>? = null,
    ) {
        val cleanup = if (terminal) collectRegisteredCallbacks(details) else null
        if (callbacks.isEmpty() && cleanup.isNullOrEmpty()) return

        val hasLargePayload = binaryChunks != null || (response?.optString("responseText")?.length ?: 0) > LARGE_PAYLOAD_THRESHOLD
        if (hasLargePayload) largeEvalPermit.acquireUninterruptibly()
        try {
            val script = buildCallbackScript(callbacks, response, cleanup, binaryPrefix, binaryChunks)
            if (script == null) {
                if (hasLargePayload) largeEvalPermit.release()
                return
            }
            val directReply = reply
            if (directReply != null) {
                try {
                    directReply.invoke(script)
                } finally {
                    if (hasLargePayload) largeEvalPermit.release()
                }
                return
            }
            val posted = mainHandler.post {
                try {
                    val page = pageRef.get()
                    if (page != null && !page.isDestroyed) page.evaluate(script)
                } finally {
                    if (hasLargePayload) largeEvalPermit.release()
                }
            }
            if (!posted && hasLargePayload) largeEvalPermit.release()
        } catch (error: Throwable) {
            if (hasLargePayload) largeEvalPermit.release()
            throw error
        }
    }

    private fun buildCallbackScript(
        callbacks: Array<String>,
        response: JSONObject?,
        cleanup: Array<String>?,
        binaryPrefix: String?,
        binaryChunks: List<String>?,
    ): String? {
        if (callbacks.isEmpty()) {
            if (cleanup.isNullOrEmpty()) return null
            return buildString {
                append("javascript:(function(){")
                for (name in cleanup) {
                    append("try{delete window[").append(JSONObject.quote(name)).append("];}catch(e){}")
                }
                append("})();")
            }
        }
        val placeholder = if (binaryChunks != null && binaryPrefix != null && response != null) {
            UUID.randomUUID().toString().also { response.put("responseDataUrl", binaryPrefix + it) }
        } else null
        val script = GmApiSource.deliverCallbacks(
            callbacks,
            response?.let { JSONObject.quote(it.toString()) },
            cleanupNames = cleanup,
        ) ?: return null
        if (placeholder == null || binaryChunks == null) return script
        val idx = script.indexOf(placeholder)
        if (idx < 0) return script
        val totalChunkLen = binaryChunks.sumOf(String::length)
        return buildString(script.length - placeholder.length + totalChunkLen) {
            append(script, 0, idx)
            for (chunk in binaryChunks) append(chunk)
            append(script, idx + placeholder.length, script.length)
        }
    }

    private fun collectRegisteredCallbacks(details: JSONObject): Array<String> {
        val list = ArrayList<String>(8)
        for (key in CALLBACK_KEYS) {
            details.optString(key).takeIf(String::isNotEmpty)?.let(list::add)
        }
        details.optJSONObject("upload")?.optString("onprogress")?.takeIf(String::isNotEmpty)?.let(list::add)
        return list.toTypedArray()
    }

    private class ResponseTooLarge : Exception()

    companion object {
        private const val TAG = "ViaUserscript"
        private const val MAX_RESPONSE = 8_388_608
        private const val MAX_CONCURRENT = 8
        private const val MAX_QUEUED = 64
        private const val BASE64_CHUNK_BYTES = 24_576 // 24KiB (multiple of 3 -> no intermediate '=' padding)
        private const val LARGE_PAYLOAD_THRESHOLD = 65_536

        private val CALLBACK_KEYS = arrayOf(
            "onabort",
            "onerror",
            "onload",
            "onloadstart",
            "onprogress",
            "onreadystatechange",
            "ontimeout",
        )

        private val mainHandler = Handler(Looper.getMainLooper())
        private val asyncConcurrency = SuspendSemaphore(MAX_CONCURRENT)
        private val syncPermit = Semaphore(MAX_CONCURRENT)
        private val largeEvalPermit = Semaphore(1, true)
        private val queuedCount = AtomicInteger(0)
    }
}

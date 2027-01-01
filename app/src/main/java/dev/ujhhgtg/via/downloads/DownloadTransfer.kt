package dev.ujhhgtg.via.downloads

import android.content.Context
import android.os.SystemClock
import dev.ujhhgtg.via.engine.Engines
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.request
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.io.IOException
import java.io.InterruptedIOException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/** m5.e/d and i5.b: probe first, persisted range chunks, bounded retries and one-connection fallback. */
internal class DownloadTransfer(
    private val context: Context?,
    initial: DownloadRecord,
    private val repository: DownloadChunkStore,
    private val control: DownloadControl,
    private val update: (DownloadRecord, Long) -> Unit,
    private val observeProgress: Boolean = true,
    private val httpClient: HttpClient = DownloadNetwork.client,
    private val isNetworkAvailable: () -> Boolean = { DownloadNetwork.isAvailable(requireNotNull(context)) },
    private val cookieProvider: suspend (String) -> String? = { Engines.backend.cookies.get(it) },
    private val openOutput: (DownloadRecord) -> DownloadOutput = { DownloadOutput.open(requireNotNull(context), it) },
    private val timeMillis: () -> Long = { SystemClock.elapsedRealtime() },
) {
    constructor(
        context: Context,
        initial: DownloadRecord,
        repository: DownloadRepository,
        control: DownloadControl,
        update: (DownloadRecord, Long) -> Unit,
        observeProgress: Boolean = true,
    ) : this(
        context = context,
        initial = initial,
        repository = repository.asChunkStore(),
        control = control,
        update = update,
        observeProgress = observeProgress,
    )

    private var record = initial
    private var chunks = emptyList<DownloadChunk>()
    private var progressTime = timeMillis()
    private var progressBytes = 0L
    private var speed = 0L
    init {
        control.pauseAction = {
            control.paused = true
            // m5.e.a reports pause immediately while probe/output preparation has no chunk workers.
            if (!control.hasChunkWorkers && !record.isComplete && !record.isFailed) status(DownloadState.PAUSED)
        }
    }

    suspend fun run(): DownloadRecord {
        try {
            if (record.isComplete) return record
            checkStopped()
            if (record.flags and 2 == 0) { status(DownloadState.CONNECTING); probe() }
            status(DownloadState.DOWNLOADING)
            var failure = transferChunks()
            if (failure != null && failure.code != 1 && failure.code != 32) {
                val nonResumable = failure.code == 24 || failure.code == 416
                val fallback = nonResumable && (record.flags and 1 != 0 || record.chunks != 1) ||
                    failure.code in 400..499 && record.chunks != 1
                if (fallback) {
                    record = record.copy(
                        chunks = 1,
                        downloadedSize = 0,
                        flags = if (nonResumable) record.flags and 1.inv() else record.flags,
                    )
                    repository.clearChunks(record.id)
                    failure = transferChunks()
                }
            }
            if (failure != null) throw failure
            val downloaded = chunks.sumOf { it.downloaded }
            val finalDownloaded = maxOf(record.downloadedSize, downloaded)
            if (finalDownloaded != record.downloadedSize || record.totalSize <= 0 || record.errorMessage != null) {
                record = record.copy(
                    downloadedSize = finalDownloaded,
                    totalSize = if (record.totalSize > 0) record.totalSize else finalDownloaded,
                    errorMessage = null,
                )
            }
            status(DownloadState.COMPLETE)
        } catch (error: CancellationException) { throw error }
        catch (error: Exception) {
            val failure =
                error as? DownloadFailure ?: DownloadFailure(if (control.paused) 1 else 20, error)
            val state = when (failure.code) { 1 -> DownloadState.PAUSED; 32 -> DownloadState.WAITING_NETWORK; else -> DownloadState.FAILED }
            val previousState = record.state
            record = record.copy(state = state, errorMessage = if (state == DownloadState.FAILED) failure.message else record.errorMessage)
            if (!control.deleted && state != previousState) update(record, speed)
        }
        return record
    }

    private fun status(value: Int) { if (record.state == value) return; record = record.copy(state = value); if (!control.deleted) update(record, speed) }
    private fun checkStopped() { if (control.paused || control.deleted || Thread.currentThread().isInterrupted) throw DownloadFailure(1) }
    private fun checkNetwork() { if (!isNetworkAvailable()) throw DownloadFailure(32) }

    /** m5.e.j advances Referer/User-Agent choices only after receiving an HTTP response. */
    private suspend fun probe() {
        checkNetwork()
        val original = record.url ?: throw DownloadFailure(21)
        val referer = record.headers["Referer"] ?: record.headers["referer"]
        val agent = record.headers["User-Agent"]
        val referers = if (!referer.isNullOrEmpty()) if (referer == original) listOf(null, referer) else listOf(null, original, referer)
            else listOf(original, null)
        val agents = if (agent == null) listOf(null) else listOf(null, agent)
        var referenceIndex = referers.lastIndex
        var agentIndex = agents.lastIndex
        var error: DownloadFailure? = null
        var transportFailures = 0
        while (referenceIndex >= 0 && agentIndex >= 0) {
            checkStopped()
            val ref = referers[referenceIndex]
            val ua = agents[agentIndex]
            record = record.copy(url = original)
            try {
                val accepted = connection(original, headers = { http, sameOrigin ->
                    error = null
                    record.headers.forEach { (name, value) ->
                        if (name.equals("Referer", true) || name.equals("User-Agent", true) || name.equals("Cookie", true)) return@forEach
                        if (!sameOrigin && name.equals("Authorization", true)) return@forEach
                        http.header(name, value)
                    }
                    if (sameOrigin && http.headers["Cookie"] == null) {
                        record.headers.entries.firstOrNull { it.key.equals("Cookie", true) }?.let { http.headers["Cookie"] = it.value }
                    }
                    ref?.let { http.headers[HEADER_REFERER] = it }; ua?.let { http.headers[HEADER_USER_AGENT] = it }
                }, redirected = { record = record.copy(url = it) }) { http, sameOrigin ->
                    checkStopped()
                    transportFailures = 0
                    referenceIndex--
                    if (referenceIndex < 0) { agentIndex--; if (agentIndex >= 0) referenceIndex = referers.lastIndex }
                    if (http.status.value != 200 && http.status.value != 206) throw DownloadFailure.http(http)
                    acceptMetadata(http, ref, ua, sameOrigin)
                }
                if (accepted) return
            } catch (failure: DownloadFailure) {
                error = failure
                if (control.paused || control.deleted || failure.code in setOf(1, 21, 22, 23, 25)) throw failure
                if (failure.code == 20 && ++transportFailures >= 2) throw failure
            }
        }
        error?.let { throw it }
    }

    private fun acceptMetadata(http: HttpResponse, referer: String?, userAgent: String?, sameOrigin: Boolean): Boolean {
        var mime = http.headers["Content-Type"]?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)?.takeIf(String::isNotEmpty)
        var extension = DownloadMimeTypes.extension(mime)
        if (mime == null || mime == "application/octet-stream") {
            val name = DownloadFiles.name(http.request.url.toString(), http.headers["Content-Disposition"], null)
            if ('.' in name) { extension = name.substringAfterLast('.'); mime = DownloadMimeTypes.mime(extension, mime) }
        }
        val html = mime == "text/html" || extension == "html" || extension == "htm"
        if (html != (record.mimeType == "text/html")) return false
        var name = record.name
        if (record.flags and 4 != 0 && mime != null && !mime.equals(record.mimeType, true)) {
            if (!extension.isNullOrEmpty() && extension != "bin") name = name.substringBeforeLast('.', name) + ".$extension"
            record = record.copy(name = name, mimeType = mime)
        }
        var total = if (http.headers["Transfer-Encoding"] == null) http.headers["Content-Length"]?.toLongOrNull() ?: -1 else -1
        if (total == -1L) total = DownloadNetwork.contentRangeLength(http.headers["Content-Range"])
        var resumable = http.headers["Accept-Ranges"].equals("bytes", true) || http.headers["Content-Range"] != null
        if (html) { total = -1; resumable = false }
        val headers = record.headers.toMutableMap()
        if (!sameOrigin) {
            headers.keys.removeAll { it.equals("Cookie", true) || it.equals("Authorization", true) }
        }
        http.headers["ETag"]?.takeIf(String::isNotEmpty)?.let { headers["ETag"] = it }
        if (referer == null) headers.remove("Referer") else headers["Referer"] = referer
        if (userAgent == null) headers.remove("User-Agent") else headers["User-Agent"] = userAgent
        val count = if (total > 0 && resumable) minOf(maxOf(1, record.chunks), maxOf(1, kotlin.math.ceil(total.toFloat() / 1_048_576f).toInt())) else 1
        if (total <= 0) resumable = false
        record = record.copy(totalSize = total, headers = headers, chunks = count,
            flags = ((record.flags or 2) and 1.inv()) or if (resumable) 1 else 0)
        update(record, speed)
        return true
    }

    private suspend fun transferChunks(): DownloadFailure? {
        checkStopped()
        chunks = repository.chunks(record.id).ifEmpty {
            val ranges = if (record.totalSize > 0 && record.flags and 1 != 0) {
                val width = record.totalSize / record.chunks
                List(record.chunks) { index -> val start = index * width
                    DownloadChunk(taskId = record.id, start = start, length = if (index == record.chunks - 1) record.totalSize - start else width) }
            } else listOf(DownloadChunk(taskId = record.id, start = 0, length = 0))
            repository.createChunks(ranges)
        }
        val sharedSink = try {
            openOutput(record).also { sink ->
                val expected = if (record.flags and 1 != 0) record.totalSize else 0L
                val existing = sink.length()
                if (existing != expected) {
                    if (existing <= 0L) {
                        repository.resetChunks(record.id)
                        chunks.forEach { it.downloaded = 0 }
                    }
                    if (expected == 0L || existing == 0L) {
                        sink.resize(expected)
                    }
                }
            }
        } catch (failure: Exception) { return DownloadFailure(12, failure) }
        control.hasChunkWorkers = true
        try {
            val remaining = chunks.toMutableList()
            var attempts = remaining.size * 2
            var connections = remaining.size
            var failure: DownloadFailure? = null
            progressTime = timeMillis(); progressBytes = record.downloadedSize
            while (remaining.isNotEmpty() && attempts > 0) {
                checkStopped()
                val waiting = remaining.drop(connections).toMutableList()
                val tasks = remaining.take(connections)
                remaining.clear()
                var terminal = false
                failure = null
                coroutineScope {
                    val workers = tasks.map { chunk ->
                        async(Dispatchers.IO) {
                            try { transferChunk(chunk, sharedSink) } catch (error: CancellationException) { throw error } catch (e: Exception) { DownloadFailure(12, e) }
                        }
                    }
                    workers.forEachIndexed { index, worker ->
                        if (terminal) { worker.cancel(); return@forEachIndexed }
                        val result = worker.await()
                        if (result != null) {
                            attempts--; connections = maxOf(1, connections - 1); failure = result
                            if (result.code in setOf(503, 500, 20, 23, 31)) remaining += tasks[index] else terminal = true
                        }
                    }
                }
                if (terminal) return failure
                remaining += waiting
                if (remaining.isNotEmpty() && attempts > 0) {
                    delay(300.milliseconds)
                    if (failure == null) failure = DownloadFailure(30)
                }
            }
            if (remaining.isEmpty()) {
                try { sharedSink.sync() } catch (e: IOException) { return DownloadFailure(12, e) }
            }
            // Successful retry consumes every chunk; the previous error must not survive the finished round.
            return if (remaining.isEmpty()) null else failure
        } finally {
            try { sharedSink.close() } catch (_: IOException) { }
        }
    }

    private suspend fun transferChunk(chunk: DownloadChunk, output: DownloadOutput): DownloadFailure? {
        if (chunk.length > 0 && chunk.downloaded == chunk.length) return null
        if (record.flags and 1 == 0) chunk.downloaded = 0
        val resumed = chunk.downloaded > 0
        return try {
            checkNetwork()
            connection(record.url ?: throw DownloadFailure(21), headers = { http, sameOrigin ->
                var etag: String? = null
                record.headers.forEach { (key, value) ->
                    when {
                        key.equals("ETag", true) -> etag = value
                        key.equals("Referer", true) -> http.headers[HEADER_REFERER] = value
                        key.equals("Cookie", true) -> Unit
                        !sameOrigin && key.equals("Authorization", true) -> Unit
                        else -> http.header(key, value)
                    }
                }
                if (sameOrigin && http.headers["Cookie"] == null) {
                    record.headers.entries.firstOrNull { it.key.equals("Cookie", true) }?.let { http.headers["Cookie"] = it.value }
                }
                http.headers["Accept-Encoding"] = "identity"; http.headers["Connection"] = "close"
                if (resumed && etag != null) http.header("If-Match", etag)
                if (chunk.length > 0) http.header("Range", "bytes=${chunk.begin}-${chunk.end}")
            }) { http, _ ->
                if (http.status.value != 200 && http.status.value != 206) throw DownloadFailure.http(http)
                if (http.status.value == 200 && (resumed || chunk.start > 0L || chunks.size > 1)) throw DownloadFailure(24)
                if (record.flags and 1 == 0 && chunks.size == 1) {
                    try { if (output.length() > 0L) output.resize(0L) } catch (failure: IOException) { throw DownloadFailure(12, failure) }
                }
                readChunk(http, chunk, output)
            }
            null
        } catch (failure: DownloadFailure) { failure }
    }

    /** Writes chunk bytes via positional pwrite on the single shared [DownloadOutput] fd. */
    private suspend fun readChunk(http: HttpResponse, chunk: DownloadChunk, output: DownloadOutput) {
        checkStopped()
        // HTTP/2 omits Connection and Transfer-Encoding, so unknown-length single-connection responses
        // legitimately arrive with no Content-Length and stream until EOF (END_STREAM).
        val length = if (http.headers["Transfer-Encoding"] == null) http.headers["Content-Length"]?.toLongOrNull() else null
        if (chunk.length <= 0) {
            if (chunk.start != 0L) throw DownloadFailure(24)
            if (length != null && length > 0) {
                chunk.length = length
                updateTotalSize(length)
            }
        } else if (length != null && length > chunk.length) {
            throw DownloadFailure(24)
        }
        val input = http.bodyAsChannel()
        val buffer = ByteArray(32_768)
        var last = timeMillis()
        fun report(forced: Boolean) {
            val now = timeMillis()
            if (forced || now - last > 1000) {
                last = now
                publishProgress(chunk, forced)
            }
        }
        while (true) {
            checkStopped()
            val count = try {
                // Ktor 3's ByteReadChannel.readAvailable returns -1 immediately when isClosedForRead
                // becomes true due to a producer failure without rethrowing closedCause.
                input.readAvailable(buffer).also {
                    if (it == -1) input.closedCause?.let { cause -> throw cause }
                }
            } catch (failure: SocketTimeoutException) {
                throw DownloadFailure(23, failure)
            } catch (failure: IOException) {
                throw DownloadFailure(20, failure)
            }
            if (count == -1) break
            val toWrite = if (chunk.length > 0) minOf(count.toLong(), chunk.length - chunk.downloaded).toInt() else count
            if (toWrite > 0) {
                try { output.writeAt(chunk.begin, buffer, 0, toWrite) } catch (failure: IOException) { throw DownloadFailure(12, failure) }
                chunk.downloaded += toWrite
            }
            report(false)
            if (chunk.length > 0 && chunk.downloaded >= chunk.length) break
        }
        report(true)
        if (chunk.length > 0 && abs(chunk.downloaded - chunk.length) > 1) throw DownloadFailure(31)
    }

    @Synchronized private fun updateTotalSize(length: Long) {
        if (record.totalSize <= 0) record = record.copy(totalSize = length)
    }

    /** h5.a writes the notifying chunk only after the task-level one-second/completion gate. */
    @Synchronized private fun publishProgress(chunk: DownloadChunk, forced: Boolean = false) {
        if (!observeProgress) return // m5.f.b uses h5.b: no task/chunk persistence callbacks.
        val now = timeMillis()
        val elapsed = now - progressTime
        if (!forced && elapsed <= 1000 && (chunk.downloaded != chunk.length || record.downloadedSize == record.totalSize)) return
        progressTime = now
        val downloaded = chunks.sumOf { it.downloaded }
        val instant = (if (downloaded < progressBytes) downloaded else downloaded - progressBytes) * 1000 / maxOf(100, elapsed)
        speed = if (record.totalSize in 1..downloaded) -1 else if (speed == 0L) instant else (speed * 3 + instant) / 4
        record = record.copy(downloadedSize = downloaded)
        progressBytes = downloaded
        repository.saveChunk(chunk)
        if (!control.deleted) update(record, speed)
    }

    /** i5.b applies fresh cookies per redirect and caps the original redirect traversal at five requests. */
    private suspend fun <T> connection(initial: String, headers: (HttpRequestBuilder, Boolean) -> Unit, redirected: (String) -> Unit = {},
        block: suspend (HttpResponse, Boolean) -> T): T {
        val origin = try { URL(initial) } catch (failure: MalformedURLException) { throw DownloadFailure(21, failure) }
        var url = initial
        repeat(5) {
            val target = try { URL(url) } catch (failure: MalformedURLException) { throw DownloadFailure(21, failure) }
            val sameOrigin = sameOrigin(origin, target)
            // Assigned only when the hop is a redirect; otherwise the block's result is returned below.
            var next: String? = null
            try {
                val cookie = cookieProvider(url)
                val result = httpClient.prepareGet(url) {
                    this.headers["Accept-Encoding"] = "identity"
                    cookie?.let { this.headers["Cookie"] = it }
                    headers(this, sameOrigin)
                }.execute { http ->
                    when (http.status.value) {
                        301, 302, 303, 307, 308 -> {
                            next = try { URL(target, http.headers["Location"]).toString() }
                                catch (failure: MalformedURLException) { throw DownloadFailure(21, failure) }
                            null
                        }
                        else -> Box(block(http, sameOrigin))
                    }
                }
                if (result != null) return result.value
            } catch (failure: DownloadFailure) { throw failure }
            catch (failure: IOException) { throw connectionFailure(failure) }
            url = next ?: throw DownloadFailure(21)
            redirected(url)
        }
        throw DownloadFailure(25)
    }

    private fun sameOrigin(a: URL, b: URL): Boolean =
        a.protocol.equals(b.protocol, true) &&
            a.host.equals(b.host, true) &&
            (a.port.takeIf { it != -1 } ?: a.defaultPort) == (b.port.takeIf { it != -1 } ?: b.defaultPort)

    private class Box<T>(val value: T)
    private companion object {
        const val HEADER_REFERER = "Referer"
        const val HEADER_USER_AGENT = "User-Agent"
    }

    private fun connectionFailure(failure: IOException) = DownloadFailure(when (failure) {
        is SocketTimeoutException -> 23
        is InterruptedIOException -> 1
        is UnknownHostException -> 21
        else -> 20
    }, failure)

}

internal class DownloadControl(val pausable: Boolean = true) {
    @Volatile var paused = false
    @Volatile var deleted = false
    @Volatile var hasChunkWorkers = false
    var pauseAction: (() -> Unit)? = null
}
internal class DownloadFailure(val code: Int, cause: Throwable? = null, message: String? = null) : IOException(message ?: when (code) {
    1 -> "User Cancel"; 2 -> "Unsupported Protocol"; 11 -> "Can Not Create File"; 12 -> "Can Not Write File"
    20 -> "Http Data Error"; 21 -> "Http Bad Request"; 22 -> "Certificate Error"; 23 -> "Network Timeout"
    24 -> "Non Resumable"; 25 -> "Too Many Redirects"; 30 -> "Task Submit Failed"; 31 -> "Chunk Verify Failed"
    32 -> "No Network Connection"; 40 -> "Decode Error"; else -> null
}, cause) {
    companion object { fun http(http: HttpResponse) = DownloadFailure(http.status.value, message = "HTTP Error: ${http.status.value} ${http.status.description}") }
}

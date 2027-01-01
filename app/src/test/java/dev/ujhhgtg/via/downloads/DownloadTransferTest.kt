package dev.ujhhgtg.via.downloads

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.Source
import okio.Timeout
import okio.buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger

class DownloadTransferTest {
    @Test fun http2RedirectedZipWithoutContentLengthCompletesWithActualSize() = runBlocking {
        val payload = ByteArray(96 * 1024) { (it % 251).toByte() }
        val client = mockClient { request ->
            when (request.url.host) {
                "github.com" -> Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_2)
                    .code(302)
                    .message("Found")
                    .header("Location", "https://codeload.github.com/octocat/repo/zip/refs/heads/main")
                    .body(streamingBody(ByteArray(0), "text/html"))
                    .build()
                "codeload.github.com" -> Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_2)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "application/zip")
                    .header("Content-Disposition", "attachment; filename=repo-main.zip")
                    .body(streamingBody(payload, "application/zip"))
                    .build()
                else -> error("Unexpected host: ${request.url}")
            }
        }
        val destination = File.createTempFile("via-transfer-h2-", ".zip")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 1,
                    name = "repo-main.zip",
                    url = "https://github.com/octocat/repo/archive/refs/heads/main.zip",
                    mimeType = "application/zip",
                    chunks = 8,
                    flags = 1,
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertNull(result.errorMessage)
            assertEquals(payload.size.toLong(), result.downloadedSize)
            assertEquals(payload.size.toLong(), result.totalSize)
            assertEquals("https://codeload.github.com/octocat/repo/zip/refs/heads/main", result.url)
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun http1ChunkedResponseWithoutContentLengthCompletes() = runBlocking {
        val payload = "chunked-zip-content".repeat(2048).toByteArray()
        val client = mockClient { request ->
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/zip")
                .header("Transfer-Encoding", "gzip, chunked")
                .body(streamingBody(payload, "application/zip"))
                .build()
        }
        val destination = File.createTempFile("via-transfer-chunked-", ".zip")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 2,
                    name = "archive.zip",
                    url = "https://example.com/archive.zip",
                    mimeType = "application/zip",
                    chunks = 8,
                    flags = 1,
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertNull(result.errorMessage)
            assertEquals(payload.size.toLong(), result.downloadedSize)
            assertEquals(payload.size.toLong(), result.totalSize)
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun emptyZeroByteHttp2FileCompletesWithoutNonResumableError() = runBlocking {
        val client = mockClient { request ->
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/octet-stream")
                .header("Content-Length", "0")
                .body(fixedBody(ByteArray(0), "application/octet-stream"))
                .build()
        }
        val destination = File.createTempFile("via-transfer-empty-", ".bin")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 3,
                    name = "empty.bin",
                    url = "https://example.com/empty.bin",
                    mimeType = "application/octet-stream",
                    chunks = 8,
                    flags = 1,
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertNull(result.errorMessage)
            assertEquals(0L, result.downloadedSize)
            assertEquals(0L, result.totalSize)
            assertEquals(0, destination.readBytes().size)
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun resumableSingleChunkFallsBackWhenServerReturns200OnResume() = runBlocking {
        val payload = ByteArray(128 * 1024) { (it % 199).toByte() }
        val requests = AtomicInteger(0)
        val client = mockClient { request ->
            requests.incrementAndGet()
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/zip")
                .header("Content-Length", payload.size.toString())
                .body(fixedBody(payload, "application/zip"))
                .build()
        }
        val destination = File.createTempFile("via-transfer-resume-fallback-", ".zip")
        destination.writeBytes(ByteArray(payload.size))
        val store = MemoryChunkStore().apply {
            createChunks(listOf(DownloadChunk(taskId = 4, start = 0, length = payload.size.toLong(), downloaded = 32 * 1024L)))
        }
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 4,
                    name = "small.zip",
                    url = "https://example.com/small.zip",
                    mimeType = "application/zip",
                    downloadedSize = 32 * 1024L,
                    totalSize = payload.size.toLong(),
                    chunks = 1,
                    flags = 3, // probed + resumable
                ),
                repository = store,
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertNull(result.errorMessage)
            assertEquals(2, requests.get())
            assertEquals(0, result.flags and 1)
            assertEquals(payload.size.toLong(), result.downloadedSize)
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun multiChunkFallsBackWhenServerIgnoresRangeWithoutContentLength() = runBlocking {
        val payload = ByteArray(2 * 1024 * 1024) { (it % 239).toByte() }
        val client = mockClient { request ->
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/zip")
                .body(streamingBody(payload, "application/zip"))
                .build()
        }
        val destination = File.createTempFile("via-transfer-multichunk-fallback-", ".zip")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 5,
                    name = "multi.zip",
                    url = "https://example.com/multi.zip",
                    mimeType = "application/zip",
                    totalSize = payload.size.toLong(),
                    chunks = 2,
                    flags = 3, // probed + resumable
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertNull(result.errorMessage)
            assertEquals(1, result.chunks)
            assertEquals(0, result.flags and 1)
            assertEquals(payload.size.toLong(), result.downloadedSize)
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun nonResumableRetryTruncatesPartialPreviousAttempt() = runBlocking {
        val firstPartial = ByteArray(128 * 1024) { 0x5A }
        val finalPayload = ByteArray(48 * 1024) { (it % 127).toByte() }
        val attempt = AtomicInteger(0)
        val client = mockClient { request ->
            val body = if (attempt.incrementAndGet() == 1) {
                failingStreamingBody(firstPartial, "application/zip")
            } else {
                streamingBody(finalPayload, "application/zip")
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/zip")
                .body(body)
                .build()
        }
        val destination = File.createTempFile("via-transfer-retry-truncate-", ".zip")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 6,
                    name = "retry.zip",
                    url = "https://example.com/retry.zip",
                    mimeType = "application/zip",
                    totalSize = -1,
                    chunks = 1,
                    flags = 2, // probed, non-resumable
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertEquals(2, attempt.get())
            assertEquals(finalPayload.size.toLong(), result.downloadedSize)
            assertEquals(finalPayload.size.toLong(), result.totalSize)
            assertArrayEquals(finalPayload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun smallBufferedStreamingFailureDoesNotCompleteSilently() = runBlocking {
        val firstPartial = ByteArray(1024) { 0x33 }
        val finalPayload = ByteArray(2048) { (it % 113).toByte() }
        val attempt = AtomicInteger(0)
        val client = mockClient { request ->
            val body = if (attempt.incrementAndGet() == 1) {
                failingStreamingBody(firstPartial, "application/zip")
            } else {
                streamingBody(finalPayload, "application/zip")
            }
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(200)
                .message("OK")
                .header("Content-Type", "application/zip")
                .body(body)
                .build()
        }
        val destination = File.createTempFile("via-transfer-small-fail-", ".zip")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 12,
                    name = "small-retry.zip",
                    url = "https://example.com/small-retry.zip",
                    mimeType = "application/zip",
                    totalSize = -1,
                    chunks = 1,
                    flags = 2, // probed, non-resumable
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertEquals(2, attempt.get())
            assertEquals(finalPayload.size.toLong(), result.downloadedSize)
            assertEquals(finalPayload.size.toLong(), result.totalSize)
            assertArrayEquals(finalPayload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun socketTimeoutDuringProbeFailsAsTimeoutInsteadOfPausing() = runBlocking {
        val client = mockClient { throw SocketTimeoutException("read timed out") }
        val destination = File.createTempFile("via-transfer-timeout-", ".zip")
        try {
            val result = withTimeout(2_000) {
                DownloadTransfer(
                    context = null,
                    initial = DownloadRecord(
                        id = 7,
                        name = "timeout.zip",
                        url = "https://example.com/timeout.zip",
                        mimeType = "application/zip",
                        chunks = 8,
                        flags = 1,
                    ),
                    repository = MemoryChunkStore(),
                    control = DownloadControl(),
                    update = { _, _ -> },
                    httpClient = client,
                    isNetworkAvailable = { true },
                    cookieProvider = { null },
                    openOutput = { FileOutput(destination) },
                    timeMillis = { 100L },
                ).run()
            }

            assertEquals(DownloadState.FAILED, result.state)
            assertEquals("Network Timeout", result.errorMessage)
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun redirectLoopDuringProbeFailsInsteadOfLoopingForever() = runBlocking {
        val requests = AtomicInteger(0)
        val client = mockClient { request ->
            if (requests.incrementAndGet() > 20) error("Infinite probe retry loop detected")
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(302)
                .message("Found")
                .header("Location", "https://example.com/loop.zip")
                .body(fixedBody(ByteArray(0), "text/html"))
                .build()
        }
        val destination = File.createTempFile("via-transfer-loop-", ".zip")
        try {
            val result = withTimeout(2_000) {
                DownloadTransfer(
                    context = null,
                    initial = DownloadRecord(
                        id = 8,
                        name = "loop.zip",
                        url = "https://example.com/loop.zip",
                        mimeType = "application/zip",
                        chunks = 8,
                        flags = 1,
                    ),
                    repository = MemoryChunkStore(),
                    control = DownloadControl(),
                    update = { _, _ -> },
                    httpClient = client,
                    isNetworkAvailable = { true },
                    cookieProvider = { null },
                    openOutput = { FileOutput(destination) },
                    timeMillis = { 100L },
                ).run()
            }

            assertEquals(DownloadState.FAILED, result.state)
            assertEquals("Too Many Redirects", result.errorMessage)
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun persistentIoFailureDuringProbeTerminatesInsteadOfLoopingForever() = runBlocking {
        val requests = AtomicInteger(0)
        val client = mockClient {
            if (requests.incrementAndGet() > 20) error("Infinite probe retry loop detected")
            throw IOException("connection refused")
        }
        val destination = File.createTempFile("via-transfer-io-", ".zip")
        try {
            val result = withTimeout(2_000) {
                DownloadTransfer(
                    context = null,
                    initial = DownloadRecord(
                        id = 9,
                        name = "io.zip",
                        url = "https://example.com/io.zip",
                        mimeType = "application/zip",
                        chunks = 8,
                        flags = 1,
                    ),
                    repository = MemoryChunkStore(),
                    control = DownloadControl(),
                    update = { _, _ -> },
                    httpClient = client,
                    isNetworkAvailable = { true },
                    cookieProvider = { null },
                    openOutput = { FileOutput(destination) },
                    timeMillis = { 100L },
                ).run()
            }

            assertEquals(DownloadState.FAILED, result.state)
            assertEquals("Http Data Error", result.errorMessage)
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun crossOriginRedirectDoesNotLeakCookieOrAuthorizationAndDoesNotDuplicateCookie() = runBlocking {
        val payload = "release-asset".toByteArray()
        val seenOriginCookies = mutableListOf<List<String>>()
        val seenCdnCookies = mutableListOf<List<String>>()
        val seenCdnAuth = mutableListOf<List<String>>()
        val client = mockClient { request ->
            when (request.url.host) {
                "github.com" -> {
                    seenOriginCookies += request.headers("Cookie")
                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_2)
                        .code(302)
                        .message("Found")
                        .header("Location", "https://objects.githubusercontent.com/asset.zip?sig=abc")
                        .body(fixedBody(ByteArray(0), "text/html"))
                        .build()
                }
                "objects.githubusercontent.com" -> {
                    seenCdnCookies += request.headers("Cookie")
                    seenCdnAuth += request.headers("Authorization")
                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_2)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "application/zip")
                        .header("Content-Length", payload.size.toString())
                        .body(fixedBody(payload, "application/zip"))
                        .build()
                }
                else -> error("Unexpected host: ${request.url}")
            }
        }
        val destination = File.createTempFile("via-transfer-redirect-auth-", ".zip")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 10,
                    name = "asset.zip",
                    url = "https://github.com/octocat/repo/releases/download/v1/asset.zip",
                    headers = mapOf(
                        "Cookie" to "session=secret",
                        "Authorization" to "Bearer top-secret",
                    ),
                    mimeType = "application/zip",
                    chunks = 8,
                    flags = 1,
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { url -> if ("github.com" in url) "session=secret" else null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertEquals(listOf(listOf("session=secret")), seenOriginCookies)
            assertEquals(listOf(emptyList<String>(), emptyList()), seenCdnCookies)
            assertEquals(listOf(emptyList<String>(), emptyList()), seenCdnAuth)
            assertArrayEquals(payload, destination.readBytes())
        } finally {
            client.close()
            destination.delete()
        }
    }

    @Test fun uppercaseContentTypeWithoutParametersIsNormalizedDuringProbe() = runBlocking {
        val payload = "zip-bytes".toByteArray()
        val client = mockClient { request ->
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_2)
                .code(200)
                .message("OK")
                .header("Content-Type", "APPLICATION/ZIP")
                .header("Content-Length", payload.size.toString())
                .body(fixedBody(payload, "application/zip"))
                .build()
        }
        val destination = File.createTempFile("via-transfer-upper-mime-", ".bin")
        try {
            val result = DownloadTransfer(
                context = null,
                initial = DownloadRecord(
                    id = 11,
                    name = "file.bin",
                    url = "https://example.com/file",
                    mimeType = "application/octet-stream",
                    chunks = 1,
                    flags = 5, // flag 4 enables updating name/mimeType from probe
                ),
                repository = MemoryChunkStore(),
                control = DownloadControl(),
                update = { _, _ -> },
                httpClient = client,
                isNetworkAvailable = { true },
                cookieProvider = { null },
                openOutput = { FileOutput(destination) },
                timeMillis = { 100L },
            ).run()

            assertEquals(DownloadState.COMPLETE, result.state)
            assertEquals("application/zip", result.mimeType)
            assertEquals("file.zip", result.name)
        } finally {
            client.close()
            destination.delete()
        }
    }

    private fun mockClient(handler: (Request) -> Response): HttpClient = HttpClient(OkHttp) {
        followRedirects = false
        engine {
            addInterceptor(Interceptor { chain -> handler(chain.request()) })
        }
    }

    private fun streamingBody(bytes: ByteArray, contentType: String): ResponseBody = object : ResponseBody() {
        private val source = Buffer().write(bytes)
        override fun contentType() = contentType.toMediaType()
        override fun contentLength(): Long = -1L
        override fun source(): BufferedSource = source
    }

    private fun failingStreamingBody(partial: ByteArray, contentType: String): ResponseBody = object : ResponseBody() {
        private val source: BufferedSource = object : Source {
            private var offset = 0
            override fun read(sink: Buffer, byteCount: Long): Long {
                if (offset >= partial.size) throw IOException("connection reset")
                val count = minOf(byteCount, (partial.size - offset).toLong()).toInt()
                sink.write(partial, offset, count)
                offset += count
                return count.toLong()
            }
            override fun timeout(): Timeout = Timeout.NONE
            override fun close() = Unit
        }.buffer()

        override fun contentType() = contentType.toMediaType()
        override fun contentLength(): Long = -1L
        override fun source(): BufferedSource = source
    }

    private fun fixedBody(bytes: ByteArray, contentType: String): ResponseBody = object : ResponseBody() {
        private val source = Buffer().write(bytes)
        override fun contentType() = contentType.toMediaType()
        override fun contentLength(): Long = bytes.size.toLong()
        override fun source(): BufferedSource = source
    }

    private class MemoryChunkStore : DownloadChunkStore {
        private var nextId = 1L
        private val store = linkedMapOf<Long, MutableList<DownloadChunk>>()

        override fun chunks(taskId: Long): List<DownloadChunk> = store[taskId].orEmpty().toList()

        override fun createChunks(chunks: List<DownloadChunk>): List<DownloadChunk> {
            val taskId = chunks.firstOrNull()?.taskId ?: return emptyList()
            val created = chunks.map { it.copy(id = nextId++) }.toMutableList()
            store[taskId] = created
            return created.toList()
        }

        override fun clearChunks(id: Long): Boolean {
            store.remove(id)
            return true
        }

        override fun resetChunks(id: Long): Boolean {
            store[id]?.forEach { it.downloaded = 0 }
            return true
        }

        override fun saveChunk(chunk: DownloadChunk): Boolean = true
    }

    private class FileOutput(file: File) : DownloadOutput() {
        private val access = RandomAccessFile(file, "rw")
        override fun length() = access.length()
        override fun resize(value: Long) = access.setLength(value)
        override fun seek(value: Long) = access.seek(value)
        override fun write(bytes: ByteArray, offset: Int, length: Int) = access.write(bytes, offset, length)
        override fun sync() = access.fd.sync()
        override fun close() = access.close()
    }
}

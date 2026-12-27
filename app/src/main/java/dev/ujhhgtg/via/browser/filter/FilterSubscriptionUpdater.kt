package dev.ujhhgtg.via.browser.filter

import dev.ujhhgtg.via.common.httpClient
import dev.ujhhgtg.via.data.BrowserPreferences
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.FileReader
import java.io.IOException
import java.io.LineNumberReader
import java.util.UUID

/** Atomic adblock subscription updater aligned with Via 7.7.0 FilterUtils. */
object FilterSubscriptionUpdater {
    enum class DownloadResult { FAILED, UNCHANGED, CHANGED }

    data class UpdateResult(val subscription: FilterStore.Subscription, val status: DownloadResult)

    suspend fun update(store: FilterStore, record: FilterStore.Subscription): FilterStore.Subscription =
        updateWithResult(store, record).subscription

    suspend fun updateWithResult(store: FilterStore, record: FilterStore.Subscription): UpdateResult {
        val target = record.filePath?.let(::File) ?: File(store.root, "${UUID.randomUUID()}.txt")
        val status = try {
            downloadAtomically(record.url, target)
        } catch (first: CancellationException) {
            throw first
        } catch (first: Exception) {
            val fallback = fallbackUrl(record.url) ?: throw first
            downloadAtomically(fallback, target)
        }
        if (status == DownloadResult.FAILED) {
            throw IOException("Failed to download valid filter subscription from ${record.url}")
        }
        val updated = readMetadata(record.copy(filePath = target.path), target)
        return UpdateResult(updated, status)
    }

    /** Runs on the app's update worker, with per-file cutoff and unchanged-file skipping. */
    suspend fun updateDue(store: FilterStore, preferences: BrowserPreferences, now: Long = System.currentTimeMillis()): Int {
        val interval = preferences.filterSubscriptionUpdateInterval
        val cutoff = now - interval
        if (interval < 3_600_000L || preferences.filterSubscriptionLastUpdated >= cutoff) return 0
        val records = store.readSubscriptions()
        if (records.isEmpty()) return 0
        var changedCount = 0
        val updated = records.map { record ->
            if (!record.enabled || (record.filePath?.let { File(it).lastModified() } ?: 0L) >= cutoff) {
                record
            } else {
                try {
                    val result = updateWithResult(store, record)
                    if (result.status == DownloadResult.CHANGED) changedCount++
                    result.subscription
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    record
                }
            }
        }
        store.writeSubscriptions(updated)
        preferences.filterSubscriptionLastUpdated = System.currentTimeMillis()
        return changedCount
    }

    internal suspend fun downloadAtomically(url: String, target: File): DownloadResult {
        val response = httpClient.get(url) {
            timeout {
                connectTimeoutMillis = 5_000
                socketTimeoutMillis = 15_000
            }
            header(
                "User-Agent",
                "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_4) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/83.0.4103.116 Safari/537.36",
            )
        }
        if (response.status.value != 200) {
            throw IOException("HTTP ${response.status.value}")
        }
        val expectedLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
        val bytes = response.bodyAsBytes()
        return writeValidatedAtomically(bytes, expectedLength, target)
    }

    /**
     * Writes [bytes] to a sibling `.tmp` file, validates `Content-Length`, rejects HTML error pages,
     * ensures at least one valid filter rule parses, and atomically replaces [target] only if content changed.
     */
    internal fun writeValidatedAtomically(bytes: ByteArray, expectedLength: Long, target: File): DownloadResult {
        val absoluteTarget = target.absoluteFile
        absoluteTarget.parentFile?.mkdirs()
        val tempFile = File.createTempFile("subscription-", ".tmp", absoluteTarget.parentFile)
        try {
            FileOutputStream(tempFile).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (expectedLength >= 0L && tempFile.length() != expectedLength) {
                return DownloadResult.FAILED
            }
            if (!isValidFilterListFile(tempFile)) {
                return DownloadResult.FAILED
            }
            if (absoluteTarget.isFile && filesEqual(tempFile, absoluteTarget)) {
                if (!absoluteTarget.setLastModified(System.currentTimeMillis())) {
                    if (!tempFile.renameTo(absoluteTarget)) {
                        return DownloadResult.FAILED
                    }
                }
                return DownloadResult.UNCHANGED
            }
            return if (tempFile.renameTo(absoluteTarget)) DownloadResult.CHANGED else DownloadResult.FAILED
        } finally {
            tempFile.delete()
        }
    }

    internal fun isValidFilterListFile(file: File): Boolean {
        file.bufferedReader(Charsets.UTF_8).use { reader ->
            while (true) {
                val raw = reader.readLine() ?: return false
                val line = raw.trim()
                if (line.startsWith('<') && '>' in line) return false
                if (FilterParser.parse(line) != null) return true
            }
        }
    }

    internal fun filesEqual(first: File, second: File): Boolean {
        var remaining = first.length()
        if (remaining != second.length()) return false
        DataInputStream(FileInputStream(first)).use { a ->
            DataInputStream(FileInputStream(second)).use { b ->
                val bufA = ByteArray(8192)
                val bufB = ByteArray(8192)
                while (remaining > 0L) {
                    val chunk = minOf(remaining, bufA.size.toLong()).toInt()
                    a.readFully(bufA, 0, chunk)
                    b.readFully(bufB, 0, chunk)
                    for (i in 0 until chunk) {
                        if (bufA[i] != bufB[i]) return false
                    }
                    remaining -= chunk
                }
            }
        }
        return true
    }

    private fun readMetadata(record: FilterStore.Subscription, file: File): FilterStore.Subscription {
        if (!file.isFile) return record
        val metadata = mutableMapOf<String, String>()
        val size = LineNumberReader(FileReader(file)).use { reader ->
            for (index in 0 until 20) {
                val line = reader.readLine() ?: break
                if (line.startsWith('!')) {
                    for (key in listOf("Title", "Homepage", "License")) {
                        if (line.contains("$key:")) metadata[key] = line.substringAfter("$key:").trim()
                    }
                }
            }
            reader.skip(Long.MAX_VALUE)
            reader.lineNumber + 1
        }
        return record.copy(
            title = metadata["Title"] ?: record.title,
            homepage = metadata["Homepage"] ?: record.homepage,
            license = metadata["License"] ?: record.license,
            size = size,
        )
    }

    internal fun fallbackUrl(url: String): String? = when {
        url.startsWith("https://fastly.jsdelivr.net/") -> null
        url.startsWith("https://cdn.jsdelivr.net/") -> url.replaceFirst("https://cdn.jsdelivr.net/", "https://fastly.jsdelivr.net/")
        url.startsWith("https://raw.githubusercontent.com/") -> url.removePrefix("https://raw.githubusercontent.com/").split('/', limit = 4)
            .takeIf { it.size == 4 }?.let { "https://fastly.jsdelivr.net/gh/${it[0]}/${it[1]}@${it[2]}/${it[3]}" }
        url.startsWith("https://github.com/") -> "https://fastly.jsdelivr.net/gh/" + url.removePrefix("https://github.com/").replace("/blob/", "@")
        url.startsWith("https://unpkg.com/") -> "https://fastly.jsdelivr.net/npm/" + url.removePrefix("https://unpkg.com/")
        else -> null
    }
}

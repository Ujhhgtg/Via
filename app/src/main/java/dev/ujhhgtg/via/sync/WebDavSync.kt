package dev.ujhhgtg.via.sync

import android.content.Context
import dev.ujhhgtg.via.data.BookmarkCollection
import dev.ujhhgtg.via.data.BookmarkHtml
import dev.ujhhgtg.via.data.BrowserDatabase
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

/**
 * Upgraded WebDAV synchronizer aligned with Via 7.7.0 wormhole:
 * - Strong ETag / `If-None-Match` (304 fast-path) & `If-Match` / `If-None-Match: *` optimistic locking
 * - `bookmarks.html.lock` distributed lock with 15-minute stale recovery & safe token-verified release
 * - Bookmark conflict detection (`BookmarkSyncConflict`) & verified resolution (`BookmarkConflictChanged`)
 * - Retry-on-412 optimistic merge loop for favorites & settings
 * - Short-circuiting on fatal transport/auth errors (`WebDavFailure.fatal`)
 */
class WebDavSync(context: Context, database: BrowserDatabase) {
    enum class Operation { SYNC, PUSH, MERGE, PULL }

    data class Failure(
        val file: String,
        val code: Int,
        val message: String,
        val operation: Operation = Operation.SYNC,
        val cause: Throwable? = null,
    ) {
        val description: String get() = when (code) {
            101 -> "Cannot merge: "
            201 -> "Cannot push: "
            301 -> "Cannot pull: "
            else -> ""
        } + message

        val isFatal: Boolean get() = cause is WebDavException && cause.isFatal
    }

    data class Outcome(
        val succeeded: List<String> = emptyList(),
        val failures: List<Failure> = emptyList(),
        val conflict: BookmarkSyncConflict? = null,
        val isConflictResolution: Boolean = false,
    ) {
        val isSuccess: Boolean get() = failures.isEmpty() && conflict == null
        val isPartialFailure: Boolean get() = succeeded.isNotEmpty() && (failures.isNotEmpty() || conflict != null)
        val hasFatalFailure: Boolean get() = failures.any { it.isFatal }
    }

    private data class SectionState(
        val name: String,
        var modified: Long = 0L,
        var synced: Long = 0L,
        var etag: String? = null,
        var remoteDigest: String? = null,
        var localDigest: String? = null,
    )

    private val store = SyncConfigurationStore(context)
    private val sections = SyncDataSections(context, database)
    private var lastRun = 0L
    private val legacyTimestamps = File(store.directory, "timestamp.txt")
    private val stateFile = File(store.directory, "sync_state.json")
    private val lockTokenFile = File(store.directory, "bookmarks.lock.token")
    private var activeConfiguration: SyncConfiguration? = null
    private var states = linkedMapOf<String, SectionState>()

    fun lastSynced(): Long {
        val config = configuration() ?: return 0L
        return SyncDataSections.names(config.sections).maxOfOrNull { states[config.remotePath + it]?.synced ?: 0L } ?: 0L
    }

    private fun configuration(): SyncConfiguration? {
        val current = store.read()
        if (current != activeConfiguration) {
            if (current?.id != activeConfiguration?.id) lastRun = 0L
            states = loadState()
            activeConfiguration = current
        }
        return current
    }

    suspend fun run(operation: Operation, forced: Boolean = true): Outcome {
        val config = configuration() ?: return Outcome()
        if (!config.isConfigured || config.sections == 0) return Outcome()
        if (!forced && (!config.autoSync || System.currentTimeMillis() - lastRun < AUTO_SYNC_COOLDOWN_MS)) {
            return Outcome()
        }
        val succeeded = mutableListOf<String>()
        val failures = mutableListOf<Failure>()
        var conflict: BookmarkSyncConflict? = null
        var anyStateChanged = false

        WebDavClient(config).use { client ->
            for (name in SyncDataSections.names(config.sections)) {
                val path = config.remotePath + name
                val state = states.getOrPut(path) { SectionState(path) }
                try {
                    val changed = when (name) {
                        SyncDataSections.BOOKMARKS -> syncBookmarks(client, path, state, operation)
                        else -> syncTextSection(client, name, path, state, operation)
                    }
                    if (changed) anyStateChanged = true
                    succeeded += name
                } catch (error: CancellationException) {
                    throw error
                } catch (error: BookmarkSyncConflict) {
                    conflict = error
                    failures += Failure(name, 101, error.message ?: "Bookmark conflict", operation, error)
                } catch (error: Exception) {
                    val code = when (operation) {
                        Operation.PUSH -> 201
                        Operation.PULL -> 301
                        Operation.SYNC, Operation.MERGE -> 101
                    }
                    val failure = Failure(name, code, error.message ?: "No message", operation, error)
                    failures += failure
                    if (failure.isFatal) break
                }
            }
        }

        if (anyStateChanged || succeeded.isNotEmpty()) {
            saveState()
        }
        if (failures.isEmpty() && conflict == null) {
            lastRun = System.currentTimeMillis()
        }
        return Outcome(succeeded = succeeded, failures = failures, conflict = conflict)
    }

    /** Resolves a detected [BookmarkSyncConflict] using [resolution] (`PULL` = Cloud, `PUSH` = Local). */
    suspend fun resolveBookmarkConflict(resolution: Operation, conflict: BookmarkSyncConflict): Outcome {
        require(resolution == Operation.PULL || resolution == Operation.PUSH)
        val config = configuration() ?: return Outcome(isConflictResolution = true)
        if (!config.isConfigured) return Outcome(isConflictResolution = true)
        val path = config.remotePath + SyncDataSections.BOOKMARKS
        val state = states.getOrPut(path) { SectionState(path) }

        return try {
            WebDavClient(config).use { client ->
                val work: suspend () -> Unit = {
                    val remote = client.getConditional(path, ifNoneMatch = null, allowMissing = true)
                    if (!remote.exists) throw BookmarkConflictChanged()
                    val currentRemoteDigest = bookmarkCollectionDigest(BookmarkHtml.read(remote.bytes.inputStream()))
                    val localBytes = sections.export(SyncDataSections.BOOKMARKS)
                    val currentLocalDigest = localBytes?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST
                    if (currentRemoteDigest != conflict.remoteDigest || currentLocalDigest != conflict.localDigest) {
                        throw BookmarkConflictChanged()
                    }
                    val now = System.currentTimeMillis()
                    if (resolution == Operation.PULL) {
                        sections.importSection(SyncDataSections.BOOKMARKS, remote.bytes, strategy = 1, lastSynced = state.synced)
                        val newLocal = sections.export(SyncDataSections.BOOKMARKS)
                        val newLocalDigest = newLocal?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST
                        state.etag = remote.etag
                        state.remoteDigest = currentRemoteDigest
                        state.localDigest = newLocalDigest
                        state.modified = remote.modifiedMillis.takeIf { it > 0 } ?: now
                        state.synced = now
                    } else {
                        val content = localBytes ?: throw IllegalStateException("No local bookmarks to push")
                        val condition = putConditionFor(remote)
                        val newEtag = client.putConditional(path, content, "text/html", condition, createParents = true)
                        state.etag = newEtag
                        state.remoteDigest = currentLocalDigest
                        state.localDigest = currentLocalDigest
                        state.modified = now
                        state.synced = now
                    }
                }
                if (resolution == Operation.PUSH) {
                    withBookmarkLock(client, "$path.lock", work)
                } else {
                    work()
                }
            }
            saveState()
            lastRun = System.currentTimeMillis()
            Outcome(succeeded = listOf(SyncDataSections.BOOKMARKS), isConflictResolution = true)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val code = if (resolution == Operation.PUSH) 201 else 301
            Outcome(
                failures = listOf(Failure(SyncDataSections.BOOKMARKS, code, error.message ?: "No message", resolution, error)),
                isConflictResolution = true,
            )
        }
    }

    private suspend fun syncBookmarks(
        client: WebDavClient,
        path: String,
        state: SectionState,
        operation: Operation,
    ): Boolean {
        val localBytesBefore = sections.export(SyncDataSections.BOOKMARKS)
        val localDigestBefore = localBytesBefore?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST

        // Fast-path conditional check without acquiring lock when local hasn't changed since baseline.
        if (operation == Operation.SYNC && state.etag != null && state.localDigest != null &&
            localDigestBefore == state.localDigest && !lockTokenFile.isFile
        ) {
            val probe = client.getConditional(path, ifNoneMatch = state.etag, allowMissing = true)
            if (probe.notModified) return false
            if (probe.exists && probe.etag == state.etag &&
                bookmarkCollectionDigest(BookmarkHtml.read(probe.bytes.inputStream())) == state.remoteDigest
            ) {
                return false
            }
        }

        var changed = false
        val body: suspend () -> Unit = {
            val now = System.currentTimeMillis()
            when (operation) {
                Operation.PULL -> {
                    val remote = client.getConditional(path, ifNoneMatch = null, allowMissing = false)
                    val remoteDigest = bookmarkCollectionDigest(BookmarkHtml.read(remote.bytes.inputStream()))
                    sections.importSection(SyncDataSections.BOOKMARKS, remote.bytes, strategy = 1, lastSynced = state.synced)
                    val newLocal = sections.export(SyncDataSections.BOOKMARKS)
                    state.etag = remote.etag
                    state.remoteDigest = remoteDigest
                    state.localDigest = newLocal?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST
                    state.modified = remote.modifiedMillis.takeIf { it > 0 } ?: now
                    state.synced = now
                    changed = true
                }

                Operation.PUSH -> {
                    val content = sections.export(SyncDataSections.BOOKMARKS)
                    if (content != null) {
                        val digest = bookmarkCollectionDigest(BookmarkHtml.read(content.inputStream()))
                        val newEtag = client.putConditional(path, content, "text/html", WebDavClient.Condition.Unconditional, createParents = true)
                        state.etag = newEtag
                        state.remoteDigest = digest
                        state.localDigest = digest
                        state.modified = now
                        state.synced = now
                        changed = true
                    }
                }

                Operation.SYNC, Operation.MERGE -> {
                    val remote = client.getConditional(
                        path = path,
                        ifNoneMatch = if (operation == Operation.SYNC) state.etag else null,
                        allowMissing = true,
                    )
                    val localBytes = sections.export(SyncDataSections.BOOKMARKS)
                    val localDigest = localBytes?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST
                    val remoteDigest = when {
                        !remote.exists -> null
                        remote.notModified -> state.remoteDigest
                        else -> bookmarkCollectionDigest(BookmarkHtml.read(remote.bytes.inputStream()))
                    }

                    val hasBaseline = state.remoteDigest != null && state.localDigest != null
                    val remoteChanged = remote.exists && !remote.notModified && remoteDigest != state.remoteDigest
                    val localChanged = localDigest != state.localDigest

                    when {
                        // Nothing changed on either side.
                        hasBaseline && !remoteChanged && !localChanged -> {
                            changed = false
                        }

                        // Remote does not exist yet: upload local if present.
                        !remote.exists -> {
                            if (localBytes != null) {
                                val newEtag = client.putConditional(
                                    path, localBytes, "text/html",
                                    WebDavClient.Condition.IfNotExists, createParents = true,
                                )
                                state.etag = newEtag
                                state.remoteDigest = localDigest
                                state.localDigest = localDigest
                                state.modified = now
                                state.synced = now
                                changed = true
                            }
                        }

                        // Both sides diverged since our last baseline: ask user to choose Cloud or Local.
                        operation == Operation.SYNC && hasBaseline && remoteChanged && localChanged && remoteDigest != localDigest -> {
                            val modMillis = remote.modifiedMillis.takeIf { it > 0L }
                                ?: client.stat(path)?.modified
                                ?: 0L
                            throw BookmarkSyncConflict(
                                modifiedMillis = modMillis,
                                remoteDigest = requireNotNull(remoteDigest),
                                localDigest = localDigest,
                            )
                        }

                        // Only remote changed (or local is empty): apply remote cleanly.
                        remoteChanged && (!localChanged || localBytes == null) -> {
                            sections.importSection(SyncDataSections.BOOKMARKS, remote.bytes, strategy = 1, lastSynced = state.synced)
                            val newLocal = sections.export(SyncDataSections.BOOKMARKS)
                            state.etag = remote.etag
                            state.remoteDigest = remoteDigest
                            state.localDigest = newLocal?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST
                            state.modified = remote.modifiedMillis.takeIf { it > 0 } ?: now
                            state.synced = now
                            changed = true
                        }

                        // Only local changed (remote unchanged since baseline): upload local safely.
                        hasBaseline && !remoteChanged && localChanged -> {
                            if (localBytes != null) {
                                val condition = putConditionFor(remote, fallbackEtag = state.etag)
                                val newEtag = client.putConditional(path, localBytes, "text/html", condition, createParents = true)
                                state.etag = newEtag
                                state.remoteDigest = localDigest
                                state.localDigest = localDigest
                                state.modified = now
                                state.synced = now
                                changed = true
                            }
                        }

                        // First sync (no baseline) or explicit MERGE with data on both sides: merge & upload if needed.
                        else -> {
                            if (!remote.notModified && remote.bytes.isNotEmpty() && remoteDigest != localDigest) {
                                val strategy = if (operation == Operation.SYNC && state.synced != 0L) 2 else 0
                                sections.importSection(SyncDataSections.BOOKMARKS, remote.bytes, strategy, state.synced)
                            }
                            val mergedBytes = sections.export(SyncDataSections.BOOKMARKS)
                            val mergedDigest = mergedBytes?.let { bookmarkCollectionDigest(BookmarkHtml.read(it.inputStream())) } ?: EMPTY_DIGEST
                            if (mergedBytes != null && mergedDigest != remoteDigest) {
                                val condition = putConditionFor(remote, fallbackEtag = state.etag)
                                val newEtag = client.putConditional(path, mergedBytes, "text/html", condition, createParents = true)
                                state.etag = newEtag
                                state.remoteDigest = mergedDigest
                                state.localDigest = mergedDigest
                                state.modified = now
                                state.synced = now
                            } else {
                                state.etag = remote.etag ?: state.etag
                                state.remoteDigest = remoteDigest ?: mergedDigest
                                state.localDigest = mergedDigest
                                state.modified = remote.modifiedMillis.takeIf { it > 0 } ?: now
                                state.synced = now
                            }
                            changed = true
                        }
                    }
                }
            }
        }

        if (operation == Operation.SYNC || operation == Operation.PUSH) {
            withBookmarkLock(client, "$path.lock", body)
        } else {
            body()
        }
        return changed
    }

    private suspend fun withBookmarkLock(client: WebDavClient, lockPath: String, block: suspend () -> Unit) {
        val remoteLock = client.getConditional(lockPath, ifNoneMatch = null, allowMissing = true)
        val savedToken = lockTokenFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)?.takeIf(String::isNotEmpty)
        val remoteBody = if (remoteLock.exists) remoteLock.bytes.toString(Charsets.UTF_8) else null
        val isOwnLock = remoteLock.exists && savedToken != null && remoteBody == savedToken

        if (remoteLock.exists && !isOwnLock) {
            val lockModified = if (remoteLock.modifiedMillis > 0L) {
                remoteLock.modifiedMillis
            } else {
                client.stat(lockPath)?.modified ?: 0L
            }
            if (lockModified <= 0L) {
                throw BookmarkLocked(unknownAge = true)
            }
            if (System.currentTimeMillis() - lockModified < LOCK_STALE_MS) {
                throw BookmarkLocked(unknownAge = false)
            }
        }

        val token = if (isOwnLock) requireNotNull(savedToken) else "<html><body>${UUID.randomUUID()}</body></html>"
        if (!isOwnLock) {
            writeAtomically(lockTokenFile, token.toByteArray(Charsets.UTF_8))
        }
        val lockCondition = if (!remoteLock.exists) {
            WebDavClient.Condition.IfNotExists
        } else {
            putConditionFor(remoteLock)
        }
        try {
            client.putConditional(lockPath, token.toByteArray(Charsets.UTF_8), "text/html", lockCondition, createParents = true)
        } catch (error: WebDavException) {
            if (error.status == 412 || error.httpStatus == 412) {
                throw BookmarkLocked(unknownAge = false)
            }
            throw error
        }

        try {
            block()
        } finally {
            runCatching {
                val verify = client.getConditional(lockPath, ifNoneMatch = null, allowMissing = true)
                if (verify.exists && verify.bytes.toString(Charsets.UTF_8) == token) {
                    val deleteCond = when {
                        verify.etag != null -> WebDavClient.Condition.IfMatch(verify.etag)
                        !verify.lastModifiedHeader.isNullOrEmpty() -> WebDavClient.Condition.IfUnmodifiedSince(verify.lastModifiedHeader)
                        else -> WebDavClient.Condition.Unconditional
                    }
                    client.delete(lockPath, deleteCond)
                }
                lockTokenFile.delete()
            }
        }
    }

    private suspend fun syncTextSection(
        client: WebDavClient,
        name: String,
        path: String,
        state: SectionState,
        operation: Operation,
    ): Boolean {
        val mime = if (name == SyncDataSections.SETTINGS) "text/plain" else "text/html"
        val maxAttempts = if (operation == Operation.SYNC) 3 else 1
        for (attempt in 0 until maxAttempts) {
            val now = System.currentTimeMillis()
            val localBefore = sections.export(name)
            val localDigestBefore = localBefore?.let(::sha256Hex) ?: EMPTY_DIGEST

            if (operation == Operation.PULL) {
                val remote = client.getConditional(path, ifNoneMatch = null, allowMissing = false)
                val remoteDigest = sha256Hex(remote.bytes)
                sections.importSection(name, remote.bytes, strategy = 1, lastSynced = state.synced)
                val localAfter = sections.export(name)
                state.etag = remote.etag
                state.remoteDigest = remoteDigest
                state.localDigest = localAfter?.let(::sha256Hex) ?: EMPTY_DIGEST
                state.modified = remote.modifiedMillis.takeIf { it > 0 } ?: now
                state.synced = now
                return true
            }

            if (operation == Operation.PUSH) {
                val content = localBefore ?: return false
                val newEtag = client.putConditional(path, content, mime, WebDavClient.Condition.Unconditional, createParents = true)
                state.etag = newEtag
                state.remoteDigest = localDigestBefore
                state.localDigest = localDigestBefore
                state.modified = now
                state.synced = now
                return true
            }

            // SYNC / MERGE with conditional GET + optimistic PUT (retry up to 3x on HTTP 412).
            val remote = client.getConditional(
                path = path,
                ifNoneMatch = if (operation == Operation.SYNC) state.etag else null,
                allowMissing = true,
            )
            if (operation == Operation.SYNC && remote.notModified && state.localDigest == localDigestBefore) {
                return false
            }

            val remoteDigest = when {
                !remote.exists -> null
                remote.notModified -> state.remoteDigest
                else -> sha256Hex(remote.bytes)
            }

            if (remote.exists && !remote.notModified && remoteDigest != state.remoteDigest) {
                val strategy = if (operation == Operation.SYNC && state.synced != 0L && name != SyncDataSections.SETTINGS) 2 else 0
                sections.importSection(name, remote.bytes, strategy, state.synced)
            }

            val merged = sections.export(name)
            val mergedDigest = merged?.let(::sha256Hex) ?: EMPTY_DIGEST
            if (merged != null && (!remote.exists || mergedDigest != remoteDigest)) {
                val condition = if (!remote.exists) {
                    WebDavClient.Condition.IfNotExists
                } else {
                    putConditionFor(remote, fallbackEtag = state.etag)
                }
                try {
                    val newEtag = client.putConditional(path, merged, mime, condition, createParents = true)
                    state.etag = newEtag
                    state.remoteDigest = mergedDigest
                    state.localDigest = mergedDigest
                    state.modified = now
                    state.synced = now
                    return true
                } catch (error: WebDavException) {
                    if ((error.status == 412 || error.httpStatus == 412) && attempt + 1 < maxAttempts) {
                        continue
                    }
                    throw error
                }
            } else {
                state.etag = remote.etag ?: state.etag
                state.remoteDigest = remoteDigest ?: mergedDigest
                state.localDigest = mergedDigest
                state.modified = remote.modifiedMillis.takeIf { it > 0 } ?: state.modified.takeIf { it > 0 } ?: now
                state.synced = now
                return true
            }
        }
        return false
    }

    private fun putConditionFor(remote: WebDavClient.RemoteFile, fallbackEtag: String? = null): WebDavClient.Condition {
        if (!remote.exists) return WebDavClient.Condition.IfNotExists
        val etag = remote.etag ?: fallbackEtag
        if (etag != null) return WebDavClient.Condition.IfMatch(etag)
        val lastMod = remote.lastModifiedHeader
        if (!lastMod.isNullOrEmpty()) return WebDavClient.Condition.IfUnmodifiedSince(lastMod)
        return WebDavClient.Condition.Unconditional
    }

    private fun loadState(): LinkedHashMap<String, SectionState> = linkedMapOf<String, SectionState>().apply {
        if (stateFile.isFile) {
            runCatching {
                val root = JSONObject(stateFile.readText(Charsets.UTF_8))
                val keys = root.keys()
                while (keys.hasNext()) {
                    val name = keys.next()
                    val obj = root.optJSONObject(name) ?: continue
                    put(
                        name,
                        SectionState(
                            name = name,
                            modified = obj.optLong("modified", 0L),
                            synced = obj.optLong("synced", 0L),
                            etag = obj.optString("etag").takeIf(String::isNotEmpty),
                            remoteDigest = obj.optString("remoteDigest").takeIf(String::isNotEmpty),
                            localDigest = obj.optString("localDigest").takeIf(String::isNotEmpty),
                        ),
                    )
                }
            }
        } else if (legacyTimestamps.isFile) {
            legacyTimestamps.forEachLine { line ->
                runCatching { JSONObject(line) }.getOrNull()?.let { obj ->
                    val name = obj.optString("name")
                    if (name.isNotEmpty()) {
                        put(name, SectionState(name = name, modified = obj.optLong("modified"), synced = obj.optLong("synced")))
                    }
                }
            }
        }
    }

    private fun saveState() {
        val root = JSONObject()
        for (state in states.values) {
            if (state.synced == 0L && state.etag == null && state.remoteDigest == null) continue
            root.put(
                state.name,
                JSONObject().apply {
                    put("modified", state.modified)
                    put("synced", state.synced)
                    state.etag?.let { put("etag", it) }
                    state.remoteDigest?.let { put("remoteDigest", it) }
                    state.localDigest?.let { put("localDigest", it) }
                },
            )
        }
        writeAtomically(stateFile, root.toString().toByteArray(Charsets.UTF_8))
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.${UUID.randomUUID()}.tmp")
        try {
            tmp.outputStream().use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
            }
        } finally {
            tmp.delete()
        }
    }

    companion object {
        private const val AUTO_SYNC_COOLDOWN_MS = 180_000L
        private const val LOCK_STALE_MS = 900_000L
        private const val EMPTY_DIGEST = "empty"

        internal fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return buildString(digest.size * 2) {
                for (b in digest) {
                    val v = b.toInt() and 0xff
                    append("0123456789abcdef"[v ushr 4])
                    append("0123456789abcdef"[v and 0x0f])
                }
            }
        }

        /** Canonical digest of a [BookmarkCollection] independent of synthetic local UUIDs. */
        internal fun bookmarkCollectionDigest(collection: BookmarkCollection): String {
            val foldersById = collection.folders.associateBy { it.id }
            fun folderPath(folderId: String): String {
                if (folderId.isEmpty()) return ""
                val chain = ArrayList<String>()
                val seen = HashSet<String>()
                var cursor = folderId
                while (cursor.isNotEmpty() && seen.add(cursor)) {
                    val folder = foldersById[cursor] ?: break
                    chain += folder.title.orEmpty()
                    cursor = folder.parentFolderId
                }
                return chain.asReversed().joinToString("/")
            }
            val lines = ArrayList<String>(collection.folders.size + collection.items.size)
            for (folder in collection.folders) {
                lines += "F\t${folderPath(folder.id)}"
            }
            for (item in collection.items) {
                lines += "B\t${folderPath(item.folderId)}\t${item.url}\t${item.title.orEmpty()}"
            }
            lines.sort()
            return sha256Hex(lines.joinToString("\n").toByteArray(Charsets.UTF_8))
        }
    }
}

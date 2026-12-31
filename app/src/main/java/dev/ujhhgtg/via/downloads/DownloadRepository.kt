package dev.ujhhgtg.via.downloads

import android.content.Context
import android.net.Uri
import dev.ujhhgtg.via.data.db.DownloadChunkEntity
import dev.ujhhgtg.via.data.db.DownloadTaskEntity
import dev.ujhhgtg.via.data.db.ViaDatabase
import org.json.JSONObject

internal interface DownloadChunkStore {
    fun chunks(taskId: Long): List<DownloadChunk>
    fun createChunks(chunks: List<DownloadChunk>): List<DownloadChunk>
    fun clearChunks(id: Long): Boolean
    fun resetChunks(id: Long): Boolean
    fun saveChunk(chunk: DownloadChunk): Boolean
}

/** Persistent downloader store backed by the unified Room [ViaDatabase]. */
class DownloadRepository(context: Context) {
    private val room = ViaDatabase.get(context.applicationContext)
    private val dao = room.downloadDao()
    private val chunkCache = HashMap<Long, List<DownloadChunk>>()

    fun list(): List<DownloadRecord> = dao.listAll().map(::toModel)
    fun list(states: IntArray): List<DownloadRecord> =
        if (states.isEmpty()) emptyList() else dao.listByStates(states.toList()).map(::toModel)

    fun get(id: Long): DownloadRecord? = dao.get(id)?.let(::toModel)
    fun insert(record: DownloadRecord): Long = dao.insertTask(toEntity(record, includeId = false))
    fun update(record: DownloadRecord): Boolean = dao.updateTask(toEntity(record, includeId = true, touchUpdated = true)) > 0
    fun delete(id: Long): Boolean = (dao.deleteTask(id) > 0).also { if (it) chunkCache.remove(id) }

    internal fun savePackageClassification(id: Long, flags: Int): Boolean = dao.updateTaskFlags(id, flags) > 0

    fun clearChunks(id: Long): Boolean = (dao.deleteChunks(id) >= 0).also { if (it) chunkCache.remove(id) }

    fun resetChunks(id: Long): Boolean = (dao.resetChunks(id) >= 0).also {
        if (it) chunkCache[id]?.forEach { chunk -> chunk.downloaded = 0 }
    }

    internal fun chunks(taskId: Long): List<DownloadChunk> = chunkCache.getOrPut(taskId) {
        dao.listChunks(taskId).map { DownloadChunk(it.id, taskId, it.start, it.length, it.downloaded) }
    }

    internal fun createChunks(chunks: List<DownloadChunk>): List<DownloadChunk> {
        chunks.forEach { chunkCache.remove(it.taskId) }
        room.runInTransaction {
            chunks.forEach { chunk ->
                chunk.id = dao.insertChunk(
                    DownloadChunkEntity(
                        taskId = chunk.taskId,
                        start = chunk.start,
                        length = chunk.length,
                        downloaded = chunk.downloaded,
                    ),
                )
            }
        }
        return chunks.firstOrNull()?.let { this.chunks(it.taskId) } ?: emptyList()
    }

    internal fun saveChunk(chunk: DownloadChunk) = dao.updateChunkDownloaded(chunk.id, chunk.downloaded) > 0

    internal fun asChunkStore(): DownloadChunkStore = object : DownloadChunkStore {
        override fun chunks(taskId: Long) = this@DownloadRepository.chunks(taskId)
        override fun createChunks(chunks: List<DownloadChunk>) = this@DownloadRepository.createChunks(chunks)
        override fun clearChunks(id: Long) = this@DownloadRepository.clearChunks(id)
        override fun resetChunks(id: Long) = this@DownloadRepository.resetChunks(id)
        override fun saveChunk(chunk: DownloadChunk) = this@DownloadRepository.saveChunk(chunk)
    }
    fun close() { chunkCache.clear() }

    private fun now() = System.currentTimeMillis() / 1000

    private fun toEntity(r: DownloadRecord, includeId: Boolean, touchUpdated: Boolean = false) = DownloadTaskEntity(
        id = if (includeId) r.id else 0L,
        name = r.name,
        url = r.url,
        headersJson = if (r.headers.isEmpty()) null else JSONObject(r.headers).toString(),
        mimeType = r.mimeType,
        path = r.path,
        fileUri = r.fileUri?.toString(),
        downloadedSize = r.downloadedSize,
        totalSize = r.totalSize,
        chunks = r.chunks,
        priority = r.priority,
        state = r.state,
        errorMessage = r.errorMessage,
        flags = r.flags,
        createdAt = if (r.createdAt == 0L) now() else r.createdAt,
        updatedAt = if (touchUpdated || r.updatedAt == 0L) now() else r.updatedAt,
    )

    private fun toModel(e: DownloadTaskEntity): DownloadRecord {
        val headers = mutableMapOf<String, String>()
        if (!e.headersJson.isNullOrEmpty()) {
            runCatching {
                val o = JSONObject(e.headersJson)
                o.keys().forEach { key -> if (!o.isNull(key)) headers[key] = o.optString(key) }
            }
        }
        return DownloadRecord(
            id = e.id,
            name = e.name,
            url = e.url,
            headers = headers,
            mimeType = e.mimeType,
            path = e.path,
            fileUri = e.fileUri?.let(Uri::parse),
            downloadedSize = e.downloadedSize,
            totalSize = e.totalSize,
            chunks = e.chunks,
            priority = e.priority,
            state = e.state,
            errorMessage = e.errorMessage,
            flags = e.flags,
            updatedAt = e.updatedAt,
            createdAt = e.createdAt,
        )
    }
}

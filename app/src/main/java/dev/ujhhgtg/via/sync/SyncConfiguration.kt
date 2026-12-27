package dev.ujhhgtg.via.sync

import android.content.Context
import dev.ujhhgtg.via.data.db.SyncConfigEntity
import dev.ujhhgtg.via.data.db.ViaDatabase
import java.io.File

/** flags: 1 auto-sync, 16 bookmarks, 32 settings, 64 favorites. */
data class SyncConfiguration(
    val id: String,
    val url: String,
    val username: String,
    val password: String,
    val digestAuth: Boolean = false,
    val trustSelfSigned: Boolean = false,
    val path: String = "/Via",
    val flags: Int = 81,
) {
    val autoSync: Boolean get() = flags and 1 != 0
    val sections: Int get() = flags and 112
    val baseUrl: String get() = if (url.isEmpty() || url.endsWith('/')) url else "$url/"
    val remotePath: String get() = path.ifEmpty { "/Via" }.removePrefix("/").let { if (it.isEmpty() || it.endsWith('/')) it else "$it/" }
    val isConfigured: Boolean get() = url.isNotEmpty() && username.isNotEmpty() && password.isNotEmpty()
    override fun toString(): String = "SyncConfiguration(id=$id, url=$url, digestAuth=$digestAuth, trustSelfSigned=$trustSelfSigned, path=$path, flags=$flags)"
}

/** WebDAV sync configuration store backed by the private internal Room [ViaDatabase]. */
class SyncConfigurationStore(context: Context) {
    private val app = context.applicationContext
    private val room = ViaDatabase.get(app)
    private val dao = room.syncConfigDao()

    val directory: File = (app.getExternalFilesDir("syncing") ?: File(app.filesDir, "syncing")).apply { mkdirs() }
    val tempDirectory: File get() = File(directory, "temp").apply { mkdirs() }

    fun read(): SyncConfiguration? = dao.getFirst()?.let { e ->
        SyncConfiguration(e.id, e.url, e.username, e.password, e.digestAuth, e.trustSelfSigned, e.path, e.flags)
    }

    fun save(configuration: SyncConfiguration?) {
        val oldId = read()?.id
        if (configuration == null) {
            tempDirectory.deleteRecursively()
            File(directory, "sync_state.json").delete()
            File(directory, "bookmarks.lock.token").delete()
            dao.deleteAll()
            return
        }
        if (oldId != null && oldId != configuration.id) {
            tempDirectory.deleteRecursively()
            File(directory, "sync_state.json").delete()
            File(directory, "bookmarks.lock.token").delete()
        }
        room.runInTransaction {
            dao.deleteAll()
            dao.upsert(
                SyncConfigEntity(
                    id = configuration.id,
                    url = configuration.baseUrl,
                    username = configuration.username,
                    password = configuration.password,
                    digestAuth = configuration.digestAuth,
                    trustSelfSigned = configuration.trustSelfSigned,
                    path = configuration.path,
                    flags = configuration.flags,
                ),
            )
        }
    }
}

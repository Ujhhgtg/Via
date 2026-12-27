package dev.ujhhgtg.via.data.migration

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import android.util.Log
import dev.ujhhgtg.via.data.db.BookmarkFolderEntity
import dev.ujhhgtg.via.data.db.BookmarkItemEntity
import dev.ujhhgtg.via.data.db.CustomSettingEntity
import dev.ujhhgtg.via.data.db.DownloadChunkEntity
import dev.ujhhgtg.via.data.db.DownloadTaskEntity
import dev.ujhhgtg.via.data.db.FavoriteEntity
import dev.ujhhgtg.via.data.db.FilterSubscriptionEntity
import dev.ujhhgtg.via.data.db.HistoryEntryEntity
import dev.ujhhgtg.via.data.db.ScriptVariableEntity
import dev.ujhhgtg.via.data.db.SessionTabEntity
import dev.ujhhgtg.via.data.db.SiteConfigurationEntity
import dev.ujhhgtg.via.data.db.SyncConfigEntity
import dev.ujhhgtg.via.data.db.UserScriptEntity
import dev.ujhhgtg.via.data.db.ViaDatabase
import dev.ujhhgtg.via.data.settings.AppSettingsStore
import dev.ujhhgtg.via.data.settings.SettingsMigration
import java.io.File
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/**
 * One-time startup importer moving legacy SQLite databases (`via`, `monkey`, `downloader`),
 * legacy `settings.xml` SharedPreferences, `filters/subscribed.txt`, and `syncing/storages.txt`
 * into the unified Room database ([ViaDatabase]) and Typed JSON DataStore ([AppSettingsStore]).
 */
object LegacyStorageImporter {
    private const val TAG = "ViaStorageMigration"
    private const val CURRENT_MIGRATION_VERSION = 2

    fun runIfNeeded(context: Context) {
        val app = context.applicationContext
        val marker = File(File(app.filesDir, "datastore"), ".legacy_migrated")
        val completedVersion = if (marker.exists()) runCatching { marker.readText().trim().toInt() }.getOrDefault(0) else 0
        if (completedVersion >= CURRENT_MIGRATION_VERSION) return

        val room = ViaDatabase.get(app)
        var newVersion = completedVersion
        if (completedVersion < 1) {
            // Delete retired assistant database if left behind.
            if (app.getDatabasePath("copilot").exists()) {
                app.deleteDatabase("copilot")
            }

            val syncKeyAndIv = importLegacyPreferences(app)
            importLegacyViaDb(app, room)
            importLegacyMonkeyDb(app, room)
            importLegacyDownloaderDb(app, room)
            importLegacyFilterSubscriptions(app, room)
            importLegacySyncConfig(app, room, syncKeyAndIv)
            newVersion = 1
        }
        if (completedVersion < 2) {
            if (normalizeStoredSiteConfigurations(room)) {
                newVersion = 2
            }
        }

        if (newVersion > completedVersion) {
            marker.parentFile?.mkdirs()
            runCatching { marker.writeText(newVersion.toString()) }
        }
    }

    private fun importLegacyPreferences(app: Context): Pair<String, String>? {
        val spFile = File(app.dataDir, "shared_prefs/settings.xml")
        if (!spFile.isFile) return null
        val sp = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val syncSecret = sp.getString("sk", null).orEmpty() to sp.getString("iv", null).orEmpty()
        runCatching {
            AppSettingsStore.get(app).updateBlocking { cur ->
                SettingsMigration.migrateLegacySharedPreferences(sp, cur)
            }
            app.deleteSharedPreferences("settings")
        }.onFailure { Log.w(TAG, "Cannot migrate legacy settings.xml", it) }
        return syncSecret.takeIf { it.first.isNotEmpty() && it.second.isNotEmpty() }
    }

    /** One-shot normalization of any pre-existing Room site_configurations rows to canonical JSON. */
    private fun normalizeStoredSiteConfigurations(room: ViaDatabase): Boolean = runCatching {
        val dao = room.siteConfigurationDao()
        val updated = dao.listAll().mapNotNull { entity ->
            val normalized = SettingsMigration.migrateSiteConfigurationJson(entity.data).toString()
            if (normalized != entity.data) entity.copy(data = normalized) else null
        }
        if (updated.isNotEmpty()) dao.upsertAll(updated)
        true
    }.onFailure { Log.w(TAG, "Cannot normalize stored site configurations", it) }.getOrDefault(false)

    private fun importLegacyViaDb(app: Context, room: ViaDatabase) {
        val dbFile = app.getDatabasePath("via")
        if (!dbFile.isFile) return
        runCatching {
            SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { legacy ->
                val folders = mutableListOf<BookmarkFolderEntity>()
                val items = mutableListOf<BookmarkItemEntity>()
                if (tableExists(legacy, "bookmark_folders")) {
                    legacy.rawQuery("SELECT _id, title, parent_folder_id, ordering, created_at, last_updated_at FROM bookmark_folders", null).use { c ->
                        while (c.moveToNext()) {
                            val id = c.getString(0) ?: continue
                            folders += BookmarkFolderEntity(id, c.getString(1), c.getString(2).orEmpty(), c.getInt(3), c.getLong(4), c.getLong(5))
                        }
                    }
                }
                if (tableExists(legacy, "bookmark_items")) {
                    legacy.rawQuery("SELECT _id, url, title, folder_id, ordering, last_updated_at, created_at FROM bookmark_items", null).use { c ->
                        while (c.moveToNext()) {
                            val id = c.getString(0) ?: continue
                            val url = c.getString(1) ?: continue
                            items += BookmarkItemEntity(id, url, c.getString(2), c.getString(3).orEmpty(), c.getInt(4), c.getLong(5), c.getLong(6))
                        }
                    }
                }
                if (items.isEmpty() && tableExists(legacy, "bookmarks")) {
                    importAncientBookmarksTable(legacy, folders, items)
                }

                val history = mutableListOf<HistoryEntryEntity>()
                if (tableExists(legacy, "history")) {
                    legacy.rawQuery("SELECT url, title, updated_at FROM history ORDER BY id ASC", null).use { c ->
                        while (c.moveToNext()) {
                            val url = c.getString(0) ?: continue
                            history += HistoryEntryEntity(url = url, title = c.getString(1), updatedAt = c.getLong(2))
                        }
                    }
                }

                val favorites = mutableListOf<FavoriteEntity>()
                if (tableExists(legacy, "favorites")) {
                    legacy.rawQuery("SELECT f_id, f_url, f_title, f_order, updated_at, created_at FROM favorites ORDER BY f_order ASC", null).use { c ->
                        while (c.moveToNext()) {
                            val url = c.getString(1) ?: continue
                            favorites += FavoriteEntity(c.getInt(0), url, c.getString(2), c.getInt(3), c.getLong(4), c.getLong(5))
                        }
                    }
                }

                val sites = mutableListOf<SiteConfigurationEntity>()
                if (tableExists(legacy, "conf")) {
                    legacy.rawQuery("SELECT domain, data FROM conf", null).use { c ->
                        while (c.moveToNext()) {
                            val domain = c.getString(0) ?: continue
                            val normalizedData = SettingsMigration.migrateSiteConfigurationJson(c.getString(1)).toString()
                            sites += SiteConfigurationEntity(domain, normalizedData)
                        }
                    }
                }

                val customSettings = mutableListOf<CustomSettingEntity>()
                if (tableExists(legacy, "settings")) {
                    legacy.rawQuery("SELECT id, title, content, note, flag, type, updated_at, created_at FROM settings", null).use { c ->
                        while (c.moveToNext()) {
                            customSettings += CustomSettingEntity(c.getInt(0), c.getString(1), c.getString(2), c.getString(3), c.getInt(4), c.getInt(5), c.getLong(6), c.getLong(7))
                        }
                    }
                }

                val sessionTabs = mutableListOf<SessionTabEntity>()
                if (tableExists(legacy, "tabs")) {
                    legacy.rawQuery("SELECT _id, url, title, file_path, flags, last_visited_at FROM tabs ORDER BY rowid ASC", null).use { c ->
                        var order = 0
                        while (c.moveToNext()) {
                            val id = c.getString(0) ?: continue
                            sessionTabs += SessionTabEntity(id, c.getString(1), c.getString(2), c.getString(3), c.getInt(4), c.getLong(5), order++)
                        }
                    }
                }

                room.runInTransaction {
                    if (folders.isNotEmpty()) room.bookmarkDao().upsertFolders(folders)
                    if (items.isNotEmpty()) room.bookmarkDao().upsertItems(items)
                    if (history.isNotEmpty()) room.historyDao().insertAll(history)
                    if (favorites.isNotEmpty()) room.favoriteDao().insertAll(favorites)
                    if (sites.isNotEmpty()) room.siteConfigurationDao().upsertAll(sites)
                    if (customSettings.isNotEmpty()) room.customSettingDao().insertAll(customSettings)
                    if (sessionTabs.isNotEmpty()) room.sessionTabDao().upsertAll(sessionTabs)
                }
            }
            app.deleteDatabase("via")
        }.onFailure { Log.w(TAG, "Cannot migrate legacy via database", it) }
    }

    private fun importAncientBookmarksTable(
        legacy: SQLiteDatabase,
        folders: MutableList<BookmarkFolderEntity>,
        items: MutableList<BookmarkItemEntity>,
    ) {
        val paths = hashMapOf("" to "")
        var folderOrder = 0
        legacy.rawQuery("SELECT url, title, folder, clickTimes, updated_at, created_at FROM bookmarks", null).use { c ->
            while (c.moveToNext()) {
                val url = c.getString(0).orEmpty()
                if (url.isEmpty() || url.length > 0x100000) continue
                val title = c.getString(1).orEmpty()
                val folderPath = c.getString(2).orEmpty()
                val order = c.getInt(3)
                val updatedAt = c.getLong(4)
                val createdAt = c.getLong(5)
                if (folderPath !in paths) {
                    var start = 0
                    while (start < folderPath.length) {
                        var slash = folderPath.indexOf('/', start)
                        while (slash > 0 && folderPath[slash - 1] == '\\') slash = folderPath.indexOf('/', slash + 1)
                        val end = if (slash == -1) folderPath.length else slash
                        val sub = folderPath.substring(0, end)
                        if (sub !in paths) {
                            val parent = paths[folderPath.substring(0, maxOf(0, start - 1))].orEmpty()
                            val name = folderPath.substring(start, end).replace("\\/", "/")
                            val now = System.currentTimeMillis() / 1000
                            val id = UUID.randomUUID().toString()
                            folders += BookmarkFolderEntity(id, name, parent, ++folderOrder, now, now)
                            paths[sub] = id
                        }
                        start = end + 1
                    }
                }
                items += BookmarkItemEntity(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    title = title,
                    folderId = paths[folderPath].orEmpty(),
                    ordering = order,
                    lastUpdatedAt = updatedAt.takeIf { it != 0L } ?: createdAt,
                    createdAt = createdAt,
                )
            }
        }
    }

    private fun importLegacyMonkeyDb(app: Context, room: ViaDatabase) {
        val dbFile = app.getDatabasePath("monkey")
        if (!dbFile.isFile) return
        runCatching {
            SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { legacy ->
                val scripts = mutableListOf<UserScriptEntity>()
                if (tableExists(legacy, "scripts")) {
                    legacy.rawQuery(
                        "SELECT _id, script_id, name, version, content, matches, exclude_matches, includes, excludes, run_at, requires, resources, enabled, flags, grant, icon_url, homepage_url, support_url, download_url, user_overrides, last_updated_at, created_at FROM scripts",
                        null,
                    ).use { c ->
                        while (c.moveToNext()) {
                            scripts += UserScriptEntity(
                                id = c.getInt(0),
                                scriptId = c.getString(1).orEmpty(),
                                name = c.getString(2).orEmpty(),
                                version = c.getString(3),
                                content = c.getString(4).orEmpty(),
                                matches = c.getString(5),
                                excludeMatches = c.getString(6),
                                includes = c.getString(7),
                                excludes = c.getString(8),
                                runAt = c.getInt(9),
                                requires = c.getString(10),
                                resources = c.getString(11),
                                enabled = c.getInt(12) == 1,
                                flags = c.getInt(13),
                                grantMask = c.getInt(14),
                                iconUrl = c.getString(15),
                                homepageUrl = c.getString(16),
                                supportUrl = c.getString(17),
                                downloadUrl = c.getString(18),
                                userOverrides = c.getString(19),
                                lastUpdatedAt = c.getLong(20),
                                createdAt = c.getLong(21),
                            )
                        }
                    }
                }

                val variables = mutableListOf<ScriptVariableEntity>()
                if (tableExists(legacy, "variables")) {
                    legacy.rawQuery("SELECT script_id, name, value FROM variables", null).use { c ->
                        while (c.moveToNext()) {
                            val sid = c.getString(0).orEmpty()
                            val name = c.getString(1).orEmpty()
                            val value = c.getString(2) ?: continue
                            if (sid.isNotEmpty() && name.isNotEmpty()) {
                                variables += ScriptVariableEntity(sid, name, value)
                            }
                        }
                    }
                }

                room.runInTransaction {
                    if (scripts.isNotEmpty()) room.scriptDao().insertAll(scripts)
                    if (variables.isNotEmpty()) room.scriptDao().upsertVariables(variables)
                }
            }
            app.deleteDatabase("monkey")
        }.onFailure { Log.w(TAG, "Cannot migrate legacy monkey database", it) }
    }

    private fun importLegacyDownloaderDb(app: Context, room: ViaDatabase) {
        val dbFile = app.getDatabasePath("downloader")
        if (!dbFile.isFile) return
        runCatching {
            SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).use { legacy ->
                val tasks = mutableListOf<DownloadTaskEntity>()
                if (tableExists(legacy, "tasks")) {
                    legacy.rawQuery(
                        "SELECT id, name, url, header, mimetype, path, file_uri, downloaded_size, total_size, chunks, priority, state, error_message, flags, updated_at, created_at FROM tasks",
                        null,
                    ).use { c ->
                        while (c.moveToNext()) {
                            tasks += DownloadTaskEntity(
                                id = c.getLong(0),
                                name = c.getString(1).orEmpty(),
                                url = c.getString(2),
                                headersJson = c.getString(3),
                                mimeType = c.getString(4),
                                path = c.getString(5),
                                fileUri = c.getString(6),
                                downloadedSize = c.getLong(7),
                                totalSize = c.getLong(8),
                                chunks = c.getInt(9),
                                priority = c.getInt(10),
                                state = c.getInt(11),
                                errorMessage = c.getString(12),
                                flags = c.getInt(13),
                                updatedAt = c.getLong(14),
                                createdAt = c.getLong(15),
                            )
                        }
                    }
                }
                val taskIds = tasks.mapTo(HashSet()) { it.id }
                val chunks = mutableListOf<DownloadChunkEntity>()
                if (tableExists(legacy, "chunks")) {
                    legacy.rawQuery("SELECT id, task_id, start, length, downloaded, flags FROM chunks", null).use { c ->
                        while (c.moveToNext()) {
                            val taskId = c.getLong(1)
                            if (taskId in taskIds) {
                                chunks += DownloadChunkEntity(c.getLong(0), taskId, c.getLong(2), c.getLong(3), c.getLong(4), c.getInt(5))
                            }
                        }
                    }
                }
                room.runInTransaction {
                    if (tasks.isNotEmpty()) room.downloadDao().insertTasks(tasks)
                    if (chunks.isNotEmpty()) room.downloadDao().insertChunks(chunks)
                }
            }
            app.deleteDatabase("downloader")
        }.onFailure { Log.w(TAG, "Cannot migrate legacy downloader database", it) }
    }

    private fun importLegacyFilterSubscriptions(app: Context, room: ViaDatabase) {
        val root = app.getExternalFilesDir("filters") ?: File(app.filesDir, "filters")
        val legacyFile = File(root, "subscribed.txt")
        if (!legacyFile.isFile) return
        runCatching {
            val entities = legacyFile.readLines().mapIndexedNotNull { idx, line ->
                runCatching {
                    val json = JSONObject(line)
                    val url = json.optString("url").trim().takeIf { it.isNotEmpty() } ?: return@runCatching null
                    val path = json.optString("filePath").ifBlank { null }
                    FilterSubscriptionEntity(
                        url = url,
                        title = json.optString("title").ifBlank { null },
                        homepage = json.optString("homepage").ifBlank { null },
                        license = json.optString("license").ifBlank { null },
                        filePath = path,
                        enabled = path != null && json.optBoolean("enabled", false),
                        size = if (path != null) json.optInt("size", 0) else 0,
                        ordering = idx,
                    )
                }.getOrNull()
            }
            if (entities.isNotEmpty()) room.filterSubscriptionDao().upsertAll(entities)
            AppSettingsStore.get(app).updateBlocking { it.copy(filterSubscriptionsInitialized = true) }
            legacyFile.delete()
            File(root, ".legacy-imported").delete()
        }.onFailure { Log.w(TAG, "Cannot migrate legacy filter subscriptions", it) }
    }

    private fun importLegacySyncConfig(app: Context, room: ViaDatabase, keyAndIv: Pair<String, String>?) {
        val dir = app.getExternalFilesDir("syncing") ?: File(app.filesDir, "syncing")
        val legacyFile = File(dir, "storages.txt")
        if (!legacyFile.isFile) return
        runCatching {
            val json = legacyFile.useLines { lines ->
                lines.filter(String::isNotBlank).firstNotNullOfOrNull { runCatching { JSONObject(it) }.getOrNull() }
            }
            if (json != null && json.optInt("type") == 1) {
                val id = json.optString("id")
                val config = json.optJSONObject("config")
                if (id.isNotEmpty() && config != null) {
                    fun decrypt(raw: String): String {
                        if (raw.isEmpty() || keyAndIv == null) return ""
                        return runCatching {
                            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                            cipher.init(
                                Cipher.DECRYPT_MODE,
                                SecretKeySpec(keyAndIv.first.toByteArray(Charsets.UTF_8), "AES"),
                                IvParameterSpec(keyAndIv.second.toByteArray(Charsets.UTF_8)),
                            )
                            cipher.doFinal(Base64.decode(raw, Base64.DEFAULT)).toString(Charsets.UTF_8)
                        }.getOrDefault("")
                    }
                    room.syncConfigDao().upsert(
                        SyncConfigEntity(
                            id = id,
                            url = config.optString("url"),
                            username = decrypt(config.optString("user")),
                            password = decrypt(config.optString("pass")),
                            digestAuth = config.optBoolean("digestAuth"),
                            path = config.optString("path", "/Via"),
                            flags = json.optInt("flags", 81),
                        ),
                    )
                }
            }
            legacyFile.delete()
        }.onFailure { Log.w(TAG, "Cannot migrate legacy WebDAV sync configuration", it) }
    }

    private fun tableExists(db: SQLiteDatabase, name: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(name)).use { it.moveToFirst() }
}

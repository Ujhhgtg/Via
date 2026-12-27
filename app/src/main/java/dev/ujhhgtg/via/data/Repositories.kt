package dev.ujhhgtg.via.data

import androidx.sqlite.db.SimpleSQLiteQuery
import dev.ujhhgtg.via.data.db.BookmarkFolderEntity
import dev.ujhhgtg.via.data.db.BookmarkItemEntity
import dev.ujhhgtg.via.data.db.FavoriteEntity
import dev.ujhhgtg.via.data.db.HistoryEntryEntity
import dev.ujhhgtg.via.data.db.SessionTabEntity
import dev.ujhhgtg.via.data.db.SiteConfigurationEntity
import dev.ujhhgtg.via.data.settings.SiteFlags
import dev.ujhhgtg.via.data.settings.SitePermissionMode
import java.io.InputStream
import java.io.OutputStream
import java.util.TimeZone
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

private fun BookmarkItemEntity.toModel() = BookmarkItem(id, url, title, folderId, ordering, lastUpdatedAt, createdAt)
private fun BookmarkFolderEntity.toModel() = BookmarkFolder(id, title, parentFolderId, ordering, createdAt, lastUpdatedAt)
private fun HistoryEntryEntity.toModel() = HistoryEntry(id, url, title, updatedAt)
private fun FavoriteEntity.toModel() = Favorite(id, url, title, ordering, updatedAt, createdAt)
private fun SiteConfigurationEntity.toModel() = SiteConfiguration(domain, data)
private fun SessionTabEntity.toModel() = SessionTab(id, url, title, filePath, flags, lastVisitedAt)

data class DeletedBookmarks(
    val folders: List<BookmarkFolder>,
    val items: List<BookmarkItem>,
) {
    val isEmpty: Boolean get() = folders.isEmpty() && items.isEmpty()
}

class BookmarkRepository(private val db: BrowserDatabase) {
    private val dao get() = db.room.bookmarkDao()

    fun listItems(folderId: String? = null, limit: Int = 0): List<BookmarkItem> {
        val rows = when {
            folderId == null && limit > 0 -> dao.listAllItemsLimited(limit)
            folderId == null -> dao.listAllItems()
            limit > 0 -> dao.listItemsInFolderLimited(folderId, limit)
            else -> dao.listItemsInFolder(folderId)
        }
        return rows.map(BookmarkItemEntity::toModel)
    }

    fun listFolders(parentFolderId: String? = null): List<BookmarkFolder> {
        val rows = if (parentFolderId == null) dao.listAllFolders() else dao.listFoldersInParent(parentFolderId)
        return rows.map(BookmarkFolderEntity::toModel)
    }

    fun observeChanges(): Flow<Unit> = combine(dao.observeAllItems(), dao.observeAllFolders()) { _, _ -> }

    fun observeFolders(): Flow<List<BookmarkFolder>> =
        dao.observeAllFolders().map { it.map(BookmarkFolderEntity::toModel) }

    fun findItem(id: String): BookmarkItem? = dao.findItem(id)?.toModel()
    fun findFolder(id: String): BookmarkFolder? = dao.findFolder(id)?.toModel()

    fun findByUrl(url: String): BookmarkItem? {
        if (url.isEmpty() || url.length > 1048576) return null
        return dao.findByUrls(urlLookupVariants(url).toList())?.toModel()
    }

    fun save(item: BookmarkItem): Boolean {
        if (item.id.isEmpty() || item.url.isEmpty() || item.url.length > 1048576) return false
        val now = System.currentTimeMillis() / 1000
        return dao.upsertItem(
            BookmarkItemEntity(
                id = item.id,
                url = item.url,
                title = item.title,
                folderId = item.folderId,
                ordering = item.ordering,
                lastUpdatedAt = item.lastUpdatedAt.takeIf { it != 0L } ?: now,
                createdAt = item.createdAt.takeIf { it != 0L } ?: now,
            ),
        ) != -1L
    }

    fun saveFolder(folder: BookmarkFolder): Boolean {
        if (folder.id.isEmpty()) return false
        val now = System.currentTimeMillis() / 1000
        return dao.upsertFolder(
            BookmarkFolderEntity(
                id = folder.id,
                title = folder.title,
                parentFolderId = folder.parentFolderId,
                ordering = folder.ordering,
                createdAt = folder.createdAt.takeIf { it != 0L } ?: now,
                lastUpdatedAt = folder.lastUpdatedAt.takeIf { it != 0L } ?: now,
            ),
        ) != -1L
    }

    fun addFolder(title: String, parentFolderId: String = "", ordering: Int = nextFolderOrder(parentFolderId)): BookmarkFolder {
        val now = System.currentTimeMillis() / 1000
        return BookmarkFolder(UUID.randomUUID().toString(), title, parentFolderId, ordering, now, now).also { saveFolder(it) }
    }

    fun deleteItems(vararg ids: String): Int = if (ids.isEmpty()) 0 else dao.deleteItems(ids.toList())
    fun deleteByUrl(url: String): Boolean = dao.deleteByUrl(url) > 0

    /** Folder removal includes descendants and their bookmarks. */
    fun deleteFolders(vararg ids: String): Int {
        val descendants = ids.flatMap { descendantFolderIds(it) }.distinct().filter(String::isNotEmpty)
        if (descendants.isEmpty()) return 0
        return db.room.runInTransaction<Int> {
            dao.deleteItemsInFolders(descendants)
            dao.deleteFolders(descendants)
        }
    }

    /** Atomically snapshot and remove the requested bookmark items and folders (including descendants). */
    fun deleteWithBackup(
        itemIds: Collection<String> = emptyList(),
        folderIds: Collection<String> = emptyList(),
    ): DeletedBookmarks {
        val cleanItemIds = itemIds.filter(String::isNotEmpty).distinct()
        val cleanFolderIds = folderIds.filter(String::isNotEmpty).distinct()
        if (cleanItemIds.isEmpty() && cleanFolderIds.isEmpty()) return DeletedBookmarks(emptyList(), emptyList())
        return db.room.runInTransaction<DeletedBookmarks> {
            val allFolderIds = cleanFolderIds.flatMap { descendantFolderIds(it) }.distinct().filter(String::isNotEmpty)
            val folders = allFolderIds.chunked(900).flatMap { dao.listFoldersByIds(it) }.map(BookmarkFolderEntity::toModel)
            val itemMap = LinkedHashMap<String, BookmarkItem>()
            allFolderIds.chunked(900).flatMap { dao.listItemsInFolders(it) }.forEach { itemMap[it.id] = it.toModel() }
            cleanItemIds.chunked(900).flatMap { dao.listItemsByIds(it) }.forEach { itemMap[it.id] = it.toModel() }
            allFolderIds.chunked(900).forEach { batch ->
                dao.deleteItemsInFolders(batch)
                dao.deleteFolders(batch)
            }
            cleanItemIds.chunked(900).forEach { batch -> dao.deleteItems(batch) }
            DeletedBookmarks(folders, itemMap.values.toList())
        }
    }

    fun deleteByUrlWithBackup(url: String): DeletedBookmarks {
        if (url.isEmpty()) return DeletedBookmarks(emptyList(), emptyList())
        return db.room.runInTransaction<DeletedBookmarks> {
            val items = dao.listItemsByUrl(url).map(BookmarkItemEntity::toModel)
            if (items.isNotEmpty()) dao.deleteByUrl(url)
            DeletedBookmarks(emptyList(), items)
        }
    }

    fun restore(backup: DeletedBookmarks): Int {
        if (backup.isEmpty) return 0
        return db.room.runInTransaction<Int> {
            backup.folders.chunked(900).forEach { batch ->
                dao.upsertFolders(
                    batch.map {
                        BookmarkFolderEntity(
                            id = it.id,
                            title = it.title,
                            parentFolderId = it.parentFolderId,
                            ordering = it.ordering,
                            createdAt = it.createdAt,
                            lastUpdatedAt = it.lastUpdatedAt,
                        )
                    },
                )
            }
            backup.items.chunked(900).forEach { batch ->
                dao.upsertItems(
                    batch.map {
                        BookmarkItemEntity(
                            id = it.id,
                            url = it.url,
                            title = it.title,
                            folderId = it.folderId,
                            ordering = it.ordering,
                            lastUpdatedAt = it.lastUpdatedAt,
                            createdAt = it.createdAt,
                        )
                    },
                )
            }
            backup.folders.size + backup.items.size
        }
    }

    fun descendantFolderIds(folderId: String): List<String> {
        val remaining = listFolders().toMutableList()
        val result = mutableListOf(folderId)
        var index = 0
        while (index < result.size) {
            val parent = result[index++]
            val children = remaining.filter { it.parentFolderId == parent }
            result.addAll(children.map { it.id })
            remaining.removeAll(children.toSet())
        }
        return result
    }

    fun search(query: String, folderId: String? = null, limit: Int = 0): List<BookmarkItem> {
        val q = query.trim()
        if (q.isEmpty()) return listItems(folderId, limit)
        val (search, args) = searchSelection(q)
        val folders = folderId?.takeIf(String::isNotEmpty)?.let { descendantFolderIds(it) }
        val where = if (folders == null) {
            search
        } else {
            val marks = folders.joinToString(",", "(", ")") { "?" }
            "folder_id IN $marks AND ($search)"
        }
        val sql = buildString {
            append("SELECT * FROM bookmark_items WHERE ")
            append(where)
            append(" ORDER BY ordering ASC")
            if (limit > 0) append(" LIMIT $limit")
        }
        val bindArgs: Array<Any> = if (folders == null) args.map { it as Any }.toTypedArray()
        else (folders + args.toList()).map { it as Any }.toTypedArray()
        return dao.searchItemsRaw(SimpleSQLiteQuery(sql, bindArgs)).map(BookmarkItemEntity::toModel)
    }

    fun searchFolders(query: String, parentFolderId: String = ""): List<BookmarkFolder> {
        val descendants = descendantFolderIds(parentFolderId).toSet()
        return listFolders().filter { it.parentFolderId in descendants && it.title.orEmpty().contains(query, true) }
    }

    fun moveItem(id: String, folderId: String): Boolean {
        val item = findItem(id) ?: return false
        return save(item.copy(folderId = folderId, ordering = nextItemOrder(folderId), lastUpdatedAt = System.currentTimeMillis() / 1000))
    }

    fun moveFolder(id: String, parentFolderId: String): Boolean {
        val folder = findFolder(id) ?: return false
        return parentFolderId !in descendantFolderIds(id) &&
            saveFolder(folder.copy(parentFolderId = parentFolderId, ordering = nextFolderOrder(parentFolderId), lastUpdatedAt = System.currentTimeMillis() / 1000))
    }

    fun reorderItems(ids: List<String>) = db.room.runInTransaction {
        ids.forEachIndexed { index, id -> dao.updateItemOrder(id, index) }
    }

    fun reorderFolders(ids: List<String>) = db.room.runInTransaction {
        ids.forEachIndexed { index, id -> dao.updateFolderOrder(id, index) }
    }

    fun childCounts(): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        listItems().forEach { counts[it.folderId] = (counts[it.folderId] ?: 0) + 1 }
        listFolders().forEach { counts[it.parentFolderId] = (counts[it.parentFolderId] ?: 0) + 1 }
        return counts
    }

    fun clear(): Int = db.room.runInTransaction<Int> {
        dao.clearItems() + dao.clearFolders()
    }

    fun exportHtml(output: OutputStream): Int = BookmarkHtml.write(output, BookmarkCollection(listFolders(), listItems()))
    fun importHtml(input: InputStream, replace: Boolean = false): Int = importCollection(BookmarkHtml.read(input), replace)

    /** Merge folders by title under the same parent, replacing bookmarks with matching URLs. */
    fun importCollection(bookmarks: BookmarkCollection, replace: Boolean = false): Int {
        if (bookmarks.folders.isEmpty() && bookmarks.items.isEmpty()) return 0
        return db.room.runInTransaction<Int> {
            if (replace) clear()
            val existing = listFolders().toMutableList()
            val remap = mutableMapOf("" to "")
            val remaining = bookmarks.folders.toMutableList()
            var count = 0
            while (remaining.isNotEmpty()) {
                val folder = remaining.firstOrNull { it.parentFolderId in remap } ?: break
                remaining.remove(folder)
                val parent = remap[folder.parentFolderId].orEmpty()
                val id = existing.firstOrNull { it.parentFolderId == parent && it.title == folder.title }?.id ?: folder.id
                remap[folder.id] = id
                val mapped = folder.copy(id = id, parentFolderId = parent)
                if (saveFolder(mapped)) count++
                existing.removeAll { it.id == id }
                existing.add(mapped)
            }
            bookmarks.items.forEach { item ->
                if (item.url.isNotEmpty() && item.url.length <= 1048576) {
                    deleteByUrl(item.url)
                    if (save(item.copy(folderId = remap[item.folderId] ?: item.folderId))) count++
                }
            }
            count
        }
    }

    fun createItemReplacingUrl(url: String, title: String, folderId: String, nowSeconds: Long): BookmarkItem? {
        if (url.isEmpty() || url.length > 1048576) return null
        return db.room.runInTransaction<BookmarkItem?> {
            dao.deleteByUrl(url)
            val order = (dao.maxItemOrderInFolder(folderId) ?: 0) + 1
            val created = BookmarkItem(UUID.randomUUID().toString(), url, title, folderId, order, nowSeconds, nowSeconds)
            if (save(created)) created else null
        }
    }

    fun nextGlobalFolderOrder(): Int = (dao.maxFolderOrder() ?: 0) + 1

    private fun nextItemOrder(folderId: String) = (listItems(folderId).maxOfOrNull { it.ordering } ?: 0) + 1
    private fun nextFolderOrder(parent: String) = (listFolders(parent).maxOfOrNull { it.ordering } ?: 0) + 1
}

class HistoryRepository(private val db: BrowserDatabase) {
    private val dao get() = db.room.historyDao()

    fun list(limit: Int = 0): List<HistoryEntry> = page(0, limit)
    fun observeChanges(): Flow<Unit> = dao.observeCount().map { }
    fun page(offset: Int, limit: Int): List<HistoryEntry> {
        val rows = if (limit > 0) dao.page(offset.coerceAtLeast(0), limit) else dao.listAll()
        return rows.map(HistoryEntryEntity::toModel)
    }

    fun record(url: String, title: String?): Boolean =
        url.isNotBlank() && importEntries(listOf(HistoryEntry(0, url, title, System.currentTimeMillis() / 1000))) > 0

    fun visited(urls: Array<String>): BooleanArray {
        if (urls.isEmpty()) return BooleanArray(0)
        val distinct = urls.filter(String::isNotBlank).distinct()
        if (distinct.isEmpty()) return BooleanArray(urls.size)
        val found = HashSet<String>()
        distinct.chunked(900).forEach { batch -> found.addAll(dao.findExistingUrls(batch)) }
        return BooleanArray(urls.size) { urls[it] in found }
    }

    fun importEntries(entries: List<HistoryEntry>, replace: Boolean = false): Int = db.room.runInTransaction<Int> {
        if (replace && entries.isNotEmpty()) clear()
        var count = 0
        var timestamp = System.currentTimeMillis() / 1000 - entries.size
        entries.forEach { entry ->
            val url = entry.url
            if (!url.isNullOrEmpty()) {
                dao.deleteByUrl(url)
                val inserted = dao.insert(
                    HistoryEntryEntity(
                        url = url,
                        title = entry.title,
                        updatedAt = entry.updatedAt.takeIf { it != 0L } ?: timestamp,
                    ),
                )
                if (inserted > 0) count++
            }
            timestamp++
        }
        count
    }

    fun search(query: String, limit: Int = 0): List<HistoryEntry> {
        if (query.trim().isEmpty()) return list(limit)
        val (selection, args) = searchSelection(query.trim())
        val sql = buildString {
            append("SELECT * FROM history WHERE ")
            append(selection)
            append(" ORDER BY updated_at DESC")
            if (limit > 0) append(" LIMIT $limit")
        }
        return dao.searchRaw(SimpleSQLiteQuery(sql, args.map { it as Any }.toTypedArray())).map(HistoryEntryEntity::toModel)
    }

    /** The deletion picker starts with the last hour, followed by local calendar days. */
    fun ranges(nowSeconds: Long = System.currentTimeMillis() / 1000): List<HistoryRange> {
        val result = mutableListOf<HistoryRange>()
        val hour = nowSeconds - 3600
        result.add(HistoryRange(hour, dao.countSince(hour)))
        val offset = TimeZone.getDefault().rawOffset / 1000L
        dao.dayBuckets(offset).forEach { bucket ->
            result.add(HistoryRange(bucket.rangeId * 86400L - offset, bucket.count))
        }
        return result
    }

    fun deleteIds(ids: List<Int>): Int = if (ids.isEmpty()) 0 else dao.deleteIds(ids)
    fun deleteByUrl(url: String) = dao.deleteByUrl(url) > 0
    fun clear() = dao.clear()
    fun clearSince(epochSeconds: Long) = dao.clearSince(epochSeconds)

    fun deleteIdsWithBackup(ids: List<Int>): List<HistoryEntry> {
        val distinct = ids.distinct()
        if (distinct.isEmpty()) return emptyList()
        return db.room.runInTransaction<List<HistoryEntry>> {
            val backup = distinct.chunked(900).flatMap { dao.listByIds(it) }.map(HistoryEntryEntity::toModel)
            distinct.chunked(900).forEach { dao.deleteIds(it) }
            backup
        }
    }

    fun deleteByUrlWithBackup(url: String): List<HistoryEntry> {
        if (url.isEmpty()) return emptyList()
        return db.room.runInTransaction<List<HistoryEntry>> {
            val backup = dao.listByUrl(url).map(HistoryEntryEntity::toModel)
            if (backup.isNotEmpty()) dao.deleteByUrl(url)
            backup
        }
    }

    fun clearSinceWithBackup(epochSeconds: Long): List<HistoryEntry> = db.room.runInTransaction<List<HistoryEntry>> {
        val backup = dao.listSince(epochSeconds).map(HistoryEntryEntity::toModel)
        if (backup.isNotEmpty()) dao.clearSince(epochSeconds)
        backup
    }

    fun clearWithBackup(): List<HistoryEntry> = db.room.runInTransaction<List<HistoryEntry>> {
        val backup = dao.listAll().map(HistoryEntryEntity::toModel)
        if (backup.isNotEmpty()) dao.clear()
        backup
    }

    fun restore(entries: List<HistoryEntry>): Int {
        if (entries.isEmpty()) return 0
        return db.room.runInTransaction<Int> {
            val distinctUrls = entries.mapNotNull { it.url?.takeIf(String::isNotEmpty) }.distinct()
            val existingUrls = HashSet<String>()
            distinctUrls.chunked(900).forEach { batch -> existingUrls.addAll(dao.findExistingUrls(batch)) }
            val toInsert = entries
                .filter { !it.url.isNullOrEmpty() && it.url !in existingUrls }
                .distinctBy { it.url }
                .map { entry ->
                    HistoryEntryEntity(
                        id = entry.id,
                        url = entry.url!!,
                        title = entry.title,
                        updatedAt = entry.updatedAt,
                    )
                }
            if (toInsert.isEmpty()) return@runInTransaction 0
            toInsert.chunked(900).forEach { batch -> dao.upsertAll(batch) }
            toInsert.size
        }
    }
}

class FavoritesRepository(private val db: BrowserDatabase) {
    private val dao get() = db.room.favoriteDao()

    fun list(): List<Favorite> = dao.listAll().map(FavoriteEntity::toModel)

    fun findByUrl(url: String): Favorite? {
        if (url.trim().isEmpty()) return null
        return dao.findByUrls(urlLookupVariants(url.trim()).toList())?.toModel()
    }

    /** An edit preserves created_at, updates updated_at, and never becomes an insert. */
    fun save(favorite: Favorite): Int {
        if (favorite.url.isEmpty()) return -1
        return try {
            db.room.runInTransaction<Int> {
                val inserting = favorite.id <= 0
                if (inserting) dao.deleteByExactUrl(favorite.url)
                var order = favorite.order
                if (inserting && order == -1) {
                    order = (dao.maxOrdering() ?: 0) + 1
                }
                val now = System.currentTimeMillis() / 1000
                if (inserting) {
                    dao.insert(
                        FavoriteEntity(
                            url = favorite.url,
                            title = favorite.title,
                            ordering = order,
                            updatedAt = now,
                            createdAt = now,
                        ),
                    ).toInt()
                } else if (dao.updateFields(favorite.id, favorite.url, favorite.title, order, now) > 0) {
                    favorite.id
                } else -1
            }
        } catch (error: Exception) {
            android.util.Log.w("ViaFavorites", "Cannot save favorite", error)
            -1
        }
    }

    fun deleteByUrl(url: String): Boolean {
        if (url.trim().isEmpty()) return false
        return dao.deleteByUrls(urlLookupVariants(url.trim()).toList()) > 0
    }

    fun deleteByUrlWithBackup(url: String): List<Favorite> {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return emptyList()
        val variants = urlLookupVariants(trimmed).toList()
        return db.room.runInTransaction<List<Favorite>> {
            val backup = dao.listByUrls(variants).map(FavoriteEntity::toModel)
            if (backup.isNotEmpty()) dao.deleteByUrls(variants)
            backup
        }
    }

    fun deleteById(id: Int) = dao.deleteById(id) > 0
    fun clear() = dao.clear()

    fun restore(favorite: Favorite): Int {
        if (favorite.url.isEmpty()) return -1
        val now = System.currentTimeMillis() / 1000
        return dao.upsert(
            FavoriteEntity(
                id = favorite.id.coerceAtLeast(0),
                url = favorite.url,
                title = favorite.title,
                ordering = favorite.order,
                updatedAt = favorite.updatedAt.takeIf { it != 0L } ?: now,
                createdAt = favorite.createdAt.takeIf { it != 0L } ?: now,
            ),
        ).toInt()
    }

    fun restore(favorites: List<Favorite>): Int {
        if (favorites.isEmpty()) return 0
        val now = System.currentTimeMillis() / 1000
        return db.room.runInTransaction<Int> {
            val entities = favorites.mapNotNull { favorite ->
                if (favorite.url.isEmpty()) return@mapNotNull null
                FavoriteEntity(
                    id = favorite.id.coerceAtLeast(0),
                    url = favorite.url,
                    title = favorite.title,
                    ordering = favorite.order,
                    updatedAt = favorite.updatedAt.takeIf { it != 0L } ?: now,
                    createdAt = favorite.createdAt.takeIf { it != 0L } ?: now,
                )
            }
            if (entities.isEmpty()) return@runInTransaction 0
            entities.chunked(900).forEach { dao.upsertAll(it) }
            entities.size
        }
    }

    fun search(query: String, limit: Int = 0): List<Favorite> {
        if (query.trim().isEmpty()) return list().let { if (limit > 0) it.take(limit) else it }
        val (selection, args) = searchSelection(query.trim(), "title", "url")
        val sql = buildString {
            append("SELECT * FROM favorites WHERE ")
            append(selection)
            append(" ORDER BY id DESC")
            if (limit > 0) append(" LIMIT $limit")
        }
        return dao.searchRaw(SimpleSQLiteQuery(sql, args.map { it as Any }.toTypedArray())).map(FavoriteEntity::toModel)
    }

    fun reorder(ids: List<Int>) = db.room.runInTransaction {
        ids.forEachIndexed { index, id -> dao.updateOrdering(id, index) }
    }

    fun importEntries(entries: List<Favorite>, replace: Boolean = false): Int = db.room.runInTransaction<Int> {
        if (replace && entries.isNotEmpty()) clear()
        var count = 0
        entries.forEach { entry ->
            if (entry.url.isNotEmpty()) {
                dao.deleteByExactUrl(entry.url)
                if (dao.insert(FavoriteEntity(url = entry.url, title = entry.title, ordering = entry.order)) > 0) count++
            }
        }
        count
    }
}

class SiteConfigurationRepository(private val db: BrowserDatabase) {
    private val dao get() = db.room.siteConfigurationDao()

    fun get(domain: String, persistentOnly: Boolean = false): SiteConfiguration? {
        val saved = dao.get(domain)?.toModel()
        if (persistentOnly) return saved
        val temporary = overrides[domain] ?: return saved
        if (temporary.expiresAt > 0 && System.currentTimeMillis() > temporary.expiresAt) {
            overrides.remove(domain)
            return saved
        }
        return when (temporary.mode) {
            0 -> temporary.configuration
            1 -> merge(saved, temporary.configuration)
            else -> saved
        }
    }

    fun all(): List<SiteConfiguration> = dao.listAll().map(SiteConfigurationEntity::toModel)
    fun observeAll(): Flow<List<SiteConfiguration>> = dao.observeAll().map { it.map(SiteConfigurationEntity::toModel) }
    fun put(config: SiteConfiguration): Boolean = dao.upsert(SiteConfigurationEntity(config.domain, config.data)) != -1L
    fun remove(domain: String) = dao.delete(domain) > 0
    fun rename(domain: String, newDomain: String): Boolean =
        !(domain.isEmpty() || newDomain.isEmpty() || domain == newDomain || get(newDomain, true) != null) &&
            dao.rename(domain, newDomain) > 0

    fun setTemporary(configuration: SiteConfiguration, expiresAt: Long = 0, mode: Int = 0) {
        if (configuration.domain.isNotEmpty() && (expiresAt <= 0 || System.currentTimeMillis() <= expiresAt)) {
            overrides[configuration.domain] = Temporary(configuration, expiresAt, mode)
        }
    }

    fun clearTemporary(domain: String) {
        overrides.remove(domain)
    }

    companion object {
        private data class Temporary(val configuration: SiteConfiguration, val expiresAt: Long, val mode: Int)
        private val overrides = mutableMapOf<String, Temporary>()

        fun merge(primary: SiteConfiguration?, fallback: SiteConfiguration?): SiteConfiguration? {
            if (primary?.isEnabled != true) return fallback
            if (fallback?.isEnabled != true) return primary
            var result: SiteConfiguration = primary
            if (primary.userAgentChoice == null) result = result.withUserAgent(fallback.userAgentChoice, fallback.customUserAgent)
            for (bit in listOf(SiteFlags.JAVASCRIPT, SiteFlags.IMAGES, SiteFlags.DESKTOP_MODE, SiteFlags.AD_BLOCKING)) {
                if (!result.overrides(bit) && fallback.overrides(bit)) result = result.withBoolean(bit, fallback.booleanOverride(bit))
            }
            if (!result.overrides(SiteFlags.INCOGNITO) && fallback.overrides(SiteFlags.INCOGNITO)) {
                result = result.withBoolean(SiteFlags.DESKTOP_MODE, fallback.booleanOverride(SiteFlags.INCOGNITO))
            }
            if (result.clipboardMode == SitePermissionMode.DEFAULT && fallback.clipboardMode != SitePermissionMode.DEFAULT) {
                result = result.withPermission(SiteFlags.CLIPBOARD_DECISION, SiteFlags.CLIPBOARD_ASK, fallback.clipboardMode)
            }
            if (primary.textZoomOverride == 0) result = result.withTextZoom(fallback.textZoomOverride)
            return result
        }
    }
}

class SessionRepository(private val db: BrowserDatabase) {
    private val dao get() = db.room.sessionTabDao()

    fun list(): List<SessionTab> = dao.listAll().map(SessionTabEntity::toModel)
    fun observeClosed(): Flow<List<SessionTab>> = dao.observeAll().map { rows ->
        rows.map(SessionTabEntity::toModel).filter { !it.isOpen && !it.isIncognito }.sortedByDescending { it.lastVisitedAt }
    }
    fun listOpen(includeIncognito: Boolean = false): List<SessionTab> = list().filter { it.isOpen && (includeIncognito || !it.isIncognito) }
    fun listClosed(): List<SessionTab> = list().filter { !it.isOpen && !it.isIncognito }.sortedByDescending { it.lastVisitedAt }
    fun clearClosed(): Int = dao.clearClosed()

    fun markClosed(id: String): Boolean {
        val tab = find(id) ?: return false
        if (tab.isIncognito) return delete(id)
        return db.room.runInTransaction<Boolean> {
            dao.deleteClosedByUrl(tab.url.orEmpty())
            save(tab.copy(flags = tab.flags and 7.inv(), lastVisitedAt = System.currentTimeMillis()))
        }
    }

    /** Persist the live ordered set while retaining separately addressable closed tabs. */
    fun replaceOpen(tabs: List<SessionTab>): Boolean = db.room.runInTransaction<Boolean> {
        val incoming = tabs.map { it.id }.toSet()
        listOpen(true).filter { it.id !in incoming }.forEach { markClosed(it.id) }
        tabs.forEachIndexed { index, tab ->
            dao.upsert(
                SessionTabEntity(
                    id = tab.id,
                    url = tab.url,
                    title = tab.title,
                    filePath = tab.filePath,
                    flags = tab.flags or 2,
                    lastVisitedAt = tab.lastVisitedAt,
                    ordering = index,
                ),
            )
        }
        true
    }

    fun importClosed(tabs: List<SessionTab>): Int = db.room.runInTransaction<Int> {
        val urls = list().mapNotNull { it.url }.toMutableSet()
        var count = 0
        tabs.forEach { tab -> if (!tab.url.isNullOrEmpty() && urls.add(tab.url) && save(tab.copy(flags = 0))) count++ }
        count
    }

    fun find(id: String): SessionTab? = dao.find(id)?.toModel()

    fun save(tab: SessionTab): Boolean {
        val existingOrder = dao.find(tab.id)?.ordering ?: 0
        return dao.upsert(
            SessionTabEntity(
                id = tab.id,
                url = tab.url,
                title = tab.title,
                filePath = tab.filePath,
                flags = tab.flags,
                lastVisitedAt = tab.lastVisitedAt,
                ordering = existingOrder,
            ),
        ) != -1L
    }

    fun delete(id: String) = dao.delete(id) > 0

    fun deleteWithBackup(id: String): SessionTab? = db.room.runInTransaction<SessionTab?> {
        val existing = find(id) ?: return@runInTransaction null
        if (dao.delete(id) > 0) existing else null
    }

    fun clearClosedWithBackup(): List<SessionTab> = db.room.runInTransaction<List<SessionTab>> {
        val closed = listClosed()
        if (closed.isNotEmpty()) dao.clearClosed()
        closed
    }

    fun restore(tabs: List<SessionTab>): Int {
        if (tabs.isEmpty()) return 0
        return db.room.runInTransaction<Int> {
            dao.upsertAll(
                tabs.map { tab ->
                    SessionTabEntity(
                        id = tab.id,
                        url = tab.url,
                        title = tab.title,
                        filePath = tab.filePath,
                        flags = tab.flags,
                        lastVisitedAt = tab.lastVisitedAt,
                        ordering = 0,
                    )
                },
            )
            tabs.size
        }
    }
}

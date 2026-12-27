package dev.ujhhgtg.via.data.db

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmark_items ORDER BY ordering ASC")
    fun listAllItems(): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_items WHERE folder_id = :folderId ORDER BY ordering ASC")
    fun listItemsInFolder(folderId: String): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_items ORDER BY ordering ASC LIMIT :limit")
    fun listAllItemsLimited(limit: Int): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_items WHERE folder_id = :folderId ORDER BY ordering ASC LIMIT :limit")
    fun listItemsInFolderLimited(folderId: String, limit: Int): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_folders ORDER BY ordering ASC")
    fun listAllFolders(): List<BookmarkFolderEntity>

    @Query("SELECT * FROM bookmark_folders WHERE parent_folder_id = :parentFolderId ORDER BY ordering ASC")
    fun listFoldersInParent(parentFolderId: String): List<BookmarkFolderEntity>

    @Query("SELECT * FROM bookmark_items WHERE id = :id LIMIT 1")
    fun findItem(id: String): BookmarkItemEntity?

    @Query("SELECT * FROM bookmark_folders WHERE id = :id LIMIT 1")
    fun findFolder(id: String): BookmarkFolderEntity?

    @Query("SELECT * FROM bookmark_items WHERE url IN (:urls) ORDER BY ordering ASC LIMIT 1")
    fun findByUrls(urls: List<String>): BookmarkItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertItem(item: BookmarkItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertItems(items: List<BookmarkItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertFolder(folder: BookmarkFolderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertFolders(folders: List<BookmarkFolderEntity>)

    @Query("SELECT * FROM bookmark_items WHERE id IN (:ids) ORDER BY ordering ASC")
    fun listItemsByIds(ids: List<String>): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_items WHERE url = :url ORDER BY ordering ASC")
    fun listItemsByUrl(url: String): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_items WHERE folder_id IN (:folderIds) ORDER BY ordering ASC")
    fun listItemsInFolders(folderIds: List<String>): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_folders WHERE id IN (:ids) ORDER BY ordering ASC")
    fun listFoldersByIds(ids: List<String>): List<BookmarkFolderEntity>

    @Query("DELETE FROM bookmark_items WHERE id IN (:ids)")
    fun deleteItems(ids: List<String>): Int

    @Query("DELETE FROM bookmark_items WHERE url = :url")
    fun deleteByUrl(url: String): Int

    @Query("DELETE FROM bookmark_items WHERE folder_id IN (:folderIds)")
    fun deleteItemsInFolders(folderIds: List<String>): Int

    @Query("DELETE FROM bookmark_folders WHERE id IN (:folderIds)")
    fun deleteFolders(folderIds: List<String>): Int

    @Query("UPDATE bookmark_items SET ordering = :ordering WHERE id = :id")
    fun updateItemOrder(id: String, ordering: Int)

    @Query("UPDATE bookmark_folders SET ordering = :ordering WHERE id = :id")
    fun updateFolderOrder(id: String, ordering: Int)

    @Query("SELECT MAX(ordering) FROM bookmark_items WHERE folder_id = :folderId")
    fun maxItemOrderInFolder(folderId: String): Int?

    @Query("SELECT MAX(ordering) FROM bookmark_folders")
    fun maxFolderOrder(): Int?

    @Query("DELETE FROM bookmark_items")
    fun clearItems(): Int

    @Query("DELETE FROM bookmark_folders")
    fun clearFolders(): Int

    @RawQuery
    fun searchItemsRaw(query: SupportSQLiteQuery): List<BookmarkItemEntity>

    @Query("SELECT * FROM bookmark_items ORDER BY ordering ASC")
    fun observeAllItems(): Flow<List<BookmarkItemEntity>>

    @Query("SELECT * FROM bookmark_folders ORDER BY ordering ASC")
    fun observeAllFolders(): Flow<List<BookmarkFolderEntity>>
}

data class HistoryDayBucket(
    @ColumnInfo(name = "range_id") val rangeId: Long,
    @ColumnInfo(name = "cnt") val count: Int,
)

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY updated_at DESC")
    fun listAll(): List<HistoryEntryEntity>

    @Query("SELECT COUNT(id) FROM history")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM history ORDER BY updated_at DESC LIMIT :limit OFFSET :offset")
    fun page(offset: Int, limit: Int): List<HistoryEntryEntity>

    @Query("SELECT url FROM history WHERE url IN (:urls)")
    fun findExistingUrls(urls: List<String>): List<String>

    @Query("SELECT * FROM history WHERE id IN (:ids) ORDER BY updated_at DESC")
    fun listByIds(ids: List<Int>): List<HistoryEntryEntity>

    @Query("SELECT * FROM history WHERE url = :url ORDER BY updated_at DESC")
    fun listByUrl(url: String): List<HistoryEntryEntity>

    @Query("SELECT * FROM history WHERE updated_at >= :epochSeconds ORDER BY updated_at DESC")
    fun listSince(epochSeconds: Long): List<HistoryEntryEntity>

    @Insert
    fun insert(entry: HistoryEntryEntity): Long

    @Insert
    fun insertAll(entries: List<HistoryEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(entries: List<HistoryEntryEntity>)

    @Query("DELETE FROM history WHERE url = :url")
    fun deleteByUrl(url: String): Int

    @Query("DELETE FROM history WHERE id IN (:ids)")
    fun deleteIds(ids: List<Int>): Int

    @Query("DELETE FROM history")
    fun clear(): Int

    @Query("DELETE FROM history WHERE updated_at >= :epochSeconds")
    fun clearSince(epochSeconds: Long): Int

    @Query("SELECT COUNT(id) FROM history WHERE updated_at >= :sinceSeconds")
    fun countSince(sinceSeconds: Long): Int

    @Query("SELECT (updated_at + :offsetSeconds) / 86400 AS range_id, COUNT(id) AS cnt FROM history GROUP BY range_id")
    fun dayBuckets(offsetSeconds: Long): List<HistoryDayBucket>

    @RawQuery
    fun searchRaw(query: SupportSQLiteQuery): List<HistoryEntryEntity>
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY ordering ASC")
    fun listAll(): List<FavoriteEntity>

    @Query("SELECT * FROM favorites WHERE url IN (:urls) LIMIT 1")
    fun findByUrls(urls: List<String>): FavoriteEntity?

    @Query("SELECT * FROM favorites WHERE url IN (:urls) ORDER BY ordering ASC")
    fun listByUrls(urls: List<String>): List<FavoriteEntity>

    @Query("SELECT MAX(ordering) FROM favorites")
    fun maxOrdering(): Int?

    @Insert
    fun insert(entity: FavoriteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: FavoriteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(entities: List<FavoriteEntity>)

    @Insert
    fun insertAll(entities: List<FavoriteEntity>)

    @Query("UPDATE favorites SET url = :url, title = :title, ordering = :ordering, updated_at = :updatedAt WHERE id = :id")
    fun updateFields(id: Int, url: String, title: String?, ordering: Int, updatedAt: Long): Int

    @Query("UPDATE favorites SET ordering = :ordering WHERE id = :id")
    fun updateOrdering(id: Int, ordering: Int)

    @Query("DELETE FROM favorites WHERE url = :url")
    fun deleteByExactUrl(url: String): Int

    @Query("DELETE FROM favorites WHERE url IN (:urls)")
    fun deleteByUrls(urls: List<String>): Int

    @Query("DELETE FROM favorites WHERE id = :id")
    fun deleteById(id: Int): Int

    @Query("DELETE FROM favorites")
    fun clear(): Int

    @RawQuery
    fun searchRaw(query: SupportSQLiteQuery): List<FavoriteEntity>
}

@Dao
interface SiteConfigurationDao {
    @Query("SELECT * FROM site_configurations WHERE domain = :domain LIMIT 1")
    fun get(domain: String): SiteConfigurationEntity?

    @Query("SELECT * FROM site_configurations")
    fun listAll(): List<SiteConfigurationEntity>

    @Query("SELECT * FROM site_configurations")
    fun observeAll(): Flow<List<SiteConfigurationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: SiteConfigurationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(entities: List<SiteConfigurationEntity>)

    @Query("DELETE FROM site_configurations WHERE domain = :domain")
    fun delete(domain: String): Int

    @Query("UPDATE site_configurations SET domain = :newDomain WHERE domain = :oldDomain")
    fun rename(oldDomain: String, newDomain: String): Int
}

@Dao
interface CustomSettingDao {
    @Query("SELECT * FROM custom_settings")
    fun listAll(): List<CustomSettingEntity>

    @Query("SELECT * FROM custom_settings WHERE type = :type")
    fun listByType(type: Int): List<CustomSettingEntity>

    @Query("SELECT * FROM custom_settings WHERE type = :type")
    fun observeByType(type: Int): Flow<List<CustomSettingEntity>>

    @Query("SELECT * FROM custom_settings WHERE id = :id LIMIT 1")
    fun find(id: Int): CustomSettingEntity?

    @Query("SELECT * FROM custom_settings WHERE content = :content AND type = :type LIMIT 1")
    fun findByContent(content: String, type: Int): CustomSettingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: CustomSettingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(entities: List<CustomSettingEntity>)

    @Query("UPDATE custom_settings SET title = :title, content = :content, note = :note, flag = :flag, type = :type, updated_at = :updatedAt WHERE id = :id")
    fun update(id: Int, title: String?, content: String?, note: String?, flag: Int, type: Int, updatedAt: Long): Int

    @Query("DELETE FROM custom_settings WHERE id = :id")
    fun delete(id: Int): Int
}

@Dao
interface SessionTabDao {
    @Query("SELECT * FROM session_tabs ORDER BY ordering ASC, last_visited_at DESC")
    fun listAll(): List<SessionTabEntity>

    @Query("SELECT * FROM session_tabs ORDER BY ordering ASC, last_visited_at DESC")
    fun observeAll(): Flow<List<SessionTabEntity>>

    @Query("SELECT * FROM session_tabs WHERE id = :id LIMIT 1")
    fun find(id: String): SessionTabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: SessionTabEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(entities: List<SessionTabEntity>)

    @Query("DELETE FROM session_tabs WHERE id = :id")
    fun delete(id: String): Int

    @Query("DELETE FROM session_tabs WHERE (flags & 2) = 0")
    fun clearClosed(): Int

    @Query("DELETE FROM session_tabs WHERE url = :url AND (flags & 2) = 0")
    fun deleteClosedByUrl(url: String): Int
}

@Dao
interface ScriptDao {
    @Query("SELECT * FROM user_scripts ORDER BY created_at DESC")
    fun listAll(): List<UserScriptEntity>

    @Query("SELECT * FROM user_scripts ORDER BY created_at DESC")
    fun observeAll(): Flow<List<UserScriptEntity>>

    @Query("SELECT * FROM user_scripts WHERE id = :id LIMIT 1")
    fun find(id: Int): UserScriptEntity?

    @Query("SELECT * FROM user_scripts WHERE id = :id LIMIT 1")
    fun observeById(id: Int): Flow<UserScriptEntity?>

    @Query("SELECT * FROM user_scripts WHERE script_id = :scriptId LIMIT 1")
    fun findByScriptId(scriptId: String): UserScriptEntity?

    @Query("SELECT * FROM user_scripts WHERE script_id = :scriptId LIMIT 1")
    fun observeByScriptId(scriptId: String): Flow<UserScriptEntity?>

    @Query("SELECT * FROM user_scripts WHERE script_id = :scriptId OR download_url = :downloadUrl LIMIT 1")
    fun findByIdentity(scriptId: String, downloadUrl: String): UserScriptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(entity: UserScriptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(entities: List<UserScriptEntity>)

    @Update
    fun update(entity: UserScriptEntity): Int

    @Query("UPDATE user_scripts SET enabled = :enabled WHERE id = :id")
    fun setEnabled(id: Int, enabled: Boolean): Int

    @Query("UPDATE user_scripts SET user_overrides = :overrides WHERE id = :id")
    fun setUserOverrides(id: Int, overrides: String?): Int

    @Query("DELETE FROM user_scripts WHERE id = :id")
    fun delete(id: Int): Int

    @Query("SELECT value FROM script_variables WHERE script_id = :scriptId AND name = :name LIMIT 1")
    fun getVariable(scriptId: String, name: String): String?

    @Query("SELECT name FROM script_variables WHERE script_id = :scriptId")
    fun listVariableNames(scriptId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertVariable(entity: ScriptVariableEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertVariables(entities: List<ScriptVariableEntity>)

    @Query("DELETE FROM script_variables WHERE script_id = :scriptId AND name = :name")
    fun deleteVariable(scriptId: String, name: String): Int

    @Query("DELETE FROM script_variables WHERE script_id = :scriptId")
    fun clearVariables(scriptId: String): Int
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_tasks ORDER BY id DESC")
    fun listAll(): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE state IN (:states) ORDER BY created_at ASC")
    fun listByStates(states: List<Int>): List<DownloadTaskEntity>

    @Query("SELECT * FROM download_tasks WHERE id = :id LIMIT 1")
    fun get(id: Long): DownloadTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertTask(entity: DownloadTaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertTasks(entities: List<DownloadTaskEntity>)

    @Update
    fun updateTask(entity: DownloadTaskEntity): Int

    @Query("DELETE FROM download_tasks WHERE id = :id")
    fun deleteTask(id: Long): Int

    @Query("UPDATE download_tasks SET flags = :flags WHERE id = :id AND flags != :flags")
    fun updateTaskFlags(id: Long, flags: Int): Int

    @Query("SELECT * FROM download_chunks WHERE task_id = :taskId ORDER BY id ASC")
    fun listChunks(taskId: Long): List<DownloadChunkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertChunk(entity: DownloadChunkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertChunks(entities: List<DownloadChunkEntity>)

    @Query("UPDATE download_chunks SET downloaded = :downloaded WHERE id = :id")
    fun updateChunkDownloaded(id: Long, downloaded: Long): Int

    @Query("UPDATE download_chunks SET downloaded = 0 WHERE task_id = :taskId")
    fun resetChunks(taskId: Long): Int

    @Query("DELETE FROM download_chunks WHERE task_id = :taskId")
    fun deleteChunks(taskId: Long): Int
}

@Dao
interface FilterSubscriptionDao {
    @Query("SELECT * FROM filter_subscriptions ORDER BY ordering ASC")
    fun listAll(): List<FilterSubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: FilterSubscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertAll(entities: List<FilterSubscriptionEntity>)

    @Query("DELETE FROM filter_subscriptions")
    fun deleteAll()
}

@Dao
interface SyncConfigDao {
    @Query("SELECT * FROM sync_configs LIMIT 1")
    fun getFirst(): SyncConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsert(entity: SyncConfigEntity)

    @Query("DELETE FROM sync_configs")
    fun deleteAll()
}

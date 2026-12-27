package dev.ujhhgtg.via.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bookmark_items",
    indices = [Index("folder_id"), Index("url")],
)
data class BookmarkItemEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String?,
    @ColumnInfo(name = "folder_id") val folderId: String = "",
    val ordering: Int = 0,
    @ColumnInfo(name = "last_updated_at") val lastUpdatedAt: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = 0,
)

@Entity(
    tableName = "bookmark_folders",
    indices = [Index("parent_folder_id")],
)
data class BookmarkFolderEntity(
    @PrimaryKey val id: String,
    val title: String?,
    @ColumnInfo(name = "parent_folder_id") val parentFolderId: String = "",
    val ordering: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = 0,
    @ColumnInfo(name = "last_updated_at") val lastUpdatedAt: Long = 0,
)

@Entity(
    tableName = "history",
    indices = [Index("url"), Index("updated_at")],
)
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val url: String,
    val title: String?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0,
)

@Entity(
    tableName = "favorites",
    indices = [Index("url"), Index("ordering")],
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val url: String,
    val title: String?,
    val ordering: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = 0,
)

@Entity(tableName = "site_configurations")
data class SiteConfigurationEntity(
    @PrimaryKey val domain: String,
    val data: String?,
)

@Entity(
    tableName = "custom_settings",
    indices = [Index("type")],
)
data class CustomSettingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String?,
    val content: String?,
    val note: String?,
    val flag: Int = 0,
    val type: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = 0,
)

@Entity(
    tableName = "session_tabs",
    indices = [Index("ordering"), Index("last_visited_at")],
)
data class SessionTabEntity(
    @PrimaryKey val id: String,
    val url: String?,
    val title: String?,
    @ColumnInfo(name = "file_path") val filePath: String?,
    val flags: Int = 0,
    @ColumnInfo(name = "last_visited_at") val lastVisitedAt: Long = 0,
    val ordering: Int = 0,
)

@Entity(
    tableName = "user_scripts",
    indices = [Index("script_id"), Index("download_url")],
)
data class UserScriptEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "script_id") val scriptId: String,
    val name: String,
    val version: String?,
    val content: String,
    val matches: String?,
    @ColumnInfo(name = "exclude_matches") val excludeMatches: String?,
    val includes: String?,
    val excludes: String?,
    @ColumnInfo(name = "run_at") val runAt: Int = 0,
    val requires: String?,
    val resources: String?,
    val enabled: Boolean = false,
    val flags: Int = 0,
    @ColumnInfo(name = "grant_mask") val grantMask: Int = 0,
    @ColumnInfo(name = "icon_url") val iconUrl: String?,
    @ColumnInfo(name = "homepage_url") val homepageUrl: String?,
    @ColumnInfo(name = "support_url") val supportUrl: String?,
    @ColumnInfo(name = "download_url") val downloadUrl: String?,
    @ColumnInfo(name = "user_overrides") val userOverrides: String?,
    @ColumnInfo(name = "last_updated_at") val lastUpdatedAt: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = 0,
)

@Entity(
    tableName = "script_variables",
    primaryKeys = ["script_id", "name"],
)
data class ScriptVariableEntity(
    @ColumnInfo(name = "script_id") val scriptId: String,
    val name: String,
    val value: String,
)

@Entity(
    tableName = "download_tasks",
    indices = [Index("state"), Index("created_at")],
)
data class DownloadTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String?,
    @ColumnInfo(name = "headers_json") val headersJson: String?,
    @ColumnInfo(name = "mime_type") val mimeType: String?,
    val path: String?,
    @ColumnInfo(name = "file_uri") val fileUri: String?,
    @ColumnInfo(name = "downloaded_size") val downloadedSize: Long = 0,
    @ColumnInfo(name = "total_size") val totalSize: Long = 0,
    val chunks: Int = 0,
    val priority: Int = 0,
    val state: Int = 0,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    val flags: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long = 0,
)

@Entity(
    tableName = "download_chunks",
    foreignKeys = [
        ForeignKey(
            entity = DownloadTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("task_id")],
)
data class DownloadChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Long,
    val start: Long,
    val length: Long,
    val downloaded: Long = 0,
    val flags: Int = 0,
)

@Entity(tableName = "filter_subscriptions")
data class FilterSubscriptionEntity(
    @PrimaryKey val url: String,
    val title: String? = null,
    val homepage: String? = null,
    val license: String? = null,
    @ColumnInfo(name = "file_path") val filePath: String? = null,
    val enabled: Boolean = false,
    val size: Int = 0,
    val ordering: Int = 0,
)

@Entity(tableName = "sync_configs")
data class SyncConfigEntity(
    @PrimaryKey val id: String,
    val url: String,
    val username: String,
    val password: String,
    @ColumnInfo(name = "digest_auth") val digestAuth: Boolean = false,
    @ColumnInfo(name = "trust_self_signed") val trustSelfSigned: Boolean = false,
    val path: String = "/Via",
    val flags: Int = 81,
)

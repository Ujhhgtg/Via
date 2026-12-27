package dev.ujhhgtg.via.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Unified Room database storing all Via-owned structured records (bookmarks, history,
 * favorites, site configurations, custom UA/search providers, session tabs, userscripts,
 * download tasks/chunks, filter subscriptions, and sync configuration).
 */
@Database(
    entities = [
        BookmarkItemEntity::class,
        BookmarkFolderEntity::class,
        HistoryEntryEntity::class,
        FavoriteEntity::class,
        SiteConfigurationEntity::class,
        CustomSettingEntity::class,
        SessionTabEntity::class,
        UserScriptEntity::class,
        ScriptVariableEntity::class,
        DownloadTaskEntity::class,
        DownloadChunkEntity::class,
        FilterSubscriptionEntity::class,
        SyncConfigEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ViaDatabase : RoomDatabase() {
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun siteConfigurationDao(): SiteConfigurationDao
    abstract fun customSettingDao(): CustomSettingDao
    abstract fun sessionTabDao(): SessionTabDao
    abstract fun scriptDao(): ScriptDao
    abstract fun downloadDao(): DownloadDao
    abstract fun filterSubscriptionDao(): FilterSubscriptionDao
    abstract fun syncConfigDao(): SyncConfigDao

    companion object {
        const val DB_NAME = "via_app.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sync_configs ADD COLUMN trust_self_signed INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var instance: ViaDatabase? = null

        fun get(context: Context): ViaDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                ViaDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .allowMainThreadQueries()
                .build()
                .also { instance = it }
        }
    }
}

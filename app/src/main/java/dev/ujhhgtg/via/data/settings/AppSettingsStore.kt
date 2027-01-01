package dev.ujhhgtg.via.data.settings

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private const val TAG = "ViaSettings"

internal class AppSettingsSerializer(
    private val onMigrated: () -> Unit = {},
) : Serializer<AppSettings> {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    override val defaultValue: AppSettings = AppSettings()

    override suspend fun readFrom(input: InputStream): AppSettings {
        val text = input.readBytes().toString(Charsets.UTF_8)
        if (text.isBlank()) return defaultValue
        val raw = try {
            json.parseToJsonElement(text) as? JsonObject
                ?: throw CorruptionException("AppSettings JSON root must be an object")
        } catch (error: CorruptionException) {
            throw error
        } catch (error: SerializationException) {
            throw CorruptionException("Cannot parse AppSettings JSON", error)
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("Cannot parse AppSettings JSON", error)
        }

        val migrated = SettingsMigration.needsJsonMigration(raw)
        val normalized = if (migrated) SettingsMigration.migrateAppSettingsJson(raw) else raw
        return try {
            val settings = json.decodeFromJsonElement(AppSettings.serializer(), normalized)
            if (migrated) onMigrated()
            settings
        } catch (error: SerializationException) {
            decodeRecoveringValidFields(normalized, error)
        } catch (error: IllegalArgumentException) {
            decodeRecoveringValidFields(normalized, error)
        }
    }

    private fun decodeRecoveringValidFields(
        normalized: JsonObject,
        originalError: Exception,
    ): AppSettings {
        val validEntries = LinkedHashMap<String, JsonElement>(normalized.size)
        val droppedKeys = mutableListOf<String>()
        for ((key, value) in normalized) {
            val valid = try {
                json.decodeFromJsonElement(AppSettings.serializer(), JsonObject(mapOf(key to value)))
                true
            } catch (_: SerializationException) {
                false
            } catch (_: IllegalArgumentException) {
                false
            }
            if (valid) {
                validEntries[key] = value
            } else {
                droppedKeys += key
            }
        }
        if (droppedKeys.isEmpty()) {
            throw CorruptionException("Cannot decode AppSettings JSON", originalError)
        }
        return try {
            val recovered = json.decodeFromJsonElement(AppSettings.serializer(), JsonObject(validEntries))
            Log.w(TAG, "Dropped ${droppedKeys.size} invalid AppSettings key(s): $droppedKeys", originalError)
            onMigrated()
            recovered
        } catch (error: SerializationException) {
            throw CorruptionException("Cannot decode AppSettings JSON", error)
        } catch (error: IllegalArgumentException) {
            throw CorruptionException("Cannot decode AppSettings JSON", error)
        }
    }

    override suspend fun writeTo(t: AppSettings, output: OutputStream) {
        output.write(json.encodeToString(AppSettings.serializer(), t).toByteArray(Charsets.UTF_8))
    }

    companion object : Serializer<AppSettings> by AppSettingsSerializer()
}

/**
 * Process-wide Typed JSON DataStore holding [AppSettings] with an in-memory [StateFlow] snapshot
 * so synchronous callers read [current] without blocking while updates persist atomically via DataStore.
 */
class AppSettingsStore internal constructor(
    private val dataStore: DataStore<AppSettings>,
    private val scope: CoroutineScope,
    migratedOnLoad: () -> Boolean = { false },
) {
    private val _state = MutableStateFlow(runBlocking { dataStore.data.first() })
    val flow: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    private val lock = Any()
    private val persistRequests = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (signal in persistRequests) {
                runCatching { dataStore.updateData { _state.value } }
                    .onFailure { Log.w(TAG, "Cannot persist AppSettings", it) }
            }
        }
        if (migratedOnLoad()) {
            persistRequests.trySend(Unit)
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val next = transform(_state.value)
            if (next == _state.value) return
            _state.value = next
        }
        persistRequests.trySend(Unit)
    }

    /** Synchronously writes [transform] through DataStore (used by one-time migration on startup). */
    fun updateBlocking(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = synchronized(lock) {
            val next = transform(_state.value)
            _state.value = next
            next
        }
        runBlocking {
            dataStore.updateData { _state.value }
        }
        return updated
    }

    companion object {
        const val FILE_NAME = "app_settings.json"
        const val CORRUPT_BACKUP_SUFFIX = ".corrupt"

        @Volatile
        private var instance: AppSettingsStore? = null

        fun file(context: Context): File = File(File(context.applicationContext.filesDir, "datastore"), FILE_NAME)

        fun get(context: Context): AppSettingsStore = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        internal fun createCorruptionHandler(
            fileProvider: () -> File,
        ): ReplaceFileCorruptionHandler<AppSettings> = ReplaceFileCorruptionHandler { ex ->
            Log.e(TAG, "AppSettings corrupted; backing up and resetting to defaults", ex)
            runCatching {
                val source = fileProvider()
                if (source.isFile) {
                    val backup = File(source.parentFile, "${source.name}$CORRUPT_BACKUP_SUFFIX")
                    source.copyTo(backup, overwrite = true)
                }
            }.onFailure { Log.w(TAG, "Cannot back up corrupted AppSettings", it) }
            AppSettings()
        }

        private fun create(appContext: Context): AppSettingsStore {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            var migrated = false
            val dataStore = DataStoreFactory.create(
                serializer = AppSettingsSerializer(onMigrated = { migrated = true }),
                corruptionHandler = createCorruptionHandler { file(appContext) },
                scope = scope,
                produceFile = {
                    file(appContext).apply { parentFile?.mkdirs() }
                },
            )
            return AppSettingsStore(dataStore, scope, migratedOnLoad = { migrated })
        }
    }
}

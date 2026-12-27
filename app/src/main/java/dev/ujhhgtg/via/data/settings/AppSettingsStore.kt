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
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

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
        return try {
            val raw = json.parseToJsonElement(text) as? JsonObject
                ?: throw CorruptionException("AppSettings JSON root must be an object")
            val migrated = SettingsMigration.needsJsonMigration(raw)
            val normalized = if (migrated) SettingsMigration.migrateAppSettingsJson(raw) else raw
            val settings = json.decodeFromJsonElement(AppSettings.serializer(), normalized)
            if (migrated) onMigrated()
            settings
        } catch (error: CorruptionException) {
            throw error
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

    init {
        if (migratedOnLoad()) {
            val migrated = _state.value
            runBlocking { dataStore.updateData { migrated } }
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = synchronized(lock) {
            val next = transform(_state.value)
            if (next == _state.value) return
            _state.value = next
            next
        }
        scope.launch {
            runCatching { dataStore.updateData { updated } }
                .onFailure { Log.w("ViaSettings", "Cannot persist AppSettings", it) }
        }
    }

    /** Synchronously writes [transform] through DataStore (used by one-time migration on startup). */
    fun updateBlocking(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = synchronized(lock) {
            val next = transform(_state.value)
            _state.value = next
            next
        }
        runBlocking {
            dataStore.updateData { updated }
        }
        return updated
    }

    companion object {
        const val FILE_NAME = "app_settings.json"

        @Volatile
        private var instance: AppSettingsStore? = null

        fun file(context: Context): File = File(File(context.applicationContext.filesDir, "datastore"), FILE_NAME)

        fun get(context: Context): AppSettingsStore = instance ?: synchronized(this) {
            instance ?: create(context.applicationContext).also { instance = it }
        }

        private fun create(appContext: Context): AppSettingsStore {
            val dispatcher = Executors.newSingleThreadExecutor { r ->
                Thread(r, "via-settings-store").apply { isDaemon = true }
            }.asCoroutineDispatcher()
            val scope = CoroutineScope(SupervisorJob() + dispatcher)
            var migrated = false
            val dataStore = DataStoreFactory.create(
                serializer = AppSettingsSerializer(onMigrated = { migrated = true }),
                corruptionHandler = ReplaceFileCorruptionHandler { AppSettings() },
                scope = scope,
                produceFile = {
                    file(appContext).apply { parentFile?.mkdirs() }
                },
            )
            return AppSettingsStore(dataStore, scope, migratedOnLoad = { migrated })
        }
    }
}

package dev.ujhhgtg.via.browser.filter

import android.content.Context
import dev.ujhhgtg.via.common.StagedFileTrash
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.db.FilterSubscriptionEntity
import dev.ujhhgtg.via.data.db.ViaDatabase
import java.io.File

/**
 * Filter storage: custom/downloaded filter rule text files live on disk under `filters/`,
 * while subscription metadata is persisted in the unified Room [ViaDatabase].
 */
class FilterStore(private val context: Context) {
    data class Subscription(
        val url: String,
        val title: String? = null,
        val homepage: String? = null,
        val license: String? = null,
        val filePath: String? = null,
        val enabled: Boolean = false,
        val size: Int = 0,
    )

    private val room = ViaDatabase.get(context.applicationContext)
    private val dao = room.filterSubscriptionDao()
    private val preferences = BrowserPreferences(context.applicationContext)

    val root: File = (context.getExternalFilesDir("filters") ?: File(context.filesDir, "filters")).apply { mkdirs() }
    val customFile: File = File(root, "custom.txt")
    val hasSavedSubscriptions: Boolean get() = preferences.filterSubscriptionsInitialized

    fun readLists(includeBuiltIn: Boolean): List<String> = buildList {
        add(readCustom())
        if (includeBuiltIn) add(runCatching { context.assets.open("simple.txt").bufferedReader().use { it.readText() } }.getOrDefault(""))
        readSubscriptions().filter { it.enabled }.forEach { subscription ->
            subscription.filePath?.let { path -> add(File(path).readTextOrNull()) }
        }
    }

    fun readCustom(): String = customFile.readTextOrNull()
    fun writeCustom(text: String) = atomicWrite(customFile, text)
    fun appendCustom(raw: String): Boolean = FilterRuntime.addCustom(this, raw)
    fun removeCustom(raw: String): Boolean = FilterRuntime.removeCustom(this, raw)

    fun readSubscriptions(): List<Subscription> {
        StagedFileTrash.pruneOrphanedTrash(listOf(root))
        return dao.listAll().map { e ->
            Subscription(
                url = e.url,
                title = e.title,
                homepage = e.homepage,
                license = e.license,
                filePath = e.filePath,
                enabled = e.filePath != null && e.enabled,
                size = if (e.filePath != null) e.size else 0,
            )
        }
    }

    fun defaultSubscriptions(): List<Subscription> {
        val language = context.resources.configuration.locales[0].language.let {
            when (it) { "in" -> "id"; "iw" -> "he"; "ji" -> "yi"; "jw" -> "jv"; "tl" -> "fil"; else -> it }
        }
        return FilterSubscriptionCatalog.create(root, language)
    }

    fun writeSubscriptions(values: Collection<Subscription>) {
        room.runInTransaction {
            dao.deleteAll()
            if (values.isNotEmpty()) {
                dao.upsertAll(
                    values.mapIndexed { idx, s ->
                        FilterSubscriptionEntity(
                            url = s.url,
                            title = s.title,
                            homepage = s.homepage,
                            license = s.license,
                            filePath = s.filePath,
                            enabled = s.filePath != null && s.enabled,
                            size = if (s.filePath != null) s.size else 0,
                            ordering = idx,
                        )
                    },
                )
            }
        }
        preferences.filterSubscriptionsInitialized = true
    }

    fun upsertSubscription(value: Subscription) {
        val values = readSubscriptions().toMutableList()
        val index = values.indexOfFirst { it.url == value.url }
        if (index < 0) values += value else values[index] = value
        writeSubscriptions(values)
    }

    private fun atomicWrite(file: File, text: String) {
        val temp = File(file.parentFile, ".${file.name}.tmp")
        temp.writeText(text)
        if (!temp.renameTo(file)) {
            file.writeText(text)
            temp.delete()
        }
    }

    private fun File.readTextOrNull(): String = if (isFile) runCatching { readText() }.getOrDefault("") else ""
}

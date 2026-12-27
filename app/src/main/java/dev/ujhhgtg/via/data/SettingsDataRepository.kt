package dev.ujhhgtg.via.data

import dev.ujhhgtg.via.data.db.CustomSettingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

/** Custom user agents (type 1) and search providers (type 2); timestamps are milliseconds. */
data class SettingsData(
    val id: Int = 0,
    val title: String? = null,
    val content: String? = null,
    val note: String? = null,
    val flag: Int = 0,
    val type: Int = 0,
    val lastUpdatedAt: Long = 0,
    val createdAt: Long = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("content", content)
        .put("note", note).put("flag", flag).put("type", type)
        .put("lastUpdatedAt", lastUpdatedAt).put("createdAt", createdAt)

    companion object {
        const val USER_AGENT = 1
        const val SEARCH_ENGINE = 2
        fun fromJson(json: JSONObject): SettingsData = SettingsData(
            json.optInt("id"), json.optString("title").ifEmpty { null }, json.optString("content").ifEmpty { null },
            json.optString("note").ifEmpty { null }, json.optInt("flag"), json.optInt("type"),
            json.optLong("lastUpdatedAt"), json.optLong("createdAt"),
        )
    }
}

private fun CustomSettingEntity.toModel() = SettingsData(id, title, content, note, flag, type, updatedAt, createdAt)

class SettingsDataRepository(private val database: BrowserDatabase) {
    private val dao get() = database.room.customSettingDao()

    fun list(type: Int? = null): List<SettingsData> =
        (if (type == null) dao.listAll() else dao.listByType(type)).map(CustomSettingEntity::toModel)

    fun observe(type: Int): Flow<List<SettingsData>> =
        dao.observeByType(type).map { it.map(CustomSettingEntity::toModel) }

    fun find(id: Int): SettingsData? = dao.find(id)?.toModel()

    fun findByContent(content: String?, type: Int): SettingsData? =
        if (content.isNullOrEmpty()) null else dao.findByContent(content, type)?.toModel()

    fun save(item: SettingsData): Int {
        val now = System.currentTimeMillis()
        val updatedAt = item.lastUpdatedAt.takeIf { it != 0L } ?: now
        val createdAt = item.createdAt.takeIf { it != 0L } ?: now
        if (item.id > 0) {
            return if (dao.update(item.id, item.title, item.content, item.note, item.flag, item.type, updatedAt) > 0) item.id else 0
        }
        return dao.insert(
            CustomSettingEntity(
                title = item.title,
                content = item.content,
                note = item.note,
                flag = item.flag,
                type = item.type,
                updatedAt = updatedAt,
                createdAt = createdAt,
            ),
        ).toInt()
    }

    fun delete(id: Int): Boolean = dao.delete(id) > 0

    fun restore(item: SettingsData): Boolean {
        val now = System.currentTimeMillis()
        return dao.insert(
            CustomSettingEntity(
                id = item.id.coerceAtLeast(0),
                title = item.title,
                content = item.content,
                note = item.note,
                flag = item.flag,
                type = item.type,
                updatedAt = item.lastUpdatedAt.takeIf { it != 0L } ?: now,
                createdAt = item.createdAt.takeIf { it != 0L } ?: now,
            ),
        ) > 0
    }

    fun importEntries(entries: List<SettingsData>): Int = database.room.runInTransaction<Int> {
        var count = 0
        entries.forEach { entry ->
            if (!entry.content.isNullOrEmpty() && findByContent(entry.content, entry.type) == null && save(entry.copy(id = 0)) > 0) count++
        }
        count
    }
}

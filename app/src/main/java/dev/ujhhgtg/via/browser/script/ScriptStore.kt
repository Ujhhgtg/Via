package dev.ujhhgtg.via.browser.script

import android.content.Context
import dev.ujhhgtg.via.data.db.ScriptVariableEntity
import dev.ujhhgtg.via.data.db.UserScriptEntity
import dev.ujhhgtg.via.data.db.ViaDatabase
import java.io.Closeable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

data class DeletedScript(
    val script: UserScript,
    val variables: Map<String, String>,
)

/** Persistent userscript store backed by the unified Room [ViaDatabase]. */
class ScriptStore(context: Context) : Closeable {
    internal val context = context.applicationContext
    private val room = ViaDatabase.get(this.context)
    private val dao = room.scriptDao()

    override fun close() = Unit

    fun list(): List<UserScript> = dao.listAll().map(::toModel)
    fun observeAll(): Flow<List<UserScript>> = dao.observeAll().map { it.map(::toModel) }
    fun find(id: Int): UserScript? = dao.find(id)?.let(::toModel)
    fun observeById(id: Int): Flow<UserScript?> = dao.observeById(id).map { it?.let(::toModel) }
    fun findByScriptId(scriptId: String): UserScript? = dao.findByScriptId(scriptId)?.let(::toModel)
    fun observeByScriptId(scriptId: String): Flow<UserScript?> = dao.observeByScriptId(scriptId).map { it?.let(::toModel) }

    fun findByIdentity(scriptId: String, downloadUrl: String?): UserScript? =
        if (downloadUrl.isNullOrEmpty()) findByScriptId(scriptId)
        else dao.findByIdentity(scriptId, downloadUrl)?.let(::toModel)

    fun save(script: UserScript): Int {
        val now = System.currentTimeMillis()
        val existing = if (script.id > 0) find(script.id) else findByIdentity(script.scriptId, script.downloadUrl)
        if (existing != null) {
            val entity = toEntity(
                script.copy(
                    id = existing.id,
                    createdAt = existing.createdAt,
                    userOverrides = script.userOverrides ?: existing.userOverrides,
                ),
                now,
            )
            dao.update(entity)
            return existing.id
        }
        return dao.insert(toEntity(script.copy(id = 0), now)).toInt()
    }

    fun insert(script: UserScript): Int = dao.insert(toEntity(script.copy(id = 0), System.currentTimeMillis())).toInt()

    fun setEnabled(id: Int, enabled: Boolean): Boolean = dao.setEnabled(id, enabled) > 0
    fun remove(id: Int): Boolean = dao.delete(id) > 0
    fun setUserOverrides(id: Int, overrides: String?): Boolean = dao.setUserOverrides(id, overrides) > 0

    fun removeWithBackup(id: Int): DeletedScript? = room.runInTransaction<DeletedScript?> {
        val script = find(id) ?: return@runInTransaction null
        val variables = listValues(script.scriptId).mapNotNull { name ->
            getValue(script.scriptId, name)?.let { name to it }
        }.toMap()
        if (dao.delete(id) <= 0) return@runInTransaction null
        dao.clearVariables(script.scriptId)
        DeletedScript(script, variables)
    }

    fun restore(deleted: DeletedScript): Boolean = room.runInTransaction<Boolean> {
        val now = System.currentTimeMillis()
        val inserted = dao.insert(toEntity(deleted.script, now)) > 0
        if (inserted && deleted.variables.isNotEmpty()) {
            dao.upsertVariables(
                deleted.variables.map { (name, value) ->
                    ScriptVariableEntity(deleted.script.scriptId, name, value)
                },
            )
        }
        inserted
    }

    fun getValue(scriptId: String, name: String): String? =
        if (scriptId.isEmpty() || name.isEmpty()) null else dao.getVariable(scriptId, name)

    fun listValues(scriptId: String): List<String> =
        if (scriptId.isEmpty()) emptyList() else dao.listVariableNames(scriptId).filter(String::isNotEmpty)

    fun setValue(scriptId: String, name: String, value: String?): Boolean {
        if (scriptId.isEmpty() || name.isEmpty()) return false
        if (value.isNullOrEmpty()) return deleteValue(scriptId, name)
        return dao.upsertVariable(ScriptVariableEntity(scriptId, name, value)) > 0
    }

    fun deleteValue(scriptId: String, name: String): Boolean = dao.deleteVariable(scriptId, name) > 0
    fun clearValues(scriptId: String): Boolean = dao.clearVariables(scriptId) > 0

    private fun jsonList(items: List<String>): String? = if (items.isEmpty()) null else JSONArray(items).toString()

    private fun toEntity(script: UserScript, now: Long) = UserScriptEntity(
        id = script.id,
        scriptId = script.scriptId,
        name = script.name,
        version = script.version,
        content = script.content,
        matches = jsonList(script.matches),
        excludeMatches = jsonList(script.excludeMatches),
        includes = jsonList(script.includes),
        excludes = jsonList(script.excludes),
        runAt = script.runAt.value,
        requires = jsonList(script.requires),
        resources = if (script.resources.isEmpty()) null else JSONObject(script.resources).toString(),
        enabled = script.enabled,
        flags = script.flags,
        grantMask = script.grantMask(),
        iconUrl = script.iconUrl,
        homepageUrl = script.homepageUrl,
        supportUrl = script.supportUrl,
        downloadUrl = script.downloadUrl,
        userOverrides = script.userOverrides,
        lastUpdatedAt = if (script.lastUpdatedAt == 0L) now else script.lastUpdatedAt,
        createdAt = if (script.createdAt == 0L) now else script.createdAt,
    )

    private fun toModel(e: UserScriptEntity): UserScript {
        fun lines(text: String?): List<String> {
            if (text.isNullOrEmpty()) return emptyList()
            return if (text.startsWith("[")) UserScript.jsonStrings(text) else text.split('\n').filter(String::isNotBlank)
        }
        val parsed = UserScript.parse(e.content, e.downloadUrl)
        val grants = if (parsed != null && parsed.grantMask() == e.grantMask) parsed.grants else UserScript.grantsForMask(e.grantMask)
        val resources = runCatching {
            val json = JSONObject(e.resources ?: "{}")
            json.keys().asSequence().associateWith { json.optString(it) }
        }.getOrElse {
            lines(e.resources).mapNotNull { line ->
                line.split('\t', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] }
            }.toMap()
        }
        return UserScript(
            id = e.id,
            scriptId = e.scriptId,
            name = e.name,
            namespace = parsed?.namespace,
            version = e.version,
            description = parsed?.description,
            content = e.content,
            matches = lines(e.matches),
            excludeMatches = lines(e.excludeMatches),
            includes = lines(e.includes),
            excludes = lines(e.excludes),
            runAt = ScriptRunAt.entries.firstOrNull { it.value == e.runAt } ?: ScriptRunAt.IDLE,
            requires = lines(e.requires),
            resources = resources,
            enabled = e.enabled,
            grants = grants,
            flags = e.flags,
            userOverrides = e.userOverrides,
            iconUrl = e.iconUrl,
            homepageUrl = e.homepageUrl,
            supportUrl = e.supportUrl,
            downloadUrl = e.downloadUrl,
            lastUpdatedAt = e.lastUpdatedAt,
            createdAt = e.createdAt,
        )
    }
}

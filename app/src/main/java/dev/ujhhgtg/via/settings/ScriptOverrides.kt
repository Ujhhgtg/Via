package dev.ujhhgtg.via.settings

import dev.ujhhgtg.via.browser.script.UserScript
import org.json.JSONArray
import org.json.JSONObject

internal data class ScriptPattern(val text: String, val include: Boolean, val custom: Boolean)

/** ta.b0.H/r/t/K/L, retaining original-vs-user rule provenance and inverse-rule deletion. */
internal class ScriptOverrides(private val script: UserScript) {
    private val originalIncludes = script.matches + script.includes
    private val originalExcludes = script.excludeMatches + script.excludes
    private val json = script.userOverrides?.let { runCatching { JSONObject(it) }.getOrNull() }
    private val includes = (UserScript.jsonStrings(json?.optString("matches")) + UserScript.jsonStrings(json?.optString("includes"))).toMutableList()
    private val excludes = (UserScript.jsonStrings(json?.optString("excludeMatches")) + UserScript.jsonStrings(json?.optString("excludes"))).toMutableList()
    var runAt = json?.optInt("runAt", 0) ?: 0

    fun rows(include: Boolean): List<ScriptPattern> {
        val negative = linkedMapOf<String, ScriptPattern>()
        originalExcludes.filterNot { it in includes }.forEach { negative.putIfAbsent(it, ScriptPattern(it, false, false)) }
        excludes.forEach { negative.putIfAbsent(it, ScriptPattern(it, false, true)) }
        if (!include) return negative.values.toList()
        val positive = linkedMapOf<String, ScriptPattern>()
        originalIncludes.filterNot { it in negative }.forEach { positive.putIfAbsent(it, ScriptPattern(it, true, false)) }
        includes.forEach { positive.putIfAbsent(it, ScriptPattern(it, true, true)) }
        return positive.values.toList()
    }
    fun add(raw: String?, include: Boolean) {
        val text = raw?.trim()?.takeIf(String::isNotEmpty) ?: return
        if (include) {
            if (text in includes) return
            excludes.remove(text)
            if (text !in originalIncludes) includes.add(text)
        } else {
            if (text in excludes) return
            includes.remove(text)
            if (text !in originalExcludes) excludes.add(text)
        }
    }
    fun delete(pattern: ScriptPattern) {
        if (!pattern.custom) add(pattern.text, !pattern.include)
        else if (pattern.include) includes.remove(pattern.text) else excludes.remove(pattern.text)
    }
    fun edit(pattern: ScriptPattern, raw: String?) {
        val text = raw?.trim()?.takeIf(String::isNotEmpty) ?: return
        if (text == pattern.text) return
        if (pattern.include) includes.remove(pattern.text) else excludes.remove(pattern.text)
        add(text, pattern.include)
    }
    fun reset() { includes.clear(); excludes.clear(); runAt = 0 }
    fun serialize(): String? {
        val value = JSONObject()
        if (runAt != 0 && runAt != script.runAt.value) value.put("runAt", runAt)
        if (includes.isNotEmpty()) value.put("matches", JSONArray(includes).toString())
        if (excludes.isNotEmpty()) value.put("excludeMatches", JSONArray(excludes).toString())
        return if (value.length() == 0) null else value.toString()
    }
}

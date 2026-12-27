package dev.ujhhgtg.via.data

import dev.ujhhgtg.via.data.settings.SiteFlags
import dev.ujhhgtg.via.data.settings.SitePermissionMode
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.data.settings.WebFlags

data class BookmarkItem(val id: String, val url: String, val title: String?, val folderId: String = "", val ordering: Int = 0, val lastUpdatedAt: Long = 0, val createdAt: Long = 0)
data class BookmarkFolder(val id: String, val title: String?, val parentFolderId: String = "", val ordering: Int = 0, val createdAt: Long = 0, val lastUpdatedAt: Long = 0)
data class HistoryEntry(val id: Int, val url: String?, val title: String?, val updatedAt: Long)
data class Favorite(val id: Int = 0, val url: String, val title: String?, val order: Int = -1, val updatedAt: Long = 0, val createdAt: Long = 0)
data class SiteConfiguration(val domain: String, val data: String?) {
    private val parsed = runCatching { org.json.JSONObject(data ?: "{}") }.getOrDefault(org.json.JSONObject())
    private fun value(name: String, fallback: Int = 0): Int = parsed.optInt(name, fallback)
    val userAgentChoice: UserAgentId?
        get() = parsed.optString("uachoice", "").takeIf(String::isNotEmpty)?.let(UserAgentId::fromSerialized)
    val customUserAgent: String? get() = parsed.optString("uastring", "").ifEmpty { null }
    val textZoomOverride: Int get() = value("textsize", 0)
    val enabledFlags: Int get() = value("enabled")
    val flags: Int get() = value("flags")
    private fun effective(bit: Int, global: Boolean): Boolean = if (enabledFlags and bit != 0) flags and bit != 0 else global
    val isEnabled: Boolean get() = effective(SiteFlags.ENABLED, false)
    fun desktopMode(globalWebFlags: Long): Boolean = effective(SiteFlags.DESKTOP_MODE, globalWebFlags and WebFlags.DESKTOP_MODE != 0L)
    fun adBlocking(globalWebFlags: Long): Boolean = effective(SiteFlags.AD_BLOCKING, globalWebFlags and WebFlags.AD_BLOCKING != 0L)
    fun incognito(globalWebFlags: Long): Boolean = effective(SiteFlags.INCOGNITO, globalWebFlags and WebFlags.INCOGNITO != 0L)
    fun allowRedirection(globalWebFlags: Long): Boolean = !effective(SiteFlags.ASK_PAGE_REDIRECTION, globalWebFlags and WebFlags.ASK_PAGE_REDIRECTION != 0L)
    fun backWithoutReload(globalWebFlags: Long): Boolean = effective(SiteFlags.QUICK_BACK, globalWebFlags and WebFlags.QUICK_BACK != 0L)
    val isEmpty: Boolean get() = customUserAgent == null && userAgentChoice == null && enabledFlags shr 1 == 0 && flags shr 1 == 0 && textZoomOverride == 0
    fun overrides(bit: Int): Boolean = enabledFlags and bit == bit
    fun booleanOverride(bit: Int): Boolean? = if (overrides(bit)) flags and bit == bit else null
    fun permissionMode(decisionBit: Int, askBit: Int): SitePermissionMode = when {
        effective(askBit, false) -> SitePermissionMode.ASK
        effective(decisionBit, false) -> SitePermissionMode.BLOCK
        !effective(decisionBit, true) -> SitePermissionMode.ALLOW
        else -> SitePermissionMode.DEFAULT
    }
    val clipboardMode: SitePermissionMode get() = permissionMode(SiteFlags.CLIPBOARD_DECISION, SiteFlags.CLIPBOARD_ASK)
    val openAppMode: SitePermissionMode get() = permissionMode(SiteFlags.OPEN_APP_DECISION, SiteFlags.OPEN_APP_ASK)
    val microphoneMode: SitePermissionMode get() = permissionMode(SiteFlags.MICROPHONE_DECISION, SiteFlags.MICROPHONE_ASK)
    val cameraMode: SitePermissionMode get() = permissionMode(SiteFlags.CAMERA_DECISION, SiteFlags.CAMERA_ASK)
    val locationMode: SitePermissionMode get() = permissionMode(SiteFlags.LOCATION_DECISION, SiteFlags.LOCATION_ASK)
    fun withBoolean(bit: Int, enabled: Boolean?): SiteConfiguration {
        val changedEnabled = if (enabled == null) enabledFlags and bit.inv() else enabledFlags or bit
        val changedFlags = if (enabled == true) flags or bit else flags and bit.inv()
        return edited { put("enabled", changedEnabled); put("flags", changedFlags) }
    }
    fun withEnabled(enabled: Boolean) = withBoolean(SiteFlags.ENABLED, enabled)
    fun withPermission(decisionBit: Int, askBit: Int, mode: SitePermissionMode): SiteConfiguration =
        withBoolean(decisionBit, when (mode) { SitePermissionMode.ALLOW -> false; SitePermissionMode.BLOCK -> true; else -> null })
            .withBoolean(askBit, if (mode == SitePermissionMode.ASK) true else null)
    fun withUserAgent(choice: UserAgentId?, custom: String? = customUserAgent): SiteConfiguration = edited {
        if (choice == null) remove("uachoice") else put("uachoice", choice.serialized)
        if (custom.isNullOrEmpty()) remove("uastring") else put("uastring", sanitizeUserAgent(custom))
    }
    fun withTextZoom(zoom: Int): SiteConfiguration = edited { if (zoom <= 0) remove("textsize") else put("textsize", zoom) }
    private fun edited(block: org.json.JSONObject.() -> Unit): SiteConfiguration {
        val json = org.json.JSONObject(parsed.toString())
        json.block()
        if (!json.has("flags")) json.put("flags", 0)
        return copy(data = json.toString())
    }

    companion object {
        fun sanitizeUserAgent(value: String): String = value.replace(Regex("[\\t\\n\\r]+"), " ").trim()
    }
}
data class SessionTab(val id: String, val url: String?, val title: String?, val filePath: String?, val flags: Int = 0, val lastVisitedAt: Long = 0) {
    val isIncognito: Boolean get() = flags and 1 != 0
    val isOpen: Boolean get() = flags and 2 != 0
}

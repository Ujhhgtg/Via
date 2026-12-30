package dev.ujhhgtg.via.platform

import java.util.Locale

/** Custom Tab action constants and pure URL/script helpers (UI lives in Compose ViaCustomTabToolbar). */
object CustomTabToolbar {
    const val SHARE = "share"
    const val BOOKMARK = "bookmark"
    const val FIND = "find"
    const val TRANSLATE = "translate"
    const val SCRIPTS = "scripts"
    const val COPY = "copy"
    const val COPY_DECODED = "copy_decoded"
    const val OPEN_IN_BROWSER = "open_in_browser"

    /** Extracts the host between "://" and the authority end, without userinfo or port, preserving IPv6 literals. */
    fun hostOf(url: String?): String {
        if (url == null || "://" !in url) return ""
        return dev.ujhhgtg.via.common.IpAddress.extractHost(url, lowercase = false).orEmpty()
    }

    /** r9.k.e with its built-in "wls" fallback (v.qq.com, film.qq.com). */
    fun scriptsBlocked(url: String?): Boolean {
        if (url.isNullOrEmpty()) return false
        val domain = if (url.indexOf('/') < 0) url else {
            val scheme = url.indexOf("://")
            if (scheme < 0) return false
            url.substring(scheme + 3).substringBefore('/').lowercase(Locale.ROOT).ifEmpty { return false }
        }
        return SCRIPT_BLOCKLIST.any { entry ->
            val at = domain.indexOf(entry)
            !(at < 0 || at > 0 && domain[at - 1] != '.' || entry.length + at < domain.length && domain[at + entry.length] != '.')
        }
    }

    private val SCRIPT_BLOCKLIST = listOf("v.qq.com", "film.qq.com")
}

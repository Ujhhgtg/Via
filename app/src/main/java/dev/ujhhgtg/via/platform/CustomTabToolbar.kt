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

    /** i6.i0.f: the authority between "://" and the next '/', without a port. */
    fun hostOf(url: String?): String {
        if (url == null) return ""
        val scheme = url.indexOf("://")
        if (scheme == -1) return ""
        val start = scheme + 3
        val end = url.indexOf('/', start).let { if (it == -1) url.length else it }
        val authority = url.substring(start, end)
        val colon = authority.indexOf(':')
        return if (colon != -1) authority.substring(0, colon) else authority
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

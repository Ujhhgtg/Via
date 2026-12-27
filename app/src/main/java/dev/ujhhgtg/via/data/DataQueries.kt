package dev.ujhhgtg.via.data

import dev.ujhhgtg.via.browser.UrlPunycode
import dev.ujhhgtg.via.search.UrlInputText

/** URL lookup alternatives: root slash, IDN Unicode host, and safely decoded non-ASCII path. */
internal fun urlLookupVariants(url: String): Array<String> {
    if (url.isEmpty()) return arrayOf(url)
    val values = linkedSetOf(url)
    val scheme = url.indexOf("://")
    if (scheme <= 0) return values.toTypedArray()
    val hostStart = scheme + 3
    val pathStart = url.indexOf('/', hostStart)
    val rootSlash = pathStart == url.lastIndex
    if (rootSlash) values.add(url.dropLast(1))
    val hostEnd = if (pathStart < 0) url.length else pathStart
    var unicode: String? = null
    val rawHost = url.substring(hostStart, hostEnd)
    if (rawHost.contains("xn--", ignoreCase = true)) {
        val decodedHost = UrlPunycode.decodeHost(rawHost, checkSpoof = false)
        if (decodedHost != rawHost) {
            unicode = url.substring(0, hostStart) + decodedHost + url.substring(hostEnd)
            values.add(unicode)
            if (rootSlash) values.add(unicode.dropLast(1))
        }
    }
    if (pathStart > 0 && !rootSlash && '%' in url.substring(pathStart)) {
        val path = UrlInputText.decodePercentSafe(url.substring(pathStart))
        if (path != url.substring(pathStart)) {
            values.add(url.substring(0, pathStart) + path)
            unicode?.let { values.add(it.substring(0, it.indexOf('/', hostStart)) + path) }
        }
    }
    return values.toTypedArray()
}

/** The original distinguishes complete HTTP URLs from title/address substrings. */
internal fun searchSelection(query: String, titleColumn: String = "title", urlColumn: String = "url"): Pair<String, Array<String>> {
    val escaped = query.replace("%", "\\%").replace("_", "\\_")
    val suffix = if (escaped != query) " ESCAPE '\\'" else ""
    return if (query.startsWith("http://", true) || query.startsWith("https://", true)) {
        "$urlColumn LIKE ?$suffix" to arrayOf("$escaped%")
    } else {
        "$urlColumn LIKE ?$suffix OR $titleColumn LIKE ?$suffix OR $titleColumn LIKE ?$suffix" to arrayOf("%_$escaped%", "%_$escaped%", "$escaped%")
    }
}

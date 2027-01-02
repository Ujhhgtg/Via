package dev.ujhhgtg.via.browser

import android.webkit.URLUtil
import androidx.core.net.toUri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/** URL and search handling shared by the shell and individual browser tabs. */
object UrlResolver {
    const val HOME = "about:home"
    const val BOOKMARKS = "v://bookmarks"
    const val HISTORY = "v://history"
    const val SCANNER = "v://scanner"
    const val DOWNLOADER = "v://downloader"
    const val READ_ALOUD = "v://readaloud"
    const val SEARCH = "v://search"
    const val ERROR_JUMP = "v://error/jump"
    const val TRANSLATOR = "v://translator/translate"
    const val INSETS_TEST = "v://insets"

    private val INTERNAL_OR_WEB_SCHEMES = setOf(
        "http", "https", "ftp", "file", "content", "about",
        "v", "view-source", "javascript", "data", "blob", "moz-extension", "chrome-extension",
    )

    fun trimInput(text: String?): String = text?.let(UrlParser::trimInput).orEmpty()

    /** The address/intent entry point rejects empty input before normalization. */
    fun resolveInput(text: String?, searchTemplate: String): String? {
        val input = trimInput(text)
        return input.takeIf(String::isNotEmpty)?.let { normalizeInput(it, searchTemplate) }
    }

    /** A null search template returns unrecognized text verbatim, as settings requires. */
    fun normalizeInput(text: String?, searchTemplate: String? = null): String? {
        if (text == null) return null
        val trimmed = trimInput(text)
        val parsed = UrlParser(trimmed)
        if (trimmed.isEmpty() || !parsed.isValid) return if (searchTemplate.isNullOrEmpty()) text else search(searchTemplate, trimmed)
        val input = parsed.value!!
        val schemeRange = parsed.schemeRange
        val host = parsed.hostRange
        val isHttp = !parsed.hasScheme || isHttpUrl(input)
        return buildString {
            if (!parsed.hasScheme) {
                if (host == null) append("http://")
                else append(if (usesHttp(UrlParser.normalizeDots(parsed.host ?: input.substring(host[0], host[1])))) "http://" else "https://")
            }
            if (host != null) {
                if (schemeRange != null) {
                    append(input.substring(schemeRange[0], schemeRange[1]).lowercase(Locale.ROOT))
                    append(input.substring(schemeRange[1], host[0]))
                } else {
                    append(input.substring(0, host[0]))
                }
                val value = input.substring(host[0], host[1])
                val formattedHost = when {
                    isHttp && dev.ujhhgtg.via.common.IpAddress.isBareIpv6Literal(value) ->
                        "[${dev.ujhhgtg.via.common.IpAddress.normalizeIpv6Inner(value)}]"
                    isHttp && value.startsWith('[') && value.endsWith(']') ->
                        dev.ujhhgtg.via.common.IpAddress.normalizeBracketedIpv6(value)
                    isHttp -> UrlPunycode.encodeHost(UrlParser.normalizeDots(value).lowercase(Locale.ROOT))
                    else -> value
                }
                append(formattedHost)
                if (host[1] < input.length) append(input.substring(host[1]))
            } else if (schemeRange != null) {
                append(input.substring(schemeRange[0], schemeRange[1]).lowercase(Locale.ROOT))
                append(input.substring(schemeRange[1]))
            } else {
                append(input)
            }
        }
    }

    private fun usesHttp(host: String): Boolean {
        if (host.startsWith('[') || ':' in host || dev.ujhhgtg.via.common.IpAddress.parseStrictIpv4(host) != null) return true
        val length = if (host.last() == '.') host.length - 1 else host.length
        val dot = host.lastIndexOf('.', length - 1)
        return dot < 0 || when (TopLevelDomains.hash(host.substring(dot + 1, length).lowercase(Locale.ROOT))) {
            186586613 -> TopLevelDomains.hash(host.substring(host.lastIndexOf('.', dot - 1) + 1, dot).lowercase(Locale.ROOT)) == 233246255
            233246255, 689013009, 884420632, 1578185509 -> true
            else -> false
        }
    }

    /** Extract HTTP URLs from surrounding text using paired punctuation boundaries. */
    fun extractUrls(text: String?): List<String> {
        if (text == null || text.length < 8) return emptyList()
        val input = trimInput(text)
        val result = mutableListOf<String>()
        val pairs = "''\"\"{}()[]<>「」『』【】〔〕〖〗〘〙〚〛（）［］｛｝＜＞〈〉《》‘’“”"
        var cursor = 0
        while (cursor < input.length) {
            val separator = input.indexOf("://", cursor)
            if (separator < 0) break
            val start = when {
                separator >= 5 && input.substring(separator - 5, separator).equals("https", true) -> separator - 5
                separator >= 4 && input.substring(separator - 4, separator).equals("http", true) -> separator - 4
                else -> { cursor = separator + 3; continue }
            }
            val previous = if (start > 0) input[start - 1] else ' '
            val pair = pairs.indexOf(previous)
            val closing = if (pair >= 0 && pair % 2 == 0) pairs[pair + 1] else ' '
            val contentStart = separator + 3
            var bracketDepth = 0
            var end = -1
            for (i in contentStart until input.length) {
                val c = input[i]
                if (c.isWhitespace() || c == '\u00a0') {
                    end = i
                    break
                }
                if (closing == ']') {
                    if (c == '[') {
                        bracketDepth++
                        continue
                    }
                    if (c == ']') {
                        if (bracketDepth > 0) {
                            bracketDepth--
                            continue
                        }
                        end = i
                        break
                    }
                } else if (c == closing) {
                    end = i
                    break
                }
            }
            if (end < 0) {
                if (start == 0) return emptyList()
                end = input.length
            }
            if (end > contentStart) input.substring(start, end).takeIf { UrlParser(it).isValid }?.let(result::add)
            cursor = end + 1
        }
        return result
    }

    fun search(template: String, query: String): String {
        val cleanQuery = trimInput(query)
        if (template.isEmpty() || cleanQuery.isEmpty()) return cleanQuery
        val index = listOf("%@", "%s", "%S").map(template::indexOf).firstOrNull { it >= 0 } ?: -1
        if (index == 0 && template.length == 2) return cleanQuery
        val encoded = encodeQuery(cleanQuery)
        return if (index >= 0) template.substring(0, index) + encoded + template.substring(index + 2) else template + encoded
    }

    fun translate(text: String): String = "$TRANSLATOR?text=${encodeQuery(text)}"

    fun unwrapErrorJump(value: String?): String? = value?.takeIf { it.startsWith(ERROR_JUMP) }?.let {
        val marker = "url="; val start = it.indexOf(marker); if (start < 0) null else runCatching { java.net.URLDecoder.decode(it.substring(start + marker.length), "UTF-8") }.getOrNull()
    }

    fun isHttpUrl(value: String?): Boolean = value?.startsWith("http://", true) == true || value?.startsWith("https://", true) == true

    /** Checks whether [value] targets a `.local` mDNS host or private/link-local/ULA network range. */
    fun isLocalNetworkUrl(value: String?): Boolean = dev.ujhhgtg.via.common.LocalNetworkAccess.isLocalNetworkUrl(value)

    /**
     * Extracts a syntactically valid RFC 3986 scheme (`ALPHA *( ALPHA / DIGIT / "+" / "-" / "." )`),
     * rejecting leading whitespace, invalid characters, and `host:port` prefixes like `localhost:8080`.
     */
    fun extractScheme(value: String?): String? {
        val text = trimInput(value)
        if (text.isEmpty()) return null
        val colon = text.indexOf(':')
        if (colon <= 0 || colon + 1 >= text.length || text[colon + 1].isWhitespace() || text[colon + 1] == '\u00a0') return null
        if (dev.ujhhgtg.via.common.IpAddress.isBareIpv6Input(text)) return null
        val first = text[0]
        if (first !in 'a'..'z' && first !in 'A'..'Z') return null
        for (i in 1 until colon) {
            val c = text[i]
            val valid = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '+' || c == '-' || c == '.'
            if (!valid) return null
        }
        val candidate = text.substring(0, colon)
        if (candidate.equals("localhost", ignoreCase = true)) return null
        if ('.' in candidate && UrlParser(candidate).isValid) return null
        return candidate.lowercase(Locale.ROOT)
    }

    /** Handles the scheme checks used by the browser navigation client. */
    fun isLoadable(value: String?): Boolean {
        val text = trimInput(value)
        if (text.isEmpty()) return false
        if (text.startsWith("view-source:", ignoreCase = true)) return true
        if (isInternal(text)) return true
        if (runCatching { URLUtil.isValidUrl(text) }.getOrDefault(false)) return true
        val scheme = extractScheme(text)
        return scheme in setOf("http", "https", "ftp", "file", "content", "about", "data", "blob", "javascript", "moz-extension", "chrome-extension")
    }

    fun isInternal(value: String?): Boolean {
        val text = trimInput(value)
        return text.startsWith("v://", ignoreCase = true) ||
            text.startsWith("folder://", ignoreCase = true) ||
            text.startsWith("history://", ignoreCase = true)
    }

    /** Matches browser-owned/special pages (home, blank, internal files, v://, moz-extension:) that should not expose URL copy actions. */
    fun isLocalPage(value: String?, filesPath: String): Boolean {
        val text = trimInput(value)
        if (text.isEmpty()) return true
        return text.startsWith("file://$filesPath/") ||
            text.startsWith("about:", ignoreCase = true) ||
            text.startsWith("moz-extension:", ignoreCase = true) ||
            text.startsWith("chrome-extension:", ignoreCase = true) ||
            isInternal(text)
    }

    fun isExternalScheme(value: String?): Boolean {
        val scheme = extractScheme(value) ?: return false
        return scheme !in INTERNAL_OR_WEB_SCHEMES
    }

    fun host(value: String?): String? {
        val trimmed = trimInput(value)
        if (trimmed.isEmpty()) return null
        dev.ujhhgtg.via.common.IpAddress.extractHost(trimmed)?.let { return it }
        return runCatching { trimmed.toUri().host?.lowercase(Locale.ROOT) }.getOrNull()
    }

    /** SiteConf keys include the port, as in i6.i0.e and the permission client e8.y0. */
    fun siteKey(value: String?): String? {
        val trimmed = trimInput(value)
        if (trimmed.isEmpty()) return null
        dev.ujhhgtg.via.common.IpAddress.extractAuthority(trimmed)?.let { return it }
        return runCatching {
            val uri = trimmed.toUri()
            val host = uri.host?.lowercase(Locale.ROOT) ?: return null
            if (uri.port == -1) host else "$host:${uri.port}"
        }.getOrNull()
    }

    /** Normalizes manual site-setting / zoom-exception host or URL input into a canonical SiteConf key. */
    fun normalizeSiteKey(raw: String): String =
        dev.ujhhgtg.via.common.IpAddress.normalizeSiteKeyInput(raw)
            ?: UrlPunycode.encodeHost(raw.trim()).lowercase(Locale.ROOT)

    /** Extracts the payload used by common download-manager schemes. */
    fun unwrapDownloadScheme(value: String?): String? {
        val text = trimInput(value)
        if (text.isEmpty()) return null
        return when {
            text.startsWith("thunder://", ignoreCase = true) -> decodeBase64Payload(text.substring(10))?.removePrefix("AA")
                ?.removeSuffix("ZZ")?.trim()
            text.startsWith("qqdl://", ignoreCase = true) -> decodeBase64Payload(text.substring(7))
            text.startsWith("flashget://", ignoreCase = true) -> decodeBase64Payload(text.substring(11))
                ?.replace("[FLASHGET]", "", ignoreCase = true)
            else -> null
        }?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun decodeBase64Payload(payload: String): String? = runCatching {
        val decoder = android.util.Base64.decode(payload, android.util.Base64.DEFAULT)
        String(decoder, StandardCharsets.UTF_8)
    }.getOrNull()

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}

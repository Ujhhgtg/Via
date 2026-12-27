package dev.ujhhgtg.via.search

import dev.ujhhgtg.via.browser.UrlPunycode
import java.net.URLDecoder

/** Editable Unicode URL formatter (IDN + safe percent-decoding) and search-query extraction. */
internal object UrlInputText {
    fun isInternalDocument(url: String, filesPath: String): Boolean {
        val prefix = "file://$filesPath/"
        if (!url.startsWith(prefix)) return false
        var name = url.substring(prefix.length)
        val query = name.indexOf('?')
        if (query > 0) name = name.substring(0, query)
        val fragment = name.indexOf('#')
        if (fragment > 0) name = name.substring(0, fragment)
        return name in setOf("homepage.html", "homepage2.html", "bookmarks.html", "folder.html", "history.html", "catalog.html", "log.html", "res.html", "save.html", "about.html", "blank.html", "images.html")
    }

    /** Form-style decoding for extracted search query parameters (where `+` represents space). */
    fun decode(value: String): String = runCatching {
        URLDecoder.decode(value, "UTF-8").takeUnless { '\ufffd' in it } ?: value
    }.getOrDefault(value)

    /**
     * Formats a network URL for human-readable display/editing:
     * - Decodes safe IDN (`xn--`) host labels via [UrlPunycode.decodeHost] (including URLs without a trailing slash).
     * - Decodes only safe non-ASCII UTF-8 percent-encoded sequences in path/query/fragment,
     *   preserving literal `+`, ASCII reserved delimiters (`%2F`, `%3F`, `%26`, `%23`, `%2B`, `%25`, `%20`, etc.),
     *   invisible/bidi control characters, and malformed `%` sequences so round-tripping never corrupts the URL.
     */
    fun display(value: String, checkSpoof: Boolean = true): String {
        val parts = parseDisplayParts(value) ?: return value
        val rawHost = value.substring(parts.hostStart, parts.authorityEnd)
        val displayHost = UrlPunycode.decodeHost(rawHost, checkSpoof = checkSpoof)

        val suffix = value.substring(parts.authorityEnd)
        val displaySuffix = if ('%' in suffix) decodePercentSafe(suffix) else suffix

        if (displayHost == rawHost && displaySuffix == suffix) return value
        return buildString(value.length) {
            append(value, 0, parts.hostStart)
            append(displayHost)
            append(displaySuffix)
        }
    }

    /**
     * Fast early-exit check equivalent to `display(value, checkSpoof) != value`, avoiding
     * full-URL decoding and intermediate string allocations when probing menu/button actions.
     */
    fun hasReadableDifference(value: String, checkSpoof: Boolean = true): Boolean {
        val parts = parseDisplayParts(value) ?: return false
        if (UrlPunycode.hasDecodableHost(value, parts.hostStart, parts.authorityEnd, checkSpoof = checkSpoof)) {
            return true
        }
        return hasSafePercentEscapes(value, parts.authorityEnd)
    }

    private data class DisplayParts(val hostStart: Int, val authorityEnd: Int)

    private fun parseDisplayParts(value: String): DisplayParts? {
        val separator = value.indexOf("://")
        if (separator <= 0 || !isSupportedDisplayScheme(value, separator)) return null
        val authorityStart = separator + 3
        if (authorityStart >= value.length) return null

        var authorityEnd = value.length
        for (i in authorityStart until value.length) {
            val c = value[i]
            if (c == '/' || c == '?' || c == '#') {
                authorityEnd = i
                break
            }
        }
        val userInfoAt = value.indexOf('@', authorityStart).takeIf { it in authorityStart..<authorityEnd }
        val hostStart = if (userInfoAt != null) userInfoAt + 1 else authorityStart
        return DisplayParts(hostStart, authorityEnd)
    }

    private fun isSupportedDisplayScheme(value: String, separator: Int): Boolean =
        (separator == 4 && value.regionMatches(0, "http", 0, 4, ignoreCase = true)) ||
            (separator == 5 && value.regionMatches(0, "https", 0, 5, ignoreCase = true)) ||
            (separator == 3 && value.regionMatches(0, "ftp", 0, 3, ignoreCase = true))

    private fun hasSafePercentEscapes(value: String, start: Int): Boolean {
        var i = value.indexOf('%', start)
        while (i >= 0) {
            val b0 = parsePercentByte(value, i)
            val next = when {
                b0 < 0 -> i + 1
                b0 < 0x80 -> i + 3
                else -> {
                    val decoded = decodeUtf8PercentCodePoint(value, i, b0)
                    if (decoded != null) {
                        if (isSafeDisplayCodePoint(decoded.codePoint)) return true
                        i + decoded.byteCount * 3
                    } else {
                        i + 3
                    }
                }
            }
            i = value.indexOf('%', next)
        }
        return false
    }

    /**
     * Percent-decodes only valid UTF-8 sequences that represent safe, printable non-ASCII Unicode
     * code points. Literal `+` is untouched, all ASCII percent-escapes (`%20`, `%2F`, `%26`, `%2B`,
     * `%25`, `%3F`, `%23`, etc.) remain encoded, and invalid or unsafe sequences are preserved verbatim.
     */
    fun decodePercentSafe(value: String): String {
        if ('%' !in value) return value
        val len = value.length
        val out = StringBuilder(len)
        var i = 0
        while (i < len) {
            if (value[i] != '%') {
                out.append(value[i])
                i++
                continue
            }
            val b0 = parsePercentByte(value, i)
            if (b0 < 0) {
                out.append('%')
                i++
                continue
            }
            // Keep all ASCII percent-escapes intact so reserved delimiters, spaces, and controls never break URL structure.
            if (b0 < 0x80) {
                out.append(value, i, i + 3)
                i += 3
                continue
            }
            // Attempt to decode one multi-byte UTF-8 sequence starting at i.
            val decoded = decodeUtf8PercentCodePoint(value, i, b0)
            if (decoded != null && isSafeDisplayCodePoint(decoded.codePoint)) {
                out.appendCodePoint(decoded.codePoint)
                i += decoded.byteCount * 3
            } else if (decoded != null) {
                out.append(value, i, i + decoded.byteCount * 3)
                i += decoded.byteCount * 3
            } else {
                out.append(value, i, i + 3)
                i += 3
            }
        }
        return out.toString()
    }

    private data class DecodedUtf8(val codePoint: Int, val byteCount: Int)

    private fun decodeUtf8PercentCodePoint(s: String, start: Int, b0: Int): DecodedUtf8? {
        return when {
            b0 in 0xC2..0xDF -> {
                val b1 = parsePercentByte(s, start + 3)
                if (b1 !in 0x80..0xBF) return null
                val cp = ((b0 and 0x1F) shl 6) or (b1 and 0x3F)
                DecodedUtf8(cp, 2)
            }
            b0 in 0xE0..0xEF -> {
                val b1 = parsePercentByte(s, start + 3)
                val b2 = parsePercentByte(s, start + 6)
                if (b1 !in 0x80..0xBF || b2 !in 0x80..0xBF) return null
                // Reject overlong 3-byte sequences and UTF-16 surrogates.
                if (b0 == 0xE0 && b1 < 0xA0) return null
                if (b0 == 0xED && b1 >= 0xA0) return null
                val cp = ((b0 and 0x0F) shl 12) or ((b1 and 0x3F) shl 6) or (b2 and 0x3F)
                DecodedUtf8(cp, 3)
            }
            b0 in 0xF0..0xF4 -> {
                val b1 = parsePercentByte(s, start + 3)
                val b2 = parsePercentByte(s, start + 6)
                val b3 = parsePercentByte(s, start + 9)
                if (b1 !in 0x80..0xBF || b2 !in 0x80..0xBF || b3 !in 0x80..0xBF) return null
                // Reject overlong 4-byte sequences and code points above U+10FFFF.
                if (b0 == 0xF0 && b1 < 0x90) return null
                if (b0 == 0xF4 && b1 >= 0x90) return null
                val cp = ((b0 and 0x07) shl 18) or ((b1 and 0x3F) shl 12) or ((b2 and 0x3F) shl 6) or (b3 and 0x3F)
                DecodedUtf8(cp, 4)
            }
            else -> null
        }
    }

    private fun parsePercentByte(s: String, index: Int): Int {
        if (index + 2 >= s.length || s[index] != '%') return -1
        val hi = hexDigit(s[index + 1])
        val lo = hexDigit(s[index + 2])
        if (hi < 0 || lo < 0) return -1
        return (hi shl 4) or lo
    }

    private fun hexDigit(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }

    private fun isSafeDisplayCodePoint(cp: Int): Boolean {
        if (cp < 0x80 || !Character.isValidCodePoint(cp)) return false
        if (Character.isISOControl(cp) || Character.isWhitespace(cp)) return false
        if (cp == 0x00A0 || cp == 0x3000 || cp == 0xFFFD) return false
        val type = Character.getType(cp)
        return type != Character.CONTROL.toInt() &&
            type != Character.FORMAT.toInt() &&
            type != Character.PRIVATE_USE.toInt() &&
            type != Character.SURROGATE.toInt() &&
            type != Character.UNASSIGNED.toInt() &&
            type != Character.LINE_SEPARATOR.toInt() &&
            type != Character.PARAGRAPH_SEPARATOR.toInt()
    }

    fun extractSearch(url: String, template: String): String? {
        if (url.isEmpty() || template.isEmpty()) return null
        val templatePath = template.indexOf('/', 8)
        if (templatePath > 0) {
            val urlPath = url.indexOf('/', 8)
            if (urlPath < 0) return null
            val sameHost = urlPath == templatePath && url.startsWith(template.substring(0, templatePath - 1))
            if (!sameHost && listOf(".baidu.com", ".bing.com", "/www.google.com", ".sogou.com").none {
                    template.lastIndexOf(it, templatePath) > 0 && url.lastIndexOf(it, urlPath) > 0
                }) return null
            if (url.lastIndexOf(".baidu.com", urlPath) > 0 && template.indexOf("/s?", templatePath) > 0 && url.indexOf("/s?", urlPath) < 0) return null
        }
        val marker = marker(template).takeIf { it >= 0 } ?: template.length
        if (marker == 0 && template.length == 2) return url
        var question = template.indexOf('?')
        if (templatePath < 0 && !url.startsWith(template.substring(0, if (question in 1..<marker) question else marker))) return null
        if (question !in 0..marker) {
            if (!url.startsWith(template.substring(0, marker))) return null
            val end = if (marker != template.length && marker != template.length - 2) {
                url.indexOf(template.substring(marker + 2), marker).takeIf { it >= 0 } ?: return null
            } else url.indexOf('?', marker).takeIf { it >= 0 } ?: url.indexOf('#', marker).takeIf { it >= 0 } ?: url.length
            return decode(url.substring(marker, end))
        }
        val ampersand = template.lastIndexOf('&', marker)
        if (ampersand >= 0) question = maxOf(question, ampersand)
        val keyStart = question + 1
        if (keyStart >= marker) return null
        var key = template.substring(keyStart, marker)
        var value = parameter(url, key)
        if (value == null && template.lastIndexOf(".baidu.com", templatePath) > 0) { key = "wd="; value = parameter(url, key) }
        if (value == null) return null
        if (marker == template.length || marker == template.length - 2) return decode(value)
        val shape = parameter(template, key, question) ?: return null
        if (value.length < shape.length - 2) return null
        if (shape.length == 2) return decode(value)
        val part = marker(shape)
        if (part < 0) return null
        val end = value.indexOf(shape.substring(part + 2))
        return if (end < part) null else decode(value.substring(part, end))
    }

    private fun marker(value: String) = value.indexOf("%s").takeIf { it >= 0 } ?: value.indexOf("%S").takeIf { it >= 0 } ?: value.indexOf("%@")
    private fun parameter(url: String, key: String, from: Int = 0): String? {
        if (url.isEmpty() || key.isEmpty() || key.length + from >= url.length) return null
        var at = url.indexOf(key, from)
        while (at >= 0 && (at == 0 || url[at - 1] != '?' && url[at - 1] != '&')) at = url.indexOf(key, at + key.length)
        if (at < 0) return null
        val start = at + key.length
        var end = url.indexOf('&', start)
        val hash = url.indexOf('#', start)
        if (hash > 0 && (end !in 0..hash)) end = hash
        if (end < 0) end = url.length
        return url.substring(start, end)
    }
}

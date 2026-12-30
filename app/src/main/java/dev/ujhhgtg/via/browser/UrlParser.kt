package dev.ujhhgtg.via.browser

import java.util.Locale

/** URL component parser and validity predicate for omnibox input and link extraction. */
class UrlParser(input: String?) {
    val value = input?.let(::trimInput)
    var schemeRange: IntArray? = null; private set
    var userInfoRange: IntArray? = null; private set
    var hostRange: IntArray? = null; private set
    var portRange: IntArray? = null; private set
    var pathRange: IntArray? = null; private set
    var queryRange: IntArray? = null; private set
    var fragmentRange: IntArray? = null; private set
    var isValid = false; private set
    val scheme get() = component(schemeRange)?.lowercase(Locale.ROOT)
    val userInfo get() = component(userInfoRange)
    val host get() = component(hostRange)?.lowercase(Locale.ROOT)
    val port get() = component(portRange)
    val path get() = component(pathRange)
    val query get() = component(queryRange)
    val fragment get() = component(fragmentRange)
    val hasScheme get() = schemeRange != null
    val lastPathComponent get() = component(lastPathRange())

    init { parse() }

    private fun range(start: Int, end: Int): IntArray? = if (start !in 0..end) null else intArrayOf(start, end)
    private fun component(range: IntArray?): String? = range?.takeIf { it.size >= 2 && it[1] >= it[0] }?.let { value!!.substring(it[0], it[1]) }

    fun lastPathRange(): IntArray? {
        val path = pathRange ?: return null
        val text = value!!
        var end = path[1]
        if (end > path[0] && text[end - 1] == '/') end--
        return range(maxOf(path[0], text.lastIndexOf('/', end - 1) + 1), end)
    }

    private fun parse() {
        val text = value
        if (text.isNullOrEmpty()) return
        var end = text.length
        schemeRange = schemeRange(0, text.indexOf(':'))
        val scheme = schemeRange
        val start = if (scheme == null) 0 else {
            val colon = scheme[1]
            if (colon + 2 >= end || text[colon + 1] != '/' || text[colon + 2] != '/') {
                pathRange = range(colon + 1, end)
                isValid = valid()
                return
            }
            colon + 3
        }
        if (start >= end) { isValid = valid(); return }
        fragmentRange = range(text.indexOf('#', start), end)
        fragmentRange?.let { end = it[0]; it[0]++ }
        queryRange = range(text.indexOf('?', start), end)
        queryRange?.let { end = it[0]; it[0]++ }
        pathRange = range(text.indexOf('/', start), end)
        if (pathRange != null) end = pathRange!![0] else pathRange = intArrayOf(end, end)
        val at = text.indexOf('@', start)
        var hostStart = start
        if (at in (start + 1)..<end) {
            userInfoRange = range(start, at)
            if (userInfoRange != null) hostStart = userInfoRange!![1] + 1
        }
        if (hostStart < end && text[hostStart] == '[') {
            val close = text.indexOf(']', hostStart)
            if (close in (hostStart + 1)..<end && close + 1 < end && text[close + 1] == ':') {
                val after = close + 2
                if (after == end || asciiOnly(text.substring(after, end), 4)) {
                    portRange = range(after, end)
                    if (portRange != null) end = close + 1
                }
            }
        } else {
            val hostCandidate = text.substring(hostStart, end)
            val firstColon = hostCandidate.indexOf(':')
            if (firstColon > 0 && firstColon == hostCandidate.lastIndexOf(':')) {
                val colon = hostStart + firstColon
                val after = colon + 1
                if (after == end || asciiOnly(text.substring(after, end), 4)) {
                    portRange = range(after, end)
                    if (portRange != null) end = portRange!![0] - 1
                }
            }
        }
        hostRange = range(hostStart, end)
        isValid = valid()
    }

    private fun valid(): Boolean {
        val text = value
        if (text.isNullOrEmpty()) return false
        val portValue = port
        if (!portValue.isNullOrEmpty() && !dev.ujhhgtg.via.common.IpAddress.isValidPort(portValue)) return false
        val whitespace = text.indexOfFirst { it.isWhitespace() || it == '\u00a0' }
        val scheme = scheme
        if (scheme == null) {
            val path = pathRange ?: return false
            return whitespace !in 0..<path[0] && validBareHost(host)
        }
        if (scheme == "http" || scheme == "https" || scheme == "ftp") {
            val host = hostRange ?: return false
            if (host[1] <= host[0]) return false
            val authorityEnd = pathRange?.get(0) ?: text.length
            if (whitespace in 0..<authorityEnd) return false
            val hostValue = this.host ?: return false
            if ('[' in hostValue || ']' in hostValue || ':' in hostValue) {
                return dev.ujhhgtg.via.common.IpAddress.isBracketedIpv6Literal(hostValue)
            }
            return validHostCharacters(hostValue, true)
        }
        val path = pathRange
        if (path != null && path[0] == schemeRange!![1] + 1) {
            if (scheme == "javascript" || scheme == "data") return true
            if (scheme == "about" && (path[0] == path[1] || asciiOnly(this.path, 3, "-"))) return true
            return scheme in setOf("view-source", "magnet", "sms", "tel", "mailto", "geo", "tg")
        }
        if (scheme == "file") {
            val pathStart = path?.get(0) ?: return false
            return (whitespace < 0 || whitespace >= pathStart) && path[1] > path[0]
        }
        return whitespace < 0
    }

    private fun validHostCharacters(host: String?, withScheme: Boolean): Boolean {
        val forbidden = if (withScheme) "!#$&\"'()*+,/;<=>?@\\^`{|}~" else "!#$%&\"'()*+,/;<=>?@\\^_`{|}~"
        return host?.any { it in forbidden || it.isWhitespace() || it == '\u00a0' } != true
    }

    private fun validBareHost(host: String?): Boolean {
        if (host.isNullOrEmpty()) return false
        val normalized = normalizeDots(host)
        if (normalized == "localhost" || hasScheme && asciiOnly(normalized, 6)) return true
        if (normalized.first() == '[' || normalized.last() == ']') {
            return dev.ujhhgtg.via.common.IpAddress.isBracketedIpv6Literal(normalized)
        }
        if (':' in normalized) {
            return dev.ujhhgtg.via.common.IpAddress.isBareIpv6Literal(normalized)
        }
        val dot = normalized.lastIndexOf('.')
        if (dot == normalized.lastIndex || normalized[0] == '.' || dot > 0 && ".." in normalized || !validHostCharacters(normalized, false)) return false
        if (path == "/") {
            if (dot >= 0 && normalized.all { it in '0'..'9' || it == '.' }) return ipv4(normalized)
            return true
        }
        if (dot < 0) return false
        val suffix = normalized.substring(dot + 1)
        return if (asciiOnly(suffix, 4)) ipv4(normalized) else TopLevelDomains.contains(suffix)
    }

    private fun ipv4(host: String): Boolean = dev.ujhhgtg.via.common.IpAddress.parseStrictIpv4(host) != null

    private fun schemeRange(start: Int, end: Int): IntArray? {
        if (start !in 0..<end) return null
        val text = value!!
        if (dev.ujhhgtg.via.common.IpAddress.isBareIpv6Input(text, start)) return null
        if (!asciiCharacter(text[start], 3) || !asciiOnly(text.substring(start, end), 7, "+.-")) return null
        val candidate = text.substring(start, end)
        if (candidate.equals("localhost", ignoreCase = true)) return null
        val dot = text.indexOf('.', start)
        if (dot in start..<end && UrlParser(candidate).isValid) return null
        return intArrayOf(start, end)
    }

    override fun toString() = "UrlParser{url='$value', scheme=$scheme, userInfo=$userInfo, host=$host, port=$port, path=$path, lastPathComponent=$lastPathComponent, query=$query, fragment=$fragment, validUrl=$isValid}"

    companion object {
        fun trimInput(input: String): String = input.trim {
            it.isWhitespace() || it == '\u00a0' || it == '\u200b' || it == '\ufeff'
        }

        fun normalizeDots(host: String): String = host.map { if (it == '\u3002' || it == '\uff0e' || it == '\uff61') '.' else it }.joinToString("")
        private fun asciiCharacter(character: Char, flags: Int): Boolean =
            flags and 1 != 0 && character in 'A'..'Z' || flags and 2 != 0 && character in 'a'..'z' || flags and 4 != 0 && character in '0'..'9' ||
                flags and 8 != 0 && (character in '0'..'9' || character in 'a'..'f' || character in 'A'..'F')
        private fun asciiOnly(value: String?, flags: Int, extra: String = ""): Boolean = !value.isNullOrEmpty() && value.all { asciiCharacter(it, flags) || it in extra }
    }
}

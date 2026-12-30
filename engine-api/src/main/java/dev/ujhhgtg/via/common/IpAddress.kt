package dev.ujhhgtg.via.common

import java.util.Locale

/**
 * Pure-Kotlin IPv4 / IPv6 and URL authority/host utilities shared across app,
 * WebView, and Gecko modules (parsing, filtering, site settings, LNP, cookies, TLS).
 */
object IpAddress {
    /** Strict dotted-quad decimal IPv4 (no leading zeros, 4 octets in 0..255). */
    fun parseStrictIpv4(host: String): IntArray? {
        if (host.length < 7 || host.length > 15) return null
        val parts = host.split('.')
        if (parts.size != 4) return null
        val octets = IntArray(4)
        for (i in 0 until 4) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3) return null
            if (part.length > 1 && part[0] == '0') return null
            var value = 0
            for (ch in part) {
                if (ch !in '0'..'9') return null
                value = value * 10 + (ch - '0')
            }
            if (value > 255) return null
            octets[i] = value
        }
        return octets
    }

    /**
     * WHATWG URL IPv4 parser (1..4 parts, decimal/octal/hex, single trailing dot allowed),
     * matching how Chromium and Gecko normalize non-canonical IPv4 literals before connecting.
     */
    fun parseWhatwgIpv4(host: String): IntArray? {
        if (host.isEmpty()) return null
        val rawParts = host.split('.')
        val parts = if (rawParts.size > 1 && rawParts.last().isEmpty()) {
            rawParts.dropLast(1)
        } else {
            rawParts
        }
        if (parts.isEmpty() || parts.size > 4) return null
        val numbers = LongArray(parts.size)
        for (i in parts.indices) {
            val parsed = parseWhatwgIpv4Number(parts[i]) ?: return null
            numbers[i] = parsed
        }
        for (i in 0 until numbers.size - 1) {
            if (numbers[i] > 255L) return null
        }
        val lastLimit = 1L shl (8 * (5 - numbers.size))
        if (numbers.last() >= lastLimit) return null
        var ipv4 = numbers.last()
        for (i in 0 until numbers.size - 1) {
            ipv4 += numbers[i] shl (8 * (3 - i))
        }
        return intArrayOf(
            ((ipv4 ushr 24) and 0xffL).toInt(),
            ((ipv4 ushr 16) and 0xffL).toInt(),
            ((ipv4 ushr 8) and 0xffL).toInt(),
            (ipv4 and 0xffL).toInt(),
        )
    }

    private fun parseWhatwgIpv4Number(input: String): Long? {
        if (input.isEmpty()) return null
        var radix = 10
        var start = 0
        if (input.length >= 2 && input[0] == '0' && (input[1] == 'x' || input[1] == 'X')) {
            radix = 16
            start = 2
            if (start == input.length) return 0L
        } else if (input.length >= 2 && input[0] == '0') {
            radix = 8
            start = 1
        }
        var value = 0L
        for (i in start until input.length) {
            val digit = when (val c = input[i]) {
                in '0'..'7' -> c - '0'
                in '8'..'9' -> if (radix == 8) return null else c - '0'
                in 'a'..'f' -> if (radix == 16) c - 'a' + 10 else return null
                in 'A'..'F' -> if (radix == 16) c - 'A' + 10 else return null
                else -> return null
            }
            value = value * radix + digit
            if (value > 0xFFFF_FFFFL) return null
        }
        return value
    }

    /**
     * Parses an unbracketed RFC 4291 IPv6 literal (with optional IPv4-embedded tail and
     * optional RFC 6874 Zone ID `%25<zone>` or raw `%<zone>`) into 16 raw bytes.
     */
    fun parseIpv6Bytes(raw: String): ByteArray? {
        if (raw.isEmpty()) return null
        val percent = raw.indexOf('%')
        val addr: String
        if (percent >= 0) {
            val zonePart = raw.substring(percent + 1)
            val zoneId = if (zonePart.startsWith("25")) zonePart.substring(2) else zonePart
            if (!isValidZoneId(zoneId)) return null
            addr = raw.substring(0, percent)
        } else {
            addr = raw
        }
        if (addr.length < 2 || ':' !in addr) return null
        if ((addr.startsWith(':') && !addr.startsWith("::")) || (addr.endsWith(':') && !addr.endsWith("::"))) {
            return null
        }
        val firstDouble = addr.indexOf("::")
        if (firstDouble >= 0 && firstDouble != addr.lastIndexOf("::")) return null

        val leftStr = if (firstDouble >= 0) addr.substring(0, firstDouble) else addr
        val rightStr = if (firstDouble >= 0) addr.substring(firstDouble + 2) else null

        val leftHextets = parseHextetList(leftStr, allowIpv4Tail = rightStr == null) ?: return null
        val rightHextets = if (rightStr != null) parseHextetList(rightStr, allowIpv4Tail = true) ?: return null else emptyList()

        val total = leftHextets.size + rightHextets.size
        val zeros = if (firstDouble >= 0) {
            if (total >= 8) return null
            8 - total
        } else {
            if (total != 8) return null
            0
        }

        val bytes = ByteArray(16)
        var out = 0
        for (h in leftHextets) {
            bytes[out++] = ((h ushr 8) and 0xff).toByte()
            bytes[out++] = (h and 0xff).toByte()
        }
        out += zeros * 2
        for (h in rightHextets) {
            bytes[out++] = ((h ushr 8) and 0xff).toByte()
            bytes[out++] = (h and 0xff).toByte()
        }
        return bytes
    }

    private fun parseHextetList(segment: String, allowIpv4Tail: Boolean): List<Int>? {
        if (segment.isEmpty()) return emptyList()
        val parts = segment.split(':')
        val result = ArrayList<Int>(parts.size + 1)
        for (i in parts.indices) {
            val part = parts[i]
            if (part.isEmpty()) return null
            if ('.' in part) {
                if (!allowIpv4Tail || i != parts.lastIndex) return null
                val ipv4 = parseStrictIpv4(part) ?: return null
                result += (ipv4[0] shl 8) or ipv4[1]
                result += (ipv4[2] shl 8) or ipv4[3]
            } else {
                if (part.length > 4) return null
                var value = 0
                for (ch in part) {
                    val d = when (ch) {
                        in '0'..'9' -> ch - '0'
                        in 'a'..'f' -> ch - 'a' + 10
                        in 'A'..'F' -> ch - 'A' + 10
                        else -> return null
                    }
                    value = (value shl 4) or d
                }
                result += value
            }
        }
        return result
    }

    private fun isValidZoneId(zone: String): Boolean =
        zone.isNotEmpty() && zone.all {
            it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '.' || it == '_' || it == '~'
        }

    fun isBareIpv6Literal(host: String): Boolean =
        !host.startsWith('[') && !host.endsWith(']') && parseIpv6Bytes(host) != null

    /** Returns true when the authority slice starting at [start] (up to `/`, `?`, or `#`) is a bare IPv6 literal. */
    fun isBareIpv6Input(text: String, start: Int = 0): Boolean =
        isBareIpv6Literal(text.substring(start, authorityEnd(text, start)))

    fun isBracketedIpv6Literal(host: String): Boolean =
        host.length >= 4 && host.first() == '[' && host.last() == ']' &&
            parseIpv6Bytes(host.substring(1, host.length - 1)) != null

    fun isIpLiteral(host: String): Boolean {
        if (host.isEmpty()) return false
        if (host.first() == '[' && host.last() == ']') return isBracketedIpv6Literal(host)
        if (':' in host) return isBareIpv6Literal(host)
        return parseStrictIpv4(host) != null
    }

    /** Returns the index of the first `/`, `?`, or `#` at or after [start], or `text.length`. */
    fun authorityEnd(text: String, start: Int = 0): Int {
        for (i in start until text.length) {
            val c = text[i]
            if (c == '/' || c == '?' || c == '#') return i
        }
        return text.length
    }

    /** Returns the 4 IPv4 octets if [ipv6] (16 bytes) is an IPv4-mapped IPv6 address (`::ffff:0:0/96`). */
    fun ipv4MappedOctets(ipv6: ByteArray): IntArray? {
        if (ipv6.size != 16) return null
        for (i in 0 until 10) if (ipv6[i].toInt() != 0) return null
        if ((ipv6[10].toInt() and 0xff) != 0xff || (ipv6[11].toInt() and 0xff) != 0xff) return null
        return intArrayOf(
            ipv6[12].toInt() and 0xff,
            ipv6[13].toInt() and 0xff,
            ipv6[14].toInt() and 0xff,
            ipv6[15].toInt() and 0xff,
        )
    }

    /** RFC 5952 canonical lowercase representation of an unbracketed IPv6 literal (without zone ID). */
    fun canonicalIpv6(raw: String): String? {
        val bytes = parseIpv6Bytes(raw) ?: return null
        val hextets = IntArray(8) { i -> ((bytes[i * 2].toInt() and 0xff) shl 8) or (bytes[i * 2 + 1].toInt() and 0xff) }
        var bestStart = -1
        var bestLen = 0
        var runStart = -1
        for (i in 0..8) {
            if (i < 8 && hextets[i] == 0) {
                if (runStart < 0) runStart = i
            } else if (runStart >= 0) {
                val len = i - runStart
                if (len >= 2 && len > bestLen) {
                    bestStart = runStart
                    bestLen = len
                }
                runStart = -1
            }
        }
        return buildString {
            var i = 0
            while (i < 8) {
                if (i == bestStart) {
                    append("::")
                    i += bestLen
                } else {
                    if (i > 0 && i != bestStart + bestLen) append(':')
                    append(hextets[i].toString(16))
                    i++
                }
            }
        }
    }

    /**
     * Normalizes an unbracketed IPv6 literal for URL use: lowercases hex digits and ensures any
     * raw `%<zone>` is RFC 6874 percent-encoded as `%25<zone>`.
     */
    fun normalizeIpv6Inner(raw: String): String {
        val percent = raw.indexOf('%')
        if (percent < 0) return raw.lowercase(Locale.ROOT)
        val addr = raw.substring(0, percent).lowercase(Locale.ROOT)
        val zonePart = raw.substring(percent + 1)
        val encodedZone = if (zonePart.startsWith("25")) zonePart else "25$zonePart"
        return "$addr%$encodedZone"
    }

    /** Normalizes a bracketed `[ipv6]` literal (hex lowercased, raw `%` encoded to `%25`). */
    fun normalizeBracketedIpv6(host: String): String =
        if (host.length >= 2 && host.first() == '[' && host.last() == ']') {
            "[${normalizeIpv6Inner(host.substring(1, host.length - 1))}]"
        } else {
            host.lowercase(Locale.ROOT)
        }

    /**
     * Canonicalizes a host string for equivalence checks (e.g. TLS hostname verification, same-origin):
     * strips IPv6 brackets and applies RFC 5952 compression, or lowercases regular hostnames.
     */
    fun canonicalHostForCompare(host: String?): String? {
        if (host.isNullOrEmpty()) return null
        val stripped = if (host.startsWith('[') && host.endsWith(']')) host.substring(1, host.length - 1) else host
        if (':' in stripped) {
            return canonicalIpv6(stripped) ?: stripped.lowercase(Locale.ROOT)
        }
        return stripped.lowercase(Locale.ROOT)
    }

    /** Returns true if [raw] is a valid TCP/UDP port string (`1..65535`). */
    fun isValidPort(raw: String?): Boolean {
        if (raw.isNullOrEmpty() || raw.length > 5) return false
        var value = 0
        for (ch in raw) {
            if (ch !in '0'..'9') return false
            value = value * 10 + (ch - '0')
        }
        return value in 1..65535
    }

    /**
     * Extracts `host[:port]` from a URL (`scheme://...`), stripping userinfo, path, query, and fragment.
     * Preserves IPv6 brackets and normalizes host case (and raw `%` Zone IDs).
     */
    fun extractAuthority(url: String?, lowercase: Boolean = true): String? {
        if (url.isNullOrEmpty()) return null
        val separator = url.indexOf("://")
        if (separator < 0) return null
        return extractAuthorityFromHostPort(url.substring(separator + 3), lowercase = lowercase)
    }

    /**
     * Extracts `host` (without port) from either a full URL (`scheme://...`) or a bare authority
     * (`[::1]:8080`, `[::1]`, `192.168.1.1:8080`, `example.com`). Preserves IPv6 brackets.
     */
    fun extractHost(urlOrAuthority: String?, lowercase: Boolean = true): String? {
        if (urlOrAuthority.isNullOrEmpty()) return null
        val separator = urlOrAuthority.indexOf("://")
        val afterScheme = if (separator >= 0) urlOrAuthority.substring(separator + 3) else urlOrAuthority
        val authority = extractAuthorityFromHostPort(afterScheme, lowercase = lowercase) ?: return null
        return splitHostPort(authority).first.takeIf(String::isNotEmpty)
    }

    /**
     * Extracts host preserving domain case (for case-sensitive filter indexes) while normalizing
     * bracketed IPv6 literals to lowercase RFC 6874 form.
     */
    fun extractLiteralHost(url: String?): String? {
        val extracted = extractHost(url, lowercase = false) ?: return null
        return if (extracted.startsWith('[')) normalizeBracketedIpv6(extracted) else extracted
    }

    /** Splits a cleaned authority (`host` or `host:port`, with optional `[ipv6]`) into `(host, portOrNull)`. */
    fun splitHostPort(authority: String): Pair<String, String?> {
        if (authority.isEmpty()) return "" to null
        if (authority.first() == '[') {
            val close = authority.indexOf(']')
            if (close < 0) return authority to null
            val host = authority.substring(0, close + 1)
            val port = if (close + 1 < authority.length && authority[close + 1] == ':') {
                authority.substring(close + 2).takeIf(String::isNotEmpty)
            } else null
            return host to port
        }
        val firstColon = authority.indexOf(':')
        if (firstColon < 0) return authority to null
        // Multiple colons without brackets => bare IPv6 literal, not host:port.
        if (authority.lastIndexOf(':') != firstColon) return authority to null
        return authority.substring(0, firstColon) to authority.substring(firstColon + 1).takeIf(String::isNotEmpty)
    }

    private fun extractAuthorityFromHostPort(afterScheme: String, lowercase: Boolean): String? {
        if (afterScheme.isEmpty()) return null
        val raw = afterScheme.substring(0, authorityEnd(afterScheme)).substringAfterLast('@')
        if (raw.isEmpty()) return null
        val (host, port) = splitHostPort(raw)
        if (host.isEmpty()) return null
        val normalizedHost = when {
            host.startsWith('[') && host.endsWith(']') ->
                if (lowercase) normalizeBracketedIpv6(host) else host
            lowercase -> host.lowercase(Locale.ROOT)
            else -> host
        }
        return if (port != null) "$normalizedHost:$port" else normalizedHost
    }

    /** RFC 1918 private + RFC 3927 link-local IPv4 ranges (excludes loopback, unspecified, multicast). */
    fun isRfc1918OrLinkLocalIpv4(o: IntArray): Boolean {
        val a = o[0]
        val b = o[1]
        return a == 10 || // 10.0.0.0/8 (RFC 1918)
            (a == 172 && b in 16..31) || // 172.16.0.0/12 (RFC 1918)
            (a == 192 && b == 168) || // 192.168.0.0/16 (RFC 1918)
            (a == 169 && b == 254) // 169.254.0.0/16 (RFC 3927 link-local)
    }

    /** Returns true if [authority] (host or host:port) targets a private, link-local, or loopback IP. */
    fun isPrivateOrLoopbackAuthority(authority: String): Boolean {
        if (authority.isEmpty()) return false
        val host = splitHostPort(authority.trim()).first.lowercase(Locale.ROOT)
        if (host.isEmpty()) return false
        if (host == "localhost" || host.endsWith(".localhost")) return true
        if (host.startsWith('[') && host.endsWith(']')) {
            val bytes = parseIpv6Bytes(host.substring(1, host.length - 1)) ?: return false
            return isPrivateOrLoopbackIpv6Bytes(bytes)
        }
        if (':' in host) {
            val bytes = parseIpv6Bytes(host) ?: return false
            return isPrivateOrLoopbackIpv6Bytes(bytes)
        }
        val octets = parseWhatwgIpv4(host) ?: return false
        return octets[0] == 127 || isRfc1918OrLinkLocalIpv4(octets)
    }

    private fun isPrivateOrLoopbackIpv6Bytes(bytes: ByteArray): Boolean {
        ipv4MappedOctets(bytes)?.let { return it[0] == 127 || isRfc1918OrLinkLocalIpv4(it) }
        val isLoopback = (0 until 15).all { bytes[it].toInt() == 0 } && bytes[15].toInt() == 1
        if (isLoopback) return true
        val firstHextet = ((bytes[0].toInt() and 0xff) shl 8) or (bytes[1].toInt() and 0xff)
        return firstHextet in 0xfc00..0xfdff || // fc00::/7 ULA
            firstHextet in 0xfe80..0xfebf // fe80::/10 link-local
    }

    /** Encodes raw `%<zone>` to `%25<zone>` inside bracketed IPv6 hosts within a full URL string. */
    fun encodeIpv6ZoneIdInUrl(url: String): String {
        val scheme = url.indexOf("://")
        if (scheme < 0) return url
        val authorityStart = scheme + 3
        val end = authorityEnd(url, authorityStart)
        val at = url.indexOf('@', authorityStart).takeIf { it in authorityStart..<end }
        val hostStart = if (at != null) at + 1 else authorityStart
        if (hostStart >= end || url[hostStart] != '[') return url
        val close = url.indexOf(']', hostStart)
        if (close !in (hostStart + 1)..<end) return url
        val inner = url.substring(hostStart + 1, close)
        val normalized = normalizeIpv6Inner(inner)
        if (normalized == inner) return url
        return url.substring(0, hostStart + 1) + normalized + url.substring(close)
    }

    /**
     * Normalizes user-entered site configuration host/URL input:
     * - Full URL -> extracts lowercase authority (`host[:port]`).
     * - Bare IPv6 -> wraps in `[...]` and lowercases.
     * - Bracketed IPv6[:port] -> lowercases host & encodes raw Zone ID.
     * - Domain[:port] -> returns null to let caller run Punycode encoding.
     */
    fun normalizeSiteKeyInput(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if ("://" in trimmed) return extractAuthority(trimmed, lowercase = true).orEmpty()
        if (isBareIpv6Literal(trimmed)) return "[${normalizeIpv6Inner(trimmed)}]"
        if (trimmed.startsWith('[')) {
            val (host, port) = splitHostPort(trimmed)
            if (isBracketedIpv6Literal(host)) {
                val normalized = normalizeBracketedIpv6(host)
                return if (port != null) "$normalized:$port" else normalized
            }
        }
        return null
    }
}

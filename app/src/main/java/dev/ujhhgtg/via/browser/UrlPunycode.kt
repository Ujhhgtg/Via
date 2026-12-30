package dev.ujhhgtg.via.browser

import java.text.Normalizer
import java.util.Locale

/**
 * Unified RFC 3492 Punycode encoder/decoder operating on full Unicode code points (including
 * supplementary plane characters such as CJK Extension B+ and emoji) with IDN homograph
 * spoofing protection for UI display.
 */
internal object UrlPunycode {
    private const val BASE = 36
    private const val TMIN = 1
    private const val TMAX = 26
    private const val SKEW = 38
    private const val DAMP = 700
    private const val INITIAL_BIAS = 72
    private const val INITIAL_N = 128

    // Cyrillic letters that are visually confusable with ASCII Latin letters in standard UI fonts.
    private val CYRILLIC_LATIN_CONFUSABLES = setOf(
        0x0430, // а (a)
        0x0435, // е (e)
        0x043E, // о (o)
        0x0440, // р (p)
        0x0441, // с (c)
        0x0443, // у (y)
        0x0445, // х (x)
        0x0455, // ѕ (s)
        0x0456, // і (i)
        0x0458, // ј (j)
        0x04BB, // һ (h)
        0x04CF, // ӏ (l)
        0x0501, // ԁ (d)
        0x051B, // ԛ (q)
        0x051D, // ԝ (w)
    )

    // Greek letters that are visually confusable with ASCII Latin letters.
    private val GREEK_LATIN_CONFUSABLES = setOf(
        0x03B1, // α (a)
        0x03B5, // ε (e)
        0x03B9, // ι (i)
        0x03BA, // κ (k)
        0x03BD, // ν (v)
        0x03BF, // ο (o)
        0x03C1, // ρ (p)
        0x03C4, // τ (t)
        0x03C5, // υ (u)
        0x03C7, // χ (x)
    )

    private val CJK_JAPANESE_SCRIPTS = setOf(
        Character.UnicodeScript.LATIN,
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
    )
    private val CJK_KOREAN_SCRIPTS = setOf(
        Character.UnicodeScript.LATIN,
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HANGUL,
    )
    private val CJK_BOPOMOFO_SCRIPTS = setOf(
        Character.UnicodeScript.LATIN,
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.BOPOMOFO,
    )

    /**
     * Encodes the host portion of a bare domain, `host:port`, or full URL into ASCII Punycode.
     * IPv6 literals and already-ASCII hosts are returned intact (with fullwidth dots normalized).
     */
    fun encodeHost(value: String): String {
        if (value.isEmpty()) return value
        val scheme = value.indexOf("://")
        val authorityStart = if (scheme < 0) 0 else scheme + 3
        val authorityEnd = dev.ujhhgtg.via.common.IpAddress.authorityEnd(value, authorityStart)
        val userInfoAt = value.indexOf('@', authorityStart).takeIf { it in authorityStart..<authorityEnd }
        val hostStart = if (userInfoAt != null) userInfoAt + 1 else authorityStart
        if (hostStart >= authorityEnd) return value

        // Normalize bracketed IPv6 literals (lowercase hex, RFC 6874 Zone ID), leaving path untouched.
        if (value[hostStart] == '[') {
            val close = value.indexOf(']', hostStart)
            if (close !in (hostStart + 1)..<authorityEnd) return value
            val rawIpv6 = value.substring(hostStart, close + 1)
            val normalizedIpv6 = dev.ujhhgtg.via.common.IpAddress.normalizeBracketedIpv6(rawIpv6)
            return if (normalizedIpv6 == rawIpv6) value else value.substring(0, hostStart) + normalizedIpv6 + value.substring(close + 1)
        }

        val portColon = value.indexOf(':', hostStart).takeIf { it in hostStart..<authorityEnd }
        val hostEnd = portColon ?: authorityEnd
        val rawHost = value.substring(hostStart, hostEnd)
        val normalizedHost = UrlParser.normalizeDots(rawHost)
        val encodedHost = encodeDomainLabels(normalizedHost)
        if (encodedHost == rawHost) return value
        return value.substring(0, hostStart) + encodedHost + value.substring(hostEnd)
    }

    /**
     * Zero-allocation fast check (for ASCII hosts) returning whether [value] in `[start, end)`
     * contains at least one Punycode (`xn--`) label that [decodeHost] would decode.
     */
    fun hasDecodableHost(value: String, start: Int, end: Int, checkSpoof: Boolean = true): Boolean {
        if (start >= end || value[start] == '[') return false
        var hostEnd = end
        for (i in start until end) {
            if (value[i] == ':') {
                hostEnd = i
                break
            }
        }
        var asciiTld: Boolean? = null
        var labelStart = start
        while (labelStart < hostEnd) {
            var labelEnd = value.indexOf('.', labelStart)
            if (labelEnd < 0 || labelEnd > hostEnd) labelEnd = hostEnd
            if (labelEnd - labelStart > 4 && value.regionMatches(labelStart, "xn--", 0, 4, ignoreCase = true)) {
                val decoded = decodeLabel(value.substring(labelStart, labelEnd))
                if (decoded != null) {
                    if (!checkSpoof) return true
                    val isAsciiTld = asciiTld ?: run {
                        var tldEnd = hostEnd
                        while (tldEnd > start && value[tldEnd - 1] == '.') tldEnd--
                        val dot = value.lastIndexOf('.', tldEnd - 1)
                        val tldStart = if (dot >= start) dot + 1 else start
                        val tldLen = tldEnd - tldStart
                        val result = tldLen > 0 &&
                            !(tldLen >= 4 && value.regionMatches(tldStart, "xn--", 0, 4, ignoreCase = true)) &&
                            (tldStart until tldEnd).all { value[it].code < 128 }
                        asciiTld = result
                        result
                    }
                    if (isSafeUnicodeLabel(decoded, isAsciiTld)) return true
                }
            }
            labelStart = labelEnd + 1
        }
        return false
    }

    /**
     * Decodes Punycode (`xn--`) labels in a host (or `host:port`) to Unicode for display.
     * When [checkSpoof] is true, labels that look like homograph attacks, mixed-script spoofs,
     * invisible/bidi traps, or invalid Punycode remain in `xn--` ASCII form.
     */
    fun decodeHost(host: String, checkSpoof: Boolean = true): String {
        if (host.isEmpty() || !host.contains("xn--", ignoreCase = true)) return host
        val trimmedStart = 0
        if (host[trimmedStart] == '[') return host
        val portColon = host.indexOf(':')
        val hostPart = if (portColon >= 0) host.substring(0, portColon) else host
        val portSuffix = if (portColon >= 0) host.substring(portColon) else ""

        val labels = hostPart.split('.')
        val tld = labels.lastOrNull { it.isNotEmpty() }.orEmpty()
        val asciiTld = tld.isNotEmpty() && !tld.startsWith("xn--", ignoreCase = true) && tld.all { it.code < 128 }

        var changed = false
        val decodedLabels = labels.map { label ->
            if (!label.startsWith("xn--", ignoreCase = true)) {
                label
            } else {
                val decoded = decodeLabel(label)
                if (decoded != null && (!checkSpoof || isSafeUnicodeLabel(decoded, asciiTld))) {
                    changed = true
                    decoded
                } else {
                    label
                }
            }
        }
        return if (changed) decodedLabels.joinToString(".") + portSuffix else host
    }

    private fun encodeDomainLabels(host: String): String {
        val labels = host.split('.')
        return labels.joinToString(".") { label -> encodeLabel(label) ?: label }
    }

    internal fun encodeLabel(label: String): String? {
        if (label.isEmpty()) return label
        val cleaned = Normalizer.normalize(
            label.replace("\u200b", "").replace("\ufeff", ""),
            Normalizer.Form.NFC,
        ).lowercase(Locale.ROOT)
        if (cleaned.isEmpty()) return ""

        val codePoints = cleaned.codePoints().toArray()
        if (codePoints.all { it < INITIAL_N }) return cleaned

        val output = StringBuilder()
        var basicCount = 0
        for (cp in codePoints) {
            if (cp < INITIAL_N) {
                output.append(cp.toChar())
                basicCount++
            }
        }
        if (basicCount > 0) output.append('-')

        var bias = INITIAL_BIAS
        var handled = basicCount
        var delta = 0
        var n = INITIAL_N

        while (handled < codePoints.size) {
            var next = Int.MAX_VALUE
            for (cp in codePoints) {
                if (cp in n until next) next = cp
            }
            if (next == Int.MAX_VALUE) return null
            if (next - n > (Int.MAX_VALUE - delta) / (handled + 1)) return null
            delta += (next - n) * (handled + 1)
            n = next

            for (cp in codePoints) {
                if (cp < n) {
                    if (delta == Int.MAX_VALUE) return null
                    delta++
                } else if (cp == n) {
                    var q = delta
                    var k = BASE
                    while (true) {
                        val t = threshold(k, bias)
                        if (q < t) break
                        val digit = encodeDigit(t + (q - t) % (BASE - t)) ?: return null
                        output.append(digit)
                        q = (q - t) / (BASE - t)
                        k += BASE
                    }
                    output.append(encodeDigit(q) ?: return null)
                    bias = adapt(delta, handled + 1, handled == basicCount)
                    delta = 0
                    handled++
                }
            }
            delta++
            n++
        }
        return "xn--$output"
    }

    internal fun decodeLabel(label: String): String? {
        if (!label.startsWith("xn--", ignoreCase = true)) return label
        val encoded = label.substring(4)
        if (encoded.isEmpty()) return null

        val delimiter = encoded.lastIndexOf('-')
        val output = ArrayList<Int>(encoded.length)
        if (delimiter > 0) {
            for (idx in 0 until delimiter) {
                val c = encoded[idx]
                if (c.code >= INITIAL_N) return null
                output.add(c.code)
            }
        }
        var position = if (delimiter >= 0) delimiter + 1 else 0
        if (position >= encoded.length) return null

        var n = INITIAL_N
        var bias = INITIAL_BIAS
        var i = 0
        while (position < encoded.length) {
            val oldI = i
            var weight = 1
            var k = BASE
            var complete = false
            while (position < encoded.length) {
                val digit = decodeDigit(encoded[position++]) ?: return null
                if (digit > (Int.MAX_VALUE - i) / weight) return null
                i += digit * weight
                val t = threshold(k, bias)
                if (digit < t) {
                    complete = true
                    break
                }
                if (weight > Int.MAX_VALUE / (BASE - t)) return null
                weight *= (BASE - t)
                k += BASE
            }
            if (!complete) return null
            val outLen = output.size + 1
            bias = adapt(i - oldI, outLen, oldI == 0)
            if (i / outLen > Int.MAX_VALUE - n) return null
            n += i / outLen
            i %= outLen
            if (!Character.isValidCodePoint(n) || n in 0xD800..0xDFFF) return null
            output.add(i, n)
            i++
        }

        val sb = StringBuilder(output.size)
        for (cp in output) {
            if (isForbiddenDecodedHostCodePoint(cp)) return null
            sb.appendCodePoint(cp)
        }
        val decoded = sb.toString()
        // Reject Punycode labels that decode to pure ASCII (redundant/malformed encoding).
        if (decoded.all { it.code < INITIAL_N }) return null
        return decoded
    }

    internal fun isSafeUnicodeLabel(label: String, asciiTld: Boolean): Boolean {
        if (label.isEmpty()) return false
        val scripts = HashSet<Character.UnicodeScript>(4)
        var cyrillicTotal = 0
        var cyrillicConfusable = 0
        var greekTotal = 0
        var greekConfusable = 0

        var idx = 0
        while (idx < label.length) {
            val cp = label.codePointAt(idx)
            idx += Character.charCount(cp)
            if (isForbiddenDecodedHostCodePoint(cp)) return false
            val type = Character.getType(cp)
            if (type == Character.CONTROL.toInt() ||
                type == Character.FORMAT.toInt() ||
                type == Character.PRIVATE_USE.toInt() ||
                type == Character.SURROGATE.toInt() ||
                type == Character.UNASSIGNED.toInt() ||
                type == Character.LINE_SEPARATOR.toInt() ||
                type == Character.PARAGRAPH_SEPARATOR.toInt()
            ) {
                return false
            }
            val script = Character.UnicodeScript.of(cp)
            if (script != Character.UnicodeScript.COMMON && script != Character.UnicodeScript.INHERITED) {
                scripts.add(script)
                when (script) {
                    Character.UnicodeScript.CYRILLIC -> {
                        cyrillicTotal++
                        val lower = Character.toLowerCase(cp)
                        if (lower in CYRILLIC_LATIN_CONFUSABLES) cyrillicConfusable++
                    }
                    Character.UnicodeScript.GREEK -> {
                        greekTotal++
                        val lower = Character.toLowerCase(cp)
                        if (lower in GREEK_LATIN_CONFUSABLES) greekConfusable++
                    }
                    else -> Unit
                }
            }
        }

        return when {
            scripts.isEmpty() -> true
            scripts.size == 1 -> {
                val only = scripts.first()
                when {
                    asciiTld && only == Character.UnicodeScript.CYRILLIC && cyrillicTotal > 0 && cyrillicConfusable == cyrillicTotal -> false
                    asciiTld && only == Character.UnicodeScript.GREEK && greekTotal > 0 && greekConfusable == greekTotal -> false
                    else -> true
                }
            }
            else -> scripts.all { it in CJK_JAPANESE_SCRIPTS } ||
                scripts.all { it in CJK_KOREAN_SCRIPTS } ||
                scripts.all { it in CJK_BOPOMOFO_SCRIPTS }
        }
    }

    private fun isForbiddenDecodedHostCodePoint(cp: Int): Boolean {
        if (Character.isISOControl(cp) || Character.isWhitespace(cp)) return true
        return when (cp) {
            0x00A0, // NBSP
            0x3000, // Ideographic space
            0x200B, 0x200C, 0x200D, 0xFEFF, // Zero-width / BOM
            '/'.code, '?'.code, '#'.code, '\\'.code, '@'.code, ':'.code, '%'.code, '.'.code,
            0x3002, 0xFF0E, 0xFF61, // Fullwidth/ideographic dots
            -> true
            else -> false
        }
    }

    private fun threshold(k: Int, bias: Int): Int = when {
        k <= bias -> TMIN
        k >= bias + TMAX -> TMAX
        else -> k - bias
    }

    private fun adapt(delta: Int, numPoints: Int, firstTime: Boolean): Int {
        var d = if (firstTime) delta / DAMP else delta / 2
        d += d / numPoints
        var k = 0
        while (d > ((BASE - TMIN) * TMAX) / 2) {
            d /= (BASE - TMIN)
            k += BASE
        }
        return k + (((BASE - TMIN + 1) * d) / (d + SKEW))
    }

    private fun encodeDigit(value: Int): Char? = when (value) {
        in 0..25 -> (value + 'a'.code).toChar()
        in 26..35 -> (value - 26 + '0'.code).toChar()
        else -> null
    }

    private fun decodeDigit(c: Char): Int? = when (c) {
        in 'a'..'z' -> c - 'a'
        in 'A'..'Z' -> c - 'A'
        in '0'..'9' -> c - '0' + 26
        else -> null
    }
}

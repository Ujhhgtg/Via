package dev.ujhhgtg.via.browser

import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.urlLookupVariants
import dev.ujhhgtg.via.records.recordDisplayUrl
import dev.ujhhgtg.via.search.UrlInputText
import java.net.IDN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlIdnAndDisplayTest {
    private val searchTemplate = "https://www.google.com/search?q=%s"

    @Test
    fun roundTripsChineseJapaneseKoreanEuropeanAndSupplementaryPlaneIdn() {
        val cases = listOf(
            "百度.com" to "xn--wxtr44c.com",
            "例子.测试" to "xn--fsqu00a.xn--0zwm56d",
            "münchen.de" to "xn--mnchen-3ya.de",
            "café.fr" to "xn--caf-dma.fr",
            "日本語.jp" to "xn--wgv71a119e.jp",
            "한글.kr" to "xn--bj0bj06e.kr",
            "한국어.kr" to IDN.toASCII("한국어.kr"),
            "google中文.com" to IDN.toASCII("google中文.com"),
        )
        for ((unicode, ascii) in cases) {
            assertEquals("encodeHost($unicode) matches RFC 3492 / IDN", ascii, UrlPunycode.encodeHost(unicode))
            assertEquals("decodeHost($ascii)", unicode, UrlPunycode.decodeHost(ascii, checkSpoof = true))
            assertEquals("decodeHost uppercase XN--", unicode, UrlPunycode.decodeHost(ascii.uppercase(), checkSpoof = true).lowercase())
        }

        // Supplementary-plane (non-BMP) code points: CJK Extension B (U+20000 𠀀) & Emoji (U+1F4A9 💩)
        val extB = "\uD840\uDC00.com"
        val extBEncoded = UrlPunycode.encodeHost(extB)
        assertTrue("Expected xn-- prefix for Extension B: $extBEncoded", extBEncoded.startsWith("xn--"))
        assertEquals(extB, UrlPunycode.decodeHost(extBEncoded, checkSpoof = true))

        val emoji = "\uD83D\uDCA9.la"
        val emojiEncoded = UrlPunycode.encodeHost(emoji)
        assertEquals("xn--ls8h.la", emojiEncoded)
        assertEquals(emoji, UrlPunycode.decodeHost(emojiEncoded, checkSpoof = true))
    }

    @Test
    fun normalizesNfcUppercaseFullwidthDotsAndZeroWidthInIdnEncode() {
        // Decomposed NFD 'e' + combining acute accent should match NFC 'é'
        assertEquals("xn--caf-dma.fr", UrlPunycode.encodeHost("cafe\u0301.fr"))
        assertEquals("xn--mnchen-3ya.de", UrlPunycode.encodeHost("MÜNCHEN.DE"))
        assertEquals("xn--wxtr44c.com:8443", UrlPunycode.encodeHost("百度。com:8443"))
        assertEquals("https://xn--wxtr44c.com/Path", UrlPunycode.encodeHost("https://百\u200b度.com/Path"))
        assertEquals("[::1]", UrlPunycode.encodeHost("[::1]"))
        assertEquals("https://[::1]:8080/test", UrlPunycode.encodeHost("https://[::1]:8080/test"))
    }

    @Test
    fun blocksHomographMixedScriptWholeScriptConfusableAndControlInjection() {
        // Mixed-script spoof: Cyrillic 'а' (U+0430) + Latin "pple"
        val mixedApple = UrlPunycode.encodeHost("\u0430pple.com")
        assertTrue(mixedApple.startsWith("xn--"))
        assertEquals(mixedApple, UrlPunycode.decodeHost(mixedApple, checkSpoof = true))
        // When checkSpoof=false (e.g. Site Settings paired display "xn--... (decoded)"), decode still works:
        assertEquals("\u0430pple.com", UrlPunycode.decodeHost(mixedApple, checkSpoof = false))

        // Whole-script Cyrillic confusable on ASCII TLD: "аррӏе.com" (all Cyrillic lookalikes)
        val wholeCyrillicApple = UrlPunycode.encodeHost("\u0430\u0440\u0440\u04CF\u0435.com")
        assertEquals(wholeCyrillicApple, UrlPunycode.decodeHost(wholeCyrillicApple, checkSpoof = true))

        // Genuine Cyrillic domain with distinctive Cyrillic letters on ASCII TLD still displays Unicode:
        val genuineRussian = UrlPunycode.encodeHost("яндекс.com")
        assertEquals("яндекс.com", UrlPunycode.decodeHost(genuineRussian, checkSpoof = true))

        // Genuine Cyrillic on Cyrillic IDN TLD (.рф) displays Unicode:
        val russianIdn = UrlPunycode.encodeHost("привет.рф")
        assertEquals("привет.рф", UrlPunycode.decodeHost(russianIdn, checkSpoof = true))

        // Whole-script Greek confusable on ASCII TLD: "αοε.com"
        val greekSpoof = UrlPunycode.encodeHost("\u03B1\u03BF\u03B5.com")
        assertEquals(greekSpoof, UrlPunycode.decodeHost(greekSpoof, checkSpoof = true))

        // Bidi override (U+202E RLO) inside Punycode must be rejected for display
        val bidiSpoof = UrlPunycode.encodeLabel("a\u202Eb")!! + ".com"
        assertEquals(bidiSpoof, UrlPunycode.decodeHost(bidiSpoof, checkSpoof = true))

        // Mixed CJK + Cyrillic must stay Punycode
        val cjkCyrillic = UrlPunycode.encodeHost("中文\u0430.com")
        assertEquals(cjkCyrillic, UrlPunycode.decodeHost(cjkCyrillic, checkSpoof = true))

        // Punycode attempting to smuggle URL delimiters (/, ?, ., @) must be rejected
        val slashSmuggle = UrlPunycode.encodeLabel("a/b中")!! + ".com"
        assertEquals(slashSmuggle, UrlPunycode.decodeHost(slashSmuggle, checkSpoof = true))
        val dotSmuggle = UrlPunycode.encodeLabel("a.b中")!! + ".com"
        assertEquals(dotSmuggle, UrlPunycode.decodeHost(dotSmuggle, checkSpoof = true))

        // Malformed Punycode must stay verbatim and NEVER turn into "null"
        assertNull(UrlPunycode.decodeLabel("xn--"))
        assertNull(UrlPunycode.decodeLabel("xn--invalid-"))
        assertNull(UrlPunycode.decodeLabel("xn--999999999999999999"))
        assertEquals("xn--999999999999999999.com", UrlPunycode.decodeHost("xn--999999999999999999.com"))
        assertFalse(UrlPunycode.decodeHost("xn--999999999999999999.com").contains("null"))
    }

    @Test
    fun searchExtractionStillDecodesFormPlusWhileDisplayPreservesLiteralPlus() {
        val searchUrl = "https://www.google.com/search?q=hello+world+%E4%BD%A0%E5%A5%BD"
        assertEquals("hello world 你好", UrlInputText.extractSearch(searchUrl, searchTemplate))
        assertEquals("https://www.google.com/search?q=hello+world+你好", UrlInputText.display(searchUrl))
    }

    @Test
    fun clipboardHelperResolvesEscapedVsReadableAndHintVisibility() {
        val punycodeHost = IDN.toASCII("xxx.中文.com")
        val punycodeUrl = "https://$punycodeHost/%E4%B8%AD%E6%96%87?a=1&b=C%2B%2B"
        val readableUrl = "https://xxx.中文.com/中文?a=1&b=C%2B%2B"
        assertEquals(punycodeUrl, UrlClipboard.resolveForCopy(punycodeUrl, decoded = false))
        assertEquals(readableUrl, UrlClipboard.resolveForCopy(punycodeUrl, decoded = true))
        assertTrue(UrlClipboard.hasReadableDifference(punycodeUrl))
        assertTrue(UrlClipboard.longPressAction(punycodeUrl) {} != null)
        assertTrue(UrlClipboard.shouldShowLongPressHint(punycodeUrl, decoded = false, suppressed = false))
        assertFalse(UrlClipboard.shouldShowLongPressHint(punycodeUrl, decoded = true, suppressed = false))
        assertFalse(UrlClipboard.shouldShowLongPressHint(punycodeUrl, decoded = false, suppressed = true))
        assertEquals(
            R.string.toast_copy_url_long_press_hint,
            UrlClipboard.toastMessageRes(punycodeUrl, decoded = false, suppressed = false),
        )
        assertEquals(
            R.string.toast_copy_url_successful,
            UrlClipboard.toastMessageRes(punycodeUrl, decoded = false, suppressed = true),
        )
        assertEquals(
            R.string.toast_copy_unescaped_url_successful,
            UrlClipboard.toastMessageRes(punycodeUrl, decoded = true, suppressed = false),
        )

        // Plain ASCII URLs have no readable difference and must never show the tip or register long press.
        val asciiUrl = "https://example.com/path?a=1&b=C%2B%2B%20test"
        assertFalse(UrlClipboard.hasReadableDifference(asciiUrl))
        assertNull(UrlClipboard.longPressAction(asciiUrl) {})
        assertFalse(UrlClipboard.hasReadableDifference(""))
        assertNull(UrlClipboard.longPressAction("") {})
        assertFalse(UrlClipboard.shouldShowLongPressHint(asciiUrl, decoded = false, suppressed = false))
        assertEquals(
            R.string.toast_copy_url_successful,
            UrlClipboard.toastMessageRes(asciiUrl, decoded = false, suppressed = false),
        )
        assertEquals(
            R.string.toast_copy_unescaped_url_successful,
            UrlClipboard.toastMessageRes(asciiUrl, decoded = true, suppressed = false),
        )

        // Passive display still protects against homograph spoofing, while explicit long-press copy
        // honors the user's request for the unescaped Unicode URL.
        val spoofUrl = "https://${UrlPunycode.encodeHost("\u0430pple.com")}/login"
        assertEquals(spoofUrl, UrlInputText.display(spoofUrl))
        assertEquals("https://\u0430pple.com/login", UrlClipboard.resolveForCopy(spoofUrl, decoded = true))
        assertTrue(UrlClipboard.hasReadableDifference(spoofUrl))
        assertTrue(UrlClipboard.shouldShowLongPressHint(spoofUrl, decoded = false, suppressed = false))

        // Fast zero-alloc hasReadableDifference must match full display() != url on every edge case.
        val edgeCases = listOf(
            "",
            "plain text",
            "javascript:alert(%E4%B8%AD)",
            "data:text/plain,%E4%B8%AD%E6%96%87",
            "https://",
            "https://example.com",
            "https://example.com/plain?a=1&b=2#frag",
            "https://example.com/path?a=C%2B%2B%20%2F%3F%26%23",
            "https://example.com/%E4%B8%AD%E6%96%87",
            "https://example.com/%E4%B8%25%E4%B8%AD",
            "https://example.com/%E2%80%AE%E2%80%8B",
            "https://example.com/%C0%AF/%ED%A0%80",
            "https://example.com/%C0%AF/%ED%A0%80/%E5%A5%BD",
            "https://example.com/%ZZ%FF%2",
            "https://xn--wxtr44c.com",
            "https://user@xn--wxtr44c.com:8443/path",
            "https://xn--999999999999999999.com/path",
            "https://example.com/xn--wxtr44c",
            "https://[::1]:8080/test",
            "https://[::1]:8080/%E4%B8%AD",
            spoofUrl,
            punycodeUrl,
            asciiUrl,
        )
        for (candidate in edgeCases) {
            for (checkSpoof in listOf(false, true)) {
                assertEquals(
                    "hasReadableDifference($candidate, checkSpoof=$checkSpoof)",
                    UrlInputText.display(candidate, checkSpoof = checkSpoof) != candidate,
                    UrlInputText.hasReadableDifference(candidate, checkSpoof = checkSpoof),
                )
            }
        }
    }

    @Test
    fun displaysPunycodeWithAndWithoutTrailingSlashPortAndUserInfo() {
        // Previously broken when no trailing slash was present!
        assertEquals("https://百度.com", UrlInputText.display("https://xn--wxtr44c.com"))
        assertEquals("http://百度.com", UrlInputText.display("http://xn--wxtr44c.com"))
        assertEquals("https://百度.com:8443", UrlInputText.display("https://xn--wxtr44c.com:8443"))
        assertEquals("https://user@百度.com/路径", UrlInputText.display("https://user@xn--wxtr44c.com/%E8%B7%AF%E5%BE%84"))
        assertEquals("https://例子.测试?q=你好", UrlInputText.display("https://xn--fsqu00a.xn--0zwm56d?q=%E4%BD%A0%E5%A5%BD"))
        assertEquals("https://例子.测试#章节", UrlInputText.display("https://xn--fsqu00a.xn--0zwm56d#%E7%AB%A0%E8%8A%82"))
        // xn-- inside path must NOT be treated as a Punycode host
        assertEquals("https://example.com/xn--wxtr44c", UrlInputText.display("https://example.com/xn--wxtr44c"))
    }

    @Test
    fun percentDecodingPreservesPlusReservedDelimitersSpacesInvalidBytesAndBidi() {
        val url = "https://example.com/%E4%B8%AD%E6%96%87/C++/a+b?q=C%2B%2B&next=https%3A%2F%2Fa.com%2F%3Fx%3D1%26y%3D2&s=%E4%BD%A0%E5%A5%BD%20%E4%B8%96%E7%95%8C#top%231"
        val expected = "https://example.com/中文/C++/a+b?q=C%2B%2B&next=https%3A%2F%2Fa.com%2F%3Fx%3D1%26y%3D2&s=你好%20世界#top%231"
        assertEquals(expected, UrlInputText.display(url))

        // Re-submitting the displayed URL keeps exact structure without breaking host or query
        assertEquals(expected, UrlResolver.resolveInput(expected, searchTemplate))

        // Malformed % sequences do not break valid UTF-8 sequences elsewhere in the same URL
        assertEquals(
            "https://example.com/中%ZZ%FF文%2",
            UrlInputText.display("https://example.com/%E4%B8%AD%ZZ%FF%E6%96%87%2"),
        )

        // Invisible / Bidi UTF-8 percent-escapes stay encoded (U+202E RLO = %E2%80%AE, U+200B ZWSP = %E2%80%8B)
        assertEquals(
            "https://example.com/测%E2%80%AE%E2%80%8B试",
            UrlInputText.display("https://example.com/%E6%B5%8B%E2%80%AE%E2%80%8B%E8%AF%95"),
        )

        // Overlong UTF-8 (%C0%AF) and surrogate UTF-8 (%ED%A0%80) stay encoded
        assertEquals(
            "https://example.com/%C0%AF/%ED%A0%80/好",
            UrlInputText.display("https://example.com/%C0%AF/%ED%A0%80/%E5%A5%BD"),
        )
    }

    @Test
    fun recordDisplayUrlAndLookupVariantsStayConsistent() {
        assertEquals("百度.com", recordDisplayUrl("https://xn--wxtr44c.com/"))
        assertEquals("百度.com/a+b/中文", recordDisplayUrl("https://xn--wxtr44c.com/a+b/%E4%B8%AD%E6%96%87"))

        val variants = urlLookupVariants("https://xn--wxtr44c.com/a+b/%E4%B8%AD%E6%96%87").toSet()
        assertTrue("https://xn--wxtr44c.com/a+b/%E4%B8%AD%E6%96%87" in variants)
        assertTrue("https://百度.com/a+b/%E4%B8%AD%E6%96%87" in variants)
        assertTrue("https://xn--wxtr44c.com/a+b/中文" in variants)
        assertTrue("https://百度.com/a+b/中文" in variants)
        // Must never turn '+' into space in lookup variants
        assertFalse(variants.any { "a b" in it })
    }
}

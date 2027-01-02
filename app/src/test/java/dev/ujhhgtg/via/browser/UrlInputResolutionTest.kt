package dev.ujhhgtg.via.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlInputResolutionTest {
    private val searchTemplate = "https://www.google.com/search?q=%s"

    @Test
    fun trimsLeadingTrailingAndUnicodeWhitespace() {
        assertEquals(
            "https://example.com",
            UrlResolver.resolveInput("   https://example.com  ", searchTemplate),
        )
        assertEquals(
            "https://example.com/a b",
            UrlResolver.resolveInput("\u3000\u00a0https://example.com/a b\u200b ", searchTemplate),
        )
        assertEquals(
            "https://example.com",
            UrlResolver.resolveInput(" example.com ", searchTemplate),
        )
        assertNull(UrlResolver.resolveInput("   \u3000\u00a0  ", searchTemplate))
    }

    @Test
    fun rejectsEmptyOrWhitespaceCorruptedHttpAuthoritiesIntoSearch() {
        assertFalse(UrlParser("https://").isValid)
        assertFalse(UrlParser("http://").isValid)
        assertFalse(UrlParser("https://ex ample.com").isValid)
        assertFalse(UrlParser("https://example.com hello").isValid)
        assertFalse(UrlParser("https://example.com:80 80").isValid)
        assertEquals(
            "https://www.google.com/search?q=https%3A%2F%2Fex%20ample.com",
            UrlResolver.resolveInput("https://ex ample.com", searchTemplate),
        )
    }

    @Test
    fun resolvesHostWithPortAndLocalhost() {
        assertEquals("http://localhost:8080", UrlResolver.resolveInput("localhost:8080", searchTemplate))
        assertEquals("http://127.0.0.1:3000/api", UrlResolver.resolveInput("127.0.0.1:3000/api", searchTemplate))
        assertEquals("https://example.com:8443/path", UrlResolver.resolveInput("example.com:8443/path", searchTemplate))
        assertEquals("http://[::1]:8080", UrlResolver.resolveInput("[::1]:8080", searchTemplate))
        assertFalse(UrlResolver.isExternalScheme("localhost:8080"))
        assertFalse(UrlResolver.isExternalScheme("example.com:8443"))
        assertFalse(UrlResolver.isExternalScheme("127.0.0.1:3000"))
    }

    @Test
    fun sendsColonContainingQueriesToSearchInsteadOfExternalScheme() {
        for (query in listOf("site:github.com via", "12:30 train", "foo: bar", "C++: vector")) {
            assertFalse("Expected query to be treated as search: $query", UrlParser(query).isValid)
            val resolved = UrlResolver.resolveInput(query, searchTemplate)!!
            assertTrue("Expected search URL for '$query', got '$resolved'", resolved.startsWith("https://www.google.com/search?q="))
            assertFalse("Search URL must not look like external scheme", UrlResolver.isExternalScheme(resolved))
        }
        assertFalse(UrlResolver.isExternalScheme(" https://example.com"))
        assertFalse(UrlResolver.isExternalScheme("12:30 train"))
        assertFalse(UrlResolver.isExternalScheme("foo: bar"))
        assertFalse(UrlResolver.isExternalScheme("C++: vector"))
        assertFalse(UrlResolver.isExternalScheme("note:"))
    }

    @Test
    fun normalizesSchemeCasePunycodeAndFullwidthDots() {
        assertEquals("https://example.com/Path", UrlResolver.resolveInput("HTTPS://Example.COM/Path", searchTemplate))
        assertEquals("https://example.com", UrlResolver.resolveInput("example。com", searchTemplate))
        assertEquals("https://xn--wxtr44c.com", UrlResolver.resolveInput("百度.com", searchTemplate))
        assertEquals("javascript:alert(1)", UrlResolver.resolveInput(" JAVASCRIPT:alert(1) ", searchTemplate))
    }

    @Test
    fun classifiesWebInternalAndExternalSchemesAccurately() {
        assertFalse(UrlResolver.isExternalScheme("https://example.com"))
        assertFalse(UrlResolver.isExternalScheme("data:text/html,<h1>Hi</h1>"))
        assertFalse(UrlResolver.isExternalScheme("blob:https://example.com/123"))
        assertFalse(UrlResolver.isExternalScheme("about:blank"))
        assertFalse(UrlResolver.isExternalScheme("view-source:https://example.com"))
        assertFalse(UrlResolver.isExternalScheme("javascript:alert(1)"))
        assertFalse(UrlResolver.isExternalScheme("v://insets"))

        assertTrue(UrlParser("data:text/html,<h1>Hi</h1>").isValid)
        assertTrue(UrlParser("file:///sdcard/my page.html").isValid)
        assertTrue(UrlResolver.isExternalScheme("mailto:test@example.com"))
        assertTrue(UrlResolver.isExternalScheme("tel:10086"))
        assertTrue(UrlResolver.isExternalScheme("weixin://dl/business"))
        assertTrue(UrlResolver.isExternalScheme("htps://example.com"))
    }

    @Test
    fun parsesFirstFragmentHashCorrectly() {
        val parsed = UrlParser("https://example.com/page#first#second")
        assertTrue(parsed.isValid)
        assertEquals("/page", parsed.path)
        assertEquals("first#second", parsed.fragment)
    }

    @Test
    fun identifiesLocalAndSpecialBrowserPagesConsistently() {
        val filesPath = "/data/user/0/dev.ujhhgtg.via/files"
        assertTrue(UrlResolver.isLocalPage("", filesPath))
        assertTrue(UrlResolver.isLocalPage("about:home", filesPath))
        assertTrue(UrlResolver.isLocalPage("about:blank", filesPath))
        assertTrue(UrlResolver.isLocalPage("about:bookmarks", filesPath))
        assertTrue(UrlResolver.isLocalPage("v://insets", filesPath))
        assertTrue(UrlResolver.isLocalPage("v://bookmarks", filesPath))
        assertTrue(UrlResolver.isLocalPage("folder://123", filesPath))
        assertTrue(UrlResolver.isLocalPage("history://", filesPath))
        for (scheme in listOf("moz-extension", "chrome-extension")) {
            val options = "$scheme://abc/options.html"
            assertTrue(UrlResolver.isLocalPage(options, filesPath))
            assertFalse(UrlResolver.isExternalScheme(options))
            assertTrue(UrlResolver.isLoadable(options))
        }
        assertTrue(UrlResolver.isLocalPage("file://$filesPath/homepage.html", filesPath))
        assertTrue(UrlResolver.isLocalPage("file://$filesPath/css-insets-test.html", filesPath))

        assertFalse(UrlResolver.isLocalPage("https://example.com", filesPath))
        assertFalse(UrlResolver.isLocalPage("http://localhost:8080", filesPath))
        assertFalse(UrlResolver.isLocalPage("file:///sdcard/Download/report.html", filesPath))
    }
}

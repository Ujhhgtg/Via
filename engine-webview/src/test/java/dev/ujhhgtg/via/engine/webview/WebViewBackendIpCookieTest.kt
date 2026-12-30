package dev.ujhhgtg.via.engine.webview

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebViewBackendIpCookieTest {
    @Test
    fun cookieDatabaseHostKeysIncludeBracketedIpv6WithoutLeadingDot() {
        val ipv6Keys = WebViewBackend.cookieDatabaseHostKeys("http://[::1]:8080/dashboard")
        assertTrue("Chromium Cookies DB stores IPv6 host_key with brackets: $ipv6Keys", "[::1]" in ipv6Keys)
        assertFalse("IPv6 host_key must never contain bogus leading dot: $ipv6Keys", ".::1" in ipv6Keys)

        val expandedKeys = WebViewBackend.cookieDatabaseHostKeys("https://[2001:0db8::1]/")
        assertTrue("Canonical bracketed IPv6 host_key expected: $expandedKeys", "[2001:db8::1]" in expandedKeys)

        val ipv4Keys = WebViewBackend.cookieDatabaseHostKeys("http://192.168.1.1:8080/admin")
        assertTrue("192.168.1.1" in ipv4Keys)
        assertFalse(".192.168.1.1" in ipv4Keys)
    }

    @Test
    fun cookieExpireHeadersOmitDomainAttributeForIpLiterals() {
        val ipv6Headers = WebViewBackend.cookieExpireHeaders("http://[::1]:8080/app/page", "sid", null, null)
        assertTrue(ipv6Headers.any { it == "sid=;Path=/app/page;Max-Age=0" })
        assertTrue(ipv6Headers.any { it == "sid=;Path=;Max-Age=0" })
        assertFalse("Must not emit invalid Domain=::1 for IPv6 cookies: $ipv6Headers", ipv6Headers.any { "Domain=::1" in it })

        val ipv4Headers = WebViewBackend.cookieExpireHeaders("http://192.168.1.1/app", "sid", null, null)
        assertTrue(ipv4Headers.any { it == "sid=;Path=/app;Max-Age=0" })
        assertFalse("Must not emit Domain=192.168.1.1 for host-only IPv4 cookies: $ipv4Headers", ipv4Headers.any { "Domain=192.168.1.1" in it })
    }
}

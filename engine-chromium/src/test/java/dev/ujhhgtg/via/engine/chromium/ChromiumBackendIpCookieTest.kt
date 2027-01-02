package dev.ujhhgtg.via.engine.chromium

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromiumBackendIpCookieTest {
    @Test
    fun cookieClearTargetExcludesSubdomainsForIpLiterals() {
        val ipv6 = ChromiumBackend.cookieClearTarget("http://[::1]:8080/page")
        assertNotNull(ipv6)
        assertEquals("::1", ipv6!!.host)
        assertFalse(ipv6.includeSubdomains)

        val ipv6Expanded = ChromiumBackend.cookieClearTarget("https://[2001:DB8::1]/page")
        assertNotNull(ipv6Expanded)
        assertEquals("2001:db8::1", ipv6Expanded!!.host)
        assertFalse(ipv6Expanded.includeSubdomains)

        val ipv4 = ChromiumBackend.cookieClearTarget("http://192.168.1.1:8080/page")
        assertNotNull(ipv4)
        assertEquals("192.168.1.1", ipv4!!.host)
        assertFalse(ipv4.includeSubdomains)

        val domain = ChromiumBackend.cookieClearTarget("https://sub.example.com/page")
        assertNotNull(domain)
        assertEquals("sub.example.com", domain!!.host)
        assertTrue(domain.includeSubdomains)
    }
}

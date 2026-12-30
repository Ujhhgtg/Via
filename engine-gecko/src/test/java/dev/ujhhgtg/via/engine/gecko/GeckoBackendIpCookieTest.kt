package dev.ujhhgtg.via.engine.gecko

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeckoBackendIpCookieTest {
    @Test
    fun cookieClearTargetUsesUnbracketedHostApiForIpv4AndIpv6() {
        val ipv6 = GeckoBackend.cookieClearTarget("http://[::1]:8080/page")
        assertNotNull(ipv6)
        assertEquals("::1", ipv6!!.host)
        assertTrue(ipv6.useHostApi)

        val ipv6Expanded = GeckoBackend.cookieClearTarget("https://[2001:DB8::1]/page")
        assertNotNull(ipv6Expanded)
        assertEquals("2001:db8::1", ipv6Expanded!!.host)
        assertTrue(ipv6Expanded.useHostApi)

        val ipv4 = GeckoBackend.cookieClearTarget("http://192.168.1.1:8080/page")
        assertNotNull(ipv4)
        assertEquals("192.168.1.1", ipv4!!.host)
        assertTrue(ipv4.useHostApi)

        val domain = GeckoBackend.cookieClearTarget("https://sub.example.com/page")
        assertNotNull(domain)
        assertEquals("sub.example.com", domain!!.host)
        assertFalse(domain.useHostApi)
    }
}

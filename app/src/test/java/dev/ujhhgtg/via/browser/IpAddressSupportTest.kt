package dev.ujhhgtg.via.browser

import dev.ujhhgtg.via.browser.filter.FilterEngine
import dev.ujhhgtg.via.browser.filter.FilterRequest
import dev.ujhhgtg.via.browser.filter.FilterRule
import dev.ujhhgtg.via.browser.filter.ResourceType
import dev.ujhhgtg.via.browser.filter.toFilterRequest
import dev.ujhhgtg.via.browser.script.UserScript
import dev.ujhhgtg.via.common.LocalNetworkAccess
import dev.ujhhgtg.via.engine.ResourceRequest
import dev.ujhhgtg.via.extensions.ExtensionPermissions
import dev.ujhhgtg.via.home.HomeFavoriteIcons
import dev.ujhhgtg.via.platform.CustomTabToolbar
import dev.ujhhgtg.via.sync.SyncConfiguration
import dev.ujhhgtg.via.sync.WebDavClient
import dev.ujhhgtg.via.tools.AdMarker
import dev.ujhhgtg.via.ui.screens.reader.ReaderPageTools
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLServerSocket
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IpAddressSupportTest {
    private val searchTemplate = "https://www.google.com/search?q=%s"

    @Test
    fun documentPolicyPreservesIpv6HostsAuthoritiesAndNavigationDomains() {
        // Host extraction must keep bracketed IPv6 intact (prevents SSL cache key collisions in SslErrorDialogs).
        assertEquals("[::1]", DocumentPolicy.host("http://[::1]:8080/path"))
        assertEquals("[2001:db8::1]", DocumentPolicy.host("https://[2001:db8::1]/page"))
        assertEquals("[2001:db8::1]", DocumentPolicy.host("https://[2001:DB8::1]:8443/page"))
        assertEquals("[fe80::1%25wlan0]", DocumentPolicy.host("http://[fe80::1%25wlan0]:8080/status"))
        assertEquals("192.168.1.1", DocumentPolicy.host("http://user:pass@192.168.1.1:8080/path"))
        assertEquals("[::1]", DocumentPolicy.host("http://user:pass@[::1]:8080/path"))

        // Authority must strip userinfo, query, and fragment, and normalize host case.
        assertEquals("[::1]:8080", DocumentPolicy.authority("http://[::1]:8080/path?x=1"))
        assertEquals("192.168.1.1", DocumentPolicy.authority("http://192.168.1.1?a=1"))
        assertEquals("192.168.1.1", DocumentPolicy.authority("http://192.168.1.1#top"))
        assertEquals("192.168.1.1:8080", DocumentPolicy.authority("http://user:pass@192.168.1.1:8080/path"))
        assertEquals("[2001:db8::1]", DocumentPolicy.authority("https://[2001:DB8::1]/path"))

        // Distinct IPv6 hosts sharing a prefix must never collapse to "[" or "[2001".
        assertEquals("[::1]", DocumentPolicy.navigationDomain("https://[::1]/a"))
        assertEquals("[::2]", DocumentPolicy.navigationDomain("https://[::2]/a"))
        assertNotEquals(
            DocumentPolicy.navigationDomain("https://[::1]/a"),
            DocumentPolicy.navigationDomain("https://[::2]/a"),
        )
        assertEquals("[2001:db8::1]", DocumentPolicy.navigationDomain("https://[2001:db8::1]/a"))
        assertEquals("[2001:4860::1]", DocumentPolicy.navigationDomain("https://[2001:4860::1]/a"))
        assertEquals("192.168.1.10", DocumentPolicy.navigationDomain("http://192.168.1.10:8080/a"))
    }

    @Test
    fun addressTitleFormatterAndCustomTabToolbarPreserveIpv6AndUserInfo() {
        assertEquals("[::1]", AddressTitleFormatter.domain("http://[::1]:8080/test"))
        assertEquals("[2001:db8::1]", AddressTitleFormatter.domain("https://[2001:db8::1]/test"))
        assertEquals("[fe80::1%25wlan0]", AddressTitleFormatter.domain("http://[fe80::1%25wlan0]:8080/"))
        assertEquals("192.168.1.1", AddressTitleFormatter.domain("http://user:pass@192.168.1.1:8080/test"))
        assertEquals("192.168.1.1", AddressTitleFormatter.domain("http://192.168.1.1?a=1"))
        assertEquals(
            "[2001:db8::1]",
            AddressTitleFormatter.formatPageTitle("Webpage not available", "http://[2001:db8::1]:8080/"),
        )

        assertEquals("[::1]", CustomTabToolbar.hostOf("http://[::1]:8080/test"))
        assertEquals("[2001:db8::1]", CustomTabToolbar.hostOf("https://[2001:db8::1]/test"))
        assertEquals("192.168.1.1", CustomTabToolbar.hostOf("http://user:pass@192.168.1.1:8080/"))
    }

    @Test
    fun readerHistoryExtensionPermissionsAdMarkerAndResourceRulesPreserveIpv6() {
        assertEquals("[::1]", ReaderPageTools.historyQuery("http://[::1]:8080/page"))
        assertEquals("[2001:db8::1]", ReaderPageTools.historyQuery("https://[2001:db8::1]/page"))
        assertEquals("192.168.1.10", ReaderPageTools.historyQuery("http://192.168.1.10:8080/page"))

        assertEquals("[::1]", ExtensionPermissions.host("http://[::1]:8080/*"))
        assertEquals("[2001:db8::1]", ExtensionPermissions.host("https://[2001:db8::1]/*"))
        assertEquals("192.168.1.1", ExtensionPermissions.host("http://192.168.1.1:8080/*"))

        assertEquals("[::1]##.ad", AdMarker.rule("[::1]", ".ad"))
        assertEquals("[::1]##.ad", AdMarker.rule("[::1]:8080", ".ad"))
        assertEquals("[2001:db8::1]##.banner", AdMarker.rule("[2001:db8::1]", ".banner"))
        assertEquals("[2001:db8::1]##.banner", AdMarker.rule("http://[2001:db8::1]/page", ".banner"))

        assertEquals("||[::1]^", ResourceDocumentActions.domainRule("http://[::1]/ad.js"))
        assertEquals("||[2001:db8::1]^", ResourceDocumentActions.domainRule("http://[2001:db8::1]/ad.js"))
        assertEquals("||[2001:db8::1]^", ResourceDocumentActions.domainRule("http://[2001:db8::1]:8080/ad.js"))
    }

    @Test
    fun urlParserAndResolverSupportBareAndBracketedIpv6AndStrictIpv4() {
        // Bare IPv6 literals must resolve to bracketed http:// URLs and never be classified as external schemes.
        assertEquals("http://[::1]", UrlResolver.resolveInput("::1", searchTemplate))
        assertEquals("http://[2001:db8::1]", UrlResolver.resolveInput("2001:db8::1", searchTemplate))
        assertEquals("http://[2001:db8::1]", UrlResolver.resolveInput("2001:DB8::1", searchTemplate))
        assertEquals("http://[fe80::1]", UrlResolver.resolveInput("fe80::1", searchTemplate))
        assertEquals("http://[fc00::1]/admin", UrlResolver.resolveInput("fc00::1/admin", searchTemplate))
        assertEquals("http://[::ffff:192.168.1.1]", UrlResolver.resolveInput("::ffff:192.168.1.1", searchTemplate))
        assertFalse(UrlResolver.isExternalScheme("fe80::1"))
        assertFalse(UrlResolver.isExternalScheme("fc00::1"))
        assertFalse(UrlResolver.isExternalScheme("2001:db8::1"))
        assertNull(UrlResolver.extractScheme("fe80::1"))

        // Bracketed IPv4-mapped / IPv4-embedded IPv6 and RFC 6874 Zone IDs must be accepted.
        assertEquals("http://[::ffff:192.168.1.1]", UrlResolver.resolveInput("[::ffff:192.168.1.1]", searchTemplate))
        assertEquals(
            "http://[::ffff:127.0.0.1]:8080/api",
            UrlResolver.resolveInput("[::ffff:127.0.0.1]:8080/api", searchTemplate),
        )
        assertEquals("http://[64:ff9b::192.0.2.33]", UrlResolver.resolveInput("[64:ff9b::192.0.2.33]", searchTemplate))
        assertEquals(
            "http://[fe80::1%25wlan0]:8080",
            UrlResolver.resolveInput("[fe80::1%25wlan0]:8080", searchTemplate),
        )
        assertEquals(
            "http://[fe80::1%25wlan0]",
            UrlResolver.resolveInput("[fe80::1%wlan0]", searchTemplate),
        )

        // Invalid bracketed tokens and unbracketed scheme IPv6 must be rejected.
        for (invalid in listOf(
            "[2026]",
            "[cafe]",
            "[deadbeef]",
            "[::::]",
            "[::1::2]",
            "[1:2:3:4:5:6:7:8:9]",
            "[12345::1]",
            "http://::1",
            "http://2001:db8::1",
            "http://[::1",
            "http://::1]",
            "010.0.0.1",
            "192.168.1.1:999999",
            "999.999.999.999/",
        )) {
            assertFalse("Expected invalid URL: $invalid", UrlParser(invalid).isValid)
        }
    }

    @Test
    fun urlResolverExtractUrlsHandlesIpv6WrappedInSquareBrackets() {
        assertEquals(
            listOf("http://[::1]:8080/test"),
            UrlResolver.extractUrls("Check [http://[::1]:8080/test] now"),
        )
        assertEquals(
            listOf("https://[2001:db8::1]/a", "http://192.168.1.1:8080/b"),
            UrlResolver.extractUrls("See (https://[2001:db8::1]/a) and [http://192.168.1.1:8080/b]"),
        )
    }

    @Test
    fun urlResolverHostAndSiteKeyWorkWithoutAndroidUriAndNormalizeIpv6() {
        assertEquals("[::1]", UrlResolver.host("http://[::1]:8080/path"))
        assertEquals("[2001:db8::1]", UrlResolver.host("https://[2001:DB8::1]/path"))
        assertEquals("[fe80::1%25wlan0]", UrlResolver.host("http://[fe80::1%25wlan0]:8080/"))
        assertEquals("192.168.1.1", UrlResolver.host("http://192.168.1.1:8080/path"))

        assertEquals("[::1]:8080", UrlResolver.siteKey("http://[::1]:8080/path"))
        assertEquals("[2001:db8::1]", UrlResolver.siteKey("https://[2001:DB8::1]/path"))
        assertEquals("192.168.1.1:8080", UrlResolver.siteKey("http://192.168.1.1:8080/path"))
        assertEquals("192.168.1.1", UrlResolver.siteKey("http://192.168.1.1/path"))
    }

    @Test
    fun filterEngineHandlesIpv4ThirdPartyAndIpv6NetworkAndCosmeticRules() {
        // IPv4 and IPv6 literals must never be split by baseDomain into fake registrable domains like "1.10".
        assertEquals("192.168.1.10", FilterRule.baseDomain("192.168.1.10"))
        assertEquals("[::1]", FilterRule.baseDomain("[::1]"))
        assertEquals("[fe80::1%25wlan0]", FilterRule.host("http://[fe80::1%25wlan0]:8080/a.js"))

        // Two different IPv4 addresses sharing the last two octets or sharing a prefix must be third-party.
        val crossIpReq = ResourceRequest("http://10.0.1.10/ad.js", isMainFrame = false)
            .toFilterRequest("http://192.168.1.10/")
        assertTrue(crossIpReq.isThirdParty)
        val prefixIpReq = ResourceRequest("http://10.0.0.10/ad.js", isMainFrame = false)
            .toFilterRequest("http://10.0.0.1/")
        assertTrue(prefixIpReq.isThirdParty)
        val sameIpReq = ResourceRequest("http://192.168.1.10/app.js", isMainFrame = false)
            .toFilterRequest("http://192.168.1.10/")
        assertFalse(sameIpReq.isThirdParty)

        val engine = FilterEngine().apply {
            addList(
                """
                [Adblock Plus 2.0]
                @@||allow.example/ok.js
                /ad.js${'$'}third-party
                [::1]##.ad
                [2001:db8::1]##.banner
                ||[::1]^
                ||[::]^
                ||ads.example^${'$'}domain=[2001:db8::1]
                ||trk.example^${'$'}domain=10.0.0.1
                0.0.0.0 tracker.example
                :: ad2.example
                ::1 ad3.example
                """.trimIndent(),
            )
        }

        assertTrue(
            engine.shouldBlock(
                FilterRequest("http://10.0.1.10/ad.js", "http://192.168.1.10/", ResourceType.SCRIPT, isThirdParty = true),
            ),
        )
        assertTrue(
            engine.shouldBlock(
                FilterRequest("http://10.0.0.10/ad.js", "http://10.0.0.1/", ResourceType.SCRIPT, isThirdParty = true),
            ),
        )
        assertTrue(engine.shouldBlock(FilterRequest("https://trk.example/a.js", "http://10.0.0.1/", ResourceType.SCRIPT)))
        assertFalse(engine.shouldBlock(FilterRequest("https://trk.example/a.js", "http://10.0.0.10/", ResourceType.SCRIPT)))
        assertTrue(engine.cosmeticCss("http://[::1]/page")?.contains(".ad{display:none!important}") == true)
        assertTrue(engine.cosmeticCss("http://[::1]:8080/page")?.contains(".ad{display:none!important}") == true)
        assertTrue(engine.cosmeticCss("https://[2001:db8::1]/page")?.contains(".banner{display:none!important}") == true)
        assertNull(engine.cosmeticCss("http://[::2]/page"))

        assertTrue(engine.shouldBlock(FilterRequest("http://[::1]/script.js", "https://site.example/", ResourceType.SCRIPT)))
        assertTrue(engine.shouldBlock(FilterRequest("http://[::]/script.js", "https://site.example/", ResourceType.SCRIPT)))
        assertTrue(engine.shouldBlock(FilterRequest("https://ads.example/a.js", "https://[2001:db8::1]/", ResourceType.SCRIPT)))
        assertFalse(engine.shouldBlock(FilterRequest("https://ads.example/a.js", "https://[2001:db8::2]/", ResourceType.SCRIPT)))

        assertTrue(engine.shouldBlock(FilterRequest("https://tracker.example/p.js", "https://site.example/", ResourceType.SCRIPT)))
        assertTrue(engine.shouldBlock(FilterRequest("https://ad2.example/p.js", "https://site.example/", ResourceType.SCRIPT)))
        assertTrue(engine.shouldBlock(FilterRequest("https://ad3.example/p.js", "https://site.example/", ResourceType.SCRIPT)))
    }

    @Test
    fun localNetworkAccessDetectsHexIpv4MappedAndWhatwgIpv4Forms() {
        // Hex-canonicalized & expanded IPv4-mapped IPv6 literals produced by Chromium/Gecko
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:c0a8:101]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:0a00:0001]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:ac10:0001]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:a9fe:0101]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[0:0:0:0:0:ffff:192.168.1.1]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[0:0:0:0:0:ffff:c0a8:101]/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:0808:0808]/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:7f00:0001]/"))

        // WHATWG abbreviated / octal / hex IPv4 forms resolved by browsers to RFC 1918 addresses
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://192.168.1/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://10.1/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://012.0.0.1/")) // octal 10.0.0.1
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://0300.0250.0.1/")) // octal 192.168.0.1
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://0xc0.0xa8.0x01.0x01/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://0xc0a80101/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://010.0.0.1/")) // octal 8.0.0.1 (public)
    }

    @Test
    fun urlPunycodeNormalizesIpv6CaseWithoutTouchingPath() {
        assertEquals("[2001:db8::1]", UrlPunycode.encodeHost("[2001:DB8::1]"))
        assertEquals("https://[2001:db8::1]:8443/Path", UrlPunycode.encodeHost("https://[2001:DB8::1]:8443/Path"))
    }

    @Test
    fun quickBackPolicyExcludesAllPrivateAndLoopbackIpRanges() {
        assertFalse(QuickBackPolicy.allowedAuthority("192.168.1.1"))
        assertFalse(QuickBackPolicy.allowedAuthority("10.0.0.1:8080"))
        assertFalse(QuickBackPolicy.allowedAuthority("172.16.0.1"))
        assertFalse(QuickBackPolicy.allowedAuthority("127.0.0.1:3000"))
        assertFalse(QuickBackPolicy.allowedAuthority("[::1]:8080"))
        assertFalse(QuickBackPolicy.allowedAuthority("[fc00::1]"))
        assertFalse(QuickBackPolicy.allowedAuthority("[fe80::1]"))
        assertTrue(QuickBackPolicy.allowedAuthority("8.8.8.8"))
        assertTrue(QuickBackPolicy.allowedAuthority("[2001:db8::1]"))
    }

    @Test
    fun homeFavoriteIconsKeyProducesSafeDeterministicKeysForIpv6AndPorts() {
        val ipv6WithFrag = HomeFavoriteIcons.key("http://[::1]:8080#top")
        val ipv6WithSlash = HomeFavoriteIcons.key("http://[::1]:8080/")
        assertEquals(ipv6WithSlash, ipv6WithFrag)
        assertFalse("Icon key must not contain unsafe filename/CSS chars: $ipv6WithSlash", ipv6WithSlash.any { it in ":[]%#" })

        val zoneKey = HomeFavoriteIcons.key("http://[fe80::1%25wlan0]/")
        assertFalse("Zone ID icon key must not contain %: $zoneKey", '%' in zoneKey)
        assertEquals("192.168.1.1", HomeFavoriteIcons.key("http://192.168.1.1/"))

        assertEquals("192.168.1.1:8080", dev.ujhhgtg.via.home.HomeIcons.authority("192.168.1.1:8080"))
        assertEquals("[::1]:8080", dev.ujhhgtg.via.home.HomeIcons.authority("[::1]:8080"))
        assertEquals("[2001:db8::1]", dev.ujhhgtg.via.home.HomeIcons.authority("https://[2001:db8::1]/page"))

        assertEquals("[::1]", dev.ujhhgtg.via.common.IpAddress.normalizeSiteKeyInput("::1"))
        assertEquals("[2001:db8::1]", dev.ujhhgtg.via.common.IpAddress.normalizeSiteKeyInput("[2001:DB8::1]"))
        assertEquals("[::1]:8080", dev.ujhhgtg.via.common.IpAddress.normalizeSiteKeyInput("http://[::1]:8080/admin"))
        assertEquals("192.168.1.1:8080", dev.ujhhgtg.via.common.IpAddress.normalizeSiteKeyInput("http://192.168.1.1:8080/"))
    }

    @Test
    fun userScriptResolvesResourcesOnIpv6ZoneIdUrls() {
        val source = """
            // ==UserScript==
            // @name Test IPv6 Script
            // @namespace test
            // @require ./lib.js
            // @resource css ./style.css
            // ==/UserScript==
            console.log('ok');
        """.trimIndent()
        val parsedEncoded = UserScript.parse(source, "http://[fe80::1%25wlan0]:8080/scripts/test.user.js")
        assertNotNull(parsedEncoded)
        assertEquals(listOf("http://[fe80::1%25wlan0]:8080/scripts/lib.js"), parsedEncoded!!.requires)
        assertEquals("http://[fe80::1%25wlan0]:8080/scripts/style.css", parsedEncoded.resources["css"])

        // Unencoded zone ID (as decoded by Android Uri) must also resolve instead of dropping @require/@resource.
        val parsedRaw = UserScript.parse(source, "http://[fe80::1%wlan0]:8080/scripts/test.user.js")
        assertNotNull(parsedRaw)
        assertEquals(listOf("http://[fe80::1%25wlan0]:8080/scripts/lib.js"), parsedRaw!!.requires)
        assertEquals("http://[fe80::1%25wlan0]:8080/scripts/style.css", parsedRaw.resources["css"])
    }

    @Test
    fun webDavClientTrustsSelfSignedTlsAndFollowsCanonicalSameOriginRedirectsOverIpv6() = runBlocking {
        // 1. Self-signed TLS handshake over IPv6 loopback (both compressed [::1] and expanded [0:0:0:0:0:0:0:1]).
        val keystoreFile = File.createTempFile("via-ipv6-test-", ".p12")
        keystoreFile.delete()
        try {
            val gen = ProcessBuilder(
                "keytool", "-genkeypair", "-alias", "test",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "1",
                "-dname", "CN=localhost",
                "-storetype", "PKCS12",
                "-keystore", keystoreFile.absolutePath,
                "-storepass", "changeit",
                "-keypass", "changeit",
            ).redirectErrorStream(true).start()
            assertEquals("keytool failed: ${gen.inputStream.bufferedReader().readText()}", 0, gen.waitFor())

            val keyStore = KeyStore.getInstance("PKCS12").apply {
                keystoreFile.inputStream().use { load(it, "changeit".toCharArray()) }
            }
            val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
                init(keyStore, "changeit".toCharArray())
            }
            val sslContext = SSLContext.getInstance("TLS").apply { init(kmf.keyManagers, null, null) }
            val tlsServer = sslContext.serverSocketFactory
                .createServerSocket(0, 8, InetAddress.getByName("::1")) as SSLServerSocket
            val tlsPort = tlsServer.localPort
            val tlsThread = Thread {
                repeat(2) {
                    runCatching {
                        tlsServer.accept().use { socket ->
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                            }
                            socket.getOutputStream().write(
                                "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                    .toByteArray(StandardCharsets.US_ASCII),
                            )
                            socket.getOutputStream().flush()
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            try {
                WebDavClient(
                    SyncConfiguration("t1", "https://[::1]:$tlsPort/dav/", "u", "p", trustSelfSigned = true),
                ).use { client ->
                    assertTrue(client.exists("probe"))
                }
                WebDavClient(
                    SyncConfiguration("t2", "https://[0:0:0:0:0:0:0:1]:$tlsPort/dav/", "u", "p", trustSelfSigned = true),
                ).use { client ->
                    assertTrue(client.exists("probe"))
                }
            } finally {
                runCatching { tlsServer.close() }
                tlsThread.join(2000)
            }
        } finally {
            keystoreFile.delete()
        }

        // 2. Same-origin redirect across equivalent IPv6 spellings ([::1] -> [0:0:0:0:0:0:0:1]) preserves auth.
        val redirectServer = ServerSocket(0, 8, InetAddress.getByName("::1"))
        val redirectPort = redirectServer.localPort
        val secondAuth = AtomicReference<String?>(null)
        val redirectThread = Thread {
            repeat(2) { idx ->
                runCatching {
                    redirectServer.accept().use { socket ->
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
                        var authHeader: String? = null
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Authorization:", ignoreCase = true)) {
                                authHeader = line.substringAfter(':').trim()
                            }
                        }
                        if (idx == 0) {
                            socket.getOutputStream().write(
                                ("HTTP/1.1 302 Found\r\nLocation: http://[0:0:0:0:0:0:0:1]:$redirectPort/dav/final\r\n" +
                                    "Content-Length: 0\r\nConnection: close\r\n\r\n")
                                    .toByteArray(StandardCharsets.US_ASCII),
                            )
                        } else {
                            secondAuth.set(authHeader)
                            socket.getOutputStream().write(
                                "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                    .toByteArray(StandardCharsets.US_ASCII),
                            )
                        }
                        socket.getOutputStream().flush()
                    }
                }
            }
        }.apply { isDaemon = true; start() }

        try {
            WebDavClient(
                SyncConfiguration("t3", "http://[::1]:$redirectPort/dav/", "alice", "secret"),
            ).use { client ->
                assertTrue(client.exists("start"))
            }
            assertNotNull("Redirect across canonical-equal IPv6 spellings should keep Authorization", secondAuth.get())
        } finally {
            runCatching { redirectServer.close() }
            redirectThread.join(2000)
        }
    }
}

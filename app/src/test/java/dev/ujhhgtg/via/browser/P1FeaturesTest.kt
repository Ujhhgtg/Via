package dev.ujhhgtg.via.browser

import dev.ujhhgtg.via.browser.filter.FilterSubscriptionUpdater
import dev.ujhhgtg.via.common.LocalNetworkAccess
import dev.ujhhgtg.via.data.BookmarkCollection
import dev.ujhhgtg.via.data.BookmarkFolder
import dev.ujhhgtg.via.data.BookmarkItem
import dev.ujhhgtg.via.home.HomeDesign
import dev.ujhhgtg.via.home.HomeStyle
import dev.ujhhgtg.via.sync.SyncConfiguration
import dev.ujhhgtg.via.sync.WebDavClient
import dev.ujhhgtg.via.sync.WebDavErrorFormatter
import dev.ujhhgtg.via.sync.WebDavException
import dev.ujhhgtg.via.sync.WebDavFailure
import dev.ujhhgtg.via.sync.WebDavSync
import dev.ujhhgtg.via.tools.PictureMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.EOFException
import java.io.File
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

class P1FeaturesTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun webDavFailureClassifiesAll20CasesAndFatality() {
        assertEquals(WebDavFailure.UNAUTHORIZED, WebDavException.fromHttp("GET", 401, "Unauthorized").failure)
        assertTrue(WebDavException.fromHttp("GET", 401, "Unauthorized").isFatal)
        assertEquals(WebDavFailure.FORBIDDEN, WebDavException.fromHttp("GET", 403, "Forbidden").failure)
        assertFalse(WebDavException.fromHttp("GET", 403, "Forbidden").isFatal)
        assertEquals(WebDavFailure.NOT_FOUND, WebDavException.fromHttp("GET", 404, "Not Found").failure)
        assertEquals(WebDavFailure.METHOD_NOT_ALLOWED, WebDavException.fromHttp("MKCOL", 405, "Method Not Allowed").failure)
        assertEquals(WebDavFailure.PROXY_AUTH, WebDavException.fromHttp("GET", 407, "Proxy Auth").failure)
        assertTrue(WebDavException.fromHttp("GET", 407, "Proxy Auth").isFatal)
        assertEquals(WebDavFailure.TOO_LARGE, WebDavException.fromHttp("PUT", 413, "Payload Too Large").failure)
        assertEquals(WebDavFailure.LOCKED, WebDavException.fromHttp("PUT", 423, "Locked").failure)
        assertEquals(WebDavFailure.RATE_LIMITED, WebDavException.fromHttp("GET", 429, "Too Many Requests").failure)
        assertTrue(WebDavException.fromHttp("GET", 429, "Too Many Requests").isFatal)
        assertEquals(WebDavFailure.UNAVAILABLE, WebDavException.fromHttp("GET", 503, "Service Unavailable").failure)
        assertTrue(WebDavException.fromHttp("GET", 503, "Service Unavailable").isFatal)
        assertEquals(WebDavFailure.NO_SPACE, WebDavException.fromHttp("PUT", 507, "Insufficient Storage").failure)

        assertEquals(WebDavFailure.CERTIFICATE, WebDavException.fromIo("GET", SSLPeerUnverifiedException("mismatch")).failure)
        assertEquals(
            WebDavFailure.CERTIFICATE,
            WebDavException.fromIo("GET", SSLHandshakeException("bad").apply { initCause(CertificateException("untrusted")) }).failure,
        )
        assertEquals(WebDavFailure.TLS, WebDavException.fromIo("GET", SSLException("handshake")).failure)
        assertEquals(WebDavFailure.UNKNOWN_HOST, WebDavException.fromIo("GET", UnknownHostException("nx")).failure)
        assertEquals(WebDavFailure.CONNECTION, WebDavException.fromIo("GET", ConnectException("refused")).failure)
        assertEquals(WebDavFailure.NO_ROUTE, WebDavException.fromIo("GET", NoRouteToHostException("no route")).failure)
        assertEquals(WebDavFailure.TIMEOUT, WebDavException.fromIo("GET", SocketTimeoutException("timeout")).failure)
        assertEquals(WebDavFailure.SOCKET, WebDavException.fromIo("GET", SocketException("reset")).failure)
        assertEquals(WebDavFailure.EOF, WebDavException.fromIo("GET", EOFException("eof")).failure)

        assertEquals(WebDavFailure.REQUEST, WebDavException.fromHttp("PUT", 500, "Internal Server Error").failure)
        assertEquals(WebDavFailure.SYNC, WebDavException("Invalid WebDAV base URL").failure)

        val detail = WebDavErrorFormatter.detailSummary(
            WebDavException.fromHttp("PUT", 500, "Internal Server Error"),
            dev.ujhhgtg.via.R.string.webdav_error_request,
        )
        assertEquals("PUT, HTTP 500 Internal Server Error", detail)
    }

    @Test
    fun webDavClientStrongEtagAndDateParsingAndXxeSafety() {
        val standard = WebDavClient(SyncConfiguration("abcd", "https://dav.example.com/dav/", "u", "p"))
        assertEquals("\"abc-123\"", standard.strongEtag("\"abc-123\""))
        assertNull(standard.strongEtag("W/\"abc-123\""))
        assertNull(standard.strongEtag("unquoted123"))

        val jianguoyun = WebDavClient(SyncConfiguration("abcd", "https://dav.jianguoyun.com/dav/", "u", "p"))
        assertEquals("abc_123+==", jianguoyun.strongEtag("abc_123+=="))
        assertNull(jianguoyun.strongEtag("W/abc123"))

        assertNotNull(WebDavClient.parseDate("Wed, 21 Oct 2015 07:28:00 GMT"))
        assertNotNull(WebDavClient.parseDate("2026-04-01T12:34:56Z"))
        assertNotNull(WebDavClient.parseDate("2026-04-01T12:34:56.123456Z"))
        assertNotNull(WebDavClient.parseDate("2026-04-01T12:34:56+08:00"))
        assertNull(WebDavClient.parseDate("not-a-date"))

        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/dav/Via/bookmarks.html</D:href>
                <D:propstat><D:prop>
                  <D:getlastmodified>Wed, 21 Oct 2015 07:28:00 GMT</D:getlastmodified>
                  <D:getetag>"v1"</D:getetag>
                </D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent().toByteArray()
        val resources = WebDavClient.parseResources(xml, "https://dav.example.com/dav/")
        assertEquals(1, resources.size)
        assertEquals("Via/bookmarks.html", resources[0].path)
        assertEquals("\"v1\"", resources[0].etag)
        assertTrue(resources[0].modified > 0L)
    }

    @Test
    fun bookmarkCollectionDigestIgnoresSyntheticUuidsAndDetectsContentChange() {
        val a = BookmarkCollection(
            folders = listOf(BookmarkFolder("f1", "Work", "", 1, 100, 100)),
            items = listOf(BookmarkItem("b1", "https://example.com", "Example", "f1", 1, 100, 100)),
        )
        val b = BookmarkCollection(
            folders = listOf(BookmarkFolder("different-f", "Work", "", 2, 200, 200)),
            items = listOf(BookmarkItem("different-b", "https://example.com", "Example", "different-f", 5, 200, 200)),
        )
        val c = BookmarkCollection(
            folders = listOf(BookmarkFolder("f1", "Work", "", 1, 100, 100)),
            items = listOf(BookmarkItem("b1", "https://example.org", "Example", "f1", 1, 100, 100)),
        )
        assertEquals(WebDavSync.bookmarkCollectionDigest(a), WebDavSync.bookmarkCollectionDigest(b))
        assertNotEquals(WebDavSync.bookmarkCollectionDigest(a), WebDavSync.bookmarkCollectionDigest(c))
    }

    @Test
    fun filterSubscriptionAtomicValidationAndUnchangedDetection() {
        val target = File(tempFolder.root, "list.txt")
        val htmlError = "<!DOCTYPE html><html><body>502 Bad Gateway</body></html>".toByteArray()
        assertEquals(
            FilterSubscriptionUpdater.DownloadResult.FAILED,
            FilterSubscriptionUpdater.writeValidatedAtomically(htmlError, htmlError.size.toLong(), target),
        )
        assertFalse(target.exists())

        val commentsOnly = "! Title: Empty List\n! No rules here\n".toByteArray()
        assertEquals(
            FilterSubscriptionUpdater.DownloadResult.FAILED,
            FilterSubscriptionUpdater.writeValidatedAtomically(commentsOnly, commentsOnly.size.toLong(), target),
        )

        val validV1 = "! Title: Test\n||ads.example.com^\n".toByteArray()
        // Mismatched content-length must fail without writing target.
        assertEquals(
            FilterSubscriptionUpdater.DownloadResult.FAILED,
            FilterSubscriptionUpdater.writeValidatedAtomically(validV1, validV1.size.toLong() + 10, target),
        )
        assertFalse(target.exists())

        // First valid write -> CHANGED
        assertEquals(
            FilterSubscriptionUpdater.DownloadResult.CHANGED,
            FilterSubscriptionUpdater.writeValidatedAtomically(validV1, validV1.size.toLong(), target),
        )
        assertEquals(String(validV1), target.readText())

        // Identical write -> UNCHANGED
        assertEquals(
            FilterSubscriptionUpdater.DownloadResult.UNCHANGED,
            FilterSubscriptionUpdater.writeValidatedAtomically(validV1, validV1.size.toLong(), target),
        )

        // Modified valid write -> CHANGED, and no leftover .tmp files
        val validV2 = "! Title: Test\n||ads.example.com^\n||tracker.example.com^\n".toByteArray()
        assertEquals(
            FilterSubscriptionUpdater.DownloadResult.CHANGED,
            FilterSubscriptionUpdater.writeValidatedAtomically(validV2, validV2.size.toLong(), target),
        )
        assertEquals(String(validV2), target.readText())
        assertTrue(tempFolder.root.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    }

    @Test
    fun pictureModeUsesViewerJs1152WithSriAndLazyLoad() {
        val script = PictureMode.buildScript("Picture <mode>", "No images")
        assertTrue(script.contains("viewerjs@1.15.2/dist/viewer.min."))
        assertTrue(script.contains("sha384-BSBuKICRQ2XNfYlPRYkFjFP6NUWgmM8f2CtD4N71dVMc2o1OE0vyD3Aqsy7fuB4j"))
        assertTrue(script.contains("sha384-59EfRojZgdfp9RBZ6XG8oNLPZrUi/M5VSZOJRMiVzE3Nace4pbWfz8qwpCDRgl3o"))
        assertTrue(script.contains("image.currentSrc || image.src"))
        assertTrue(script.contains("fetchpriority='high'"))
        assertTrue(script.contains("loading='lazy'"))
        assertTrue(script.contains("Picture &lt;mode&gt;"))
    }

    @Test
    fun homeStyleEmitsCssGridAndFadeInTransition() {
        val withSearch = HomeDesign(
            logoBits = 0, favoriteBits = 0, searchBits = 0, customBits = 0, backgroundBits = 0,
            accentColor = -1, backgroundPath = null, dark = false, backgroundDimmingDisabled = false,
            rtl = false, extraCss = "",
        )
        val cssWithSearch = HomeStyle.css(withSearch)
        assertTrue(cssWithSearch.contains("@supports (display: grid)"))
        assertTrue(cssWithSearch.contains("display:grid;grid-template-columns:repeat(auto-fill,"))
        assertTrue(cssWithSearch.contains("justify-content:space-between;column-gap:18px;width:auto;"))
        assertTrue(cssWithSearch.contains("overscroll-behavior-y:none;"))

        // Disable search bar bit (searchEnabled == false) and verify opacity fade-in transition.
        val withoutSearch = HomeDesign(
            logoBits = 0, favoriteBits = 0, searchBits = 0, customBits = 2, backgroundBits = 0,
            accentColor = -1, backgroundPath = null, dark = false, backgroundDimmingDisabled = false,
            rtl = false, extraCss = "",
        )
        assertFalse(withoutSearch.searchEnabled)
        val cssNoSearch = HomeStyle.css(withoutSearch)
        assertTrue(cssNoSearch.contains("#content{top:18px;transition:opacity .14s;}"))
    }

    @Test
    fun localNetworkDetectionCoversMdnsAndPrivateIpv4AndIpv6Ranges() {
        // .local mDNS
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://printer.local/status"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("https://my-nas.local.:8443/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://.local/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://localhost:8080/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://sub.localhost/"))

        // Single-label intranet host
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://router/"))

        // RFC 1918 & link-local IPv4
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://10.0.0.1/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://172.16.0.1/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://172.31.255.254/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://192.168.1.1:8080/dav/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://169.254.169.254/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://172.15.0.1/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://172.32.0.1/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://127.0.0.1:8080/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("https://8.8.8.8/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://010.0.0.1/"))

        // IPv6 ULA, link-local, and IPv4-mapped
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[fc00::1]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("https://[fd12:3456:789a::1]:8443/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[fe80::1%25wlan0]/"))
        assertTrue(LocalNetworkAccess.isLocalNetworkUrl("http://[::ffff:192.168.1.2]/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("http://[::1]:8080/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("https://[2001:db8::1]/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("https://example.com/"))
        assertFalse(LocalNetworkAccess.isLocalNetworkUrl("file:///sdcard/index.html"))

        // UrlResolver facade
        assertTrue(UrlResolver.isLocalNetworkUrl("http://homeassistant.local:8123/"))
        assertFalse(UrlResolver.isLocalNetworkUrl("https://github.com/"))
    }
}

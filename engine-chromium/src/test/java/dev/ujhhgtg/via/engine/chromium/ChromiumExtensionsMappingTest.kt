package dev.ujhhgtg.via.engine.chromium

import dev.ujhhgtg.chromium.ChromiumExtensionInfo
import dev.ujhhgtg.via.engine.DisabledReason
import dev.ujhhgtg.via.engine.ExtensionInstallError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChromiumExtensionsMappingTest {
    @Test
    fun mapsExtensionMetadataAndErrors() {
        val raw = ChromiumExtensionInfo(
            id = "cjpalhdlnbpafiamejdnhcphjbkeiagm",
            name = "uBlock Origin",
            version = "1.62.0",
            description = "Efficient wide-spectrum content blocker",
            homepageUrl = "https://github.com/gorhill/uBlock",
            storeUrl = "https://chromewebstore.google.com/detail/cjpalhdlnbpafiamejdnhcphjbkeiagm",
            optionsUrl = "chrome-extension://cjpalhdlnbpafiamejdnhcphjbkeiagm/dashboard.html",
            optionsInTab = true,
            userEnabled = true,
            enabled = true,
            disabledReason = null,
            permissions = listOf("storage", "webRequest", "webRequestBlocking"),
            origins = listOf("<all_urls>"),
            optionalPermissions = listOf("privacy"),
            grantedOptionalPermissions = emptyList(),
            optionalOrigins = emptyList(),
            grantedOptionalOrigins = emptyList(),
        )
        val mapped = ChromiumExtensions.mapInfo(raw)
        assertEquals("uBlock Origin", mapped.name)
        assertEquals("https://chromewebstore.google.com/detail/cjpalhdlnbpafiamejdnhcphjbkeiagm", mapped.storeUrl)
        assertNull(mapped.disabledReason)
        assertTrue(mapped.enabled)

        assertEquals(DisabledReason.BLOCKLISTED, ChromiumExtensions.mapInfo(raw.copy(disabledReason = "BLOCKLISTED")).disabledReason)
        assertEquals(DisabledReason.INCOMPATIBLE, ChromiumExtensions.mapInfo(raw.copy(disabledReason = "INCOMPATIBLE")).disabledReason)

        assertEquals(ExtensionInstallError.Kind.CORRUPT, ChromiumExtensions.mapErrorKind("CORRUPT"))
        assertEquals(ExtensionInstallError.Kind.CANCELED, ChromiumExtensions.mapErrorKind("CANCELED"))
        assertEquals(ExtensionInstallError.Kind.UNSIGNED, ChromiumExtensions.mapErrorKind("UNSIGNED"))
        assertEquals(ExtensionInstallError.Kind.BLOCKLISTED, ChromiumExtensions.mapErrorKind("BLOCKLISTED"))
        assertEquals(ExtensionInstallError.Kind.OTHER, ChromiumExtensions.mapErrorKind(null))
    }

    @Test
    fun installPathsAreLocalAndDecodedExactlyOnce() {
        assertEquals("/data/cache/my x+y%20.crx",
            ChromiumExtensions.resolveFilePath("file:///data/cache/my%20x+y%2520.crx"))
        assertEquals("/tmp/test.zip", ChromiumExtensions.resolveFilePath("file:/tmp/test.zip"))
        assertEquals("/tmp/test.zip", ChromiumExtensions.resolveFilePath("/tmp/test.zip"))
        assertNull(ChromiumExtensions.resolveFilePath("content://downloads/42"))
        assertNull(ChromiumExtensions.resolveFilePath("https://example.com/some.crx"))
        assertNull(ChromiumExtensions.resolveFilePath("file://server/share/tool.zip"))
        assertNull(ChromiumExtensions.resolveFilePath(""))
    }

    @Test
    fun storeInfoAdvertisesChromeWebStoreAndCrxZip() {
        val info = ChromiumExtensions.storeInfo
        assertEquals("https://chromewebstore.google.com/", info.storeUrl)
        assertEquals("application/x-chrome-extension", info.primaryMimeType)
        assertTrue(".crx" in info.packageExtensions)
        assertTrue(".zip" in info.packageExtensions)
    }
}

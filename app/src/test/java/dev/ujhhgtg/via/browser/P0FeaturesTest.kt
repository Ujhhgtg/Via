package dev.ujhhgtg.via.browser

import dev.ujhhgtg.via.browser.script.GmApiSource
import dev.ujhhgtg.via.downloads.BlobDownloadTransfer
import dev.ujhhgtg.via.video.FullscreenVideoController
import dev.ujhhgtg.via.video.VideoScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class P0FeaturesTest {
    @Test
    fun gmApiUsesSafeWindowCallbacksAndCleanup() {
        val api = GmApiSource.scriptApi("script-1", "sec-123", 256 or 128 or 64)
        assertTrue(api.contains("var unsafeWindow = window;"))
        assertTrue(api.contains("document.head || document.documentElement"))
        assertTrue(api.contains("Object.defineProperty(window, k,"))
        assertFalse(api.contains("unsafeWindow[identifier+"))

        val delivered = GmApiSource.deliverCallbacks(
            strArr = arrayOf("cb_load"),
            str = "\"{\\\"readyState\\\":4}\"",
            cleanupNames = arrayOf("cb_load", "cb_err"),
        )
        assertNotNull(delivered)
        assertTrue(delivered!!.contains("window[\"cb_load\"](obj)"))
        assertTrue(delivered.contains("delete window[\"cb_load\"]"))
        assertTrue(delivered.contains("delete window[\"cb_err\"]"))
    }

    @Test
    fun blobTransferScriptContainsChunkedSlicingAndPagehideAbort() {
        val script = BlobDownloadTransfer.buildTransferScript("sec", "blob:https://example.com/1", "tx-1")
        assertTrue(script.contains("blob.slice("))
        assertTrue(script.contains("65536"))
        assertTrue(script.contains("pagehide"))
        assertTrue(script.contains("blobDownload"))
    }

    @Test
    fun videoScriptsSupportVisibilityAwareLookupAndHoldSpeed() {
        val meta = VideoScripts.metadata()
        assertTrue(meta.contains("visibleArea"))
        assertTrue(meta.contains("bestVideo"))
        assertTrue(meta.contains("videoFullscreenType"))

        val hold = VideoScripts.holdPlaybackRate(2.0f)
        assertTrue(hold.contains("__VIA_HELD_VIDEO"))
        assertTrue(hold.contains("2.0"))

        val parsed = FullscreenVideoController.parseMetadata("\"120.5,1.25,1920,1080,1\"")
        assertNotNull(parsed)
        assertEquals(120.5f, parsed!!.duration, 0.01f)
        assertEquals(1.25f, parsed.rate, 0.01f)
        assertEquals(1920, parsed.width)
        assertEquals(1080, parsed.height)
    }
}

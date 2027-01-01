package dev.ujhhgtg.via.browser

import android.graphics.Bitmap
import android.net.http.SslCertificate
import android.os.Bundle
import android.print.PrintDocumentAdapter
import android.view.View
import dev.ujhhgtg.via.engine.ContextMenuHandler
import dev.ujhhgtg.via.engine.EngineConfig
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.PageBridge
import dev.ujhhgtg.via.engine.PageSettings
import dev.ujhhgtg.via.engine.ScriptChannel
import dev.ujhhgtg.via.engine.SelectionAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserTabTest {
    private class FakePage(
        override var url: String? = null,
        override var title: String? = null,
        override var progress: Int = 100,
    ) : EnginePage {
        override val view: View get() = throw UnsupportedOperationException()
        override val favicon: Bitmap? = null
        override val certificate: SslCertificate? = null
        override val userAgent: String? = null
        override val javaScriptEnabled: Boolean = true
        override var isDestroyed: Boolean = false
        override fun configure(config: EngineConfig) = Unit
        override fun apply(settings: PageSettings) = Unit
        override fun setDarkening(enabled: Boolean) = Unit
        override fun installBridges(via: PageBridge, scripts: ScriptChannel?) = Unit
        override fun load(url: String, headers: Map<String, String>) = Unit
        override fun reload() = Unit
        override fun stopLoading() = Unit
        override val canGoBack: Boolean = false
        override val canGoForward: Boolean = false
        override fun goBack() = Unit
        override fun goForward() = Unit
        override val scrollX: Int = 0
        override val scrollY: Int = 0
        override fun scrollTo(x: Int, y: Int) = Unit
        override fun saveState(out: Bundle): Boolean = false
        override fun restoreState(state: Bundle): String? = null
        override fun destroy() { isDestroyed = true }
        override fun evaluate(script: String, callback: ((String) -> Unit)?) = Unit
        override fun find(query: String, listener: ((Int, Int, Boolean) -> Unit)?) = Unit
        override fun findNext(forward: Boolean) = Unit
        override fun pageUp(toEdge: Boolean) = Unit
        override fun pageDown(toEdge: Boolean) = Unit
        override fun setTextZoom(percent: Int) = Unit
        override fun sampleTopLeftPixel(callback: (Int) -> Unit) = callback(0)
        override val edgeGestureReady: Boolean = false
        override fun canScrollHorizontally(direction: Int): Boolean = false
        override fun setSelectionActions(actions: List<SelectionAction>, onClick: ((Int, String) -> Unit)?) = Unit
        override fun finishSelection() = Unit
        override fun setContextMenuHandler(handler: ContextMenuHandler?) = Unit
        override fun pause() = Unit
        override fun resume() = Unit
        override fun createPrintAdapter(title: String): PrintDocumentAdapter? = null
        override fun saveArchive(path: String, callback: (String?) -> Unit) = callback(null)
    }

    @Test fun uncommittedPageFallsBackToRequestedUrl() {
        val page = FakePage(url = null)
        val tab = BrowserTab(1L, page, requestedUrl = "https://example.com/path")
        assertEquals("https://example.com/path", tab.url)
    }

    @Test fun committedInternalDocumentMapsBackToLogicalUrl() {
        val homeFile = "file:///data/user/0/dev.ujhhgtg.via/files/homepage2.html"
        val page = FakePage(url = homeFile)
        val tab = BrowserTab(1L, page, requestedUrl = UrlResolver.HOME).apply {
            internalDocumentUrl = homeFile
        }
        assertEquals(UrlResolver.HOME, tab.url)
        assertEquals(UrlResolver.HOME, tab.displayUrl(homeFile))
    }

    @Test fun navigatingAwayFromInternalDocumentClearsInternalMapping() {
        val homeFile = "file:///data/user/0/dev.ujhhgtg.via/files/homepage2.html"
        val page = FakePage(url = homeFile)
        val tab = BrowserTab(1L, page, requestedUrl = UrlResolver.HOME).apply {
            internalDocumentUrl = homeFile
        }
        tab.update(url = "https://example.com", title = "Example")
        assertNull(tab.internalDocumentUrl)
        assertEquals("https://example.com", tab.requestedUrl)
        assertEquals("Example", tab.title)
    }

    @Test fun updatingWithSameInternalDocumentPreservesLogicalUrl() {
        val homeFile = "file:///data/user/0/dev.ujhhgtg.via/files/homepage2.html"
        val page = FakePage(url = homeFile)
        val tab = BrowserTab(1L, page, requestedUrl = UrlResolver.HOME).apply {
            internalDocumentUrl = homeFile
        }
        tab.update(url = homeFile, title = "Home")
        assertEquals(homeFile, tab.internalDocumentUrl)
        assertEquals(UrlResolver.HOME, tab.requestedUrl)
        assertEquals(UrlResolver.HOME, tab.url)
    }

    @Test fun closingSelectedTabSelectsPreviousOrNextFallback() {
        // [10, 20, 30] closing middle (20 at index 1) -> previous (10)
        assertEquals(10L, TabController.nextSelectedTabIdAfterClose(listOf(10L, 30L), closedIndex = 1))
        // [10, 20, 30] closing last (30 at index 2) -> previous (20)
        assertEquals(20L, TabController.nextSelectedTabIdAfterClose(listOf(10L, 20L), closedIndex = 2))
        // [10, 20, 30] closing first (10 at index 0) -> next (20)
        assertEquals(20L, TabController.nextSelectedTabIdAfterClose(listOf(20L, 30L), closedIndex = 0))
        // [10] closing only tab -> none
        assertNull(TabController.nextSelectedTabIdAfterClose(emptyList(), closedIndex = 0))
    }
}

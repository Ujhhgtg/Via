package dev.ujhhgtg.via.engine.chromium

import dev.ujhhgtg.chromium.ChromiumRequestInterceptor
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor.Decision
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor.Request
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor.ResourceType
import dev.ujhhgtg.via.engine.InterceptDecision
import dev.ujhhgtg.via.engine.ResourceRequest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class ChromiumInterceptionTest {
    @get:Rule val directory = TemporaryFolder()

    private fun request(path: String, type: ResourceType = ResourceType.DOCUMENT): Request =
        Request("file://${directory.root.path}/$path", type == ResourceType.DOCUMENT, emptyMap(), type)

    @Test
    fun servesGeneratedPagesAtOriginalUrlsAndReadsUpdates() {
        val pages = ChromiumLocalPages(directory.root)
        for (name in listOf("homepage2.html", "bookmarks.html", "folder.html", "history.html", "catalog.html",
            "log.html", "res.html", "save.html", "blank.html", "about.html", "images.html", "css-insets-test.html")) {
            val file = directory.newFile(name)
            file.writeText("首页 $name")
            val page = pages.onRequest(request("$name?folder=%E4%B8%AD#top")) as Decision.Serve
            assertEquals("text/html; charset=utf-8", page.mimeType)
            assertEquals("首页 $name", page.open().bufferedReader().use { it.readText() })
            file.writeText("updated")
            val reloaded = pages.onRequest(request(name)) as Decision.Serve
            assertEquals("updated", reloaded.open().bufferedReader().use { it.readText() })
        }
    }

    @Test
    fun servesHomeStylesAndIconsOnlyAsTheirExpectedResourceTypes() {
        val pages = ChromiumLocalPages(directory.root)
        directory.newFile("homepage.css").writeText("body { margin: 0 }")
        val icons = directory.newFolder("icon")
        File(icons, "例子.com.png").writeBytes(byteArrayOf(0, 1, 2))
        val css = pages.onRequest(request("homepage.css", ResourceType.STYLESHEET)) as Decision.Serve
        assertEquals("text/css; charset=utf-8", css.mimeType)
        val icon = pages.onRequest(request("icon/%E4%BE%8B%E5%AD%90.com.png", ResourceType.IMAGE)) as Decision.Serve
        assertEquals("image/png", icon.mimeType)
        assertArrayEquals(byteArrayOf(0, 1, 2), icon.open().use { it.readBytes() })
        assertEquals(Decision.Allow, pages.onRequest(request("homepage.css", ResourceType.SCRIPT)))
    }

    @Test
    fun leavesOtherFilesAndSubframesToChromium() {
        val pages = ChromiumLocalPages(directory.root)
        val other = directory.newFile("other.html")
        val home = directory.newFile("homepage2.html")
        directory.newFile("private.png")
        val icons = directory.newFolder("icon")
        Files.createSymbolicLink(File(icons, "alias.png").toPath(), other.toPath())
        Files.createSymbolicLink(File(directory.root, "bookmarks.html").toPath(), other.toPath())
        for (name in listOf(other.name, "bookmarks.html", "missing.html", "../homepage2.html")) {
            assertEquals(Decision.Allow, pages.onRequest(request(name)))
        }
        for (name in listOf("icon/alias.png", "icon/../private.png", "icon/..%2Fprivate.png")) {
            assertEquals(Decision.Allow, pages.onRequest(request(name, ResourceType.IMAGE)))
        }
        assertEquals(Decision.Allow, pages.onRequest(request(home.name, ResourceType.SUBDOCUMENT)))
        assertEquals(Decision.Allow, pages.onRequest(request(home.name, ResourceType.XHR)))
        assertEquals(Decision.Allow, pages.onRequest(request(home.name).copy(url = "https://example.org/homepage2.html")))
    }

    @Test
    fun mapsRequestTypesAndDecisionsFaithfully() {
        val req = ChromiumRequestInterceptor.Request(
            url = "https://example.com/app.js",
            isMainFrame = false,
            headers = mapOf("Accept" to "*/*"),
            type = ChromiumRequestInterceptor.ResourceType.SCRIPT,
        )
        val mapped = ChromiumInterception.toResourceRequest(req)
        assertEquals("https://example.com/app.js", mapped.url)
        assertEquals(false, mapped.isMainFrame)
        assertEquals(ResourceRequest.Type.SCRIPT, mapped.type)

        assertTrue(ChromiumInterception.toDecision(InterceptDecision.Allow) is ChromiumRequestInterceptor.Decision.Allow)
        assertTrue(ChromiumInterception.toDecision(InterceptDecision.BlockEmpty) is ChromiumRequestInterceptor.Decision.BlockEmpty)
        assertTrue(ChromiumInterception.toDecision(InterceptDecision.BlockImage) is ChromiumRequestInterceptor.Decision.BlockImage)

        val served = ChromiumInterception.toDecision(
            InterceptDecision.Serve("text/html", mapOf("X-Test" to "1")) { ByteArrayInputStream("hi".toByteArray()) },
        ) as ChromiumRequestInterceptor.Decision.Serve
        assertEquals("text/html", served.mimeType)
        assertEquals("1", served.headers["X-Test"])
        assertEquals("hi", served.open().readBytes().toString(Charsets.UTF_8))
    }
}

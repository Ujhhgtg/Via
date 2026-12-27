package dev.ujhhgtg.via.browser

import android.content.Context
import dev.ujhhgtg.via.browser.filter.FilterEngine
import dev.ujhhgtg.via.browser.script.ScriptManager
import dev.ujhhgtg.via.browser.script.ScriptRunAt
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SiteConfiguration
import dev.ujhhgtg.via.data.settings.SitePermissionMode
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.engine.EnginePage

/**
 * c8.s6.L/va and i6.s/r: decides what each document phase injects. Engine-neutral: a backend
 * announces phases (WebView via bootstrap.js and action 101) and this class runs the scripts.
 */
internal class DocumentInjection(
    context: Context,
    private val preferences: BrowserPreferences,
    private val siteConfiguration: (String) -> SiteConfiguration?,
    private val filterEngine: FilterEngine?,
    private val scripts: ScriptManager?,
    private val secret: String,
    private val onReaderCheckRequested: () -> Unit,
) {
    private val documentScripts = DocumentScripts(context)
    private val documentReader by lazy { dev.ujhhgtg.via.reader.ReaderMode(context) }

    /** The phase announcer; [viewId] identifies the page in its action-101 messages. */
    fun installCoordinator(page: EnginePage, viewId: Int, startedUrl: String? = null) {
        if (page.preloadsDocumentScripts || page.isDestroyed) return
        val url = startedUrl?.takeIf(String::isNotEmpty) ?: page.url ?: return
        if (!page.javaScriptEnabled || url.isEmpty() || url.startsWith("file://", true)) return
        page.evaluate(documentScripts.bootstrap(secret, viewId))
    }

    /** runAt = 1 (head), 2 (DOMContentLoaded), 4 (load). */
    fun inject(page: EnginePage, runAt: Int, fallbackUrl: String? = null): Boolean {
        if (page.isDestroyed || !page.javaScriptEnabled) return false
        val url = page.url?.takeIf(String::isNotEmpty) ?: fallbackUrl?.takeIf(String::isNotEmpty) ?: return false
        if (url.startsWith("file://", true)) return false
        if (!page.preloadsDocumentScripts) sources(url, runAt).forEach { page.evaluate(it) }
        if (runAt == 4) onReaderCheckRequested()
        if (runAt == 2) documentReader.prepare(page) { prepared -> if (prepared) onReaderCheckRequested() }
        return true
    }

    fun sources(url: String, runAt: Int, includeStartScripts: Boolean = true, inlineResources: Boolean = false): List<String> = buildList {
        if (url.startsWith("file://", true)) return@buildList
        val host = DocumentPolicy.host(url)
        if (host.isEmpty()) return@buildList
        val enabled = preferences.scriptsEnabled
        if (runAt == 4) {
            add(documentScripts.marker(secret))
            if (enabled) addAll(scripts?.phaseSources(url, ScriptRunAt.IDLE).orEmpty())
            return@buildList
        }
        if (runAt == 1) {
            val site = siteConfiguration(DocumentPolicy.authority(url))?.takeIf { it.isEnabled }
            val flags = preferences.webFlags
            val source = StringBuilder()
            val blocking = site?.adBlocking(flags) ?: (flags and WebFlags.AD_BLOCKING != 0L)
            if (blocking && UrlResolver.isHttpUrl(url)) {
                if (!inlineResources) source.append(documentScripts.blockerLink(host))
                val css = documentScripts.blockerStyle(filterEngine?.cosmeticCss(url))
                if (css.isNotEmpty()) add(css)
            }
            val desktop = site?.desktopMode(flags) ?: (flags and WebFlags.DESKTOP_MODE != 0L)
            if (host != "music.163.com" && host != "taobao.com" && desktop) source.append(documentScripts.desktopViewport())
            else if (flags and WebFlags.FORCE_ZOOM != 0L) source.append(documentScripts.source("viewport-unlock"))
            val clipboard = site?.clipboardMode?.takeIf { it != SitePermissionMode.DEFAULT } ?: when {
                flags and WebFlags.CLIPBOARD_ASK != 0L -> SitePermissionMode.ASK
                flags and WebFlags.CLIPBOARD_BLOCK != 0L -> SitePermissionMode.BLOCK
                else -> SitePermissionMode.ALLOW
            }
            source.append(documentScripts.clipboard(clipboard))
            source.append(documentScripts.downloadLinks(secret))
            source.append(documentScripts.source("blob-cache"))
            source.append(documentScripts.source("print"))
            source.append(documentScripts.source("notification"))
            if (flags and WebFlags.VIBRATE == 0L) source.append(documentScripts.source("vibration"))
            val font = preferences.uiFont
            if (font.isNotEmpty()) {
                if (inlineResources) {
                    val file = java.io.File(preferences.fontDirectory, font)
                    if (file.isFile) {
                        val mime = dev.ujhhgtg.via.downloads.DownloadMimeTypes.mime(file.extension, "font/ttf") ?: "font/ttf"
                        val data = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
                        source.append(documentScripts.fontUri("data:$mime;base64,$data"))
                    }
                } else source.append(documentScripts.font(font))
            }
            if (source.isNotEmpty()) add(source.toString())
            if (enabled && includeStartScripts) addAll(scripts?.phaseSources(url, ScriptRunAt.START).orEmpty())
            return@buildList
        }
        if (enabled) addAll(scripts?.phaseSources(url, ScriptRunAt.END).orEmpty())
    }
}

package dev.ujhhgtg.via.engine.chromium

import dev.ujhhgtg.chromium.ChromiumRequestInterceptor
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor.Decision
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor.Request
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor.ResourceType
import dev.ujhhgtg.via.engine.GeneratedPages
import dev.ujhhgtg.via.engine.InterceptDecision
import dev.ujhhgtg.via.engine.ResourceRequest
import java.io.File
import java.net.URI

// Chrome's Android file loader excludes app-private storage. Serve Via's generated
// documents at their original URLs so history, relative links and the bridge agree.
internal class ChromiumLocalPages(private val filesDir: File) : ChromiumRequestInterceptor {
    private val prefix = "file://${filesDir.path}/"

    override fun onRequest(request: Request): Decision {
        val url = request.url
        if (!url.startsWith(prefix)) return Decision.Allow
        val name = url.substring(prefix.length).substringBefore('?').substringBefore('#')
        val mime = when {
            request.isMainFrame && (GeneratedPages.isDocument(url, filesDir.path) || name == "css-insets-test.html") ->
                "text/html; charset=utf-8"
            request.type == ResourceType.STYLESHEET && name == "homepage.css" -> "text/css; charset=utf-8"
            request.type == ResourceType.IMAGE && name.startsWith("icon/") && name.endsWith(".png") -> "image/png"
            else -> return Decision.Allow
        }
        val root = filesDir.canonicalFile
        val file = if (mime == "image/png") {
            val icon = URI("file:///$name").path.removePrefix("/icon/")
            if ('/' in icon || '\u0000' in icon) return Decision.Allow
            File(root, "icon/$icon")
        } else File(root, name)
        if (file.canonicalFile != file || !file.isFile) return Decision.Allow
        return Decision.Serve(mime, mapOf("Cache-Control" to "no-store")) { file.inputStream() }
    }
}

/** Translates between Chromium network interception types and Via's engine-neutral contracts. */
internal object ChromiumInterception {
    fun toResourceRequest(request: ChromiumRequestInterceptor.Request): ResourceRequest = ResourceRequest(
        url = request.url,
        isMainFrame = request.isMainFrame,
        headers = request.headers,
        type = when (request.type) {
            ChromiumRequestInterceptor.ResourceType.DOCUMENT -> ResourceRequest.Type.DOCUMENT
            ChromiumRequestInterceptor.ResourceType.SUBDOCUMENT -> ResourceRequest.Type.SUBDOCUMENT
            ChromiumRequestInterceptor.ResourceType.SCRIPT -> ResourceRequest.Type.SCRIPT
            ChromiumRequestInterceptor.ResourceType.STYLESHEET -> ResourceRequest.Type.STYLESHEET
            ChromiumRequestInterceptor.ResourceType.IMAGE -> ResourceRequest.Type.IMAGE
            ChromiumRequestInterceptor.ResourceType.MEDIA -> ResourceRequest.Type.MEDIA
            ChromiumRequestInterceptor.ResourceType.FONT -> ResourceRequest.Type.FONT
            ChromiumRequestInterceptor.ResourceType.XHR -> ResourceRequest.Type.XHR
            ChromiumRequestInterceptor.ResourceType.WEBSOCKET -> ResourceRequest.Type.WEBSOCKET
            ChromiumRequestInterceptor.ResourceType.OTHER -> ResourceRequest.Type.OTHER
        },
    )

    fun toDecision(decision: InterceptDecision): ChromiumRequestInterceptor.Decision = when (decision) {
        InterceptDecision.Allow -> ChromiumRequestInterceptor.Decision.Allow
        InterceptDecision.BlockEmpty -> ChromiumRequestInterceptor.Decision.BlockEmpty
        InterceptDecision.BlockImage -> ChromiumRequestInterceptor.Decision.BlockImage
        is InterceptDecision.Serve -> ChromiumRequestInterceptor.Decision.Serve(
            mimeType = decision.mime,
            headers = decision.headers,
            open = decision.open,
        )
    }
}

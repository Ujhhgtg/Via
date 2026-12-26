package dev.ujhhgtg.via.engine.webview

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import dev.ujhhgtg.via.engine.InterceptDecision
import dev.ujhhgtg.via.engine.ResourceRequest
import java.io.ByteArrayInputStream

/** Maps WebView requests to [ResourceRequest]s and [InterceptDecision]s to WebView responses. */
internal object WebViewInterception {
    private val emptyBytes = byteArrayOf()
    private val imageBlockedBytes = android.util.Base64.decode(
        "R0lGODlhAQABAID/AMDAwAAAACH5BAEAAAAALAAAAAABAAEAAAICRAEAOw==", android.util.Base64.DEFAULT)

    fun response(decision: InterceptDecision): WebResourceResponse? = when (decision) {
        InterceptDecision.Allow -> null
        InterceptDecision.BlockEmpty -> WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(emptyBytes))
        InterceptDecision.BlockImage -> WebResourceResponse("image/gif", "UTF-8", ByteArrayInputStream(imageBlockedBytes))
        is InterceptDecision.Serve -> runCatching {
            WebResourceResponse(decision.mime, "UTF-8", decision.open()).apply {
                if (decision.headers.isNotEmpty()) responseHeaders = decision.headers
            }
        }.getOrNull()
    }

    fun resourceRequest(request: WebResourceRequest) =
        ResourceRequest(request.url.toString(), request.isForMainFrame, request.requestHeaders ?: emptyMap())
}

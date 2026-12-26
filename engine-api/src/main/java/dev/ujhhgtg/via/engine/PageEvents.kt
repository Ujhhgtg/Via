package dev.ujhhgtg.via.engine

import android.graphics.Bitmap
import java.io.InputStream

/**
 * What an [EnginePage] reports to the app. Each backend translates its own client/delegate
 * callbacks into these; Via's per-page policy lives behind this interface.
 * Calls arrive on the main thread unless noted.
 */
interface PageEvents {
    /**
     * A recordable top-level visit (not a redirect source or error page). Returns whether Via's history
     * keeps [url]; the page itself is recorded at [onPageFinished]. Main thread.
     */
    fun onVisited(url: String): Boolean = false
    /** Visited-link state for each of [urls], from Via's history. Called on a background thread. */
    fun getVisited(urls: Array<String>): BooleanArray = BooleanArray(urls.size)
    /**
     * A URL-scoped injection plan: 0 (document_start), 1 (head), 2 (DOMContentLoaded), 4 (load). Main thread.
     * Subframe documents ([mainFrame] false) receive only the userscripts that may run in frames.
     */
    fun documentScripts(url: String, mainFrame: Boolean = true): Map<Int, List<String>> = emptyMap()
    fun onDocumentPhase(phase: Int) = Unit
    fun onPageStarted(url: String)
    fun onPageFinished(url: String)
    /** Same-document or visited-history URL change (e.g. SPA pushState/replaceState/hash). */
    fun onLocationChanged(url: String) = Unit
    /** Engine renderer process crashed or was killed; return true if handled by replacing the page. */
    fun onRenderProcessGone(didCrash: Boolean): Boolean = false
    fun onProgressChanged(progress: Int)
    fun onReceivedTitle(title: String)
    fun onReceivedIcon(icon: Bitmap?)
    fun onReceivedTouchIconUrl(url: String)

    /** A navigation is about to start; true cancels it. */
    fun onNavigation(url: String, mainFrame: Boolean, isRedirect: Boolean): Boolean

    /** Decides a network request. Called on the engine's network thread. */
    fun onRequest(request: ResourceRequest): InterceptDecision
    /** Requests that only expose a URL (WebView's legacy interception path); only virtual resources are served. */
    fun onUrlRequest(url: String): InterceptDecision?

    fun onDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?, size: Long,
        body: InputStream? = null)
    fun onError(error: LoadError)
    fun onHttpAuth(request: HttpAuthRequest)
    fun onSslError(request: SslErrorRequest)
    fun onFormResubmission(request: FormResubmissionRequest)
    /** True when the dialog was handled; false lets the engine show its own. */
    fun onJsDialog(request: JsDialogRequest): Boolean
    fun onCreateWindow(request: PopupRequest)
    fun onCloseWindow()
    fun onGeolocationPrompt(request: LocationRequest)
    fun onGeolocationHidePrompt()
    /** Runtime permissions requested by an engine before its site permission callback. */
    fun onAndroidPermissions(permissions: Array<String>, complete: (Boolean) -> Unit) = complete(false)
    fun onPermissionRequest(request: MediaPermissionRequest)
    fun onPermissionRequestCanceled(request: MediaPermissionRequest)
    fun onShowFullscreen(request: FullscreenRequest)
    fun onHideFullscreen()
    /** True when the app shows a chooser and will complete [request]. */
    fun onFileChooser(request: FileChooserRequest): Boolean
}

package dev.ujhhgtg.via.engine.chromium

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslCertificate
import android.os.Bundle
import android.print.PrintDocumentAdapter
import android.view.View
import dev.ujhhgtg.chromium.ChromiumContextMenuListener
import dev.ujhhgtg.chromium.ChromiumContextTarget
import dev.ujhhgtg.chromium.ChromiumPageSettings
import dev.ujhhgtg.chromium.ChromiumRequestInterceptor
import dev.ujhhgtg.chromium.ChromiumRuntime
import dev.ujhhgtg.chromium.ChromiumScriptHost
import dev.ujhhgtg.chromium.ChromiumSelectionAction
import dev.ujhhgtg.chromium.ChromiumSession
import dev.ujhhgtg.chromium.ChromiumSessionDelegate
import dev.ujhhgtg.via.engine.ContextMenuHandler
import dev.ujhhgtg.via.engine.ContextTarget
import dev.ujhhgtg.via.engine.EngineConfig
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.FileChooserRequest
import dev.ujhhgtg.via.engine.FormResubmissionRequest
import dev.ujhhgtg.via.engine.FullscreenRequest
import dev.ujhhgtg.via.engine.GeneratedPages
import dev.ujhhgtg.via.engine.HttpAuthRequest
import dev.ujhhgtg.via.engine.InterceptDecision
import dev.ujhhgtg.via.engine.JsDialogRequest
import dev.ujhhgtg.via.engine.LoadError
import dev.ujhhgtg.via.engine.LocationRequest
import dev.ujhhgtg.via.engine.MediaPermissionRequest
import dev.ujhhgtg.via.engine.PageBridge
import dev.ujhhgtg.via.engine.PageEvents
import dev.ujhhgtg.via.engine.PageSettings
import dev.ujhhgtg.via.engine.PopupRequest
import dev.ujhhgtg.via.engine.ScriptChannel
import dev.ujhhgtg.via.engine.SelectionAction
import dev.ujhhgtg.via.engine.SslErrorRequest
import java.io.InputStream

/** [EnginePage] backed by an embedded Chromium [ChromiumSession]. */
internal class ChromiumPage(
    context: Context,
    runtime: ChromiumRuntime,
    private val events: PageEvents,
) : EnginePage {
    internal val session: ChromiumSession = runtime.createSession(context).also { created ->
        if (created.view.id == View.NO_ID) {
            created.view.id = View.generateViewId()
        }
    }

    private val storeScript by lazy {
        context.assets.open("via-engine/chrome-store.js").bufferedReader().use { it.readText() }
    }

    private var scriptChannel: ScriptChannel? = null
    private var multipleWindows: Boolean = true
    private var pendingMedia: MediaPermissionRequest? = null
    private var locationPending = false
    private var lastSettings: PageSettings? = null

    override val view: View get() = session.view
    override val isDestroyed: Boolean get() = session.isDestroyed
    override val url: String? get() = session.url
    override val title: String? get() = session.title
    override val progress: Int get() = session.progress
    override val favicon: Bitmap? get() = session.favicon
    override val certificate: SslCertificate? get() = session.certificate
    override val userAgent: String? get() = session.userAgent
    override val javaScriptEnabled: Boolean get() = session.javaScriptEnabled
    override val preloadsDocumentScripts: Boolean = true
    override val supportsCompositorToolbarClipping: Boolean = true

    override val canGoBack: Boolean get() = session.canGoBack
    override val canGoForward: Boolean get() = session.canGoForward
    override val scrollX: Int get() = session.scrollX
    override val scrollY: Int get() = session.scrollY
    override val edgeGestureReady: Boolean get() = session.edgeGestureReady

    override fun setDynamicToolbarMaxHeight(maxHeight: Int) = session.setDynamicToolbarMaxHeight(maxHeight)
    override fun setVerticalClipping(clippingHeight: Int) = session.setVerticalClipping(clippingHeight)

    override fun configure(config: EngineConfig) {
        multipleWindows = config.multipleWindows
        ChromiumBackend.applyConfig(config)
        session.setDarkening(config.darkening)
        lastSettings?.let(::apply)
    }

    override fun apply(settings: PageSettings) {
        lastSettings = settings
        session.applySettings(
            ChromiumPageSettings(
                javaScript = settings.javaScript,
                images = settings.images,
                userAgent = settings.userAgent,
                textZoom = settings.textZoom,
                desktop = settings.desktop,
                multipleWindows = multipleWindows,
                preferDark = ChromiumBackend.prefersDark(view.context),
            ),
        )
    }

    override fun setDarkening(enabled: Boolean) = session.setDarkening(enabled)

    override fun installBridges(via: PageBridge, scripts: ScriptChannel?) {
        scriptChannel?.observeValues(null)
        scriptChannel = scripts
        val interfaces = ChromiumBridges.buildInterfaces(via, scripts)
        scripts?.observeValues { script, name, value, oldValue, origin ->
            val code = scripts.valueChangeScript(script, name, value, oldValue, origin !== scripts) ?: return@observeValues
            view.post { if (!isDestroyed) session.evaluateJavascript(code) }
        }
        session.setScriptHost(object : ChromiumScriptHost {
            override fun documentScripts(url: String, mainFrame: Boolean): Map<Int, List<String>> {
                val plan = events.documentScripts(url, mainFrame)
                if (!mainFrame || !isStoreDetail(url)) return plan
                return plan + (0 to (plan[0].orEmpty() + storeScript))
            }

            override fun onDocumentPhase(phase: Int) = events.onDocumentPhase(phase)

            override fun javascriptInterfaces(): Map<String, Any> = interfaces
        })
    }

    private val filesDir = context.filesDir

    override fun load(url: String, headers: Map<String, String>) {
        if (GeneratedPages.isDocument(url, filesDir.path)) session.setTransparentBackground(true)
        session.load(url, headers)
    }
    override fun reload() = session.reload()
    override fun stopLoading() = session.stopLoading()
    override fun goBack() = session.goBack()
    override fun goForward() = session.goForward()

    override fun scrollTo(x: Int, y: Int) = session.scrollTo(x, y)
    override fun pageUp(toEdge: Boolean) = session.pageUp(toEdge)
    override fun pageDown(toEdge: Boolean) = session.pageDown(toEdge)

    override fun saveState(out: Bundle): Boolean = session.saveState(out)
    override fun restoreState(state: Bundle): String? = session.restoreState(state)

    private fun cancelMediaPrompt() {
        val request = pendingMedia ?: return
        events.onPermissionRequestCanceled(request)
        request.deny()
    }

    override fun destroy() {
        if (isDestroyed) return
        cancelMediaPrompt()
        if (locationPending) events.onGeolocationHidePrompt()
        ChromiumExtensions.unregisterPage(session)
        scriptChannel?.observeValues(null)
        scriptChannel = null
        session.setDelegate(null)
        session.setRequestInterceptor(null)
        session.setScriptHost(null)
        session.destroy()
    }

    override fun evaluate(script: String, callback: ((String) -> Unit)?) =
        session.evaluateJavascript(script, callback)

    override fun find(query: String, listener: ((Int, Int, Boolean) -> Unit)?) =
        session.find(query, listener)

    override fun findNext(forward: Boolean) = session.findNext(forward)
    override fun setTextZoom(percent: Int) = session.setTextZoom(percent)
    override fun sampleTopLeftPixel(callback: (Int) -> Unit) = session.sampleTopLeftPixel(callback)
    override fun canScrollHorizontally(direction: Int): Boolean = session.canScrollHorizontally(direction)

    override fun setSelectionActions(actions: List<SelectionAction>, onClick: ((Int, String) -> Unit)?) {
        session.setSelectionActions(
            actions.map { ChromiumSelectionAction(it.id, it.title, it.hide) },
            onClick,
        )
    }

    override fun finishSelection() = session.finishSelection()

    override fun setContextMenuHandler(handler: ContextMenuHandler?) {
        if (handler == null) {
            session.setContextMenuListener(null)
            return
        }
        session.setContextMenuListener(object : ChromiumContextMenuListener {
            override val enabled: Boolean get() = handler.enabled
            override fun onContextMenu(target: ChromiumContextTarget) {
                handler.onContextMenu(ContextTarget(target.linkUrl, target.srcUrl, target.title, target.rawX, target.rawY))
            }
        })
    }

    override fun pause() = session.pause()
    override fun resume() = session.resume()
    override fun createPrintAdapter(title: String): PrintDocumentAdapter? = session.createPrintAdapter(title)
    override fun saveArchive(path: String, callback: (String?) -> Unit) = session.saveMhtArchive(path, callback)

    override fun equals(other: Any?) = other === this
    override fun hashCode() = System.identityHashCode(this)

    private fun isStoreDetail(url: String): Boolean =
        javaScriptEnabled && url.startsWith("https://chromewebstore.google.com/detail/")

    private val delegate = object : ChromiumSessionDelegate {
        override fun onVisited(url: String): Boolean {
            session.setTransparentBackground(GeneratedPages.isDocument(url, filesDir.path))
            return events.onVisited(url)
        }
        override fun getVisited(urls: Array<String>): BooleanArray = events.getVisited(urls)
        override fun onPageStarted(url: String) {
            cancelMediaPrompt()
            events.onPageStarted(url)
        }
        override fun onPageFinished(url: String) {
            if (isStoreDetail(url)) session.evaluateJavascript(storeScript)
            events.onPageFinished(url)
        }

        override fun onLocationChanged(url: String) {
            if (isStoreDetail(url)) session.evaluateJavascript(storeScript)
            events.onLocationChanged(url)
        }

        override fun onRenderProcessGone(didCrash: Boolean): Boolean = events.onRenderProcessGone(didCrash)
        override fun onProgressChanged(progress: Int) = events.onProgressChanged(progress)
        override fun onReceivedTitle(title: String) = events.onReceivedTitle(title)
        override fun onReceivedIcon(icon: Bitmap?) = events.onReceivedIcon(icon)
        override fun onReceivedTouchIconUrl(url: String) = events.onReceivedTouchIconUrl(url)
        override fun onNavigation(url: String, mainFrame: Boolean, isRedirect: Boolean): Boolean =
            events.onNavigation(url, mainFrame, isRedirect)

        override fun onDownload(
            url: String,
            userAgent: String?,
            contentDisposition: String?,
            mimeType: String?,
            size: Long,
            body: InputStream?,
        ) = events.onDownload(url, userAgent, contentDisposition, mimeType, size, body)

        override fun onLoadError(url: String, method: String, errorCode: Int) {
            events.onError(LoadError(url, method, mapLoadError(errorCode)))
        }

        override fun onHttpAuth(host: String, realm: String?, proceed: (String, String) -> Unit, cancel: () -> Unit) {
            events.onHttpAuth(object : HttpAuthRequest(host, realm) {
                override fun proceed(username: String, password: String) = proceed(username, password)
                override fun cancel() = cancel()
            })
        }

        override fun onSslError(
            url: String,
            primaryError: Int,
            certificate: SslCertificate?,
            proceed: () -> Unit,
            cancel: () -> Unit,
        ) {
            val kind = mapSslError(primaryError)
            events.onSslError(object : SslErrorRequest(url, kind, setOf(kind), certificate) {
                override fun proceed() = proceed()
                override fun cancel() = cancel()
            })
        }

        override fun onFormResubmission(resend: () -> Unit, cancel: () -> Unit) {
            events.onFormResubmission(object : FormResubmissionRequest() {
                override fun resend() = resend()
                override fun cancel() = cancel()
            })
        }

        override fun onJsDialog(
            kind: Int,
            url: String,
            message: String?,
            defaultValue: String?,
            confirm: (String) -> Unit,
            cancel: () -> Unit,
        ): Boolean {
            val mappedKind = when (kind) {
                0 -> JsDialogRequest.Kind.ALERT
                1 -> JsDialogRequest.Kind.CONFIRM
                2 -> JsDialogRequest.Kind.PROMPT
                else -> JsDialogRequest.Kind.BEFORE_UNLOAD
            }
            return events.onJsDialog(object : JsDialogRequest(mappedKind, url, message, defaultValue) {
                override fun confirm(text: String) = confirm(text)
                override fun cancel() = cancel()
            })
        }

        override fun onCreateWindow(
            isDialog: Boolean,
            userGesture: Boolean,
            attach: (ChromiumSession) -> Unit,
            deny: () -> Unit,
        ) {
            if (!multipleWindows) {
                attach(session)
                return
            }
            events.onCreateWindow(object : PopupRequest(isDialog, userGesture) {
                override val canAttach: Boolean = true
                override fun attach(page: EnginePage) = attach((page as ChromiumPage).session)
                override fun deny() = deny()
            })
        }

        override fun onCloseWindow() = events.onCloseWindow()

        override fun onGeolocationPrompt(origin: String, respond: (Boolean, Boolean) -> Unit) {
            locationPending = true
            events.onGeolocationPrompt(object : LocationRequest(origin) {
                override fun respond(allow: Boolean, retain: Boolean) {
                    locationPending = false
                    respond(allow, retain)
                }
            })
        }

        override fun onGeolocationHidePrompt() {
            locationPending = false
            events.onGeolocationHidePrompt()
        }

        override fun onAndroidPermissions(permissions: Array<String>, complete: (Boolean) -> Unit) =
            events.onAndroidPermissions(permissions, complete)

        override fun onMediaPermission(
            origin: String,
            resources: Set<String>,
            grant: (Set<String>) -> Unit,
            deny: () -> Unit,
        ) {
            val mapped = resources.mapNotNull(::toMediaResource).toSet()
            if (mapped.isEmpty() || pendingMedia != null) {
                deny()
                return
            }
            val request = object : MediaPermissionRequest(origin, mapped) {
                override fun grant(resources: Set<Resource>) {
                    pendingMedia = null
                    grant(resources.map(::fromMediaResource).toSet())
                }
                override fun deny() {
                    pendingMedia = null
                    deny()
                }
            }
            pendingMedia = request
            events.onPermissionRequest(request)
        }

        override fun onShowFullscreen(view: View, onExit: () -> Unit) =
            events.onShowFullscreen(FullscreenRequest(view, onExit))

        override fun onHideFullscreen() = events.onHideFullscreen()

        override fun onFileChooser(
            acceptTypes: List<String>,
            title: String?,
            captureEnabled: Boolean,
            multiple: Boolean,
            complete: (Array<Uri>?) -> Unit,
        ): Boolean {
            return events.onFileChooser(object : FileChooserRequest(acceptTypes, title, captureEnabled) {
                override fun createIntent(): Intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = acceptTypes.singleOrNull()?.takeIf { it.isNotBlank() } ?: "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple)
                }

                override fun complete(resultCode: Int, data: Intent?) {
                    if (resultCode != Activity.RESULT_OK || data == null) {
                        complete(null)
                        return
                    }
                    val clip = data.clipData
                    val picked = if (clip != null && clip.itemCount > 0) {
                        (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
                    } else {
                        listOfNotNull(data.data)
                    }
                    val files = if (multiple) picked else picked.take(1)
                    complete(files.takeIf { it.isNotEmpty() }?.toTypedArray())
                }

                override fun cancel() = complete(null)
                override fun complete(uris: Array<Uri>?) = complete(uris)
            })
        }
    }

    init {
        ChromiumExtensions.registerPage(session, this)
        session.setDelegate(delegate)
        val localPages = ChromiumLocalPages(filesDir)
        session.setRequestInterceptor(object : ChromiumRequestInterceptor {
            override fun onRequest(request: ChromiumRequestInterceptor.Request): ChromiumRequestInterceptor.Decision {
                val decision = events.onRequest(ChromiumInterception.toResourceRequest(request))
                return if (decision == InterceptDecision.Allow) localPages.onRequest(request)
                else ChromiumInterception.toDecision(decision)
            }
        })
    }

    companion object {
        // Chromium net::Error codes (net/base/net_error_list.h)
        private const val ERR_TIMED_OUT = -7
        private const val ERR_NETWORK_CHANGED = -21
        private const val ERR_CONNECTION_CLOSED = -100
        private const val ERR_CONNECTION_RESET = -101
        private const val ERR_CONNECTION_REFUSED = -102
        private const val ERR_NAME_NOT_RESOLVED = -105
        private const val ERR_INTERNET_DISCONNECTED = -106
        private const val ERR_ADDRESS_UNREACHABLE = -109
        private const val ERR_CONNECTION_TIMED_OUT = -118
        private const val ERR_NAME_RESOLUTION_FAILED = -137

        internal fun mapLoadError(netError: Int): LoadError.Kind = when (netError) {
            ERR_NAME_NOT_RESOLVED, ERR_NAME_RESOLUTION_FAILED -> LoadError.Kind.HOST_LOOKUP
            ERR_CONNECTION_REFUSED, ERR_INTERNET_DISCONNECTED, ERR_ADDRESS_UNREACHABLE -> LoadError.Kind.CONNECT
            ERR_CONNECTION_TIMED_OUT, ERR_TIMED_OUT -> LoadError.Kind.TIMEOUT
            ERR_CONNECTION_RESET, ERR_CONNECTION_CLOSED, ERR_NETWORK_CHANGED -> LoadError.Kind.IO
            else -> LoadError.Kind.OTHER
        }

        // Chromium net::Error SSL codes (net/base/net_error_list.h)
        internal fun mapSslError(error: Int): SslErrorRequest.Kind = when (error) {
            -200 -> SslErrorRequest.Kind.ID_MISMATCH
            -201 -> SslErrorRequest.Kind.DATE_INVALID
            -202 -> SslErrorRequest.Kind.UNTRUSTED
            -206, -207 -> SslErrorRequest.Kind.INVALID
            else -> SslErrorRequest.Kind.INVALID
        }

        private fun toMediaResource(name: String): MediaPermissionRequest.Resource? = when (name) {
            "AUDIO_CAPTURE" -> MediaPermissionRequest.Resource.AUDIO_CAPTURE
            "VIDEO_CAPTURE" -> MediaPermissionRequest.Resource.VIDEO_CAPTURE
            "PROTECTED_MEDIA" -> MediaPermissionRequest.Resource.PROTECTED_MEDIA
            else -> null
        }

        private fun fromMediaResource(res: MediaPermissionRequest.Resource): String = res.name
    }
}

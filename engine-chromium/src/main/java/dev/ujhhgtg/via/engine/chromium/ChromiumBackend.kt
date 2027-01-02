package dev.ujhhgtg.via.engine.chromium

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import androidx.core.net.toUri
import dev.ujhhgtg.chromium.ChromiumPageSettings
import dev.ujhhgtg.chromium.ChromiumRuntime
import dev.ujhhgtg.chromium.ChromiumRuntimeConfig
import dev.ujhhgtg.chromium.ChromiumSession
import dev.ujhhgtg.chromium.ChromiumSessionDelegate
import dev.ujhhgtg.via.common.IpAddress
import dev.ujhhgtg.via.engine.BrowserBackend
import dev.ujhhgtg.via.engine.Capabilities
import dev.ujhhgtg.via.engine.CookieAccess
import dev.ujhhgtg.via.engine.EngineConfig
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.PageEvents
import dev.ujhhgtg.via.engine.PagePreview
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Embedded de-Googled Chromium backend built on `dev.ujhhgtg:chromium-view-arm64-v8a`.
 * One [ChromiumRuntime] per process, exposing native WebContents sessions through [ChromiumPage].
 */
object ChromiumBackend : BrowserBackend {
    override val id = "chromium"

    override val capabilities = Capabilities(
        syncScriptBridge = true,
        syncGmXhr = true,
        mhtArchive = true,
        sslProceed = true,
        perPageTextZoom = true,
        algorithmicDarkening = true,
        userAgentMetadata = true,
        quickBackSegments = false,
        translucentPages = true,
        webExtensions = true,
        safeBrowsing = false,
    )

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var runtime: ChromiumRuntime? = null
    private var orientationLockHandler: ((Int) -> Boolean)? = null
    private var orientationUnlockHandler: (() -> Unit)? = null

    override val engineMajorVersion: Int
        get() = runtime?.majorVersion ?: FALLBACK_MAJOR_VERSION

    override fun isAvailable(): Boolean = true

    override fun versionInfo(): List<Pair<String, String>> =
        listOf("Chromium Engine" to (runtime?.fullVersion ?: "159.0.8154.112"))

    override fun onProcessStart(app: Application, processName: String?, isMainProcess: Boolean) {
        ChromiumRuntime.onProcessStart(app, processName, isMainProcess)
    }

    override fun defaultUserAgent(context: Context): String = runtime(context).defaultUserAgent(context)

    override fun createPage(context: Context, events: PageEvents): EnginePage =
        ChromiumPage(context, runtime(context), events)

    internal fun prefersDark(context: Context): Boolean {
        val light = TypedValue()
        return context.theme.resolveAttribute(android.R.attr.isLightTheme, light, true) && light.data == 0
    }

    override fun createPreview(context: Context): PagePreview = object : PagePreview {
        private val session: ChromiumSession = runtime(context).createPreviewSession(context).apply {
            setTransparentBackground(true)
            applySettings(ChromiumPageSettings(preferDark = prefersDark(context)))
            setRequestInterceptor(ChromiumLocalPages(context.filesDir))
            setDelegate(object : ChromiumSessionDelegate {
                override fun onNavigation(url: String, mainFrame: Boolean, isRedirect: Boolean): Boolean = mainFrame
            })
        }

        override val view get() = session.view

        override fun load(url: String) = session.load(url)

        override fun setActive(active: Boolean) {
            if (active) session.resume() else session.pause()
        }

        override fun destroy() = session.destroy()
    }

    override fun setOrientationHandler(onLock: ((Int) -> Boolean)?, onUnlock: (() -> Unit)?) {
        orientationLockHandler = onLock
        orientationUnlockHandler = onUnlock
        runtime?.setOrientationHandler(onLock, onUnlock)
    }

    override val extensions: dev.ujhhgtg.via.engine.ExtensionManager get() = ChromiumExtensions

    internal fun runtime(context: Context): ChromiumRuntime = runtime ?: ChromiumRuntime.getOrCreate(context).also { created ->
        runtime = created
        ChromiumExtensions.attach(created)
        if (orientationLockHandler != null || orientationUnlockHandler != null) {
            created.setOrientationHandler(orientationLockHandler, orientationUnlockHandler)
        }
    }

    internal fun applyConfig(config: EngineConfig) {
        runtime?.applyConfig(
            ChromiumRuntimeConfig(
                acceptCookies = config.acceptCookies,
                thirdPartyCookies = config.thirdPartyCookies,
                remoteDebugging = config.remoteDebugging,
                darkening = config.darkening,
            ),
        )
    }

    override fun clearCache(context: Context) { main.post { runtime(context).clearCache() } }
    override fun clearFormData(context: Context) { main.post { runtime(context).clearFormData() } }
    override fun clearStorage(context: Context) { main.post { runtime(context).clearStorage() } }
    override fun clearCookies(context: Context) { main.post { runtime(context).clearCookies() } }
    override fun clearLocationPermissions() { main.post { runtime?.clearLocationPermissions() } }

    override val cookies: CookieAccess = object : CookieAccess {
        override suspend fun get(url: String): String? {
            val active = runtime ?: return null
            return suspendCancellableCoroutine { continuation ->
                main.post {
                    active.cookies.getCookies(url) { value ->
                        if (continuation.isActive) continuation.resume(value)
                    }
                }
            }
        }

        override fun flush() {
            runtime?.cookies?.flush()
        }

        override suspend fun clearForSite(context: Context, url: String): Boolean {
            val target = cookieClearTarget(url) ?: return false
            return suspendCancellableCoroutine { continuation ->
                main.post {
                    runtime(context).cookies.clearForHost(target.host, target.includeSubdomains) { cleared ->
                        if (continuation.isActive) continuation.resume(cleared)
                    }
                }
            }
        }
    }

    internal data class CookieClearTarget(val host: String, val includeSubdomains: Boolean)

    internal fun cookieClearTarget(url: String): CookieClearTarget? {
        val host = IpAddress.extractHost(url)
            ?: url.toUri().host?.takeIf(String::isNotEmpty)?.lowercase(Locale.ROOT)
            ?: return null
        if (IpAddress.isIpLiteral(host)) {
            val canonical = IpAddress.canonicalHostForCompare(host) ?: return null
            return CookieClearTarget(canonical, includeSubdomains = false)
        }
        return CookieClearTarget(host, includeSubdomains = true)
    }

    private const val FALLBACK_MAJOR_VERSION = 159
}

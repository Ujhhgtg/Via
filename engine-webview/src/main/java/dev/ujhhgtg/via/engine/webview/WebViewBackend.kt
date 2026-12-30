package dev.ujhhgtg.via.engine.webview

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebViewDatabase
import androidx.webkit.CookieManagerCompat
import androidx.webkit.WebViewFeature
import dev.ujhhgtg.via.engine.BrowserBackend
import dev.ujhhgtg.via.engine.CookieAccess
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.PageEvents
import dev.ujhhgtg.via.engine.PagePreview
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.util.concurrent.Executors

/** System WebView: the default backend. Owns every process-global android.webkit call. */
object WebViewBackend : BrowserBackend {
    override val id = "webview"

    override val capabilities = dev.ujhhgtg.via.engine.Capabilities()

    override val engineMajorVersion: Int
        get() = WebView.getCurrentWebViewPackage()?.versionName?.substringBefore('.', "")?.toIntOrNull() ?: 0

    /** w9.r.f: the loaded WebView package is missing or has no name. */
    override fun isAvailable(): Boolean = !WebView.getCurrentWebViewPackage()?.packageName.isNullOrEmpty()

    override fun versionInfo(): List<Pair<String, String>> = WebView.getCurrentWebViewPackage()?.let {
        listOf("WebView Impl" to it.packageName, "WebView Version" to "${it.versionName}(${it.longVersionCode})")
    }.orEmpty()

    /** The WebView provider package, for looking up its own string resources. */
    val providerPackage: String? get() = WebView.getCurrentWebViewPackage()?.packageName

    override fun onProcessStart(app: Application, processName: String?, isMainProcess: Boolean) {
        // BrowserApp.k leaves the main process on the normal app_webview profile.
        if (!isMainProcess) { if (!processName.isNullOrEmpty()) WebView.setDataDirectorySuffix(processName); return }
        // Preserve the profile written by the earlier reconstruction's unconditional suffix.
        val previous = File(app.applicationInfo.dataDir, "app_webview_${app.packageName}")
        val current = File(app.applicationInfo.dataDir, "app_webview")
        if (previous.isDirectory && !current.exists()) runCatching { previous.copyRecursively(current) }
    }

    override fun defaultUserAgent(context: Context): String = WebSettings.getDefaultUserAgent(context)

    /** Applies the common WebView policy recovered from Via's `s4.b.f` and `e8.i`. */
    @SuppressLint("SetJavaScriptEnabled", "WebSettingsDeprecated")
    override fun createPage(context: Context, events: PageEvents): EnginePage {
        val webView = GestureWebView(context).apply {
            id = View.generateViewId()
            setBackgroundColor(0)
            isFocusable = true
            isScrollbarFadingEnabled = true
            isSaveEnabled = true
            scrollBarSize = 10
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_YES
        }
        webView.settings.apply {
            @Suppress("DEPRECATION")
            setEnableSmoothTransition(true)
            mediaPlaybackRequiresUserGesture = false
            domStorageEnabled = true
            allowFileAccess = true
            setSupportZoom(true)
            javaScriptCanOpenWindowsAutomatically = true
            defaultTextEncodingName = "UTF-8"
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            allowContentAccess = true
            minimumFontSize = 1
            cacheMode = WebSettings.LOAD_DEFAULT
            setGeolocationEnabled(true)
            @Suppress("DEPRECATION")
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        webView.webViewClient = PageWebViewClient(events)
        webView.webChromeClient = PageChromeClient(events)
        webView.setDownloadListener { url, userAgent, disposition, mime, size ->
            events.onDownload(url, userAgent, disposition, mime, size)
        }
        return WebViewPage.of(webView)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun createPreview(context: Context): PagePreview = object : PagePreview {
        override val view = WebView(context).apply {
            setBackgroundColor(0)
            settings.javaScriptEnabled = true
            settings.allowFileAccess = true
            settings.cacheMode = WebSettings.LOAD_NO_CACHE
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.isForMainFrame
            }
        }

        override fun load(url: String) = view.loadUrl(url)

        override fun setActive(active: Boolean) {
            if (active) view.onResume() else view.onPause()
        }

        override fun destroy() {
            view.stopLoading()
            view.removeAllViews()
            view.destroy()
        }
    }

    private val cleanupExecutor = Executors.newSingleThreadExecutor { Thread(it, "ViaWebViewCleanup") }

    override fun clearCache(context: Context) {
        val appContext = context.applicationContext
        WebView(context).apply { clearCache(true); clearSslPreferences(); destroy() }
        cleanupExecutor.execute {
            arrayOf(
                "app_webview/Default/Service Worker/CacheStorage",
                "app_webview/Default/Service Worker/ScriptCache",
                "app_webview/Default/GPUCache",
                "app_webview/BrowserMetrics",
            ).forEach { relative ->
                runCatching { File(appContext.dataDir, relative).deleteRecursively() }
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun clearFormData(context: Context) = WebViewDatabase.getInstance(context).clearFormData()

    override fun clearStorage(context: Context) = WebStorage.getInstance().deleteAllData()

    override fun clearCookies(context: Context) {
        WebViewDatabase.getInstance(context).clearHttpAuthUsernamePassword()
        CookieManager.getInstance().apply {
            removeAllCookies { flush() }
            flush()
        }
    }

    override fun clearLocationPermissions() = GeolocationPermissions.getInstance().clearAll()

    override val cookies: CookieAccess = object : CookieAccess {
        override suspend fun get(url: String): String? = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
        override fun flush() = CookieManager.getInstance().flush()

        /** z8.b0.t/p/q/r/u: delete from Chromium's cookie DB, else expire every visible cookie. */
        override suspend fun clearForSite(context: Context, url: String): Boolean {
            val success = clearCookieDatabase(context, url) || expireCookies(url)
            if (success) flush()
            return success
        }
    }

    private fun isIpHost(host: String): Boolean = dev.ujhhgtg.via.common.IpAddress.isIpLiteral(host)

    internal fun cookieDatabaseHostKeys(url: String): List<String> {
        val parsed = url.toHttpUrlOrNull() ?: return emptyList()
        var host = parsed.host
        val root = parsed.topPrivateDomain()
        if (':' in host) return listOf("[$host]", host)
        if (isIpHost(host)) return listOf(host)
        val domains = ArrayList<String>()
        while (true) {
            domains += host; domains += ".$host"
            if (host == root) break
            val dot = host.indexOf('.')
            if (root == null || dot < 0) break
            host = host.substring(dot + 1)
        }
        return domains
    }

    internal fun cookieExpireHeaders(url: String, name: String, path: String?, domain: String?): List<String> {
        val parsed = url.toHttpUrlOrNull() ?: return emptyList()
        val root = parsed.topPrivateDomain()
        val isIp = isIpHost(parsed.host)
        val paths = ArrayList<String>().apply {
            add(""); var p = ""
            parsed.encodedPathSegments.forEach { p += "/$it"; add(p) }
        }
        return buildList {
            if (path == null || domain == null) {
                if (isIp) {
                    paths.forEach { route -> add("$name=;Path=$route;Max-Age=0") }
                } else {
                    val domains = ArrayList<String>().apply {
                        var host = parsed.host; add(host)
                        root?.let { top -> while (host != top) { host = host.substring(host.indexOf('.') + 1); add(host) } }
                        add("")
                    }
                    domains.forEach { host ->
                        paths.forEach { route ->
                            if (host.isEmpty()) add("$name=;Path=$route;Max-Age=0")
                            else add("$name=;Domain=$host;Path=$route;Max-Age=0")
                        }
                    }
                }
            } else {
                add("$name=;Path=$path;Max-Age=0")
                if (!isIp && domain.isNotEmpty()) {
                    add("$name=;Domain=$domain;Path=$path;Max-Age=0")
                }
            }
        }
    }

    private fun clearCookieDatabase(context: Context, url: String): Boolean {
        val domains = cookieDatabaseHostKeys(url)
        if (domains.isEmpty()) return false
        val file = File(context.dataDir, "app_webview/Default/Cookies")
        return file.isFile && runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { database ->
                database.beginTransaction()
                try { domains.forEach { database.delete("cookies", "host_key = ?", arrayOf(it)) }; database.setTransactionSuccessful() } finally { database.endTransaction() }
            }
            true
        }.getOrDefault(false)
    }

    private fun expireCookies(url: String): Boolean = runCatching {
        if (url.toHttpUrlOrNull() == null) return false
        val manager = CookieManager.getInstance()
        val infos = if (WebViewFeature.isFeatureSupported(WebViewFeature.GET_COOKIE_INFO)) CookieManagerCompat.getCookieInfo(manager, url)
            else manager.getCookie(url)?.takeIf(String::isNotEmpty)?.split(';').orEmpty()
        infos.forEach { info ->
            val parts = info.split(';').map { it.split('=', limit = 2).let { pair -> pair[0].trim() to pair.getOrNull(1)?.trim() } }
            val name = parts.first().first
            val path = parts.firstOrNull { it.first.equals("path", true) }?.second
            val domain = parts.firstOrNull { it.first.equals("domain", true) }?.second
            cookieExpireHeaders(url, name, path, domain).forEach { header ->
                manager.setCookie(url, header, null)
            }
        }
        true
    }.getOrDefault(false)
}

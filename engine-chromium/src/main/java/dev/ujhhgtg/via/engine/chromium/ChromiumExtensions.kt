package dev.ujhhgtg.via.engine.chromium

import android.graphics.Bitmap
import dev.ujhhgtg.chromium.ChromiumExtensionController
import dev.ujhhgtg.chromium.ChromiumExtensionInfo
import dev.ujhhgtg.chromium.ChromiumExtensionListener
import dev.ujhhgtg.chromium.ChromiumPageSettings
import dev.ujhhgtg.chromium.ChromiumRuntime
import dev.ujhhgtg.chromium.ChromiumSession
import dev.ujhhgtg.chromium.ChromiumSessionDelegate
import dev.ujhhgtg.via.engine.DisabledReason
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.ExtensionAction
import dev.ujhhgtg.via.engine.ExtensionInfo
import dev.ujhhgtg.via.engine.ExtensionInstallError
import dev.ujhhgtg.via.engine.ExtensionManager
import dev.ujhhgtg.via.engine.ExtensionPrompt
import dev.ujhhgtg.via.engine.ExtensionStoreInfo
import dev.ujhhgtg.via.engine.ExtensionUi
import dev.ujhhgtg.via.engine.InstallSource
import dev.ujhhgtg.via.engine.PopupHandle
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.net.URI
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * User-installed Chrome WebExtensions backed by Desktop Android Chromium (`//extensions` +
 * `//chrome/browser/extensions`, with MV2 preserved). Mirrors [GeckoExtensions] lifecycle.
 */
internal object ChromiumExtensions : ExtensionManager {
    override val storeInfo = ExtensionStoreInfo(
        storeUrl = "https://chromewebstore.google.com/",
        storeName = "Chrome Web Store",
        primaryMimeType = "application/x-chrome-extension",
        packageExtensions = setOf(".crx", ".zip"),
        supportsUnsignedSetting = true,
    )

    private var runtime: ChromiumRuntime? = null
    private val controller: ChromiumExtensionController? get() = runtime?.extensions
    private val listeners = LinkedHashSet<() -> Unit>()
    private val pagesBySession = java.util.IdentityHashMap<ChromiumSession, ChromiumPage>()
    private var enabledByApp = true
    private var allowUnsigned = false
    private var popupHandle: PopupHandle? = null

    override var ui: ExtensionUi? = null

    fun registerPage(session: ChromiumSession, page: ChromiumPage) {
        pagesBySession[session] = page
    }

    fun unregisterPage(session: ChromiumSession) {
        pagesBySession.remove(session)
    }

    fun attach(created: ChromiumRuntime) {
        if (runtime === created) return
        runtime = created
        val ctrl = created.extensions
        ctrl.setListener(object : ChromiumExtensionListener {
            override fun onExtensionsChanged() = changed()

            override fun onInstallPrompt(
                kind: Int,
                extension: ChromiumExtensionInfo,
                sourceUri: String?,
                permissions: List<String>,
                origins: List<String>,
                permissionMessages: List<String>,
                respond: (Boolean) -> Unit,
            ): Boolean {
                val target = ui ?: return false
                val promptKind = when (kind) {
                    0 -> ExtensionPrompt.Kind.INSTALL
                    1 -> ExtensionPrompt.Kind.UPDATE
                    else -> ExtensionPrompt.Kind.OPTIONAL
                }
                target.onPrompt(
                    ExtensionPrompt(
                        kind = promptKind,
                        extension = mapInfo(extension),
                        sourceUri = sourceUri,
                        permissions = permissions,
                        origins = origins,
                        dataCollection = emptyList(),
                        respond = respond,
                        permissionMessages = permissionMessages,
                    ),
                )
                return true
            }

            override fun onConfirmDialog(
                title: String,
                message: String,
                okLabel: String?,
                cancelLabel: String?,
                respond: (Boolean) -> Unit,
            ): Boolean = ui?.onConfirmDialog(title, message, okLabel, cancelLabel, respond) == true

            override fun onOpenTab(url: String, active: Boolean): ChromiumSession? {
                val page = ui?.openTab(active) as? ChromiumPage ?: return null
                if (url.isNotEmpty()) page.load(url)
                if (active) {
                    popupHandle?.let { popup -> page.view.post { popup.close() } }
                }
                return page.session
            }

            override fun onSelectTab(session: ChromiumSession) {
                val page = pagesBySession[session] ?: return
                ui?.selectTab(page)
                popupHandle?.close()
            }

            override fun onCloseTab(session: ChromiumSession) {
                val page = pagesBySession[session] ?: return
                ui?.closeTab(page)
            }
        })
        ctrl.configure(enabledByApp, allowUnsigned)
        changed()
    }

    override fun configure(enabled: Boolean, allowUnsigned: Boolean) {
        this.enabledByApp = enabled
        this.allowUnsigned = allowUnsigned
        controller?.configure(enabled, allowUnsigned)
    }

    override suspend fun setAllEnabled(enabled: Boolean) = configure(enabled, allowUnsigned)

    override suspend fun list(): List<ExtensionInfo> {
        val ctrl = controller ?: return emptyList()
        return ctrl.list().map(::mapInfo).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    override suspend fun install(uri: String, source: InstallSource): ExtensionInfo {
        val ctrl = controller ?: throw ExtensionInstallError(ExtensionInstallError.Kind.OTHER, null)
        val path = resolveFilePath(uri)
            ?: throw ExtensionInstallError(ExtensionInstallError.Kind.CORRUPT, null)
        return suspendCancellableCoroutine { continuation ->
            ctrl.installFromFile(path, uri) { installed, errorKind ->
                if (!continuation.isActive) return@installFromFile
                if (installed != null) {
                    changed()
                    continuation.resume(mapInfo(installed))
                } else {
                    continuation.resumeWithException(ExtensionInstallError(mapErrorKind(errorKind), null))
                }
            }
        }
    }

    override suspend fun uninstall(id: String) {
        controller?.uninstall(id)
        changed()
    }

    override suspend fun setEnabled(id: String, enabled: Boolean): ExtensionInfo {
        val ctrl = controller ?: throw IllegalStateException("No Chromium runtime")
        val updated = ctrl.setEnabled(id, enabled) ?: throw IllegalArgumentException(id)
        changed()
        return mapInfo(updated)
    }

    override suspend fun update(id: String): ExtensionInfo? {
        val ctrl = controller ?: return null
        return suspendCancellableCoroutine { continuation ->
            ctrl.update(id) { updated ->
                if (!continuation.isActive) return@update
                if (updated != null) changed()
                continuation.resume(updated?.let(::mapInfo))
            }
        }
    }

    override suspend fun setOptionalPermission(
        id: String,
        permission: String?,
        origin: String?,
        granted: Boolean,
        dataCollection: String?,
    ): ExtensionInfo {
        val ctrl = controller ?: throw IllegalStateException("No Chromium runtime")
        return suspendCancellableCoroutine { continuation ->
            ctrl.setOptionalPermission(id, permission, origin, granted) { updated ->
                if (!continuation.isActive) return@setOptionalPermission
                if (updated != null) {
                    changed()
                    continuation.resume(mapInfo(updated))
                } else {
                    continuation.resumeWithException(IllegalArgumentException(id))
                }
            }
        }
    }

    override suspend fun icon(id: String, size: Int): Bitmap? {
        val ctrl = controller ?: return null
        return suspendCancellableCoroutine { continuation ->
            ctrl.loadIcon(id, size) { bmp ->
                if (continuation.isActive) continuation.resume(bmp)
            }
        }
    }

    override fun openOptions(id: String) {
        val ctrl = controller ?: return
        val ext = ctrl.list().firstOrNull { it.id == id } ?: return
        val url = ext.optionsUrl?.takeIf(String::isNotEmpty) ?: return
        if (!ext.enabled) return
        if (ext.optionsInTab) {
            ui?.openUrl(url)
        } else {
            showPopupSheet(ext.name, url)
        }
    }

    override fun actions(page: EnginePage): List<ExtensionAction> {
        val ctrl = controller ?: return emptyList()
        val session = (page as? ChromiumPage)?.session
        if (!enabledByApp || session == null || session.isDestroyed) return emptyList()
        return ctrl.getActions(session).map { action ->
            ExtensionAction(
                extensionId = action.extensionId,
                extensionName = action.extensionName,
                title = action.title,
                badgeText = action.badgeText,
                badgeBackground = action.badgeBackground,
                badgeTextColor = action.badgeTextColor,
                enabled = action.enabled,
            ) { size -> icon(action.extensionId, size) }
        }
    }

    override fun clickAction(page: EnginePage, id: String) {
        val ctrl = controller ?: return
        val session = (page as? ChromiumPage)?.session
        if (!enabledByApp || session == null || session.isDestroyed) return
        val popupUrl = ctrl.clickAction(session, id) ?: return
        val title = ctrl.getActions(session).firstOrNull { it.extensionId == id }?.let {
            it.title ?: it.extensionName
        } ?: id
        showPopupSheet(title, popupUrl)
    }

    override fun addListener(listener: () -> Unit) { listeners += listener }
    override fun removeListener(listener: () -> Unit) { listeners -= listener }
    private fun changed() = listeners.toList().forEach { it() }

    private fun showPopupSheet(title: String, url: String) {
        val activeRuntime = runtime ?: return
        val target = ui ?: return
        popupHandle?.close()
        var popupSession: ChromiumSession? = null
        var handle: PopupHandle? = null
        handle = target.showPopup(
            title = title,
            createView = { ctx ->
                val created = activeRuntime.createPopupSession(ctx)
                popupSession = created
                created.applySettings(ChromiumPageSettings(preferDark = ChromiumBackend.prefersDark(ctx)))
                created.setDelegate(object : ChromiumSessionDelegate {
                    override fun onCloseWindow() {
                        created.view.post { handle?.close() }
                    }

                    override fun onCreateWindow(
                        isDialog: Boolean,
                        userGesture: Boolean,
                        attach: (ChromiumSession) -> Unit,
                        deny: () -> Unit,
                    ) {
                        val newPage = target.openTab(active = true) as? ChromiumPage
                        if (newPage != null) {
                            attach(newPage.session)
                            created.view.post { handle?.close() }
                        } else {
                            deny()
                        }
                    }

                    override fun onNavigation(url: String, mainFrame: Boolean, isRedirect: Boolean): Boolean {
                        if (mainFrame && !url.startsWith("chrome-extension://", ignoreCase = true)) {
                            created.view.post {
                                handle?.close()
                                target.openUrl(url)
                            }
                            return true
                        }
                        return false
                    }
                })
                created.load(url)
                created.view
            },
            onClosed = {
                popupSession?.destroy()
                popupSession = null
                if (popupHandle === handle) popupHandle = null
            },
        )
        popupHandle = handle
    }

    internal fun resolveFilePath(uri: String): String? {
        if (File(uri).isAbsolute) return uri
        return runCatching { File(URI(uri)).absolutePath }.getOrNull()
    }

    internal fun mapInfo(ext: ChromiumExtensionInfo): ExtensionInfo = ExtensionInfo(
        id = ext.id,
        name = ext.name,
        version = ext.version,
        description = ext.description,
        creator = null,
        homepageUrl = ext.homepageUrl,
        storeUrl = ext.storeUrl,
        optionsUrl = ext.optionsUrl,
        optionsInTab = ext.optionsInTab,
        userEnabled = ext.userEnabled,
        enabled = ext.enabled,
        disabledReason = when (ext.disabledReason) {
            "UNSIGNED" -> DisabledReason.UNSIGNED
            "BLOCKLISTED" -> DisabledReason.BLOCKLISTED
            "INCOMPATIBLE" -> DisabledReason.INCOMPATIBLE
            else -> null
        },
        permissions = ext.permissions,
        origins = ext.origins,
        optionalPermissions = ext.optionalPermissions,
        grantedOptionalPermissions = ext.grantedOptionalPermissions,
        optionalOrigins = ext.optionalOrigins,
        grantedOptionalOrigins = ext.grantedOptionalOrigins,
        dataCollection = emptyList(),
    )

    internal fun mapErrorKind(kind: String?): ExtensionInstallError.Kind = when (kind) {
        "NETWORK" -> ExtensionInstallError.Kind.NETWORK
        "CORRUPT" -> ExtensionInstallError.Kind.CORRUPT
        "UNSIGNED" -> ExtensionInstallError.Kind.UNSIGNED
        "INCOMPATIBLE" -> ExtensionInstallError.Kind.INCOMPATIBLE
        "BLOCKLISTED" -> ExtensionInstallError.Kind.BLOCKLISTED
        "CANCELED" -> ExtensionInstallError.Kind.CANCELED
        "POSTPONED" -> ExtensionInstallError.Kind.POSTPONED
        else -> ExtensionInstallError.Kind.OTHER
    }
}

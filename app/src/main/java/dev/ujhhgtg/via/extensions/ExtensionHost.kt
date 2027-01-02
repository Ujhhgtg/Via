package dev.ujhhgtg.via.extensions

import android.content.Context
import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.downloads.DownloadStreamRegistry
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.ExtensionInstallError
import dev.ujhhgtg.via.engine.ExtensionManager
import dev.ujhhgtg.via.engine.ExtensionPrompt
import dev.ujhhgtg.via.engine.ExtensionUi
import dev.ujhhgtg.via.engine.InstallSource
import dev.ujhhgtg.via.engine.PopupHandle
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.components.ViaWindow
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * The browser's side of [ExtensionManager]: permission prompts, popups, tabs opened by extensions, and
 * installs from `.xpi` links. Lives as long as the browser controller.
 */
class ExtensionHost(
    private val activity: ComponentActivity,
    val manager: ExtensionManager,
    private val tabs: Tabs,
) : ExtensionUi {
    interface Tabs {
        fun openTab(active: Boolean): EnginePage?
        fun openUrl(url: String)
        fun select(page: EnginePage)
        fun close(page: EnginePage)
        /** Hands a staged link body to the standard download dialog. */
        fun download(link: LinkInstall)
        /** Shows the standard download dialog for an extension's `downloads.download`. */
        fun download(download: dev.ujhhgtg.via.engine.ExtensionDownload)
        fun openSettings()
    }

    /** A `.xpi` link response, staged in [DownloadStreamRegistry] under [streamId]. */
    class LinkInstall(
        val url: String,
        val userAgent: String?,
        val disposition: String?,
        val mime: String?,
        val size: Long,
        val streamId: String,
    ) {
        /** Set once the user chose Download, so the staged body is handed over instead of closed. */
        var downloading = false
    }

    private val alive get() = !activity.isFinishing && !activity.isDestroyed
    /** Link installs waiting for Gecko's prompt, by the `file://` URI passed to install. */
    private val links = HashMap<String, LinkInstall>()

    private val prompts = mutableSetOf<ViaDialog>()

    fun attach() { manager.ui = this }
    fun detach() {
        if (manager.ui === this) manager.ui = null
        prompts.toList().forEach { it.dismiss() }
    }

    private fun showPrompt(dialog: ViaDialog, decline: () -> Unit) {
        dialog.canceledOnTouchOutside(false).onDismiss {
            prompts.remove(dialog)
            decline()
        }.show()
        if (dialog.isShowing()) prompts.add(dialog) else decline()
    }

    // --- Link installs ---

    /** Fetches an extension package URL (for engines like Chromium whose onDownload omits the stream) and installs it. */
    fun installUrl(url: String, userAgent: String?, disposition: String?, mime: String?) {
        activity.lifecycleScope.launch {
            val suffix = ExtensionFiles.primaryExtension(manager.storeInfo)
            var streamId: String? = null
            try {
                val size = withContext(Dispatchers.IO) {
                    var target = url.toHttpUrl()
                    repeat(5) {
                        val request = Request.Builder().url(target)
                        if (!userAgent.isNullOrEmpty()) request.header("User-Agent", userAgent)
                        Engines.backend.cookies.get(target.toString())?.let { request.header("Cookie", it) }
                        val response = linkClient.newCall(request.build()).execute()
                        if (response.isRedirect) {
                            target = response.use { it.header("Location")?.let(target::resolve) }
                                ?: throw IOException("Invalid extension redirect")
                        } else {
                            try {
                                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                                val input = response.body.byteStream()
                                streamId = DownloadStreamRegistry.register(activity.applicationContext, input, suffix)
                                return@withContext response.body.contentLength()
                            } finally {
                                if (streamId == null) response.close()
                            }
                        }
                    }
                    throw IOException("Too many extension redirects")
                }
                installLink(LinkInstall(url, userAgent, disposition, mime, size, checkNotNull(streamId)))
                streamId = null
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                toast(R.string.extension_error_network)
            } finally {
                streamId?.let(DownloadStreamRegistry::close)
            }
        }
    }

    fun installLink(link: LinkInstall) {
        activity.lifecycleScope.launch {
            val file = try {
                DownloadStreamRegistry.file(link.streamId)
            } catch (error: CancellationException) {
                DownloadStreamRegistry.close(link.streamId)
                throw error
            }
            if (file == null) { DownloadStreamRegistry.close(link.streamId); toast(R.string.extension_error_network); return@launch }
            val uri = file.toURI().toString().replaceFirst("file:/", "file:///")
            links[uri] = link
            try {
                val installed = manager.install(uri, InstallSource.LINK)
                toast(activity.getString(R.string.extension_installed, installed.name))
            } catch (error: CancellationException) {
                if (!link.downloading) DownloadStreamRegistry.close(link.streamId)
                throw error
            } catch (error: ExtensionInstallError) {
                if (link.downloading) return@launch
                if (error.kind != ExtensionInstallError.Kind.CANCELED) {
                    showError(error, link)
                    return@launch
                }
            } catch (error: Throwable) {
                showError(ExtensionInstallError(ExtensionInstallError.Kind.OTHER, null, error), link)
                return@launch
            } finally {
                links.remove(uri)
            }
            DownloadStreamRegistry.close(link.streamId)
        }
    }

    private fun download(link: LinkInstall) {
        link.downloading = true
        tabs.download(link)
    }

    private fun showError(error: ExtensionInstallError, link: LinkInstall?) {
        if (!alive) { link?.let { DownloadStreamRegistry.close(it.streamId) }; return }
        val dialog = ViaDialog(activity).title(R.string.extension_install_failed).message(errorMessage(activity, error))
            .positive(android.R.string.ok)
        if (link != null) {
            dialog.neutral(R.string.action_download_file) { download(link) }
                .onDismiss { if (!link.downloading) DownloadStreamRegistry.close(link.streamId) }
        }
        dialog.show()
    }

    // --- ExtensionUi ---

    override fun onPrompt(prompt: ExtensionPrompt) {
        if (!alive) { prompt.deny(); return }
        val name = prompt.extension.name
        val lines = prompt.permissionMessages.ifEmpty {
            ExtensionPermissions.lines(activity, prompt.permissions, prompt.origins)
        }
        val data = ExtensionPermissions.dataLines(activity, prompt.dataCollection)
        val message = buildString {
            if (prompt.kind == ExtensionPrompt.Kind.INSTALL && prompt.extension.version.isNotEmpty())
                append(activity.getString(R.string.info_version)).append(": ").append(prompt.extension.version).append("\n\n")
            if (lines.isNotEmpty()) {
                append(activity.getString(when (prompt.kind) {
                    ExtensionPrompt.Kind.INSTALL -> R.string.extension_install_permissions
                    ExtensionPrompt.Kind.UPDATE -> R.string.extension_update_permissions
                    ExtensionPrompt.Kind.OPTIONAL -> R.string.extension_optional_request
                }, name))
                lines.forEach { append("\n• ").append(it) }
            }
            if (data.isNotEmpty()) {
                if (isNotEmpty()) append("\n\n")
                append(activity.getString(R.string.extension_data_collection))
                data.forEach { append("\n• ").append(it) }
            }
        }.trim()
        val dialog = ViaDialog(activity).title(if (prompt.kind == ExtensionPrompt.Kind.INSTALL)
            activity.getString(R.string.extension_install_title, name) else name)
        if (message.isNotEmpty()) dialog.message(message)
        dialog.positive(when (prompt.kind) {
            ExtensionPrompt.Kind.INSTALL -> R.string.extension_add
            ExtensionPrompt.Kind.UPDATE -> R.string.update
            ExtensionPrompt.Kind.OPTIONAL -> R.string.allow
        }) { _, _ -> prompt.allow() }
        dialog.negative(android.R.string.cancel) { prompt.deny() }
        val link = prompt.sourceUri?.substringAfterLast('/')?.let { n -> links.entries.firstOrNull { it.key.endsWith("/$n") }?.value }
        if (prompt.kind == ExtensionPrompt.Kind.INSTALL && link != null) {
            dialog.neutral(R.string.action_download_file) { download(link); prompt.deny() }
        }
        showPrompt(dialog, prompt::deny)
    }

    override fun onConfirmDialog(
        title: String,
        message: String,
        okLabel: String?,
        cancelLabel: String?,
        respond: (Boolean) -> Unit,
    ): Boolean {
        if (!alive) {
            respond(false)
            return true
        }
        var answered = false
        fun finish(accepted: Boolean) {
            if (answered) return
            answered = true
            respond(accepted)
        }
        val dialog = ViaDialog(activity).title(title.ifEmpty { activity.getString(R.string.settings_extensions) })
        if (message.isNotEmpty()) dialog.message(message)
        if (!okLabel.isNullOrEmpty()) {
            dialog.positive(okLabel) { _, _ -> finish(true) }
        } else {
            dialog.positive(android.R.string.ok) { _, _ -> finish(true) }
        }
        if (!cancelLabel.isNullOrEmpty()) {
            dialog.negative(cancelLabel) { finish(false) }
        } else {
            dialog.negative(android.R.string.cancel) { finish(false) }
        }
        showPrompt(dialog) { finish(false) }
        return true
    }

    override fun showPopup(title: String, createView: (Context) -> View, onClosed: () -> Unit): PopupHandle? {
        if (!alive) return null
        val host = ViaDialog.resolveHost(activity) ?: return null
        var closed = false
        fun closeOnce() {
            if (!closed) {
                closed = true
                onClosed()
            }
        }
        val remove = host.show { dismiss ->
            val popupHeight = (LocalConfiguration.current.screenHeightDp * 3 / 5).dp
            DisposableEffect(Unit) { onDispose { closeOnce() } }
            ViaWindow(
                onDismissRequest = dismiss,
                menuGravity = Gravity.BOTTOM,
                windowWidthPx = ViewGroup.LayoutParams.MATCH_PARENT,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(popupHeight)
                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius)),
                ) {
                    BasicText(
                        text = title,
                        style = ViaTheme.typography.dialogTitle.copy(
                            color = ViaTheme.colors.primaryText,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                    )
                    AndroidView(
                        factory = { ctx -> createView(ctx) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            }
        }
        return PopupHandle { remove(); closeOnce() }
    }

    override fun openTab(active: Boolean): EnginePage? = if (alive) tabs.openTab(active) else null
    override fun openUrl(url: String) { if (alive) tabs.openUrl(url) }
    override fun selectTab(page: EnginePage) { if (alive) tabs.select(page) }
    override fun closeTab(page: EnginePage) { if (alive) tabs.close(page) }

    override fun onDownload(download: dev.ujhhgtg.via.engine.ExtensionDownload) {
        if (!alive) {
            runCatching { download.body.close() }
            download.finish(dev.ujhhgtg.via.engine.ExtensionDownload.Outcome.CANCELED)
            return
        }
        tabs.download(download)
    }

    override fun onInstallFailed(error: ExtensionInstallError) { if (alive) showError(error, null) }

    override fun onProcessDisabled(restart: () -> Unit) {
        if (!alive) { restart(); return }
        ViaDialog(activity).title(R.string.settings_extensions).message(R.string.extension_process_disabled)
            .positive(R.string.extension_restart) { _, _ -> restart() }.negative(android.R.string.cancel).show()
    }

    // --- Actions sheet ---

    /** The menu's Extensions entry: each extension's action for [page]'s tab. */
    fun showActions(page: EnginePage?) {
        if (!alive) return
        val actions = page?.let(manager::actions).orEmpty()
        val dialog = ViaDialog(activity).title(R.string.settings_extensions)
        if (actions.isEmpty()) {
            dialog.message(if (BrowserPreferences(activity).extensionsEnabled) R.string.extension_actions_empty else R.string.extension_actions_off)
                .positive(R.string.settings) { _, _ -> tabs.openSettings() }
                .negative(android.R.string.cancel).show()
            return
        }
        dialog.customContent {
            val density = LocalDensity.current
            val iconPx = with(density) { 24.dp.roundToPx() }
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                items(actions, key = { it.extensionId }) { action ->
                    var icon by remember(action.extensionId) { mutableStateOf<Bitmap?>(null) }
                    LaunchedEffect(action.extensionId) {
                        icon = runCatching { action.loadIcon(iconPx) }.getOrNull()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .alpha(if (action.enabled) 1f else 0.5f)
                            .clickable(enabled = action.enabled) {
                                dialog.dismiss()
                                if (page != null) manager.clickAction(page, action.extensionId)
                            }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val bmp = icon
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            ViaSkinIcon(
                                resId = R.drawable.puzzle,
                                contentDescription = null,
                                tint = ViaTheme.colors.secondaryText,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        BasicText(
                            text = action.title ?: action.extensionName,
                            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (!action.badgeText.isNullOrEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            BasicText(
                                text = action.badgeText!!,
                                style = ViaTheme.typography.rowSummary.copy(
                                    fontSize = 11.sp,
                                    color = action.badgeTextColor?.let(::Color) ?: Color.White,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(action.badgeBackground?.let(::Color) ?: Color(0xFF5A5A5A))
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }
        dialog.negative(R.string.settings) { tabs.openSettings() }.show()
    }

    private fun toast(resource: Int) = ViaToast.show(activity, resource)
    private fun toast(text: String) = ViaToast.makeText(activity, text, ViaToast.LENGTH_SHORT).show()

    companion object {
        private val linkClient by lazy { OkHttpClient.Builder().followRedirects(false).build() }

        fun errorMessage(context: Context, error: ExtensionInstallError): String = context.getString(when (error.kind) {
            ExtensionInstallError.Kind.NETWORK -> R.string.extension_error_network
            ExtensionInstallError.Kind.CORRUPT -> R.string.extension_error_corrupt
            ExtensionInstallError.Kind.UNSIGNED -> R.string.extension_error_unsigned
            ExtensionInstallError.Kind.INCOMPATIBLE -> R.string.extension_error_incompatible
            ExtensionInstallError.Kind.BLOCKLISTED -> R.string.extension_error_blocklisted
            else -> R.string.extension_install_failed
        })

        /** Installs a picked document. The copy is removed once the engine has read it. */
        suspend fun installFile(context: Context, manager: ExtensionManager, uri: android.net.Uri) =
            withContext(Dispatchers.IO) { ExtensionFiles.copy(context, uri, manager.storeInfo) }.let { file ->
                try { manager.install(file.toURI().toString().replaceFirst("file:/", "file:///"), InstallSource.FILE) }
                finally { applicationIoScope.launch { file.delete() } }
            }
    }
}

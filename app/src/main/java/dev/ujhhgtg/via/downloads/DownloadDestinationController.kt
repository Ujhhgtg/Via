package dev.ujhhgtg.via.downloads

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.URLUtil
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.common.LocalNetworkAccess
import dev.ujhhgtg.via.common.launchIo
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.settings.ExternalDownloadManagers
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import kotlinx.coroutines.launch

/** c8.s6.Xa/na/f8/B4/Q4/M8. */
class DownloadDestinationController(
    private val activity: ComponentActivity,
    private val isBrowserVisible: () -> Boolean = { !activity.isFinishing && !activity.isDestroyed },
    private val onStarted: (Long) -> Unit,
) {
    /** s6.Xa's page-side downloads (blob: and wormhole streams); returns true when the page takes over. */
    var interceptPageDownload: ((DownloadRequest, ExternalDownloadManagers.Manager?) -> Boolean)? = null
    private data class Pending(val request: DownloadRequest, val length: Long)
    private var pending: Pending? = null

    private val notifications: ActivityResultLauncher<String> = activity.activityResultRegistry.register(
        "via_download_notifications",
        ActivityResultContracts.RequestPermission(),
    ) { }

    private val tree: ActivityResultLauncher<Uri?> = activity.activityResultRegistry.register(
        "via_download_tree",
        object : ActivityResultContracts.OpenDocumentTree() {
            override fun createIntent(context: Context, input: Uri?): Intent = super.createIntent(context, input)
                .addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        },
    ) { uri ->
        if (uri != null) {
            activity.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            BrowserPreferences(activity).downloadDirectory = uri.toString()
            val previous = pending
            pending = null
            if (previous != null) show(previous.request, previous.length)
        } else {
            pending?.let { pending = null; it.request.streamId?.let(DownloadStreamRegistry::close) }
        }
    }

    fun dispose() {
        notifications.unregister()
        tree.unregister()
    }

    fun show(request: DownloadRequest, length: Long = request.contentLength) {
        if (activity.isFinishing || activity.isDestroyed) {
            request.streamId?.let { DownloadStreamRegistry.close(it) }
            return
        }
        val manager = selectedManager(activity)
        if (request.streamId == null && manager != null && manager.packageName != "system" && manager.packageName != "rpc" &&
            ExternalDownloadManagers.sendLink(activity, manager, request.url)
        ) return
        val check = { allowed: Boolean ->
            if (!activity.isFinishing && !activity.isDestroyed && isBrowserVisible()) {
                if (allowed) showPrepared(request, length) else ViaToast.show(activity, R.string.title_permission_denied)
            } else {
                request.streamId?.let { DownloadStreamRegistry.close(it) }
                Unit
            }
        }
        if (request.streamId != null) check(true) else LocalNetworkAccess.check(activity, request.url, completed = check)
    }

    private fun showPrepared(request: DownloadRequest, length: Long) {
        if (Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            runCatching { notifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
        if (request.streamId == null && interceptPageDownload?.invoke(request, selectedManager(activity)) == true) return
        val directory = BrowserPreferences(activity).downloadDirectory
        if (directory.startsWith("content://") && !activity.contentResolver.persistedUriPermissions.any {
                it.uri == directory.toUri() && it.isWritePermission
            }
        ) {
            reselect(Pending(request, length))
            return
        }
        DownloadConfirmation.show(
            activity,
            DownloadCoordinator.get(activity),
            request,
            length,
            onRequest = ::submit,
            onStarted = onStarted,
        )
    }

    private fun submit(request: DownloadRequest) {
        val submit = { allowed: Boolean ->
            if (!activity.isFinishing && !activity.isDestroyed) {
                if (allowed) submitPrepared(request) else ViaToast.show(activity, R.string.title_permission_denied)
            } else {
                request.streamId?.let { DownloadStreamRegistry.close(it) }
                Unit
            }
        }
        if (request.streamId != null) submit(true) else LocalNetworkAccess.check(activity, request.url, completed = submit)
    }

    private fun submitPrepared(request: DownloadRequest) {
        val manager = selectedManager(activity)
        if (request.streamId == null && manager?.packageName == "system") {
            if (!URLUtil.isNetworkUrl(request.url)) { ViaToast.show(activity, R.string.cannot_download); return }
            activity.lifecycleScope.launch {
                val id = ExternalDownloadManagers.downloadWithSystem(activity, request.url, request.fileName.orEmpty(), request.userAgent, request.mimeType)
                if (id > 0) ViaToast.show(activity, R.string.download_pending, actionText = R.string.view_downloads) {
                    ExternalDownloadManagers.openDownloads(activity, "system")
                } else ViaToast.show(activity, R.string.download_failed)
            }
            return
        }
        if (request.streamId == null && manager?.packageName == "rpc") {
            if (!URLUtil.isNetworkUrl(request.url)) ViaToast.show(activity, R.string.cannot_download)
            return
        }
        val directory = BrowserPreferences(activity).downloadDirectory
        val original = DownloadRecord(
            name = request.fileName.orEmpty(),
            url = request.url,
            mimeType = request.mimeType,
            path = request.directory ?: request.path ?: directory,
            fileUri = request.fileUri,
            totalSize = request.contentLength,
        )
        activity.launchIo({ DownloadFiles.prepare(activity.applicationContext, original, directory) }, { prepared ->
            when (prepared.status) {
                2 -> {
                    request.streamId?.let(DownloadStreamRegistry::close)
                    ViaToast.show(activity, R.string.download_failed)
                }
                3 -> if (request.streamId != null) reselect(Pending(request, request.contentLength))
                else ViaToast.show(activity, R.string.title_permission_denied, actionText = R.string.grant) {
                    reselect(Pending(request, request.contentLength))
                }
                else -> {
                    val destination = prepared.record
                    val id = DownloadCoordinator.get(activity).enqueue(
                        request.copy(
                            fileName = destination.name,
                            directory = destination.path,
                            path = destination.path,
                            fileUri = destination.fileUri,
                        ),
                    )
                    if (id > 0) onStarted(id)
                }
            }
        }, {
            request.streamId?.let(DownloadStreamRegistry::close)
            android.util.Log.w("ViaDownloads", "Download destination preparation failed", it)
        })
    }

    private fun selectedManager(context: Context) = ExternalDownloadManagers.managers.firstOrNull {
        it.packageName == BrowserPreferences(context).downloadManager
    }

    private fun reselect(request: Pending) {
        pending = null
        val directory = BrowserPreferences(activity).downloadDirectory
        val discard = { pending = null; request.request.streamId?.let(DownloadStreamRegistry::close); Unit }
        if (!directory.startsWith("content://")) { discard(); return }
        pending = request
        ViaDialog(activity).title(R.string.title_permission_denied)
            .message(R.string.message_reselect_download_location)
            .positive(android.R.string.ok) { _, _ ->
                pending = request
                runCatching { tree.launch(directory.toUri()) }.onFailure { discard() }
            }.negative(android.R.string.cancel) { discard() }.onCancel { discard() }.show()
    }
}

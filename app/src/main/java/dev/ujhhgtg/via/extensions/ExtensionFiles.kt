package dev.ujhhgtg.via.extensions

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dev.ujhhgtg.via.downloads.DownloadFiles
import dev.ujhhgtg.via.engine.ExtensionStoreInfo
import java.io.File

/** Extension packages that pass through Via: link responses and picked files. */
object ExtensionFiles {
    const val MIME = "application/x-xpinstall"
    const val CRX_MIME = "application/x-chrome-extension"

    private val defaultStore = ExtensionStoreInfo(
        storeUrl = "https://addons.mozilla.org/android/",
        storeName = "addons.mozilla.org",
        primaryMimeType = MIME,
        packageExtensions = setOf(".xpi"),
    )

    /** A link response is an extension package by its engine MIME type or package suffix from a web server. */
    fun isPackage(
        url: String,
        mime: String?,
        disposition: String?,
        storeInfo: ExtensionStoreInfo = defaultStore,
    ): Boolean {
        val type = mime?.substringBefore(';')?.trim()
        if (type.equals(storeInfo.primaryMimeType, ignoreCase = true)) return true
        val web = url.startsWith("https://", true) || url.startsWith("http://", true)
        val generic = type.isNullOrEmpty() || type.equals("application/octet-stream", true) || type.equals("application/zip", true)
        // Only recognize dedicated package extensions (e.g. .xpi / .crx) on web links, never generic .zip links.
        if (!web || !generic) return false
        val name = DownloadFiles.name(url, disposition, null)
        return storeInfo.packageExtensions.any { !it.equals(".zip", true) && name.endsWith(it, true) }
    }

    fun primaryExtension(storeInfo: ExtensionStoreInfo = defaultStore): String =
        storeInfo.packageExtensions.firstOrNull { !it.equals(".zip", ignoreCase = true) }
            ?: storeInfo.packageExtensions.firstOrNull()
            ?: ".xpi"

    /** Resolves an appropriate suffix for a picked document URI (preserving `.crx`, `.zip`, `.xpi`). */
    private fun resolveSuffix(context: Context, uri: Uri, storeInfo: ExtensionStoreInfo): String {
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
        if (!displayName.isNullOrEmpty()) {
            val matched = storeInfo.packageExtensions.firstOrNull { displayName.endsWith(it, ignoreCase = true) }
            if (matched != null) return matched
        }
        return primaryExtension(storeInfo)
    }

    /** Copies a picked document into the cache, since engines install from `file://` URIs. Worker thread. */
    fun copy(context: Context, uri: Uri, storeInfo: ExtensionStoreInfo = defaultStore): File {
        val suffix = resolveSuffix(context, uri, storeInfo)
        val file = File.createTempFile("via-ext-", suffix, context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
                ?: throw java.io.IOException("Cannot read $uri")
        } catch (error: Throwable) { file.delete(); throw error }
        return file
    }

    /** Removes package copies left by an earlier process. */
    fun cleanup(context: Context) {
        context.cacheDir.listFiles { file ->
            file.name.startsWith("via-ext-") || file.name.startsWith("via-xpi-")
        }?.forEach(File::delete)
    }
}

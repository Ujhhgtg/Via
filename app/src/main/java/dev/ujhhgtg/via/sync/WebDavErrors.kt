package dev.ujhhgtg.via.sync

import android.content.Context
import dev.ujhhgtg.via.R
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLPeerUnverifiedException

/** 20 granular WebDAV failure categories aligned with Via 7.7.0 wormhole. */
enum class WebDavFailure(val fatal: Boolean = false) {
    UNAUTHORIZED(fatal = true),
    FORBIDDEN,
    NOT_FOUND,
    METHOD_NOT_ALLOWED,
    PROXY_AUTH(fatal = true),
    TOO_LARGE,
    LOCKED,
    RATE_LIMITED(fatal = true),
    UNAVAILABLE(fatal = true),
    NO_SPACE,
    CERTIFICATE(fatal = true),
    TLS(fatal = true),
    UNKNOWN_HOST(fatal = true),
    CONNECTION(fatal = true),
    NO_ROUTE(fatal = true),
    TIMEOUT,
    SOCKET,
    EOF,
    REQUEST,
    SYNC,
}

class WebDavException(
    message: String,
    val status: Int = 0,
    val method: String? = null,
    val httpStatus: Int = status,
    val reason: String? = null,
    cause: Throwable? = null,
) : IOException(message, cause) {
    val kind: WebDavFailure? = classifyCause(cause)
    val exceptionTypes: String? = buildExceptionChain(cause)

    val failure: WebDavFailure
        get() = when (httpStatus) {
            401 -> WebDavFailure.UNAUTHORIZED
            403 -> WebDavFailure.FORBIDDEN
            404 -> WebDavFailure.NOT_FOUND
            405 -> WebDavFailure.METHOD_NOT_ALLOWED
            407 -> WebDavFailure.PROXY_AUTH
            413 -> WebDavFailure.TOO_LARGE
            423 -> WebDavFailure.LOCKED
            429 -> WebDavFailure.RATE_LIMITED
            503 -> WebDavFailure.UNAVAILABLE
            507 -> WebDavFailure.NO_SPACE
            else -> kind ?: if (httpStatus == 0 && method == null) WebDavFailure.SYNC else WebDavFailure.REQUEST
        }

    val isFatal: Boolean get() = failure.fatal

    companion object {
        private val KNOWN_REASONS = setOf(
            "Bad Request", "Not Acceptable", "Request Timeout", "Conflict", "Gone",
            "Length Required", "Precondition Failed", "URI Too Long", "Unsupported Media Type",
            "Range Not Satisfiable", "Unprocessable Entity", "Unprocessable Content",
            "Failed Dependency", "Upgrade Required", "Precondition Required",
            "Request Header Fields Too Large", "Moved Permanently", "Found", "See Other",
            "Not Modified", "Temporary Redirect", "Permanent Redirect",
            "Internal Server Error", "Not Implemented", "Bad Gateway",
            "Gateway Timeout", "HTTP Version Not Supported", "Loop Detected",
        )

        private val KNOWN_IO_MESSAGES = setOf(
            "unexpected end of stream",
            "Cannot replace download",
            "stream was reset",
            "Required SETTINGS preface not received",
            "Too many follow-up requests",
        )

        fun fromHttp(method: String, httpStatus: Int, reason: String?, mappedStatus: Int = httpStatus): WebDavException =
            WebDavException(
                message = "WebDAV HTTP $httpStatus",
                status = mappedStatus,
                method = method,
                httpStatus = httpStatus,
                reason = reason?.takeIf { it in KNOWN_REASONS },
            )

        fun fromIo(method: String, error: IOException): WebDavException =
            WebDavException(
                message = error.message?.takeIf { it in KNOWN_IO_MESSAGES }.orEmpty(),
                status = 0,
                method = method,
                httpStatus = 0,
                reason = null,
                cause = error,
            )

        internal fun classifyCause(error: Throwable?): WebDavFailure? = when (error) {
            null -> null
            is SSLPeerUnverifiedException -> WebDavFailure.CERTIFICATE
            is SSLException -> {
                var cursor: Throwable? = error.cause
                var depth = 0
                var cert = false
                while (cursor != null && depth < 8) {
                    if (cursor is CertificateException) {
                        cert = true
                        break
                    }
                    cursor = cursor.cause
                    depth++
                }
                if (cert) WebDavFailure.CERTIFICATE else WebDavFailure.TLS
            }
            is UnknownHostException -> WebDavFailure.UNKNOWN_HOST
            is ConnectException -> WebDavFailure.CONNECTION
            is NoRouteToHostException -> WebDavFailure.NO_ROUTE
            is SocketTimeoutException -> WebDavFailure.TIMEOUT
            is SocketException -> WebDavFailure.SOCKET
            is EOFException -> WebDavFailure.EOF
            else -> null
        }

        private fun buildExceptionChain(error: Throwable?): String? {
            if (error == null) return null
            val names = LinkedHashSet<String>()
            var cursor: Throwable? = error
            var depth = 0
            while (cursor != null && depth < 4) {
                cursor.javaClass.simpleName.takeIf(String::isNotEmpty)?.let(names::add)
                cursor = cursor.cause
                depth++
            }
            return names.takeIf { it.isNotEmpty() }?.joinToString(" → ")
        }
    }
}

class BookmarkLocked(val unknownAge: Boolean) : IllegalStateException(
    if (unknownAge) {
        "Cannot determine the age of bookmarks.html.lock. Remove it only after confirming no device is syncing."
    } else {
        "Remote bookmarks are locked"
    },
)

class BookmarkSyncConflict(
    val modifiedMillis: Long,
    val remoteDigest: String,
    val localDigest: String,
) : Exception("Bookmark sync conflict")

class BookmarkConflictChanged : Exception("Bookmarks changed since conflict review")

object WebDavErrorFormatter {
    fun format(context: Context, error: Throwable, operation: WebDavSync.Operation): String = when (error) {
        is BookmarkConflictChanged -> context.getString(R.string.bookmark_conflict_changed)
        is BookmarkLocked -> context.getString(
            if (error.unknownAge) R.string.webdav_lock_unknown_age else R.string.webdav_bookmarks_locked,
        )
        is WebDavException -> formatWebDav(context, error)
        else -> {
            val detail = error.message?.takeIf(String::isNotEmpty) ?: "No message"
            when (operation) {
                WebDavSync.Operation.PUSH -> "Cannot push: $detail"
                WebDavSync.Operation.PULL -> "Cannot pull: $detail"
                WebDavSync.Operation.SYNC, WebDavSync.Operation.MERGE -> "Cannot merge: $detail"
            }
        }
    }

    fun formatWebDav(context: Context, error: WebDavException): String {
        val stringRes = messageRes(error.failure)
        val base = context.getString(stringRes)
        val detail = detailSummary(error, stringRes)
        return if (detail.isEmpty()) base else context.getString(R.string.webdav_error_with_detail, base, detail)
    }

    fun messageRes(failure: WebDavFailure): Int = when (failure) {
        WebDavFailure.UNAUTHORIZED -> R.string.webdav_error_unauthorized
        WebDavFailure.FORBIDDEN -> R.string.webdav_error_forbidden
        WebDavFailure.NOT_FOUND -> R.string.webdav_error_not_found
        WebDavFailure.METHOD_NOT_ALLOWED -> R.string.webdav_error_method_not_allowed
        WebDavFailure.PROXY_AUTH -> R.string.webdav_error_proxy_auth
        WebDavFailure.TOO_LARGE -> R.string.webdav_error_too_large
        WebDavFailure.LOCKED -> R.string.webdav_error_locked
        WebDavFailure.RATE_LIMITED -> R.string.webdav_error_rate_limited
        WebDavFailure.UNAVAILABLE -> R.string.webdav_error_unavailable
        WebDavFailure.NO_SPACE -> R.string.webdav_error_no_space
        WebDavFailure.CERTIFICATE -> R.string.webdav_error_certificate
        WebDavFailure.TLS -> R.string.webdav_error_tls
        WebDavFailure.UNKNOWN_HOST -> R.string.webdav_error_unknown_host
        WebDavFailure.CONNECTION -> R.string.webdav_error_connection
        WebDavFailure.NO_ROUTE -> R.string.webdav_error_no_route
        WebDavFailure.TIMEOUT -> R.string.webdav_error_timeout
        WebDavFailure.SOCKET -> R.string.webdav_error_socket
        WebDavFailure.EOF -> R.string.webdav_error_eof
        WebDavFailure.REQUEST -> R.string.webdav_error_request
        WebDavFailure.SYNC -> R.string.webdav_error_sync
    }

    internal fun detailSummary(error: WebDavException, messageResId: Int): String {
        val core = if (error.httpStatus != 0) {
            buildString {
                append("HTTP ").append(error.httpStatus)
                if (messageResId == R.string.webdav_error_request && error.reason != null) {
                    append(' ').append(error.reason)
                }
            }
        } else {
            val types = error.exceptionTypes
            val msg = error.message.orEmpty()
            when {
                types == null -> msg
                error.kind == null && msg.isNotEmpty() -> "$types: $msg"
                else -> types
            }
        }
        val method = error.method ?: return core
        return if (core.isEmpty()) method else "$method, $core"
    }

    fun sectionLabelRes(file: String): Int? = when (file) {
        SyncDataSections.BOOKMARKS -> R.string.sync_data_bookmarks
        SyncDataSections.FAVORITES -> R.string.sync_data_favorites
        SyncDataSections.SETTINGS -> R.string.sync_data_settings
        else -> null
    }

    /** Groups identical failure messages across sections just like 7.7.0 o83.g(context). */
    fun formatOutcomeErrors(
        context: Context,
        failures: List<WebDavSync.Failure>,
        hadSuccess: Boolean,
        hasConflict: Boolean,
    ): String {
        val grouped = LinkedHashMap<String, MutableList<String>?>()
        for (failure in failures) {
            val error = failure.cause
            if (error is BookmarkSyncConflict) continue
            val text = if (error != null) format(context, error, failure.operation) else failure.description
            val fatal = error is WebDavException && error.isFatal
            val sectionRes = sectionLabelRes(failure.file)
            if (sectionRes == null || fatal) {
                grouped[text] = null
            } else {
                val label = context.getString(sectionRes)
                val existing = grouped[text]
                if (existing == null && text !in grouped) {
                    grouped[text] = mutableListOf(label)
                } else {
                    existing?.add(label)
                }
            }
        }
        val showSectionPrefix = hadSuccess || hasConflict || grouped.size > 1
        val delimiter = context.getString(R.string.sync_error_delimiter)
        return grouped.entries.joinToString("\n") { (msg, sections) ->
            if (!showSectionPrefix || sections.isNullOrEmpty()) msg
            else context.getString(R.string.sync_error_section_prefix, sections.joinToString(delimiter), msg)
        }
    }
}

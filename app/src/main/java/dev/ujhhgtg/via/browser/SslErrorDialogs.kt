package dev.ujhhgtg.via.browser

import android.app.Activity
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.SslWarningType
import dev.ujhhgtg.via.engine.SslErrorRequest
import dev.ujhhgtg.via.engine.SslErrorRequest.Kind
import dev.ujhhgtg.via.reader.PageSecurityDialogs
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import dev.ujhhgtg.via.ui.theme.viaColors
import java.util.Locale

/** e8.h0 and process-wide d8.f: error-mask policy and a single decision per host/mask. */
internal object SslErrorDialogs {
    private val choices = HashMap<String, Boolean>()
    private val pending = HashMap<String, MutableList<SslErrorRequest>>()
    private val errors = listOf(
        Triple(Kind.UNTRUSTED, SslWarningType.UNTRUSTED, R.string.ssl_warning_certificate_untrusted),
        Triple(Kind.DATE_INVALID, SslWarningType.DATE_INVALID, R.string.ssl_warning_certificate_date_invalid),
        Triple(Kind.EXPIRED, SslWarningType.EXPIRED, R.string.ssl_warning_certificate_expired),
        Triple(Kind.ID_MISMATCH, SslWarningType.DOMAIN_MISMATCH, R.string.ssl_warning_certificate_domain_mismatch),
        Triple(Kind.NOT_YET_VALID, SslWarningType.NOT_YET_VALID, R.string.ssl_warning_certificate_not_yet_valid),
        Triple(Kind.INVALID, SslWarningType.INVALID, R.string.ssl_warning_certificate_invalid),
    )

    fun show(activity: Activity, pageUrl: String?, preferences: BrowserPreferences, handler: SslErrorRequest) {
        val error = handler
        // Without a way to proceed there is nothing to ask; the engine shows its own error page.
        if (!dev.ujhhgtg.via.engine.Engines.backend.capabilities.sslProceed) { handler.cancel(); return }
        val warningTypes = errors.mapNotNullTo(LinkedHashSet()) { (kind, type, _) -> if (kind in error.errors) type else null }
        val ignored = preferences.ignoredSslWarning
        if (ignored.isNotEmpty() && ignored.containsAll(warningTypes)) { handler.proceed(); return }
        val errorHost = DocumentPolicy.host(error.url)
        val pageHost = DocumentPolicy.host(pageUrl.orEmpty())
        val host = errorHost.ifEmpty { pageHost }
        val canonicalErrorHost = dev.ujhhgtg.via.common.IpAddress.canonicalHostForCompare(errorHost).orEmpty()
        val canonicalPageHost = dev.ujhhgtg.via.common.IpAddress.canonicalHostForCompare(pageHost).orEmpty()
        val cacheHost = canonicalErrorHost.ifEmpty { canonicalPageHost }
        choices[cacheHost]?.let { allow -> if (allow) handler.proceed() else handler.cancel(); return }
        if (canonicalErrorHost.isNotEmpty() && canonicalPageHost.isNotEmpty() && canonicalErrorHost != canonicalPageHost && error.primaryError != Kind.UNTRUSTED) {
            handler.cancel(); return
        }
        val key = "$cacheHost:${warningTypes.joinToString(",") { it.id }}"
        pending[key]?.let { it += handler; return }
        pending[key] = mutableListOf(handler)

        val descriptions = errors.filter { (kind, _, _) -> kind in error.errors }
            .joinToString("") { (_, _, label) -> "- ${activity.getString(label)}\n" }
        val message = activity.getString(R.string.ssl_warning_insecure_connection_message,
            host.ifEmpty { activity.getString(R.string.the_site).lowercase(Locale.ROOT) }, descriptions)
        val dialog = ViaDialog(activity).title(R.string.title_warning)
        val start = message.indexOf(descriptions)
        val body = if (error.certificate == null || start < 0 || descriptions.isEmpty()) message else buildAnnotatedString {
            append(message)
            val accent = activity.viaColors().accent
            val link = LinkAnnotation.Clickable("certificate", TextLinkStyles(SpanStyle(color = accent))) {
                dialog.message(PageSecurityDialogs.certificateText(activity, error.certificate))
            }
            addLink(link, start, start + descriptions.length)
        }
        fun complete(allow: Boolean, remember: Boolean) {
            if (remember && cacheHost.isNotEmpty()) choices[cacheHost] = allow
            val waiting = pending.remove(key) ?: listOf(handler)
            waiting.forEach { if (allow) it.proceed() else it.cancel() }
        }
        dialog.message(body)
            .check(R.string.ssl_warning_dont_ask_again, false).cancelable(false).canceledOnTouchOutside(false)
            .positive(android.R.string.ok) { _, result -> complete(true, result.checked) }
            .negativeResult(android.R.string.cancel) { _, result -> complete(false, result.checked) }
            .show()
    }
}

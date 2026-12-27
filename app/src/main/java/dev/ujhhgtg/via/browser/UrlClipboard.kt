package dev.ujhhgtg.via.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.search.UrlInputText
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.components.ViaToastState

/**
 * Unified URL clipboard helper:
 * - Short-press ([decoded] = false): copies the canonical escaped ASCII URL. When the URL
 *   actually differs from its safely decoded readable form and the user has not muted the tip,
 *   shows a Toast reminding them they can long-press to copy the unescaped readable version,
 *   with a persistent "Don't remind me again" action.
 * - Long-press ([decoded] = true): copies the unescaped Unicode URL (decoding all valid Punycode
 *   labels without homograph suppression, while preserving reserved URI delimiters).
 */
internal object UrlClipboard {
    fun resolveForCopy(url: String, decoded: Boolean): String =
        if (decoded) UrlInputText.display(url, checkSpoof = false) else url

    fun hasReadableDifference(url: String): Boolean =
        url.isNotEmpty() && UrlInputText.hasReadableDifference(url, checkSpoof = false)

    /** Returns [action] only when [url] actually has an unescaped form; otherwise `null`. */
    fun longPressAction(url: String, action: () -> Unit): (() -> Unit)? =
        if (hasReadableDifference(url)) action else null

    /** Returns a long-press callback that copies the unescaped [url], or `null` if [url] is already unescaped. */
    fun decodedCopyAction(
        context: Context,
        url: String,
        toast: ViaToastState? = null,
        label: CharSequence? = context.getString(R.string.hint_url),
        afterCopy: (() -> Unit)? = null,
    ): (() -> Unit)? = longPressAction(url) {
        copy(context, url, decoded = true, toast = toast, label = label)
        afterCopy?.invoke()
    }

    fun shouldShowLongPressHint(url: String, decoded: Boolean, suppressed: Boolean, showHint: Boolean = true): Boolean =
        showHint && !decoded && !suppressed && hasReadableDifference(url)

    fun toastMessageRes(url: String, decoded: Boolean, suppressed: Boolean, showHint: Boolean = true): Int = when {
        decoded -> R.string.toast_copy_unescaped_url_successful
        shouldShowLongPressHint(url, decoded = false, suppressed = suppressed, showHint = showHint) ->
            R.string.toast_copy_url_long_press_hint
        else -> R.string.toast_copy_url_successful
    }

    fun copy(
        context: Context,
        url: String,
        decoded: Boolean = false,
        toast: ViaToastState? = null,
        label: CharSequence? = context.getString(R.string.hint_url),
        showHint: Boolean = true,
    ) {
        if (url.isEmpty()) return
        val value = resolveForCopy(url, decoded)
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText(label, value))

        val prefs = BrowserPreferences(context)
        val hint = shouldShowLongPressHint(url, decoded, prefs.suppressDecodedUrlCopyHint, showHint)
        val message = context.getString(toastMessageRes(url, decoded, prefs.suppressDecodedUrlCopyHint, showHint))
        val actionText = if (hint) context.getString(R.string.dont_remind_me_again) else null
        val onDismissForever: (() -> Unit)? = if (hint) {
            { prefs.suppressDecodedUrlCopyHint = true }
        } else null

        if (toast != null) {
            toast.show(
                text = message,
                actionText = actionText,
                action = onDismissForever,
            )
        } else {
            ViaToast.show(
                context = context,
                text = message,
                duration = if (hint) ViaToast.LENGTH_LONG else ViaToast.LENGTH_SHORT,
                actionText = actionText,
                action = onDismissForever,
            )
        }
    }
}

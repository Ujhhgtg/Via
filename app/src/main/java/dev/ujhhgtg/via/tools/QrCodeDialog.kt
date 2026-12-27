package dev.ujhhgtg.via.tools

import android.app.Activity
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import dev.ujhhgtg.via.ui.screens.tools.ViaQrCodeDialog

/** c8.yb: the QR page is a small Via dialog with an image and a save row. */
object QrCodeDialog {
    fun show(activity: Activity, content: String) {
        if (content.isEmpty()) return
        if (content.length > 1024) {
            ViaToast.show(
                context = activity,
                text = activity.getString(R.string.link_too_long_to_generate_qr_code),
                duration = ViaToast.LENGTH_LONG,
                actionText = activity.getString(R.string.action_copy),
                onActionLongClick = UrlClipboard.decodedCopyAction(activity, content, label = null)?.let { copyDecoded ->
                    {
                        copyDecoded()
                        true
                    }
                },
            ) {
                UrlClipboard.copy(activity, content, decoded = false, label = null)
            }
            return
        }
        ViaDialog.resolveHost(activity)?.show { dismiss ->
            ViaQrCodeDialog(content = content, onDismiss = dismiss)
        }
    }
}

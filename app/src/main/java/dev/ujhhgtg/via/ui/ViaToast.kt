package dev.ujhhgtg.via.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import dev.ujhhgtg.via.ui.components.ViaToastState
import dev.ujhhgtg.via.ui.components.findActivity

/**
 * Pure Compose toast dispatcher preserving the imperative [ViaToast] call surface for
 * non-Composable browser helpers without static host registries.
 */
object ViaToast {
    const val LENGTH_SHORT = 0
    const val LENGTH_LONG = 1

    private val main = Handler(Looper.getMainLooper())

    fun makeText(context: Context, text: CharSequence, duration: Int) = ToastHandle(context, text, duration)
    fun makeText(context: Context, resource: Int, duration: Int) = ToastHandle(context, context.getString(resource), duration)

    fun show(
        context: Context,
        text: CharSequence,
        duration: Int = LENGTH_SHORT,
        actionText: CharSequence? = null,
        onActionLongClick: (() -> Boolean)? = null,
        onCancel: (() -> Unit)? = null,
        singleLine: Boolean = false,
        action: (() -> Unit)? = null,
    ) {
        val target = resolveHost(context) ?: return
        runOnMain {
            target.show(
                text = text,
                actionText = actionText,
                singleLine = singleLine,
                onActionLongClick = onActionLongClick,
                onCancel = onCancel,
                action = action,
            )
        }
    }

    fun show(
        context: Context,
        resource: Int,
        duration: Int = LENGTH_SHORT,
        actionText: Int? = null,
        onActionLongClick: (() -> Boolean)? = null,
        onCancel: (() -> Unit)? = null,
        action: (() -> Unit)? = null,
    ) = show(
        context = context,
        text = context.getString(resource),
        duration = duration,
        actionText = actionText?.let(context::getString),
        onActionLongClick = onActionLongClick,
        onCancel = onCancel,
        action = action,
    )

    class ToastHandle internal constructor(
        private val context: Context,
        private val text: CharSequence,
        private val duration: Int,
    ) {
        fun show() = show(context, text, duration)
    }

    private fun resolveHost(context: Context): ViaToastState? =
        (context.findActivity() as? ViaUiHost)?.toastHost

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else main.post(block)
    }
}

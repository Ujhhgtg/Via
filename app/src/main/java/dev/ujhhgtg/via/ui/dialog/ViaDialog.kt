package dev.ujhhgtg.via.ui.dialog

import android.app.Activity
import android.content.DialogInterface
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.ui.ViaUiHost
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogHostState
import dev.ujhhgtg.via.ui.components.ViaDialogInputFields
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaProgressDialog

/**
 * Pure Compose dialog builder keeping Via's imperative API surface for non-UI browser controllers.
 * Every dialog renders through [ViaDialogHostState] using [ViaAlertDialog] / [ViaProgressDialog].
 */
class ViaDialog(private val activity: Activity) {
    data class Item(
        val id: Int,
        val text: String,
        val trailingAction: ViaDialogItem.IconAction? = null,
        val onLongClick: (() -> Unit)? = null,
    )
    data class Result(val selected: IntArray?, val checked: Boolean, val edit: Array<String>?)

    private var maximumWidthPx = 0
    private var title: String? = null
    private var titleIcon: Drawable? = null
    private var message by mutableStateOf<CharSequence?>(null)
    private var checkLabel: String? = null
    private var checked: Boolean? = null
    private var requireCheck = false

    private val itemsState = mutableStateOf<List<Item>?>(null)
    private var accentItems = false
    private var itemClick: ((Int) -> Unit)? = null
    private var itemLongClick: ((Int) -> Boolean)? = null

    private var singleChoiceLabels: List<String>? = null
    private var singleChoiceSelected = -1
    private var highlightOnly = false
    private var multiChoiceLabels: List<String>? = null
    private var multiChoiceSelected: IntArray = IntArray(0)

    private val inputSpecs = mutableListOf<ViaInputFieldSpec>()
    private var progressText: String? = null
    private var customComposable: (@Composable () -> Unit)? = null

    private var positive: String? = null
    private var positiveClick: ((View, Result) -> Unit)? = null
    private var negative: String? = null
    private var negativeClick: ((View) -> Unit)? = null
    private var negativeResultClick: ((View, Result) -> Unit)? = null
    private var neutral: String? = null
    private var neutralClick: ((View) -> Unit)? = null
    private var cancelable = true
    private var outsideCancelable = true
    private var dismissListener: DialogInterface.OnDismissListener? = null
    private var cancelListener: DialogInterface.OnCancelListener? = null
    private var blur = -1
    private var centered = false

    private var activeDismiss: (() -> Unit)? = null
    private var showing = false

    fun title(resource: Int) = title(activity.getString(resource))
    fun title(value: String) = apply { title = value }
    fun titleIcon(value: Drawable?) = apply { titleIcon = value }
    fun message(resource: Int) = message(activity.getString(resource))
    fun message(value: CharSequence) = apply { message = value }
    fun customContent(content: @Composable () -> Unit) = apply { customComposable = content }
    fun maximumWidth(value: Int) = apply { maximumWidthPx = value }
    fun centered(value: Boolean) = apply { centered = value }
    fun cancelable(value: Boolean) = apply { cancelable = value }
    fun canceledOnTouchOutside(value: Boolean) = apply { outsideCancelable = value }
    fun blurMode(value: Int) = apply { blur = value }
    fun onDismiss(listener: DialogInterface.OnDismissListener?) = apply { dismissListener = listener }
    fun onCancel(listener: DialogInterface.OnCancelListener?) = apply { cancelListener = listener }
    fun positive(resource: Int, callback: ((View, Result) -> Unit)? = null) = positive(activity.getString(resource), callback)
    fun positive(text: String, callback: ((View, Result) -> Unit)? = null) = apply { positive = text; positiveClick = callback }
    fun negative(resource: Int, callback: ((View) -> Unit)? = null) = negative(activity.getString(resource), callback)
    fun negative(text: String, callback: ((View) -> Unit)? = null) = apply { negative = text; negativeClick = callback; negativeResultClick = null }
    fun negativeResult(resource: Int, callback: ((View, Result) -> Unit)?) = apply {
        negative = activity.getString(resource)
        negativeClick = null
        negativeResultClick = callback
    }
    fun neutral(resource: Int, callback: ((View) -> Unit)? = null) = neutral(activity.getString(resource), callback)
    fun neutral(text: String, callback: ((View) -> Unit)? = null) = apply { neutral = text; neutralClick = callback }
    fun check(resource: Int, value: Boolean) = check(activity.getString(resource), value)
    fun check(text: String, value: Boolean) = apply { checkLabel = text; checked = value }
    fun checkRequired(value: Boolean) = apply { requireCheck = value }
    fun note(resource: Int) = apply { checkLabel = activity.getString(resource) }

    fun items(
        labels: Array<String>,
        accent: Boolean = false,
        onClick: ((Int) -> Unit)? = null,
        onLongClick: ((Int) -> Boolean)? = null,
    ) = items(labels.mapIndexed { index, text -> Item(index, text) }, accent, onClick, onLongClick)

    fun items(
        items: List<Item>,
        accent: Boolean = false,
        onClick: ((Int) -> Unit)? = null,
        onLongClick: ((Int) -> Boolean)? = null,
    ) = apply {
        itemsState.value = items
        accentItems = accent
        itemClick = onClick
        itemLongClick = onLongClick
    }

    fun replaceItems(items: List<Item>): Boolean {
        if (itemsState.value == null) return false
        runOnMain { itemsState.value = items }
        return true
    }

    fun multipleChoice(labels: Array<String>, selected: IntArray) = apply {
        multiChoiceLabels = labels.toList()
        multiChoiceSelected = selected.copyOf()
    }

    fun singleChoice(labels: Array<String>, selected: Int, onClick: ((Int) -> Unit)? = null) = apply {
        singleChoiceLabels = labels.toList()
        singleChoiceSelected = selected
        highlightOnly = false
        itemClick = onClick
    }

    fun highlightedChoice(labels: Array<String>, selected: Int, onClick: ((Int) -> Unit)? = null) = apply {
        singleChoiceLabels = labels.toList()
        singleChoiceSelected = selected
        highlightOnly = true
        itemClick = onClick
    }

    fun input(text: String?, hint: String?, lines: Int, @Suppress("UNUSED_PARAMETER") id: Int = -1) = apply {
        inputSpecs.add(ViaInputFieldSpec(initialText = text.orEmpty(), hint = hint, lines = lines))
    }


    fun progress(resource: Int) = progress(activity.getString(resource))
    fun progress(text: String) = apply { progressText = text }

    fun show() = showInternal(anchoredAt = null)

    fun showAt(x: Int, y: Int) = showInternal(anchoredAt = IntOffset(x, y))

    fun showAnchored(view: View?, x: Int = view?.width ?: 0, y: Int = (view?.height ?: 0) / 2) {
        if (view == null) {
            show()
            return
        }
        val position = IntArray(2)
        view.getLocationOnScreen(position)
        showAt(position[0] + x, position[1] + y)
    }

    private fun showInternal(anchoredAt: IntOffset?) {
        runOnMain {
            if (showing || activity.isFinishing || activity.isDestroyed) return@runOnMain
            val host = resolveHost(activity) ?: return@runOnMain
            showing = true
            val dummyDialog = object : DialogInterface {
                override fun cancel() = dismiss()
                override fun dismiss() = this@ViaDialog.dismiss()
            }
            val callbackView = activity.window.decorView
            val maxWidthDp = if (maximumWidthPx > 0) {
                (maximumWidthPx / activity.resources.displayMetrics.density).dp
            } else null

            var dismissedOnce = false
            fun notifyDismiss(cancelled: Boolean, removeEntry: () -> Unit) {
                if (dismissedOnce) return
                dismissedOnce = true
                showing = false
                activeDismiss = null
                removeEntry()
                if (cancelled) cancelListener?.onCancel(dummyDialog)
                dismissListener?.onDismiss(dummyDialog)
            }

            val removeEntry = host.show { dismissFromHost ->
                val effectiveBlur = if (blur == -1) {
                    if (anchoredAt != null) 2 else 1
                } else blur
                val pText = progressText
                if (pText != null && pText.isNotEmpty() && title == null && message == null && positive == null && negative == null) {
                    ViaProgressDialog(
                        text = pText,
                        onDismissRequest = { notifyDismiss(cancelled = true, removeEntry = dismissFromHost) },
                        cancelable = cancelable,
                        dismissOnClickOutside = outsideCancelable,
                        blurMode = effectiveBlur,
                    )
                    return@show
                }

                val currentItems = itemsState.value?.map { item ->
                    val action = item.trailingAction
                    ViaDialogItem(
                        id = item.id,
                        text = item.text,
                        trailingAction = action?.copy(
                            onClick = {
                                action.onClick()
                                notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                            },
                            onLongClick = action.onLongClick?.let { longClick ->
                                {
                                    longClick()
                                    notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                                }
                            },
                        ),
                        onLongClick = item.onLongClick?.let { longClick ->
                            {
                                longClick()
                                notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                            }
                        },
                    )
                }
                val inputs = remember {
                    mutableStateListOf<String>().apply { inputSpecs.forEach { add(it.initialText) } }
                }

                ViaAlertDialog(
                    onActionDismiss = {},
                    onDismissRequest = { notifyDismiss(cancelled = true, removeEntry = dismissFromHost) },
                    title = title,
                    titleIcon = titleIcon,
                    message = message?.toString(),
                    annotatedMessage = message as? AnnotatedString,
                    centered = centered,
                    cancelable = if (anchoredAt != null) true else cancelable,
                    dismissOnClickOutside = if (anchoredAt != null) true else outsideCancelable,
                    blurMode = effectiveBlur,
                    inputMode = inputSpecs.isNotEmpty(),
                    maxWidthDp = maxWidthDp,
                    anchoredAt = anchoredAt,
                    items = currentItems,
                    accentItems = accentItems,
                    onItemClick = if (currentItems != null) { index ->
                        itemClick?.invoke(index)
                        notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                    } else null,
                    onItemLongClick = itemLongClick?.let { handler ->
                        { index ->
                            handler(index).also { handled ->
                                if (handled) notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                            }
                        }
                    },
                    singleChoiceItems = singleChoiceLabels,
                    selectedSingleChoice = singleChoiceSelected,
                    highlightOnlyChoice = highlightOnly,
                    onSingleChoiceSelect = if (singleChoiceLabels != null && itemClick != null) { index ->
                        itemClick?.invoke(index)
                        notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                    } else null,
                    multiChoiceItems = multiChoiceLabels,
                    initialMultiChoice = multiChoiceSelected.toSet(),
                    checkLabel = checkLabel,
                    initialChecked = checked,
                    requireCheck = requireCheck,
                    positiveText = positive,
                    onPositiveClick = { selected, isChecked ->
                        val res = Result(
                            selected = if (singleChoiceLabels != null && !highlightOnly || multiChoiceLabels != null) selected else null,
                            checked = isChecked,
                            edit = if (inputSpecs.isNotEmpty()) inputs.toTypedArray() else null,
                        )
                        positiveClick?.invoke(callbackView, res)
                        notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                    },
                    negativeText = negative,
                    onNegativeResult = { isChecked ->
                        negativeClick?.invoke(callbackView)
                        negativeResultClick?.invoke(
                            callbackView,
                            Result(
                                selected = null,
                                checked = isChecked,
                                edit = if (inputSpecs.isNotEmpty()) inputs.toTypedArray() else null,
                            ),
                        )
                        notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                    },
                    neutralText = neutral,
                    onNeutralClick = {
                        neutralClick?.invoke(callbackView)
                        notifyDismiss(cancelled = false, removeEntry = dismissFromHost)
                    },
                    customContent = if (inputSpecs.isNotEmpty() || customComposable != null) {
                        {
                            if (inputSpecs.isNotEmpty()) {
                                ViaDialogInputFields(fields = inputSpecs, values = inputs)
                            }
                            customComposable?.invoke()
                        }
                    } else null,
                )
            }
            activeDismiss = {
                if (!dismissedOnce) {
                    dismissedOnce = true
                    showing = false
                    activeDismiss = null
                    removeEntry()
                    dismissListener?.onDismiss(dummyDialog)
                }
            }
        }
    }

    fun dismiss() {
        runOnMain { activeDismiss?.invoke() }
    }

    fun isShowing(): Boolean = showing

    companion object {
        private val main = Handler(Looper.getMainLooper())

        fun resolveHost(activity: Activity): ViaDialogHostState? =
            (activity as? ViaUiHost)?.dialogHost

        private fun runOnMain(block: () -> Unit) {
            if (Looper.myLooper() == Looper.getMainLooper()) block()
            else main.post(block)
        }
    }
}

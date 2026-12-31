package dev.ujhhgtg.via.ui.components

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager.LayoutParams
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.util.function.Consumer

private class ViaComponentDialog(
    context: Context,
    private var onDismiss: () -> Unit,
    private var dismissOnBack: Boolean,
) : ComponentDialog(context, R.style.Via_Dialog_Window) {
    init {
        onBackPressedDispatcher.addCallback(this) {
            if (dismissOnBack) onDismiss()
        }
    }

    fun updateBehavior(onDismiss: () -> Unit, dismissOnBack: Boolean, dismissOnClickOutside: Boolean) {
        this.onDismiss = onDismiss
        this.dismissOnBack = dismissOnBack
        setCancelable(dismissOnBack)
        setCanceledOnTouchOutside(dismissOnClickOutside)
    }

    override fun cancel() {
        onDismiss()
    }
}

/**
 * Native dialog window hosting Compose content with SurfaceFlinger cross-window blur
 * and native window animations so WebView/GeckoView surfaces behind the dialog are never
 * recorded into cross-window RenderNodes.
 */
@SuppressLint("RtlHardcoded")
@Composable
internal fun ViaWindow(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = true),
    blurMode: Int = 1,
    anchor: IntOffset? = null,
    edgeMargin: Dp = 12.dp,
    decorTranslationY: Float = 0f,
    menuGravity: Int? = null,
    windowWidthPx: Int = LayoutParams.WRAP_CONTENT,
    showAboveIme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val hostView = LocalView.current
    val density = LocalDensity.current
    val parentComposition = rememberCompositionContext()
    val isDark = ViaTheme.isDark
    val dialogColor = ViaTheme.colors.dialog
    val strokeColor = ViaTheme.colors.controlStroke
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentContent by rememberUpdatedState(content)
    val edgeMarginPx = with(density) { edgeMargin.roundToPx() }

    val dialogAndView = remember(hostView, showAboveIme) {
        val context = hostView.context
        val composeView = ComposeView(context).apply {
            setParentCompositionContext(parentComposition)
            setContent { currentContent() }
        }
        val dialog = ViaComponentDialog(
            context = context,
            onDismiss = { currentOnDismiss() },
            dismissOnBack = properties.dismissOnBackPress,
        ).apply {
            if (showAboveIme) window?.addFlags(LayoutParams.FLAG_ALT_FOCUSABLE_IM)
            window?.decorView?.let { decor ->
                decor.setViewTreeLifecycleOwner(hostView.findViewTreeLifecycleOwner())
                decor.setViewTreeViewModelStoreOwner(hostView.findViewTreeViewModelStoreOwner())
                decor.setViewTreeSavedStateRegistryOwner(hostView.findViewTreeSavedStateRegistryOwner())
            }
            setContentView(
                composeView,
                ViewGroup.LayoutParams(
                    if (windowWidthPx == LayoutParams.WRAP_CONTENT) ViewGroup.LayoutParams.WRAP_CONTENT
                    else ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ),
            )
        }
        dialog to composeView
    }
    val dialog = dialogAndView.first
    val composeView = dialogAndView.second

    SideEffect {
        dialog.updateBehavior(
            onDismiss = { currentOnDismiss() },
            dismissOnBack = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
        )
        dialog.window?.decorView?.translationY = decorTranslationY
    }

    DisposableEffect(dialog, isDark, dialogColor, strokeColor, blurMode, anchor, edgeMarginPx, menuGravity, windowWidthPx) {
        val activity = hostView.context.findActivity()
        val window = dialog.window
        var cleanupBlur: (() -> Unit)? = null
        val targetChildWidth = if (windowWidthPx == LayoutParams.WRAP_CONTENT) {
            ViewGroup.LayoutParams.WRAP_CONTENT
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        if (composeView.layoutParams?.width != targetChildWidth) {
            composeView.layoutParams = ViewGroup.LayoutParams(targetChildWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        if (window != null) {
            val background = createDialogBackground(hostView.context, dialogColor, strokeColor)
            window.setBackgroundDrawable(background)

            window.setSoftInputMode(LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            syncSystemBars(activity, hostView, window)

            val defaultDim = if (menuGravity != null) 0.2f else 0.4f
            configureWindowLayout(window, hostView, anchor, edgeMarginPx, menuGravity, defaultDim, windowWidthPx)

            if (activity != null) {
                cleanupBlur = attachWindowBlur(
                    activity = activity,
                    window = window,
                    background = background,
                    blurMode = blurMode,
                    isDark = isDark,
                    hasAnchor = anchor != null,
                    defaultDim = defaultDim,
                )
            }
        }
        if (!dialog.isShowing && (activity == null || (!activity.isFinishing && !activity.isDestroyed))) {
            dialog.show()
            window?.setLayout(windowWidthPx, LayoutParams.WRAP_CONTENT)
        }
        onDispose {
            cleanupBlur?.invoke()
        }
    }

    DisposableEffect(dialog) {
        onDispose {
            if (dialog.isShowing) dialog.dismiss()
        }
    }
}

@SuppressLint("RtlHardcoded")
private fun configureWindowLayout(
    window: Window,
    hostView: View,
    anchor: IntOffset?,
    edgeMarginPx: Int,
    menuGravity: Int?,
    defaultDim: Float,
    windowWidthPx: Int,
) {
    val attrs = window.attributes
    attrs.width = windowWidthPx
    attrs.height = LayoutParams.WRAP_CONTENT
    when {
        anchor != null -> {
            val rootInsets = ViewCompat.getRootWindowInsets(hostView)
            val statusVisible = rootInsets?.isVisible(WindowInsetsCompat.Type.statusBars()) ?: true
            val bars = rootInsets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars()) ?: Insets.NONE
            val bottomHalf = anchor.y > hostView.height / 2
            val rightHalf = anchor.x > hostView.width / 2
            val topInset = if (statusVisible || Build.VERSION.SDK_INT >= 35) bars.top else 0
            val bottomInset = if (statusVisible || Build.VERSION.SDK_INT < 35) bars.bottom else 0

            attrs.gravity = (if (bottomHalf) Gravity.BOTTOM else Gravity.TOP) or
                (if (rightHalf) Gravity.RIGHT else Gravity.LEFT)
            attrs.x = if (rightHalf) {
                (hostView.width - anchor.x - bars.right).coerceAtLeast(edgeMarginPx)
            } else {
                (anchor.x - bars.left).coerceAtLeast(edgeMarginPx)
            }
            attrs.y = if (bottomHalf) {
                (hostView.height - anchor.y - bottomInset).coerceAtLeast(0)
            } else {
                (anchor.y - topInset).coerceAtLeast(0)
            }
            attrs.flags = attrs.flags and LayoutParams.FLAG_DIM_BEHIND.inv()
            attrs.windowAnimations = R.style.Via_Dialog_Animation
        }
        menuGravity != null -> {
            attrs.gravity = menuGravity or Gravity.END
            attrs.x = 0
            attrs.y = 0
            attrs.flags = attrs.flags or LayoutParams.FLAG_DIM_BEHIND
            attrs.dimAmount = defaultDim
            attrs.windowAnimations = if (menuGravity and Gravity.TOP == Gravity.TOP) {
                R.style.Via_Menu_Top_Animation
            } else {
                R.style.Via_Menu_Bottom_Animation
            }
        }
        else -> {
            attrs.gravity = Gravity.CENTER
            attrs.x = 0
            attrs.y = 0
            attrs.flags = attrs.flags or LayoutParams.FLAG_DIM_BEHIND
            attrs.dimAmount = defaultDim
            attrs.windowAnimations = R.style.Via_Dialog_Animation
        }
    }
    window.attributes = attrs
    window.setLayout(attrs.width, attrs.height)
}

private fun createDialogBackground(context: Context, dialogColor: Color, strokeColor: Color): GradientDrawable {
    val density = context.resources.displayMetrics.density
    val strokePx = (1f * density + 0.5f).toInt().coerceAtLeast(1)
    return GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = ViaDimensions.CornerRadius.value * density
        setColor(dialogColor.toArgb())
        setStroke(strokePx, strokeColor.toArgb())
        setPadding(1, strokePx, 1, strokePx)
    }
}

private fun syncSystemBars(activity: Activity?, hostView: View, dialogWindow: Window) {
    val hostWindow = activity?.window ?: return
    val hostController = WindowCompat.getInsetsController(hostWindow, hostView)
    val dialogController = WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView)
    dialogController.isAppearanceLightStatusBars = hostController.isAppearanceLightStatusBars
    dialogController.isAppearanceLightNavigationBars = hostController.isAppearanceLightNavigationBars
    val hostInsets = ViewCompat.getRootWindowInsets(hostView)
    if (hostInsets != null && !hostInsets.isVisible(WindowInsetsCompat.Type.statusBars())) {
        dialogController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        dialogController.hide(WindowInsetsCompat.Type.systemBars())
    }
}

private fun attachWindowBlur(
    activity: Activity,
    window: Window,
    background: Drawable,
    blurMode: Int,
    isDark: Boolean,
    hasAnchor: Boolean,
    defaultDim: Float,
): () -> Unit {
    if (blurMode == 0 || Build.VERSION.SDK_INT < 31 || !BrowserPreferences(activity).blurEffect) {
        background.alpha = 255
        if (!hasAnchor) window.setDimAmount(defaultDim)
        return {}
    }
    val behind = blurMode == 1
    var fallbackActive = false
    if (behind) {
        window.addFlags(LayoutParams.FLAG_BLUR_BEHIND or LayoutParams.FLAG_DIM_BEHIND)
    }
    fun applyFallback(enabled: Boolean) {
        if (!behind) return
        fallbackActive = enabled
        activity.window.decorView.setRenderEffect(
            if (enabled) RenderEffect.createBlurEffect(30f, 30f, Shader.TileMode.MIRROR) else null,
        )
        background.alpha = if (enabled) { if (isDark) 229 else 216 } else 255
        if (!hasAnchor) window.setDimAmount(if (enabled) 0.2f else defaultDim)
    }
    val changed = Consumer<Boolean> { enabled ->
        if (!enabled) {
            if (behind) applyFallback(true) else background.alpha = 255
        } else {
            if (fallbackActive) applyFallback(false)
            background.alpha = if (isDark) 216 else 204
            if (!hasAnchor) window.setDimAmount(0.2f)
            window.setBackgroundBlurRadius(80)
            if (behind) window.attributes.blurBehindRadius = 30
            window.attributes = window.attributes
        }
    }
    var registered = false
    val listener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) {
            if (!registered) {
                registered = true
                window.windowManager.addCrossWindowBlurEnabledListener(changed)
            }
        }
        override fun onViewDetachedFromWindow(view: View) {
            if (registered) {
                registered = false
                window.windowManager.removeCrossWindowBlurEnabledListener(changed)
            }
            if (fallbackActive) applyFallback(false)
        }
    }
    window.decorView.addOnAttachStateChangeListener(listener)
    if (window.decorView.isAttachedToWindow && !registered) {
        registered = true
        window.windowManager.addCrossWindowBlurEnabledListener(changed)
    }
    return {
        window.decorView.removeOnAttachStateChangeListener(listener)
        if (registered) {
            registered = false
            window.windowManager.removeCrossWindowBlurEnabledListener(changed)
        }
        if (fallbackActive) applyFallback(false)
    }
}

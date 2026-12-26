package dev.ujhhgtg.via.ui

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import androidx.core.view.isNotEmpty
import androidx.core.view.isVisible

/** c8.f8 canvas plus c8.s6.Ka/ub/fb/U8 chrome placement and viewport policy. */
class BrowserLayout(context: Context) : FrameLayout(context) {
    private val canvas = RelativeLayout(context)
    val content = FrameLayout(context).apply { id = generateViewId() }
    val top = LinearLayout(context).apply { id = generateViewId(); orientation = LinearLayout.VERTICAL }
    val bottom = LinearLayout(context).apply { id = generateViewId(); orientation = LinearLayout.VERTICAL }
    val chromeOverlay = FrameLayout(context).apply { id = dev.ujhhgtg.via.R.id.browser_overlay_container }
    internal val progress = BrowserProgressBar(context)

    private var chromeConfigured = false
    private var addressBar: View? = null
    private var navigation: View? = null
    private var tabs: View? = null
    private var customBar: View? = null
    private var embedAddress: (View?) -> Unit = {}
    private var geometry = BrowserLayoutPolicy.Geometry(0, false, dp(48f), dp(48f))
    private val easing = PathInterpolator(.2f, .2f, .8f, .8f)
    private var keyboardVisible = false
    private var onVisibilityChanged: (Boolean) -> Unit = {}
    private val bottomCompanions = mutableListOf<View>()
    private var topInsetPadding = BrowserInsetsPolicy.EdgeInsets.ZERO
    private var bottomInsetPadding = BrowserInsetsPolicy.EdgeInsets.ZERO
    private var contentInsetPadding = BrowserInsetsPolicy.EdgeInsets.ZERO
    private var searchStripView: View? = null

    var toolbarsShown: Boolean = true
        private set
    private var settledToolbarsShown: Boolean = true
    private var animatingToolbars: Boolean = false
    var usesOverlayViewport: Boolean = false
        private set
    val mode: Int get() = geometry.mode
    val topHeight: Int get() = geometry.topHeight
    val bottomHeight: Int get() = geometry.bottomHeight
    val effectiveTopHeight: Int get() = if (topHeight > 0) topHeight + topInsetPadding.top else 0
    val effectiveBottomHeight: Int get() = if (bottomHeight > 0) bottomHeight + bottomInsetPadding.bottom else 0
    val hasVisibleTopToolbar: Boolean get() = topHeight > 0 && settledToolbarsShown
    val hasVisibleBottomToolbar: Boolean get() = bottomHeight > 0 && settledToolbarsShown && !keyboardVisible
    val tabBarEnabled: Boolean get() = geometry.tabBar

    init {
        canvas.addView(content, bounded(-1))
        canvas.addView(progress, RelativeLayout.LayoutParams(-1, progress.stripHeight).apply { addRule(RelativeLayout.BELOW, top.id); alignWithParent = true })
        canvas.addView(chromeOverlay, bounded(-1))
        canvas.addView(top, RelativeLayout.LayoutParams(-1, topHeight).apply { addRule(RelativeLayout.ALIGN_PARENT_TOP) })
        canvas.addView(bottom, RelativeLayout.LayoutParams(-1, bottomHeight).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) })
        addView(canvas, LayoutParams(-1, -1))
        val colors = context.obtainStyledAttributes(intArrayOf(android.R.attr.colorBackground))
        val background = try { colors.getColor(0, Color.WHITE) } finally { colors.recycle() }
        setChromeColor(background)
    }

    /** embedAddress mirrors g0.f/k: combined modes place address inside the navigation row. */
    fun setChrome(addressBar: View, navigation: View, tabBar: View? = null, customToolbar: View? = null, embedAddress: (View?) -> Unit = {}) {
        this.addressBar = addressBar; this.navigation = navigation; this.tabs = tabBar; this.customBar = customToolbar
        this.embedAddress = embedAddress
        chromeConfigured = false
    }

    fun configure(
        storedMode: Int,
        tabBarEnabled: Boolean,
        landscape: Boolean,
        preferTop: Boolean = false,
        customTab: Boolean = false,
        appFullscreen: Boolean = false,
        fullscreenPreference: Boolean = false,
        hideMode: Int = 0,
    ): BrowserLayoutPolicy.Geometry {
        val desired = BrowserLayoutPolicy.resolve(storedMode, tabBarEnabled, landscape, preferTop, customTab, dp(48f), dp(48f), dp(36f))
        val overlay = BrowserLayoutPolicy.overlayViewport(customTab, appFullscreen, fullscreenPreference, hideMode)
        val changed = desired != geometry || !chromeConfigured
        geometry = desired
        if (changed) {
            top.animate().cancel(); bottom.animate().cancel(); content.animate().cancel(); progress.animate().cancel()
            embedAddress(null)
            listOfNotNull(addressBar, navigation, tabs, customBar).forEach(::detach)
            top.removeAllViews(); bottom.removeAllViews()
            if (desired.mode == 1 || desired.mode == 2) addressBar?.let { embedAddress(it) }
            fun place(container: LinearLayout, view: View?, height: Int) {
                view?.let { detach(it); container.addView(it, LinearLayout.LayoutParams(-1, height)) }
            }
            when (desired.mode) {
                0 -> { place(top, addressBar, dp(48f)); place(bottom, navigation, dp(48f)) }
                1 -> { place(top, navigation, dp(48f)); if (desired.tabBar) place(top, tabs, dp(36f)) }
                2 -> { if (desired.tabBar) place(bottom, tabs, dp(36f)); place(bottom, navigation, dp(48f)) }
                3 -> { place(bottom, addressBar, dp(48f)); place(bottom, navigation, dp(48f)) }
                4 -> place(top, customBar, dp(48f))
            }
            top.layoutParams = top.layoutParams.apply { height = effectiveTopHeight }
            bottom.layoutParams = bottom.layoutParams.apply { height = effectiveBottomHeight }
            chromeConfigured = true
        }
        usesOverlayViewport = overlay
        if (!overlay) toolbarsShown = true
        animatingToolbars = false
        settledToolbarsShown = toolbarsShown
        val topH = effectiveTopHeight
        val bottomH = effectiveBottomHeight
        top.layoutParams = top.layoutParams.apply { height = topH }
        bottom.layoutParams = bottom.layoutParams.apply { height = bottomH }
        // In steady state with toolbars visible, bound content between top and bottom so
        // fixed-bottom web UI is never pushed offscreen or buried under the bottom toolbar.
        content.layoutParams = if (overlay && !toolbarsShown) RelativeLayout.LayoutParams(-1, -1) else bounded(-1)
        chromeOverlay.layoutParams = bounded(-1)
        content.translationY = 0f
        top.translationY = if (toolbarsShown) 0f else -topH.toFloat()
        bottom.translationY = if (toolbarsShown) 0f else bottomH.toFloat()
        top.visibility = if (topHeight > 0 && toolbarsShown) VISIBLE else GONE
        bottom.visibility = if (bottomHeight > 0 && toolbarsShown && !keyboardVisible) VISIBLE else GONE
        progress.translationY = 0f
        progress.layoutParams = RelativeLayout.LayoutParams(-1, progress.stripHeight).apply {
            alignWithParent = true
            if (topHeight > 0) addRule(RelativeLayout.BELOW, top.id) else addRule(RelativeLayout.ABOVE, bottom.id)
        }
        applyContentAndStripPadding()
        requestApplyInsets()
        return desired
    }

    /** Applies computed system-bar/cutout insets to top/bottom chrome and WebView content. */
    fun applyInsetsPlan(plan: BrowserInsetsPolicy.Plan) {
        topInsetPadding = plan.topToolbarPadding
        bottomInsetPadding = plan.bottomToolbarPadding
        contentInsetPadding = plan.contentPadding

        top.setPadding(topInsetPadding.left, topInsetPadding.top, topInsetPadding.right, 0)
        bottom.setPadding(bottomInsetPadding.left, 0, bottomInsetPadding.right, bottomInsetPadding.bottom)

        val topH = effectiveTopHeight
        val bottomH = effectiveBottomHeight
        if (top.layoutParams.height != topH) {
            top.layoutParams = top.layoutParams.apply { height = topH }
        }
        if (bottom.layoutParams.height != bottomH) {
            bottom.layoutParams = bottom.layoutParams.apply { height = bottomH }
        }
        if (!toolbarsShown && !animatingToolbars) {
            top.translationY = -topH.toFloat()
            bottom.translationY = bottomH.toFloat()
        }
        applyContentAndStripPadding()
    }

    private var onInsetsChanged: (BrowserInsetsPolicy.EdgeInsets) -> Unit = {}

    fun setInsetsChangedListener(listener: (BrowserInsetsPolicy.EdgeInsets) -> Unit) {
        onInsetsChanged = listener
        listener(safeAreaInsets())
    }

    fun safeAreaInsets() = BrowserInsetsPolicy.EdgeInsets(
        left = topInsetPadding.left,
        top = if (hasVisibleTopToolbar) 0 else topInsetPadding.top,
        right = topInsetPadding.right,
        bottom = if (hasVisibleBottomToolbar) 0 else bottomInsetPadding.bottom,
    )

    private fun applyContentAndStripPadding() {
        val safe = safeAreaInsets()
        chromeOverlay.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        (progress.layoutParams as? RelativeLayout.LayoutParams)?.let { lp ->
            val desiredTopMargin = if (topHeight > 0 && !hasVisibleTopToolbar) contentInsetPadding.top else 0
            if (lp.topMargin != desiredTopMargin) {
                lp.topMargin = desiredTopMargin
                progress.layoutParams = lp
            }
        }
        onInsetsChanged(safe)
        val strip = searchStripView
        val stripHeight = dp(40f)
        if (strip != null) {
            val stripBottomPad = if (hasVisibleBottomToolbar) 0 else bottomInsetPadding.bottom
            strip.setPadding(bottomInsetPadding.left, 0, bottomInsetPadding.right, stripBottomPad)
            val desiredStripHeight = stripHeight + stripBottomPad
            if (strip.layoutParams.height != desiredStripHeight) {
                strip.layoutParams = strip.layoutParams.apply { height = desiredStripHeight }
            }
            val contentBottom = if (hasVisibleBottomToolbar) {
                contentInsetPadding.bottom + stripHeight
            } else {
                maxOf(contentInsetPadding.bottom, bottomInsetPadding.bottom) + stripHeight
            }
            content.setPadding(contentInsetPadding.left, contentInsetPadding.top, contentInsetPadding.right, contentBottom)
        } else {
            content.setPadding(contentInsetPadding.left, contentInsetPadding.top, contentInsetPadding.right, contentInsetPadding.bottom)
        }
    }

    fun setChromeColor(color: Int) { setChromeColors(color, color) }
    fun setChromeColors(topColor: Int, bottomColor: Int) {
        top.setBackgroundColor(topColor)
        bottom.setBackgroundColor(bottomColor)
    }

    /**
     * c8.s6.b9/Cb: the engine quick-switch strip rides directly above the
     * content in the canvas (inserted at content+1, above the bottom toolbar),
     * and the content gains a matching bottom inset so the page is not
     * overlaid. It slides with the toolbar as a bottom companion.
     */
    fun attachSearchStrip(strip: View): Boolean {
        if (strip.parent === canvas) return false
        detachSearchStrip()
        (strip.parent as? ViewGroup)?.removeView(strip)
        canvas.addView(strip, canvas.indexOfChild(content) + 1, RelativeLayout.LayoutParams(-1, dp(40f)).apply {
            addRule(RelativeLayout.ABOVE, bottom.id)
            alignWithParent = true
        })
        searchStripView = strip
        strip.tag = SEARCH_STRIP_TAG
        addBottomCompanion(strip)
        applyContentAndStripPadding()
        return true
    }

    fun detachSearchStrip() {
        (0 until canvas.childCount).map(canvas::getChildAt).filter { it.tag == SEARCH_STRIP_TAG }.forEach { strip ->
            removeBottomCompanion(strip)
            canvas.removeView(strip)
        }
        searchStripView = null
        applyContentAndStripPadding()
    }
    fun setToolbarVisibilityListener(listener: (Boolean) -> Unit) { onVisibilityChanged = listener }
    fun addBottomCompanion(view: View) { if (view !in bottomCompanions) bottomCompanions += view }
    fun removeBottomCompanion(view: View) { bottomCompanions -= view }

    /** Expands content to full viewport cleanly during slide-out, then re-dispatches edge-to-edge insets. */
    fun hideToolbars(animated: Boolean = true) {
        if (!toolbarsShown || !usesOverlayViewport || keyboardVisible) return
        toolbarsShown = false
        top.animate().cancel(); bottom.animate().cancel(); content.animate().cancel(); progress.animate().cancel()
        val topH = effectiveTopHeight
        val bottomH = effectiveBottomHeight
        if (!animated) {
            content.layoutParams = RelativeLayout.LayoutParams(-1, -1)
            content.translationY = 0f
            finishHideToolbars()
        } else {
            animatingToolbars = true
            content.layoutParams = RelativeLayout.LayoutParams(-1, -1)
            if (topH > 0) content.translationY = topH.toFloat()
            move(content, 0f, true) {
                if (topH == 0 && bottomH == 0) finishHideToolbars()
            }
            if (topH > 0) move(top, -topH.toFloat(), true) { finishHideToolbars() }
            if (bottomH > 0) move(bottom, bottomH.toFloat(), true) { if (topH == 0) finishHideToolbars() }
        }
        val progressOffset = if (topHeight > 0) -topH.toFloat() else bottomH.toFloat()
        move(progress, progressOffset, animated) { progress.translationY = 0f }
        bottomCompanions.filter { it.isVisible }.forEach { companion -> move(companion, bottomH.toFloat(), animated) { companion.translationY = 0f } }
        chromeOverlayOffset()?.let { offset ->
            move(chromeOverlay, offset, animated) { chromeOverlay.translationY = 0f }
        }
        onVisibilityChanged(false)
    }

    private fun finishHideToolbars() {
        if (toolbarsShown) return
        animatingToolbars = false
        settledToolbarsShown = false
        if (topHeight > 0) {
            top.visibility = GONE
            top.translationY = -effectiveTopHeight.toFloat()
        }
        if (bottomHeight > 0) {
            bottom.visibility = GONE
            bottom.translationY = effectiveBottomHeight.toFloat()
        }
        requestApplyInsets()
    }

    fun showToolbars(animated: Boolean = true) {
        if (toolbarsShown || !usesOverlayViewport || keyboardVisible) return
        toolbarsShown = true
        top.animate().cancel(); bottom.animate().cancel(); content.animate().cancel(); progress.animate().cancel()
        val topH = effectiveTopHeight
        val bottomH = effectiveBottomHeight
        if (!animated) {
            if (topHeight > 0) { top.visibility = VISIBLE; top.translationY = 0f }
            if (bottomHeight > 0 && !keyboardVisible) { bottom.visibility = VISIBLE; bottom.translationY = 0f }
            finishShowToolbars()
        } else {
            animatingToolbars = true
            if (topH > 0) {
                top.visibility = VISIBLE
                top.translationY = -topH.toFloat()
                move(top, 0f, true)
                move(content, topH.toFloat(), true) { finishShowToolbars() }
            }
            if (bottomH > 0 && !keyboardVisible) {
                bottom.visibility = VISIBLE
                bottom.translationY = bottomH.toFloat()
                move(bottom, 0f, true) { if (topH == 0) finishShowToolbars() }
            }
            if (topH == 0 && bottomH == 0) finishShowToolbars()
        }
        progress.translationY = if (topHeight > 0) -topH.toFloat() else bottomH.toFloat()
        move(progress, 0f, animated)
        bottomCompanions.filter { it.isVisible }.forEach { companion -> companion.translationY = bottomH.toFloat(); move(companion, 0f, animated) }
        chromeOverlayOffset()?.let { offset ->
            chromeOverlay.translationY = offset
            move(chromeOverlay, 0f, animated)
        }
        onVisibilityChanged(true)
    }

    private fun finishShowToolbars() {
        if (!toolbarsShown) return
        animatingToolbars = false
        settledToolbarsShown = true
        content.translationY = 0f
        content.layoutParams = bounded(-1)
        requestApplyInsets()
    }

    /** s6.ha reads the attached pane's LayoutParams, including after AdMarker moves it. */
    private fun chromeOverlayOffset(): Float? {
        if (chromeOverlay.childCount != 1) return null
        val root = chromeOverlay.getChildAt(0) as? ViewGroup ?: return null
        // BrowserOverlayFragment contains the stationary scrim followed by the pane.
        val params = root.getChildAt(1)?.layoutParams as? LayoutParams ?: return null
        return if (params.gravity and Gravity.BOTTOM == Gravity.BOTTOM) effectiveBottomHeight.toFloat() else -effectiveTopHeight.toFloat()
    }

    /** c8.s6.a: IME hides the bottom container and freezes toolbar reveal/hide decisions. */
    fun setKeyboardVisible(visible: Boolean, requestInsets: Boolean = true) {
        if (visible == keyboardVisible) return
        keyboardVisible = visible
        bottom.visibility = if (bottomHeight > 0 && toolbarsShown && !keyboardVisible) VISIBLE else GONE
        if (requestInsets) requestApplyInsets()
    }

    private fun move(view: View, target: Float, animated: Boolean, ended: (() -> Unit)? = null) {
        if (!animated) { view.translationY = target; ended?.invoke(); return }
        view.animate().translationY(target).setDuration(180).setInterpolator(easing).withEndAction { ended?.invoke() }.start()
    }
    private fun bounded(height: Int) = RelativeLayout.LayoutParams(-1, height).apply { addRule(RelativeLayout.BELOW, top.id); addRule(RelativeLayout.ABOVE, bottom.id); alignWithParent = true }
    private fun detach(view: View) { (view.parent as? ViewGroup)?.removeView(view) }
    private fun dp(value: Float) = (value * resources.displayMetrics.density + .5f).toInt()

    companion object {
        const val SEARCH_STRIP_TAG = "search_strip"
    }
}

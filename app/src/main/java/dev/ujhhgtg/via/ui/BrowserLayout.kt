package dev.ujhhgtg.via.ui

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RelativeLayout
import kotlin.math.roundToInt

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
    private var minContentTop: Int = 0
    private var minContentBottom: Int = 0
    private var searchStripView: View? = null
    private var toolbarAnimator: ValueAnimator? = null
    /** 1f = fully shown, 0f = fully hidden; drives toolbars and content bounds in lockstep. */
    private var toolbarProgress: Float = 1f
    private var lastDispatchedTopInsetOverlap: Int = -1
    private var lastDispatchedBottomInsetOverlap: Int = -1

    var toolbarsShown: Boolean = true
        private set
    var usesOverlayViewport: Boolean = false
        private set
    val mode: Int get() = geometry.mode
    val topHeight: Int get() = geometry.topHeight
    val bottomHeight: Int get() = geometry.bottomHeight
    val effectiveTopHeight: Int get() = if (topHeight > 0) topHeight + topInsetPadding.top else 0
    val effectiveBottomHeight: Int get() = if (bottomHeight > 0) bottomHeight + bottomInsetPadding.bottom else 0
    val visibleTopHeight: Int get() = if (topHeight > 0) (effectiveTopHeight * toolbarProgress).roundToInt() else 0
    val visibleBottomHeight: Int get() = if (bottomHeight > 0 && !keyboardVisible) (effectiveBottomHeight * toolbarProgress).roundToInt() else 0
    val hasVisibleTopToolbar: Boolean get() = visibleTopHeight > 0
    val hasVisibleBottomToolbar: Boolean get() = visibleBottomHeight > 0
    val tabBarEnabled: Boolean get() = geometry.tabBar

    init {
        canvas.addView(content, fullBounds())
        canvas.addView(progress, RelativeLayout.LayoutParams(-1, progress.stripHeight).apply { addRule(RelativeLayout.ALIGN_PARENT_TOP) })
        canvas.addView(chromeOverlay, fullBounds())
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
            cancelToolbarAnimation()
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
            chromeConfigured = true
        }
        usesOverlayViewport = overlay
        if (!overlay) toolbarsShown = true
        cancelToolbarAnimation()
        toolbarProgress = if (toolbarsShown) 1f else 0f
        progress.translationY = 0f
        progress.layoutParams = RelativeLayout.LayoutParams(-1, progress.stripHeight).apply {
            addRule(if (topHeight > 0) RelativeLayout.ALIGN_PARENT_TOP else RelativeLayout.ALIGN_PARENT_BOTTOM)
        }
        applyToolbarFrame(requestInsetsIfNeeded = false)
        requestApplyInsets()
        return desired
    }

    /** Applies computed system-bar/cutout insets to top/bottom chrome and WebView content. */
    fun applyInsetsPlan(plan: BrowserInsetsPolicy.Plan) {
        topInsetPadding = plan.topToolbarPadding
        bottomInsetPadding = plan.bottomToolbarPadding
        contentInsetPadding = plan.contentPadding
        minContentTop = plan.minContentTop
        minContentBottom = plan.minContentBottom

        top.setPadding(topInsetPadding.left, topInsetPadding.top, topInsetPadding.right, 0)
        bottom.setPadding(bottomInsetPadding.left, 0, bottomInsetPadding.right, bottomInsetPadding.bottom)
        applyToolbarFrame(requestInsetsIfNeeded = false)
    }

    private var onInsetsChanged: (BrowserInsetsPolicy.EdgeInsets) -> Unit = {}

    fun setInsetsChangedListener(listener: (BrowserInsetsPolicy.EdgeInsets) -> Unit) {
        onInsetsChanged = listener
        listener(safeAreaInsets())
    }

    fun safeAreaInsets() = BrowserInsetsPolicy.EdgeInsets(
        left = topInsetPadding.left,
        top = maxOf(0, topInsetPadding.top - visibleTopHeight),
        right = topInsetPadding.right,
        bottom = maxOf(0, bottomInsetPadding.bottom - visibleBottomHeight),
    )

    private fun applyToolbarFrame(requestInsetsIfNeeded: Boolean) {
        val topH = effectiveTopHeight
        val bottomH = effectiveBottomHeight
        if (top.layoutParams.height != topH) {
            top.layoutParams = top.layoutParams.apply { height = topH }
        }
        if (bottom.layoutParams.height != bottomH) {
            bottom.layoutParams = bottom.layoutParams.apply { height = bottomH }
        }

        val visibleTop = visibleTopHeight
        val visibleBottom = visibleBottomHeight

        top.visibility = if (topHeight > 0 && visibleTop > 0) VISIBLE else GONE
        bottom.visibility = if (bottomHeight > 0 && !keyboardVisible && visibleBottom > 0) VISIBLE else GONE
        top.translationY = -(topH - visibleTop).toFloat()
        bottom.translationY = (bottomH - visibleBottom).toFloat()

        val safe = safeAreaInsets()
        chromeOverlay.setPadding(safe.left, safe.top, safe.right, safe.bottom)
        updateMargins(chromeOverlay, 0, visibleTop, 0, visibleBottom)
        onInsetsChanged(safe)

        val strip = searchStripView
        val stripHeight = dp(40f)
        val extraBottomForStrip: Int
        if (strip != null) {
            val stripBottomPad = maxOf(0, bottomInsetPadding.bottom - visibleBottom)
            strip.setPadding(bottomInsetPadding.left, 0, bottomInsetPadding.right, stripBottomPad)
            val desiredStripHeight = stripHeight + stripBottomPad
            val lp = strip.layoutParams as RelativeLayout.LayoutParams
            if (lp.height != desiredStripHeight || lp.bottomMargin != visibleBottom) {
                lp.height = desiredStripHeight
                lp.bottomMargin = visibleBottom
                strip.layoutParams = lp
            }
            extraBottomForStrip = stripHeight + stripBottomPad
        } else {
            extraBottomForStrip = 0
        }

        val contentTop = maxOf(minContentTop, visibleTop)
        val contentBottom = if (strip != null) {
            visibleBottom + extraBottomForStrip
        } else {
            maxOf(minContentBottom, visibleBottom)
        }
        content.translationY = 0f
        updateMargins(content, contentInsetPadding.left, contentTop, contentInsetPadding.right, contentBottom)
        content.setPadding(0, 0, 0, 0)

        (progress.layoutParams as? RelativeLayout.LayoutParams)?.let { lp ->
            val targetTop = if (topHeight > 0) contentTop else 0
            val targetBottom = if (topHeight > 0) 0 else contentBottom
            if (lp.topMargin != targetTop || lp.bottomMargin != targetBottom) {
                lp.topMargin = targetTop
                lp.bottomMargin = targetBottom
                progress.layoutParams = lp
            }
        }

        if (requestInsetsIfNeeded) {
            val topOverlap = maxOf(0, topInsetPadding.top - visibleTop)
            val bottomOverlap = maxOf(0, bottomInsetPadding.bottom - visibleBottom)
            if (topOverlap != lastDispatchedTopInsetOverlap || bottomOverlap != lastDispatchedBottomInsetOverlap) {
                lastDispatchedTopInsetOverlap = topOverlap
                lastDispatchedBottomInsetOverlap = bottomOverlap
                requestApplyInsets()
            }
        } else {
            lastDispatchedTopInsetOverlap = maxOf(0, topInsetPadding.top - visibleTop)
            lastDispatchedBottomInsetOverlap = maxOf(0, bottomInsetPadding.bottom - visibleBottom)
        }
    }

    private fun updateMargins(view: View, left: Int, top: Int, right: Int, bottom: Int) {
        val lp = (view.layoutParams as? RelativeLayout.LayoutParams) ?: fullBounds()
        if (lp.leftMargin != left || lp.topMargin != top || lp.rightMargin != right || lp.bottomMargin != bottom) {
            lp.setMargins(left, top, right, bottom)
            view.layoutParams = lp
        }
    }

    fun setChromeColor(color: Int) { setChromeColors(color, color) }
    fun setChromeColors(topColor: Int, bottomColor: Int) {
        top.setBackgroundColor(topColor)
        bottom.setBackgroundColor(bottomColor)
    }

    /**
     * c8.s6.b9/Cb: the engine quick-switch strip rides directly above the
     * bottom toolbar (or system bottom inset when hidden), and content tracks
     * above it cleanly in lockstep during toolbar animations.
     */
    fun attachSearchStrip(strip: View): Boolean {
        if (strip.parent === canvas) return false
        detachSearchStrip()
        (strip.parent as? ViewGroup)?.removeView(strip)
        canvas.addView(strip, canvas.indexOfChild(content) + 1, RelativeLayout.LayoutParams(-1, dp(40f)).apply {
            addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
        })
        searchStripView = strip
        strip.tag = SEARCH_STRIP_TAG
        addBottomCompanion(strip)
        applyToolbarFrame(requestInsetsIfNeeded = false)
        return true
    }

    fun detachSearchStrip() {
        (0 until canvas.childCount).map(canvas::getChildAt).filter { it.tag == SEARCH_STRIP_TAG }.forEach { strip ->
            removeBottomCompanion(strip)
            canvas.removeView(strip)
        }
        searchStripView = null
        applyToolbarFrame(requestInsetsIfNeeded = false)
    }
    fun setToolbarVisibilityListener(listener: (Boolean) -> Unit) { onVisibilityChanged = listener }
    fun addBottomCompanion(view: View) { if (view !in bottomCompanions) bottomCompanions += view }
    fun removeBottomCompanion(view: View) { bottomCompanions -= view }

    /** Slides toolbars out while resizing WebView margins in lockstep so content stays flush. */
    fun hideToolbars(animated: Boolean = true) {
        if (!toolbarsShown || !usesOverlayViewport || keyboardVisible) return
        toolbarsShown = false
        animateToolbars(target = 0f, animated = animated)
        onVisibilityChanged(false)
    }

    fun showToolbars(animated: Boolean = true) {
        if (toolbarsShown || !usesOverlayViewport || keyboardVisible) return
        toolbarsShown = true
        animateToolbars(target = 1f, animated = animated)
        onVisibilityChanged(true)
    }

    private fun animateToolbars(target: Float, animated: Boolean) {
        cancelToolbarAnimation()
        if (!animated || toolbarProgress == target) {
            toolbarProgress = target
            applyToolbarFrame(requestInsetsIfNeeded = false)
            requestApplyInsets()
            return
        }
        val start = toolbarProgress
        val duration = (kotlin.math.abs(target - start) * 180f).toLong().coerceAtLeast(1L)
        toolbarAnimator = ValueAnimator.ofFloat(start, target).apply {
            this.duration = duration
            interpolator = easing
            addUpdateListener {
                toolbarProgress = it.animatedValue as Float
                applyToolbarFrame(requestInsetsIfNeeded = true)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (toolbarAnimator === animation) toolbarAnimator = null
                    if (!cancelled) {
                        toolbarProgress = target
                        applyToolbarFrame(requestInsetsIfNeeded = false)
                        requestApplyInsets()
                    }
                }
            })
            start()
        }
    }

    private fun cancelToolbarAnimation() {
        toolbarAnimator?.cancel()
        toolbarAnimator = null
        top.animate().cancel()
        bottom.animate().cancel()
        content.animate().cancel()
        progress.animate().cancel()
    }

    /** c8.s6.a: IME hides the bottom container and freezes toolbar reveal/hide decisions. */
    fun setKeyboardVisible(visible: Boolean, requestInsets: Boolean = true) {
        if (visible == keyboardVisible) return
        keyboardVisible = visible
        applyToolbarFrame(requestInsetsIfNeeded = false)
        if (requestInsets) requestApplyInsets()
    }

    private fun fullBounds() = RelativeLayout.LayoutParams(-1, -1)
    private fun detach(view: View) { (view.parent as? ViewGroup)?.removeView(view) }
    private fun dp(value: Float) = (value * resources.displayMetrics.density + .5f).toInt()

    companion object {
        const val SEARCH_STRIP_TAG = "search_strip"
    }
}

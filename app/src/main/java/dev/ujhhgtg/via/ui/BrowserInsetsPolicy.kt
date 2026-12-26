package dev.ujhhgtg.via.ui

/**
 * Computes native chrome padding, WebView container padding, and the remaining WindowInsets
 * forwarded to WebView so CSS `env(safe-area-inset-*)` and IME visual-viewport behavior work
 * consistently across all toolbar modes, auto-hide states, and WebView versions (144+ and <144).
 */
object BrowserInsetsPolicy {
    data class EdgeInsets(
        val left: Int = 0,
        val top: Int = 0,
        val right: Int = 0,
        val bottom: Int = 0,
    ) {
        val isEmpty: Boolean get() = left == 0 && top == 0 && right == 0 && bottom == 0

        companion object {
            val ZERO = EdgeInsets()
        }
    }

    /**
     * WebView capability tiers from Chromium's Android WebView inset milestones:
     * - M144+: systemBars + displayCutout forwarded to CSS safe-area-inset-* in all WebViews.
     * - M139+: ime() forwarded to WebView visual viewport / interactive-widget.
     * - M136–M143: systemBars + displayCutout forwarded in fullscreen WebViews only.
     * - <M136: displayCutout in fullscreen with viewport-fit=cover; native padding elsewhere.
     */
    data class EngineInsets(
        val systemBarsInNonFullscreen: Boolean,
        val systemBarsInFullscreen: Boolean,
        val nativeIme: Boolean,
    ) {
        companion object {
            fun forEngine(backendId: String, majorVersion: Int): EngineInsets {
                if (backendId != "webview") {
                    return EngineInsets(
                        systemBarsInNonFullscreen = false,
                        systemBarsInFullscreen = false,
                        nativeIme = false,
                    )
                }
                return EngineInsets(
                    systemBarsInNonFullscreen = majorVersion >= 144,
                    systemBarsInFullscreen = majorVersion >= 136,
                    nativeIme = majorVersion >= 139,
                )
            }
        }
    }

    data class Input(
        val statusBar: EdgeInsets,
        val navBar: EdgeInsets,
        val cutout: EdgeInsets,
        val tappable: EdgeInsets,
        val ime: EdgeInsets,
        val imeVisible: Boolean,
        val hasTopToolbar: Boolean,
        val hasBottomToolbar: Boolean,
        val fullscreen: Boolean,
        val edgeToEdgeStatusBar: Boolean,
        val engine: EngineInsets,
    )

    data class Plan(
        val topToolbarPadding: EdgeInsets,
        val bottomToolbarPadding: EdgeInsets,
        val contentPadding: EdgeInsets,
        val webViewStatusBar: EdgeInsets,
        val webViewNavBar: EdgeInsets,
        val webViewCutout: EdgeInsets,
        val webViewImeBottom: Int,
    )

    fun resolve(input: Input): Plan {
        val sideLeft = maxOf(input.statusBar.left, input.navBar.left, input.cutout.left)
        val sideRight = maxOf(input.statusBar.right, input.navBar.right, input.cutout.right)

        val topToolbarPadding = EdgeInsets(
            left = sideLeft,
            top = maxOf(input.statusBar.top, input.cutout.top),
            right = sideRight,
            bottom = 0,
        )
        val bottomToolbarPadding = EdgeInsets(
            left = sideLeft,
            top = 0,
            right = sideRight,
            bottom = maxOf(input.navBar.bottom, input.cutout.bottom),
        )

        // --- TOP EDGE ---
        val contentTop: Int
        val webStatusTop: Int
        val webCutoutTop: Int
        when {
            input.hasTopToolbar -> {
                contentTop = 0
                webStatusTop = 0
                webCutoutTop = 0
            }
            input.fullscreen -> {
                contentTop = 0
                webStatusTop = if (input.engine.systemBarsInFullscreen) input.statusBar.top else 0
                webCutoutTop = input.cutout.top
            }
            input.edgeToEdgeStatusBar && input.engine.systemBarsInNonFullscreen -> {
                contentTop = 0
                webStatusTop = input.statusBar.top
                webCutoutTop = input.cutout.top
            }
            else -> {
                contentTop = maxOf(input.statusBar.top, input.cutout.top)
                webStatusTop = 0
                webCutoutTop = 0
            }
        }

        // --- BOTTOM EDGE ---
        val contentBottom: Int
        val webNavBottom: Int
        val webCutoutBottom: Int
        val webImeBottom: Int
        when {
            input.imeVisible -> {
                contentBottom = 0
                if (input.engine.nativeIme) {
                    webImeBottom = input.ime.bottom
                    webNavBottom = 0
                    webCutoutBottom = 0
                } else {
                    webImeBottom = 0
                    webNavBottom = 0
                    webCutoutBottom = 0
                }
            }
            input.hasBottomToolbar -> {
                contentBottom = 0
                webNavBottom = 0
                webCutoutBottom = 0
                webImeBottom = 0
            }
            input.fullscreen -> {
                contentBottom = 0
                webNavBottom = if (input.engine.systemBarsInFullscreen) input.navBar.bottom else 0
                webCutoutBottom = input.cutout.bottom
                webImeBottom = 0
            }
            input.tappable.bottom == 0 && input.engine.systemBarsInNonFullscreen -> {
                // Gesture navigation (or no bottom nav bar) on WebView 144+:
                // extend content behind the translucent gesture bar and forward insets to CSS.
                contentBottom = 0
                webNavBottom = input.navBar.bottom
                webCutoutBottom = input.cutout.bottom
                webImeBottom = 0
            }
            else -> {
                // 3-button nav bar or WebView < 144 non-fullscreen: keep native padding so
                // content is never covered when CSS env(safe-area-inset-bottom) would be 0px.
                contentBottom = maxOf(input.navBar.bottom, input.cutout.bottom)
                webNavBottom = 0
                webCutoutBottom = 0
                webImeBottom = 0
            }
        }

        // --- LEFT & RIGHT EDGES (landscape cutouts and side navigation bars) ---
        val allowHorizontalEdgeToEdge = input.fullscreen || input.engine.systemBarsInNonFullscreen
        val contentLeft: Int
        val webStatusLeft: Int
        val webNavLeft: Int
        val webCutoutLeft: Int
        if (input.tappable.left > 0 || !allowHorizontalEdgeToEdge) {
            contentLeft = sideLeft
            webStatusLeft = 0
            webNavLeft = 0
            webCutoutLeft = 0
        } else {
            contentLeft = 0
            webStatusLeft = if (input.fullscreen && !input.engine.systemBarsInFullscreen) 0 else input.statusBar.left
            webNavLeft = if (input.fullscreen && !input.engine.systemBarsInFullscreen) 0 else input.navBar.left
            webCutoutLeft = input.cutout.left
        }

        val contentRight: Int
        val webStatusRight: Int
        val webNavRight: Int
        val webCutoutRight: Int
        if (input.tappable.right > 0 || !allowHorizontalEdgeToEdge) {
            contentRight = sideRight
            webStatusRight = 0
            webNavRight = 0
            webCutoutRight = 0
        } else {
            contentRight = 0
            webStatusRight = if (input.fullscreen && !input.engine.systemBarsInFullscreen) 0 else input.statusBar.right
            webNavRight = if (input.fullscreen && !input.engine.systemBarsInFullscreen) 0 else input.navBar.right
            webCutoutRight = input.cutout.right
        }

        return Plan(
            topToolbarPadding = topToolbarPadding,
            bottomToolbarPadding = bottomToolbarPadding,
            contentPadding = EdgeInsets(contentLeft, contentTop, contentRight, contentBottom),
            webViewStatusBar = EdgeInsets(webStatusLeft, webStatusTop, webStatusRight, 0),
            webViewNavBar = EdgeInsets(webNavLeft, 0, webNavRight, webNavBottom),
            webViewCutout = EdgeInsets(webCutoutLeft, webCutoutTop, webCutoutRight, webCutoutBottom),
            webViewImeBottom = webImeBottom,
        )
    }
}

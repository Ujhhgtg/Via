package dev.ujhhgtg.via.ui

import dev.ujhhgtg.via.ui.BrowserInsetsPolicy.EdgeInsets
import dev.ujhhgtg.via.ui.BrowserInsetsPolicy.EngineInsets
import dev.ujhhgtg.via.ui.BrowserInsetsPolicy.Input
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserInsetsPolicyTest {
    private val wv144 = EngineInsets.forEngine("webview", 144)
    private val wv140 = EngineInsets.forEngine("webview", 140)
    private val wv136 = EngineInsets.forEngine("webview", 136)
    private val wv130 = EngineInsets.forEngine("webview", 130)

    private val portraitGesture = Input(
        statusBar = EdgeInsets(top = 96),
        navBar = EdgeInsets(bottom = 64),
        cutout = EdgeInsets(top = 96),
        tappable = EdgeInsets.ZERO,
        ime = EdgeInsets.ZERO,
        imeVisible = false,
        hasTopToolbar = false,
        hasBottomToolbar = false,
        fullscreen = false,
        pageSupportsTopSafeArea = false,
        engine = wv144,
    )

    @Test fun engineCapabilityTiersMatchChromiumMilestones() {
        assertTrue(wv144.systemBarsInNonFullscreen && wv144.systemBarsInFullscreen && wv144.nativeIme)
        assertFalse(wv140.systemBarsInNonFullscreen)
        assertTrue(wv140.systemBarsInFullscreen && wv140.nativeIme)
        assertFalse(wv136.systemBarsInNonFullscreen)
        assertTrue(wv136.systemBarsInFullscreen)
        assertFalse(wv136.nativeIme)
        assertFalse(wv130.systemBarsInNonFullscreen || wv130.systemBarsInFullscreen || wv130.nativeIme)
    }

    @Test fun topToolbarOnly_webView144_extendsBottomEdgeToEdgeWithGestureNav() {
        val plan = BrowserInsetsPolicy.resolve(portraitGesture.copy(hasTopToolbar = true, hasBottomToolbar = false))
        assertEquals(96, plan.topToolbarPadding.top)
        assertEquals(0, plan.contentPadding.top)
        assertEquals(0, plan.contentPadding.bottom)
        assertEquals(0, plan.webViewStatusBar.top)
        assertEquals(64, plan.webViewNavBar.bottom)
        assertEquals(0, plan.webViewCutout.top)
    }

    @Test fun topToolbarOnly_webView143_usesNativeBottomPaddingToAvoidOcclusion() {
        val plan = BrowserInsetsPolicy.resolve(portraitGesture.copy(hasTopToolbar = true, hasBottomToolbar = false, engine = wv140))
        assertEquals(64, plan.contentPadding.bottom)
        assertEquals(0, plan.webViewNavBar.bottom)
    }

    @Test fun topToolbarOnly_threeButtonNav_alwaysUsesNativeBottomPadding() {
        val plan = BrowserInsetsPolicy.resolve(
            portraitGesture.copy(hasTopToolbar = true, hasBottomToolbar = false, tappable = EdgeInsets(bottom = 126), navBar = EdgeInsets(bottom = 126)),
        )
        assertEquals(126, plan.contentPadding.bottom)
        assertEquals(0, plan.webViewNavBar.bottom)
    }

    @Test fun bottomToolbarOnly_unadaptedPage_keepsStatusBarPaddedAndConsumesBottom() {
        val plan = BrowserInsetsPolicy.resolve(portraitGesture.copy(hasTopToolbar = false, hasBottomToolbar = true, pageSupportsTopSafeArea = false))
        assertEquals(96, plan.contentPadding.top)
        assertEquals(0, plan.contentPadding.bottom)
        assertEquals(64, plan.bottomToolbarPadding.bottom)
        assertEquals(0, plan.webViewStatusBar.top)
        assertEquals(0, plan.webViewNavBar.bottom)
        assertEquals(0, plan.webViewCutout.top)
    }

    @Test fun bottomToolbarOnly_topSafeAreaPage_webView144_forwardsTopInset() {
        val plan = BrowserInsetsPolicy.resolve(portraitGesture.copy(hasTopToolbar = false, hasBottomToolbar = true, pageSupportsTopSafeArea = true))
        assertEquals(0, plan.contentPadding.top)
        assertEquals(96, plan.webViewStatusBar.top)
        assertEquals(96, plan.webViewCutout.top)
        assertEquals(0, plan.webViewNavBar.bottom)
    }

    @Test fun bottomToolbarOnly_topSafeAreaPage_webView143_fallsBackToNativeTopPadding() {
        val plan = BrowserInsetsPolicy.resolve(
            portraitGesture.copy(hasTopToolbar = false, hasBottomToolbar = true, pageSupportsTopSafeArea = true, engine = wv140),
        )
        assertEquals(96, plan.contentPadding.top)
        assertEquals(0, plan.webViewStatusBar.top)
        assertEquals(0, plan.webViewCutout.top)
    }

    @Test fun autoHiddenToolbars_webView144_forwardsBottomAndAdaptedTopInsets() {
        val defaultTop = BrowserInsetsPolicy.resolve(portraitGesture.copy(hasTopToolbar = false, hasBottomToolbar = false, pageSupportsTopSafeArea = false))
        assertEquals(96, defaultTop.contentPadding.top)
        assertEquals(0, defaultTop.contentPadding.bottom)
        assertEquals(64, defaultTop.webViewNavBar.bottom)

        val edgeTop = BrowserInsetsPolicy.resolve(portraitGesture.copy(hasTopToolbar = false, hasBottomToolbar = false, pageSupportsTopSafeArea = true))
        assertEquals(0, edgeTop.contentPadding.top)
        assertEquals(0, edgeTop.contentPadding.bottom)
        assertEquals(96, edgeTop.webViewStatusBar.top)
        assertEquals(64, edgeTop.webViewNavBar.bottom)
    }

    @Test fun fullscreen_forwardsDisplayCutoutOnAllWebViewVersions() {
        for (engine in listOf(wv144, wv140, wv136, wv130)) {
            val plan = BrowserInsetsPolicy.resolve(
                portraitGesture.copy(
                    statusBar = EdgeInsets.ZERO,
                    navBar = EdgeInsets.ZERO,
                    cutout = EdgeInsets(left = 88, top = 0, right = 0, bottom = 0),
                    hasTopToolbar = false,
                    hasBottomToolbar = false,
                    fullscreen = true,
                    engine = engine,
                ),
            )
            assertEquals(EdgeInsets.ZERO, plan.contentPadding)
            assertEquals(88, plan.webViewCutout.left)
            assertEquals(88, plan.topToolbarPadding.left)
            assertEquals(88, plan.bottomToolbarPadding.left)
        }
    }

    @Test fun landscapeCutout_nonFullscreen_144ForwardsAnd143Pads() {
        val landscape = portraitGesture.copy(
            statusBar = EdgeInsets(top = 64),
            navBar = EdgeInsets(bottom = 48),
            cutout = EdgeInsets(left = 96),
            hasTopToolbar = true,
            hasBottomToolbar = false,
        )
        val p144 = BrowserInsetsPolicy.resolve(landscape.copy(engine = wv144))
        assertEquals(96, p144.topToolbarPadding.left)
        assertEquals(0, p144.contentPadding.left)
        assertEquals(96, p144.webViewCutout.left)

        val p143 = BrowserInsetsPolicy.resolve(landscape.copy(engine = wv140))
        assertEquals(96, p143.topToolbarPadding.left)
        assertEquals(96, p143.contentPadding.left)
        assertEquals(0, p143.webViewCutout.left)
    }

    @Test fun imeInsets_forwardedOn139PlusAndConsumedBelow139() {
        val imeInput = portraitGesture.copy(
            ime = EdgeInsets(bottom = 780),
            imeVisible = true,
            hasTopToolbar = true,
            hasBottomToolbar = false,
        )
        val p140 = BrowserInsetsPolicy.resolve(imeInput.copy(engine = wv140))
        assertEquals(780, p140.webViewImeBottom)
        assertEquals(0, p140.contentPadding.bottom)

        val p136 = BrowserInsetsPolicy.resolve(imeInput.copy(engine = wv136))
        assertEquals(0, p136.webViewImeBottom)
        assertEquals(0, p136.contentPadding.bottom)
    }

    @Test fun partialBottomOcclusion_transitionsSafeAreaInsetSmoothlyOnWebView144() {
        // Bottom toolbar (144px) + gesture nav (64px) = 208px when fully shown.
        val aboveNav = BrowserInsetsPolicy.resolve(
            portraitGesture.copy(hasBottomToolbar = true, bottomOcclusion = 120),
        )
        assertEquals(0, aboveNav.webViewNavBar.bottom)
        assertEquals(0, aboveNav.minContentBottom)

        // Last phase as bottom toolbar slides below the 64px gesture bar height.
        val insideNav = BrowserInsetsPolicy.resolve(
            portraitGesture.copy(hasBottomToolbar = true, bottomOcclusion = 24),
        )
        assertEquals(40, insideNav.webViewNavBar.bottom)
        assertEquals(0, insideNav.contentPadding.bottom)
        assertEquals(0, insideNav.minContentBottom)

        // On WebView <144, minContentBottom holds steady at 64px so content never dips under nav bar.
        val legacyInsideNav = BrowserInsetsPolicy.resolve(
            portraitGesture.copy(hasBottomToolbar = true, bottomOcclusion = 24, engine = wv140),
        )
        assertEquals(0, legacyInsideNav.webViewNavBar.bottom)
        assertEquals(40, legacyInsideNav.contentPadding.bottom)
        assertEquals(64, legacyInsideNav.minContentBottom)
    }
}

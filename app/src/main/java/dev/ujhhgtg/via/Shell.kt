package dev.ujhhgtg.via

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.ui.ViaActivity
import dev.ujhhgtg.via.ui.ViaUiHost
import dev.ujhhgtg.via.ui.components.ViaDialogHostState
import dev.ujhhgtg.via.ui.components.ViaToastState
import dev.ujhhgtg.via.ui.components.enableViaEdgeToEdge
import dev.ujhhgtg.via.ui.navigation.Navigator
import dev.ujhhgtg.via.ui.navigation.ViaNavigation
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.screens.CODE_MISSING_WEBVIEW
import dev.ujhhgtg.via.ui.screens.browser.BrowserController
import dev.ujhhgtg.via.ui.theme.ViaThemeState
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

open class Shell : ViaActivity(), ViaUiHost {
    override val dialogHost = ViaDialogHostState()
    override val toastHost = ViaToastState()
    private lateinit var themeState: ViaThemeState
    private var browser by mutableStateOf<BrowserController?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableViaEdgeToEdge(displayedNight)
        if (Engines.backend.id == "gecko" || Engines.backend.id == "chromium") {
            @Suppress("DEPRECATION")
            val display = windowManager.defaultDisplay
            val current = display.mode
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = 0
                preferredRefreshRate = display.supportedModes.filter {
                    it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
                }.maxOfOrNull { it.refreshRate } ?: current.refreshRate
            }
        }
        themeState = ViaThemeState(this, displayedNight)
        val customTab = intent.getBooleanExtra("CUSTOM_TAB", false)
        val initial = if (Engines.backend.isAvailable()) ViaRoute.Browser
            else ViaRoute.WebViewMissing(CODE_MISSING_WEBVIEW)
        setContent {
            val stack = rememberNavBackStack<ViaRoute>(initial)
            val navigator = remember(stack) { Navigator(stack) }
            val root = stack.firstOrNull()
            LaunchedEffect(root) {
                if (root == ViaRoute.Browser && browser == null) {
                    val controller = BrowserController(this@Shell, customTab)
                    controller.bindNavigation(
                        navigator,
                        isBrowserTop = { navigator.current() == ViaRoute.Browser },
                        onNightToggled = { themeState.isDark = it },
                        onThemeRefresh = { themeState.refresh(forcedDark = controller.night()) },
                    )
                    controller.initialize(savedInstanceState)
                    browser = controller
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) controller.onResume()
                }
            }
            ViaNavigation(navigator, browser, dialogHost, toastHost, themeState)
        }
    }

    override fun onResume() {
        super.onResume()
        themeState.refresh(this, forcedDark = browser?.night() ?: displayedNight)
        browser?.onResume()
    }

    override fun onPause() {
        browser?.onPause()
        super.onPause()
    }

    override fun onStop() {
        browser?.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        browser?.onDestroy()
        toastHost.dismiss(invokeCancel = true)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        browser?.onSaveInstanceState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onNightThemeChanged(night: Boolean) {
        themeState.isDark = night
        browser?.onNightThemeChanged(night)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        themeState.refresh(this, forcedDark = browser?.night() ?: displayedNight)
        browser?.onConfigurationChanged(newConfig)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        browser?.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        browser?.onNewIntent(intent) ?: setIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        browser?.onWindowFocusChanged(hasFocus)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        browser?.onKeyDown(event) == true || super.onKeyDown(keyCode, event)
}

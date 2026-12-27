package dev.ujhhgtg.via.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Enables edge-to-edge on [ComponentActivity] using AndroidX's official API
 * with fully transparent system bars and zero contrast scrim.
 */
fun ComponentActivity.enableViaEdgeToEdge(darkTheme: Boolean) {
    val style = if (darkTheme) {
        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
    } else {
        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
    }
    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    window.isStatusBarContrastEnforced = false
    window.isNavigationBarContrastEnforced = false
}

/**
 * Declaratively applies status-bar and navigation-bar icon appearance for the current Compose screen.
 */
@Composable
fun ViaSystemBarIcons(
    lightStatus: Boolean,
    lightNavigation: Boolean = lightStatus,
) {
    if (LocalLifecycleOwner.current.lifecycle.currentStateAsState().value != Lifecycle.State.RESUMED) return
    val view = LocalView.current
    SideEffect {
        val window = view.context.findActivity()?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = lightStatus
        controller.isAppearanceLightNavigationBars = lightNavigation
    }
}

/**
 * Applies fullscreen system-bar hiding via [WindowInsetsControllerCompat].
 */
fun setWindowFullscreen(activity: Activity, fullscreen: Boolean) {
    val window = activity.window ?: return
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (fullscreen) {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

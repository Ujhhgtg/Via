package dev.ujhhgtg.via.ui.navigation

import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

/**
 * Exact Android AccelerateDecelerateInterpolator curve used by Via's fragment transitions.
 */
private val AccelerateDecelerateEasing = Easing { input ->
    ((cos((input + 1.0) * PI) / 2.0) + 0.5).toFloat()
}

// ViewDragHelper.smoothSlideViewTo uses the quintic scroller with a 600 ms cap.
private val SwipeSettleEasing = Easing { input ->
    val t = input - 1f
    1f + t * t * t * t * t
}
private val SwipeSettle = NavSettleSpec.Tween(durationMillis = 600, easing = SwipeSettleEasing)

private const val VIA_SLIDE_DURATION_MS = 220
private const val VIA_FADE_DURATION_MS = 240

/**
 * Original SwipeBackLayout dimAlpha = 64 / 255 (~0.251f).
 */
const val VIA_NAV_DIM_AMOUNT = 64f / 255f

private val ViaSlideMotion = NavMotion(
    commit = SwipeSettle,
    cancel = SwipeSettle,
    programmatic = NavSettleSpec.Tween(durationMillis = VIA_SLIDE_DURATION_MS, easing = AccelerateDecelerateEasing),
)

private val ViaFadeMotion = NavMotion(
    commit = NavSettleSpec.Tween(durationMillis = VIA_FADE_DURATION_MS, easing = AccelerateDecelerateEasing),
    cancel = NavSettleSpec.Tween(durationMillis = VIA_FADE_DURATION_MS, easing = AccelerateDecelerateEasing),
    programmatic = NavSettleSpec.Tween(durationMillis = VIA_FADE_DURATION_MS, easing = AccelerateDecelerateEasing),
)

// XML page transitions use mirrored offsets. SwipeBackLayout additionally dims
// the revealed page and moves the top page to the right for system back events.
val ViaSlideNavTransition: NavTransition = navGraphicsTransition(
    motion = ViaSlideMotion,
    scrim = { scope -> if (scope.gesture != null) scope.relativeDepth.coerceIn(0f, 1f) else 0f },
) { scope ->
    val depth = scope.relativeDepth.coerceIn(-1f, 1f)
    val width = scope.layoutSize.width.toFloat()
    val direction = if (scope.layoutDirection == LayoutDirection.Rtl) -1f else 1f
    val gesture = scope.gesture != null
    translationX = if (depth <= 0f) {
        -depth * width * if (gesture) 1f else direction
    } else {
        val parallax = if (gesture) max(width * 0.3f, with(scope.density) { 66.dp.toPx() }) else width * 0.3f
        -depth * parallax * direction
    }
}

/**
 * Translates Via's search_enter/exit and sheet_enter/exit (240ms alpha crossfade)
 * into a miuix-nav [NavTransition].
 */
val ViaFadeNavTransition: NavTransition = navGraphicsTransition(
    opaqueDepth = 1f,
    motion = ViaFadeMotion,
    scrim = { 0f },
) { scope ->
    val depth = scope.relativeDepth
    alpha = if (depth <= 0f) {
        (1f + depth).coerceIn(0f, 1f)
    } else {
        1f
    }
}

/**
 * Shared [NavDisplayEffects] mirroring WeKit's M3NavEffects, tuned to Via's background and dim.
 */
@Composable
fun rememberViaNavEffects(): NavDisplayEffects {
    val backdropColor = ViaTheme.colors.background
    return remember(backdropColor) {
        NavDisplayEffects(
            enableCornerClip = false,
            dimAmount = VIA_NAV_DIM_AMOUNT,
            backdropColor = backdropColor,
            blockInputDuringTransition = false,
        )
    }
}

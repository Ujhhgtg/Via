package dev.ujhhgtg.via.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

data class ViaToastMessage(
    val id: Long,
    val text: String,
    val actionText: String? = null,
    val singleLine: Boolean = false,
    val onAction: (() -> Unit)? = null,
    val onActionLongClick: (() -> Boolean)? = null,
    val onCancel: (() -> Unit)? = null,
)

@Stable
class ViaToastState {
    private var nextId by mutableLongStateOf(1L)
    var current by mutableStateOf<ViaToastMessage?>(null)
        private set

    /**
     * Height in px of an active input/action bar anchored directly above the IME or bottom nav bar
     * (e.g. bottom/expanded URL editor bar), reported by the active overlay screen.
     */
    var imeAttachedBarPx by mutableIntStateOf(0)

    fun show(
        text: CharSequence,
        actionText: CharSequence? = null,
        singleLine: Boolean = false,
        onActionLongClick: (() -> Boolean)? = null,
        onCancel: (() -> Unit)? = null,
        action: (() -> Unit)? = null,
    ) {
        current?.onCancel?.invoke()
        if (text.isEmpty()) {
            current = null
            return
        }
        current = ViaToastMessage(
            id = nextId++,
            text = text.toString(),
            actionText = actionText?.toString(),
            singleLine = singleLine,
            onAction = action,
            onActionLongClick = onActionLongClick,
            onCancel = onCancel,
        )
    }

    fun dismiss(invokeCancel: Boolean = true) {
        val msg = current ?: return
        current = null
        if (invokeCancel) msg.onCancel?.invoke()
    }
}

val LocalViaToast = staticCompositionLocalOf<ViaToastState> {
    error("LocalViaToast not provided")
}

private val DecelerateEasing = Easing { 1f - (1f - it) * (1f - it) }

/**
 * Pure Compose port of [dev.ujhhgtg.via.ui.ViaToast]:
 * `#CC1E1E1E` 30dp pill, 14sp message, optional bold uppercase accent action button,
 * 180ms fade + 20px translateY, system-bar bottom clearance.
 */
@Composable
fun ViaToastHost(
    state: ViaToastState,
    modifier: Modifier = Modifier,
    expectingIme: () -> Boolean = { false },
    bottomChromePx: (navBottomPx: Int) -> Int = { 0 },
    extraImeBarPx: () -> Int = { 0 },
) {
    val active = state.current
    var displayed by remember { mutableStateOf<ViaToastMessage?>(null) }
    if (active != null) displayed = active

    LaunchedEffect(active?.id) {
        if (active != null) {
            delay(if (active.actionText.isNullOrEmpty()) 1600L else 3500L)
            if (state.current?.id == active.id) {
                state.dismiss(invokeCancel = true)
            }
        }
    }

    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = active != null
    val isOnScreen = visibleState.currentState || visibleState.targetState
    val wasOnScreen = remember { booleanArrayOf(false) }
    // When transitioning from hidden -> visible, snap offsets immediately so the toast
    // only plays its restrained 20px enter slide instead of sweeping from a stale position.
    val snapToTarget = !wasOnScreen[0]

    val imeBarTargetPx = maxOf(state.imeAttachedBarPx, extraImeBarPx()).toFloat()
    // Standard 120dp clearance applies everywhere (settings, top toolbar, auto-hidden toolbar);
    // only reduce clearance when an IME-attached bottom bar (e.g. bottom URL/find bar) is active
    // or when the rising IME itself overtakes the standard height.
    val wantStandardFloor = imeBarTargetPx <= 0.5f
    val isExpectingIme = expectingIme()
    val prevWantStandardFloor = remember { booleanArrayOf(wantStandardFloor) }
    var holdingStandardForIme by remember { mutableStateOf(false) }
    var snapStandardRelease by remember { mutableStateOf(false) }

    val shouldStartHold = prevWantStandardFloor[0] && !wantStandardFloor && wasOnScreen[0] && isExpectingIme
    val activeHold = (holdingStandardForIme || shouldStartHold) && !wantStandardFloor && isOnScreen && isExpectingIme

    SideEffect {
        wasOnScreen[0] = isOnScreen
        prevWantStandardFloor[0] = wantStandardFloor
        if (holdingStandardForIme != activeHold) {
            holdingStandardForIme = activeHold
            if (activeHold) snapStandardRelease = false
        }
    }
    LaunchedEffect(holdingStandardForIme) {
        if (holdingStandardForIme) {
            // Fallback in case a hardware keyboard is attached and the soft IME never opens.
            delay(350L)
            holdingStandardForIme = false
        }
    }

    val imeBarAnim = remember { Animatable(imeBarTargetPx) }
    LaunchedEffect(imeBarTargetPx, snapToTarget) {
        if (snapToTarget) imeBarAnim.snapTo(imeBarTargetPx)
        else if (imeBarAnim.value != imeBarTargetPx) {
            imeBarAnim.animateTo(imeBarTargetPx, tween(180, easing = DecelerateEasing))
        }
    }

    val standardWeightTarget = if (wantStandardFloor || activeHold) 1f else 0f
    val standardWeightAnim = remember { Animatable(standardWeightTarget) }
    LaunchedEffect(standardWeightTarget, snapToTarget, snapStandardRelease) {
        when {
            snapToTarget -> standardWeightAnim.snapTo(standardWeightTarget)
            snapStandardRelease && standardWeightTarget == 0f -> {
                standardWeightAnim.snapTo(0f)
                snapStandardRelease = false
            }
            standardWeightAnim.value != standardWeightTarget -> {
                standardWeightAnim.animateTo(standardWeightTarget, tween(180, easing = DecelerateEasing))
            }
        }
    }

    val imeInsets = WindowInsets.ime
    val navCutoutInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
    val topSafeInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    Box(
        modifier = modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val sidePad = 16.dp.roundToPx()
                val leftInset = navCutoutInsets.getLeft(this, layoutDirection) + sidePad
                val rightInset = navCutoutInsets.getRight(this, layoutDirection) + sidePad
                val topInset = maxOf(topSafeInsets.getTop(this), sidePad)

                val imeBottom = imeInsets.getBottom(this)
                val navBottom = navCutoutInsets.getBottom(this)
                val systemBottom = maxOf(imeBottom, navBottom)

                val imeBarPx = if (snapToTarget) imeBarTargetPx else imeBarAnim.value
                val imeBarFraction = (imeBarPx / 48.dp.toPx()).coerceIn(0f, 1f)
                val imeGap = lerp(16.dp.toPx(), 12.dp.toPx(), imeBarFraction)
                val imeTargetBottom = (systemBottom + imeBarPx + imeGap).roundToInt()

                val standardWeight = if (snapToTarget) standardWeightTarget else standardWeightAnim.value
                val chromeBottom = bottomChromePx(navBottom)
                val chromeFloor = if (chromeBottom > 0) chromeBottom + 16.dp.roundToPx() else 0
                val rawStandardFloor = maxOf(120.dp.roundToPx(), navBottom + 64.dp.roundToPx(), chromeFloor)
                val standardFloor = (rawStandardFloor * standardWeight).roundToInt()

                if (holdingStandardForIme && imeBottom > 0 && imeTargetBottom >= standardFloor) {
                    snapStandardRelease = true
                    holdingStandardForIme = false
                }

                val bottomInset = maxOf(imeTargetBottom, standardFloor)

                val maxW = (constraints.maxWidth - leftInset - rightInset).coerceAtLeast(0)
                val maxH = (constraints.maxHeight - topInset - bottomInset).coerceAtLeast(0)
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        maxWidth = maxW,
                        minHeight = 0,
                        maxHeight = maxH,
                    ),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val x = leftInset + ((maxW - placeable.width) / 2).coerceAtLeast(0)
                    val y = (constraints.maxHeight - bottomInset - placeable.height).coerceAtLeast(topInset)
                    placeable.place(x, y)
                }
            },
    ) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn(tween(180, easing = DecelerateEasing)) +
                slideInVertically(tween(180, easing = DecelerateEasing)) { 20 },
            exit = fadeOut(tween(180, easing = DecelerateEasing)) +
                slideOutVertically(tween(180, easing = DecelerateEasing)) { 20 },
        ) {
            val message = displayed ?: return@AnimatedVisibility
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(30.dp))
                    .background(ViaTheme.colors.toastBackground)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViaText(
                    text = message.text,
                    color = ViaTheme.colors.overlayText,
                    maxLines = if (message.singleLine) 1 else Int.MAX_VALUE,
                    overflow = if (message.singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .weight(1f, fill = false)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                )
                if (!message.actionText.isNullOrEmpty()) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 56.dp, max = 200.dp)
                            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                            .viaClickable(
                                onLongClick = message.onActionLongClick?.let { handler ->
                                    { if (state.current?.id == message.id) handler() }
                                },
                                onClick = {
                                    if (state.current?.id == message.id) {
                                        message.onAction?.invoke()
                                        state.dismiss(invokeCancel = false)
                                    }
                                },
                            )
                            .padding(8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ViaText(
                            text = message.actionText.uppercase(),
                            color = ViaTheme.colors.toastAction,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

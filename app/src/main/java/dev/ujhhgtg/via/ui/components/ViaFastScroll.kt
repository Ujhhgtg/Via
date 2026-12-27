package dev.ujhhgtg.via.ui.components

import android.view.ViewConfiguration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The hit area follows the thumb, leaving the rest of the list edge scrollable. */
@Composable
fun BoxScope.ViaFastScrollBar(listState: LazyListState, modifier: Modifier = Modifier) {
    val indicator = listState.scrollIndicatorState ?: return
    val density = LocalDensity.current
    val minimum = with(density) { 64.dp.roundToPx() }
    val thumbHeight by remember(indicator, minimum) {
        derivedStateOf {
            val viewport = indicator.viewportSize
            val range = indicator.contentSize
            if (viewport <= minimum || range - viewport <= viewport) 0
            else (viewport * (viewport.toFloat() / range).coerceAtMost(0.25f)).roundToInt().coerceAtLeast(minimum)
        }
    }
    if (thumbHeight == 0) return
    var dragging by remember { mutableStateOf(false) }
    val alpha = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val active = listState.isScrollInProgress || dragging
    LaunchedEffect(active) {
        if (active) alpha.snapTo(1f) else {
            delay(1500)
            alpha.animateTo(0f, tween(ViewConfiguration.getScrollBarFadeDuration(), easing = LinearEasing))
        }
    }
    val visible by remember { derivedStateOf { alpha.value > 0f } }
    if (!visible) return

    fun thumbPosition(track: Int): Float {
        if (!listState.canScrollBackward) return 0f
        if (!listState.canScrollForward) return track.toFloat()
        val scrollable = (indicator.contentSize - indicator.viewportSize).coerceAtLeast(1)
        return (indicator.scrollOffset.toFloat() / scrollable).coerceIn(0f, 1f) * track
    }

    Box(
        modifier.align(Alignment.TopEnd)
            .offset {
                val track = indicator.viewportSize - thumbHeight
                IntOffset(0, thumbPosition(track).roundToInt())
            }
            .width(24.dp).height(with(density) { thumbHeight.toDp() })
            .graphicsLayer { this.alpha = alpha.value }
            .pointerInput(listState) {
                val slop = 4.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val track = indicator.viewportSize - size.height
                    if (track <= 0) return@awaitEachGesture
                    down.consume()
                    scope.launch { listState.stopScroll() }
                    dragging = true
                    var position = thumbPosition(track)
                    var distance = 0f
                    var moved = false
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            if (!change.pressed) break
                            distance += change.position.y - change.previousPosition.y
                            if (!moved) {
                                if (abs(distance) <= slop) continue
                                distance -= sign(distance) * slop
                                moved = true
                            }
                            val range = indicator.contentSize
                            val total = listState.layoutInfo.totalItemsCount
                            if (total == 0 || range <= indicator.viewportSize) break
                            position = (position + distance).coerceIn(0f, track.toFloat())
                            distance = 0f
                            // Sticky headers skew the estimated row height. Let LazyColumn
                            // measure the real end and fill the viewport backwards there.
                            when (position.roundToInt()) {
                                0 -> listState.requestScrollToItem(0)
                                track -> listState.requestScrollToItem(total - 1)
                                else -> {
                                    val average = (range / total).coerceAtLeast(1)
                                    val offset = (position / track * (range - indicator.viewportSize)).roundToInt()
                                    listState.requestScrollToItem(offset / average, offset % average)
                                }
                            }
                        }
                    } finally {
                        dragging = false
                    }
                }
            },
        contentAlignment = Alignment.CenterEnd,
    ) {
        Box(Modifier.fillMaxHeight().width(if (dragging) 6.dp else 5.dp).background(
            if (dragging) ViaTheme.colors.accent else Color(0x80808080),
            RoundedCornerShape(topStart = 999.dp, bottomStart = 999.dp),
        ))
    }
}

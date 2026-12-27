package dev.ujhhgtg.via.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.math.PI
import kotlin.math.cos

private val AccelerateEasing = Easing { it * it }
private val AccelerateDecelerateEasing = Easing { ((cos((it + 1.0) * PI) / 2.0) + 0.5).toFloat() }

/**
 * Pure Compose port of [dev.ujhhgtg.via.ui.BrowserOverlayFragment]:
 * stationary `#70808080` scrim fading over 160ms + surface sheet animating alpha and ±120px translateY
 * over 160ms with AccelerateInterpolator and Via's 18dp directional corner radii.
 */
@Composable
fun ViaBrowserOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.BottomEnd,
    fromBottom: Boolean = true,
    allCornersRounded: Boolean = false,
    scrimEnabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onDismiss)

    val radius = ViaDimensions.CornerRadius
    val topRadius = if (allCornersRounded || fromBottom) radius else 0.dp
    val bottomRadius = if (allCornersRounded || !fromBottom) radius else 0.dp
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )
    val slideOffsetPx = if (fromBottom) 120 else -120
    val dismissLabel = stringResource(R.string.hide_popup_window)

    Box(modifier = modifier.fillMaxSize()) {
        if (scrimEnabled) {
            AnimatedVisibility(
                visibleState = remember { MutableTransitionState(false) }.apply { targetState = visible },
                enter = fadeIn(tween(160, easing = AccelerateDecelerateEasing)),
                exit = fadeOut(tween(160, easing = AccelerateDecelerateEasing)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ViaTheme.colors.popupScrim)
                        .semantics { contentDescription = dismissLabel }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss,
                        ),
                )
            }
        }

        AnimatedVisibility(
            visibleState = remember { MutableTransitionState(false) }.apply { targetState = visible },
            enter = fadeIn(tween(160, easing = AccelerateEasing)) +
                slideInVertically(tween(160, easing = AccelerateEasing)) { slideOffsetPx },
            exit = fadeOut(tween(160, easing = AccelerateEasing)) +
                slideOutVertically(tween(160, easing = AccelerateEasing)) { slideOffsetPx },
            modifier = Modifier.align(alignment),
        ) {
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(ViaTheme.colors.surface)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                content = content,
            )
        }
    }
}

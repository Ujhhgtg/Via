package dev.ujhhgtg.via.ui.screens.browser

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.zIndex
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import dev.ujhhgtg.via.R
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.roundToIntRect
import dev.ujhhgtg.via.ui.components.ViaWindow
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.home.HomeIcons
import dev.ujhhgtg.via.platform.CustomTabToolbar
import dev.ujhhgtg.via.data.settings.VideoGesture
import dev.ujhhgtg.via.data.settings.VideoOrientation
import dev.ujhhgtg.via.search.SearchProvider
import dev.ujhhgtg.via.ui.BrowserInsetsPolicy
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.findActivity
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.viaClickable
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.video.FullscreenVideoActions
import dev.ujhhgtg.via.video.VideoPictureInPicture
import dev.ujhhgtg.via.video.VideoWindowPolicy
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class AddressMenuAction(
    val label: String,
    val onClick: () -> Unit,
    val onLongClick: (() -> Unit)? = null,
)

@Composable
private fun AddressMenu(actions: List<AddressMenuAction>, anchor: IntOffset, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(ViaDimensions.CornerRadius)
    ViaWindow(onDismissRequest = onDismiss, blurMode = 2, anchor = anchor, edgeMargin = 6.dp) {
        Row(
            Modifier.widthIn(max = (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 12).dp)
                .clip(shape)
                .horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        ) {
            actions.forEach { item ->
                Box(
                    Modifier.height(48.dp)
                        .viaClickable(
                            onLongClick = item.onLongClick?.let { longClick ->
                                {
                                    onDismiss()
                                    longClick()
                                }
                            },
                            onClick = {
                                onDismiss()
                                item.onClick()
                            },
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(item.label, style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText))
                }
            }
        }
    }
}

// --- Browser Address Bar ---

@Composable
fun ViaBrowserAddressBar(
    title: String,
    siteInfoIconRes: Int,
    siteInfoColor: Color,
    isLoading: Boolean,
    isHome: Boolean,
    showSniffer: Boolean,
    pillStyle: Boolean,
    twoRowStyle: Boolean,
    textColor: Color,
    iconColor: Color,
    pillBackground: Color,
    onSiteInfoClick: () -> Unit,
    onSiteInfoLongClick: () -> Unit,
    onAddressClick: () -> Unit,
    addressActions: () -> List<AddressMenuAction>,
    onSnifferClick: () -> Unit,
    onSnifferLongClick: () -> Unit,
    onReloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentHorizPad = if (twoRowStyle) 16.dp else 0.dp
    val pillModifier = if (pillStyle || twoRowStyle) {
        val pillHorizInset = if (twoRowStyle) 16.dp else 4.dp
        val pillVertInset = 4.dp
        Modifier.drawBehind {
            val h = pillHorizInset.toPx()
            val v = pillVertInset.toPx()
            val r = ViaDimensions.CornerRadius.toPx()
            drawRoundRect(
                color = pillBackground,
                topLeft = Offset(h, v),
                size = Size((size.width - h * 2f).coerceAtLeast(0f), (size.height - v * 2f).coerceAtLeast(0f)),
                cornerRadius = CornerRadius(r, r),
            )
        }
    } else Modifier

    var bounds by remember { mutableStateOf(IntRect.Zero) }
    var actions by remember { mutableStateOf<List<AddressMenuAction>>(emptyList()) }
    if (actions.isNotEmpty()) {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val above = bounds.center.y > androidx.compose.ui.platform.LocalView.current.height / 2
        val anchor = IntOffset(if (rtl) bounds.right else bounds.left, if (above) bounds.top else bounds.bottom)
        AddressMenu(actions, anchor) { actions = emptyList() }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(pillModifier)
            .padding(horizontal = contentHorizPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViaIconButton(
            iconRes = siteInfoIconRes,
            contentDescription = stringResource(R.string.site_info),
            tint = siteInfoColor,
            shape = CircleShape,
            onClick = onSiteInfoClick,
            onLongClick = onSiteInfoLongClick,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onGloballyPositioned { bounds = it.boundsInWindow().roundToIntRect() }
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onAddressClick,
                    onLongClick = { actions = addressActions() },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(
                text = title,
                style = ViaTheme.typography.rowTitle.copy(color = textColor, fontSize = 16.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        AnimatedVisibility(
            visible = showSniffer,
            enter = fadeIn(tween(150)) + scaleIn(tween(150)),
            exit = fadeOut(tween(150)) + scaleOut(tween(150)),
        ) {
            ViaIconButton(
                iconRes = R.drawable.resource_sniffer_button,
                contentDescription = stringResource(R.string.resource_sniffer),
                tint = iconColor,
                shape = CircleShape,
                onClick = onSnifferClick,
                onLongClick = onSnifferLongClick,
            )
        }

        val reloadRes = when {
            isLoading -> R.drawable.close
            isHome -> R.drawable.shortcut_scan_icon
            else -> R.drawable.reload
        }
        val reloadDesc = when {
            !isLoading && isHome -> stringResource(R.string.scan_qr_code)
            else -> stringResource(R.string.operation_reload)
        }
        ViaIconButton(
            iconRes = reloadRes,
            contentDescription = reloadDesc,
            tint = iconColor,
            shape = CircleShape,
            onClick = onReloadClick,
        )
    }
}

// --- Browser Navigation Bar ---

@Composable
fun ViaBrowserNavigationBar(
    tabCount: Int,
    tabBounceTrigger: Int,
    swipeTabPosition: Int,
    iconColor: Color,
    embeddedAddress: (@Composable () -> Unit)? = null,
    onItemClick: (Int) -> Unit,
    onItemLongClick: (Int) -> Unit,
    onToolbarSwipe: (fraction: Float, released: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val bounceY = remember { Animatable(0f) }
    // Remember the trigger value already present when entering composition so re-showing
    // the navigation bar (e.g. after IME dismissal or returning from another screen) never replays an old bounce.
    var lastHandledBounce by remember { mutableIntStateOf(tabBounceTrigger) }
    LaunchedEffect(tabBounceTrigger) {
        if (tabBounceTrigger != lastHandledBounce) {
            lastHandledBounce = tabBounceTrigger
            val peak = with(density) { -48.dp.toPx() * 0.3f }
            bounceY.snapTo(0f)
            bounceY.animateTo(0f, keyframes {
                durationMillis = 280
                peak at 140
            })
        }
    }

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val swipeOffsetX = remember { Animatable(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val swipeRangePx = with(density) { 84.dp.toPx() }
    val latestOnToolbarSwipe by rememberUpdatedState(onToolbarSwipe)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clipToBounds()
            .pointerInput(rtl, swipeRangePx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pointerId = down.id
                    var dragging = false
                    var totalDx = 0f
                    var totalDy = 0f
                    var currentOffset = swipeOffsetX.value
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId }
                            ?: event.changes.firstOrNull { it.pressed }?.also { pointerId = it.id }
                            ?: break
                        if (!change.pressed) {
                            if (dragging) change.consume()
                            break
                        }
                        val dx = change.position.x - change.previousPosition.x
                        val dy = change.position.y - change.previousPosition.y
                        if (!dragging) {
                            totalDx += dx
                            totalDy += dy
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                dragging = true
                                settleJob?.cancel()
                                currentOffset = swipeOffsetX.value
                                change.consume()
                                currentOffset = (currentOffset + dx).coerceIn(-swipeRangePx, swipeRangePx)
                                scope.launch { swipeOffsetX.snapTo(currentOffset) }
                                val frac = (currentOffset / swipeRangePx).coerceIn(-1f, 1f)
                                latestOnToolbarSwipe(if (rtl) -frac else frac, false)
                            } else if (abs(totalDy) > touchSlop) {
                                break
                            }
                        } else {
                            change.consume()
                            currentOffset = (currentOffset + dx).coerceIn(-swipeRangePx, swipeRangePx)
                            scope.launch { swipeOffsetX.snapTo(currentOffset) }
                            val frac = (currentOffset / swipeRangePx).coerceIn(-1f, 1f)
                            latestOnToolbarSwipe(if (rtl) -frac else frac, false)
                        }
                    }
                    if (dragging) {
                        val finalFrac = (currentOffset / swipeRangePx).coerceIn(-1f, 1f)
                        latestOnToolbarSwipe(if (rtl) -finalFrac else finalFrac, true)
                        settleJob?.cancel()
                        settleJob = scope.launch {
                            swipeOffsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 450f,
                                ),
                            )
                        }
                    }
                }
            },
    ) {
        val widthDp = maxWidth.value.roundToInt()
        val unit = if (widthDp < 420) widthDp / 7 else if (widthDp > 900) 72 else 60
        val units = if (unit <= 0) 6 else widthDp / unit
        val showArrows = embeddedAddress == null || units > 8
        val addressWeight = (units - 3 - if (showArrows) 2 else 0).coerceAtLeast(3).toFloat()

        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = swipeOffsetX.value },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (embeddedAddress != null) {
                Box(
                    modifier = Modifier
                        .weight(addressWeight)
                        .fillMaxHeight()
                        .padding(start = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    embeddedAddress()
                }
            }
            if (showArrows) {
                NavIconCell(R.drawable.chevron_left, stringResource(R.string.operation_goback), iconColor, Modifier.weight(1f), { onItemClick(0) }, { onItemLongClick(0) })
                NavIconCell(R.drawable.chevron_right, stringResource(R.string.operation_goforward), iconColor, Modifier.weight(1f), { onItemClick(1) }, { onItemLongClick(1) })
            }
            NavIconCell(R.drawable.house, stringResource(R.string.desc_home), iconColor, Modifier.weight(1f), { onItemClick(2) }, { onItemLongClick(2) })

            val tabDesc = if (swipeTabPosition >= 0) {
                stringResource(R.string.tab_position_description, swipeTabPosition, tabCount)
            } else {
                pluralStringResource(R.plurals.open_tabs, tabCount, tabCount)
            }
            val countLabel = if (swipeTabPosition >= 0) {
                String.format(Locale.ROOT, "%d/%d", swipeTabPosition, tabCount)
            } else if (tabCount <= 99) tabCount.toString() else ":)"

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .offset { IntOffset(0, bounceY.value.roundToInt()) }
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                    .combinedClickable(
                        onClick = { onItemClick(3) },
                        onLongClick = { onItemLongClick(3) },
                    )
                    .semantics { contentDescription = tabDesc },
                contentAlignment = Alignment.Center,
            ) {
                ViaSkinIcon(
                    resId = R.drawable.tab_square,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .size(22.dp)
                        .alpha(if (swipeTabPosition >= 0) 0.15f else 1f),
                )
                BasicText(
                    text = countLabel,
                    style = ViaTheme.typography.menuLabel.copy(
                        fontSize = with(density) { 11.dp.toSp() },
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        color = iconColor,
                    ),
                    modifier = Modifier.padding(bottom = 1.dp),
                )
            }
            NavIconCell(R.drawable.menu, stringResource(R.string.desc_menu), iconColor, Modifier.weight(1f), { onItemClick(4) }, { onItemLongClick(4) })
        }
    }
}

@Composable
private fun NavIconCell(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    ViaIconButton(
        iconRes = iconRes,
        contentDescription = contentDescription,
        tint = tint,
        size = null,
        modifier = modifier.fillMaxHeight(),
        onClick = onClick,
        onLongClick = onLongClick,
    )
}

// --- Browser Tab Strip ---

data class TabSnapshot(val id: Long, val title: String, val url: String, val favicon: Bitmap?)

@Composable
internal fun tabFavicon(tab: TabSnapshot): Bitmap? {
    val context = LocalContext.current
    if (tab.favicon != null) return tab.favicon
    return produceState<Bitmap?>(null, tab.url) {
        value = withContext(Dispatchers.IO) { HomeIcons.load(context, tab.url) }
    }.value
}

/** The favicon is the reorder handle. Keep the pointer bound to the tab ID as its index changes. */
internal class TabDrag {
    var active by mutableStateOf(false)
        private set
    var offset by mutableFloatStateOf(0f)
        private set
    private var current = 0

    fun handle(index: Int, count: Int, step: Float, horizontal: Boolean, move: (Int, Int) -> Boolean): Modifier {
        if (count < 2) return Modifier
        return Modifier.pointerInput(count, step, horizontal) {
            detectDragGestures(
                onDragStart = {
                    active = true
                    current = index
                },
                onDragCancel = ::reset,
                onDragEnd = ::reset,
            ) { change, amount ->
                change.consume()
                offset += if (horizontal) amount.x else amount.y
                val delta = (offset / step).roundToInt()
                val target = (current + delta).coerceIn(0, count - 1)
                if (current != target && move(current, target)) {
                    offset -= (target - current) * step
                    current = target
                }
            }
        }
    }

    private fun reset() {
        offset = 0f
        active = false
    }
}

@Composable
fun ViaBrowserTabStrip(
    tabs: List<TabSnapshot>,
    selectedId: Long?,
    iconColor: Color,
    textColor: Color,
    onSelect: (Int) -> Unit,
    onClose: (Int) -> Unit,
    onNewTab: () -> Unit,
    onMove: (Int, Int) -> Boolean,
    onLongPress: (Int, IntOffset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val selectedIndex = tabs.indexOfFirst { it.id == selectedId }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val previous = stringResource(R.string.move_tab_previous)
    val next = stringResource(R.string.move_tab_next)
    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(36.dp)) {
        val widthDp = maxWidth.value.roundToInt()
        val unit = if (widthDp < 420) widthDp / 7 else if (widthDp > 900) 72 else 60
        val count = (widthDp / unit.coerceAtLeast(1)).coerceAtLeast(2)
        val listWidth = constraints.maxWidth * (count - 1) / count
        val cellPx = with(density) {
            val available = constraints.maxWidth / count * (count - 1) - 2 * 1.dp.roundToPx()
            (available / 2).coerceIn(100.dp.roundToPx(), 180.dp.roundToPx())
        }
        val cellWidth = with(density) { cellPx.toDp() }
        val step = cellPx + with(density) { 1.dp.roundToPx() }
        val closeSize = with(density) { (48.dp.roundToPx() - 2 * 14.dp.toPx().toInt()).toDp() }
        LaunchedEffect(selectedId, cellPx) {
            if (selectedIndex < 0) return@LaunchedEffect
            val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == selectedId }
            when {
                item == null -> listState.scrollToItem(selectedIndex, if (selectedIndex == 0) 0 else step - listWidth)
                item.offset < 0 -> listState.scrollBy(item.offset.toFloat())
                item.offset + step > listWidth -> listState.scrollBy((item.offset + step - listWidth).toFloat())
            }
        }

        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            LazyRow(
                state = listState,
                modifier = Modifier.width(with(density) { listWidth.toDp() }).fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(tabs, key = { _, t -> t.id }) { index, tab ->
                    val isSelected = tab.id == selectedId
                    val itemAlpha = if (isSelected) 1f else 0.45f
                    val drag = remember { TabDrag() }
                    val position = stringResource(R.string.tab_position_description, index + 1, tabs.size)
                    val animation = if (drag.active) Modifier else Modifier.animateItem(
                        fadeInSpec = tween(120), placementSpec = tween(250), fadeOutSpec = tween(120),
                    )
                    var anchor by remember { mutableStateOf(IntOffset.Zero) }

                    Row(animation.zIndex(if (drag.active) 1f else 0f).graphicsLayer { translationX = drag.offset }) {
                        Row(
                            modifier = Modifier
                                .background(if (drag.active) ViaTheme.colors.highlight else Color.Transparent)
                                .width(cellWidth)
                                .semantics {
                                    contentDescription = position
                                    customActions = listOf(
                                        CustomAccessibilityAction(previous) { index > 0 && onMove(index, index - 1) },
                                        CustomAccessibilityAction(next) { index < tabs.lastIndex && onMove(index, index + 1) },
                                    )
                                }
                                .onGloballyPositioned { anchor = it.popupAnchor() }
                                .fillMaxHeight()
                                .combinedClickable(
                                    onClick = { onSelect(index) },
                                    onLongClick = { onLongPress(index, anchor) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val bmp = tabFavicon(tab)
                            Box(
                                modifier = Modifier.width(48.dp).fillMaxHeight().alpha(itemAlpha)
                                    .then(drag.handle(index, tabs.size, if (rtl) -step.toFloat() else step.toFloat(), true, onMove)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bmp != null) {
                                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(22.dp))
                                } else {
                                    ViaSkinIcon(R.drawable.globe, null, tint = iconColor, modifier = Modifier.size(22.dp))
                                }
                            }
                            BasicText(
                                text = tab.title.ifBlank { tab.url },
                                style = ViaTheme.typography.rowTitle.copy(color = textColor),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).alpha(itemAlpha),
                            )
                            ViaIconButton(
                                iconRes = R.drawable.close,
                                contentDescription = stringResource(R.string.operation_closetab),
                                tint = iconColor,
                                size = null,
                                iconSize = closeSize,
                                modifier = Modifier.width(48.dp).fillMaxHeight().alpha(itemAlpha),
                                onClick = { onClose(index) },
                            )
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(ViaTheme.colors.controlStroke))
                    }
                }
            }
            ViaIconButton(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.action_new_tab),
                tint = iconColor,
                size = null,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onNewTab,
            )
        }
    }
}

// --- Browser Search Engine Quick-Switch Strip ---

@Composable
fun ViaBrowserSearchStrip(
    providers: List<SearchProvider>,
    matchedIndex: Int,
    controlTint: Color,
    textColor: Color,
    onEngineSelected: (SearchProvider) -> Unit,
    onEditSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(matchedIndex) {
        if (matchedIndex in providers.indices) runCatching { listState.scrollToItem(matchedIndex) }
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth().height(40.dp),
        contentPadding = PaddingValues(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(providers, key = { _, p -> p.id.serialized }) { index, provider ->
            val selected = index == matchedIndex
            val shape = RoundedCornerShape(ViaDimensions.CornerRadius)
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .fillMaxHeight()
                    .widthIn(max = 96.dp)
                    .clip(shape)
                    .border(1.dp, if (selected) ViaTheme.colors.accent else ViaTheme.colors.controlStroke, shape)
                    .clickable { if (!selected) onEngineSelected(provider) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = provider.name,
                    style = ViaTheme.typography.rowSummary.copy(
                        color = if (selected) ViaTheme.colors.accent else textColor,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        item(key = "__settings__") {
            ViaIconButton(
                iconRes = R.drawable.settings,
                contentDescription = stringResource(R.string.search_settings),
                tint = controlTint,
                size = null,
                iconSize = 20.dp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp).width(48.dp).fillMaxHeight(),
                onClick = onEditSelected,
            )
        }
    }
}

// --- Browser Progress Bar ---

@Composable
fun ViaBrowserProgressBar(
    progress: Int,
    modifier: Modifier = Modifier,
    tabId: Long? = null,
    height: Dp = 3.dp,
) {
    val full = 1000
    val pending = 800
    var position by remember(tabId) { mutableIntStateOf(0) }
    var opacity by remember(tabId) { mutableFloatStateOf(1f) }
    val latest by rememberUpdatedState(progress)
    LaunchedEffect(tabId) {
        var running = false
        var first = true
        val decelerate = Easing { 1f - (1f - it) * (1f - it) }
        snapshotFlow { latest * 10 }
            // Ignore small updates without cancelling the ongoing slow advance.
            .filter { target ->
                if (target >= full) running else position == 0 || abs(target - position) >= full / 8
            }
            .collectLatest { target ->
                val start = position
                val distance = abs(target - start)
                val catchUp = target < pending && !first && start >= target
                first = false
                running = true
                opacity = 1f
                val duration = when {
                    catchUp -> abs(pending - start) * 30
                    target < pending -> (pending - target) * 30 + distance
                    target < full -> distance
                    else -> distance / 2
                }
                animate(0f, 1f, animationSpec = tween(duration, easing = decelerate)) { t, _ ->
                    position = when {
                        catchUp -> start + t * t * abs(pending - start)
                        target < pending -> {
                            val fast = (duration * t / distance.coerceAtLeast(1)).coerceAtMost(1f)
                            start + fast * (target - start) + t * (pending - target)
                        }
                        target < full -> start + t * (target - start)
                        else -> {
                            opacity = 1f - t
                            start + t * (full - start)
                        }
                    }.toInt()
                }
                if (target >= full) {
                    position = 0
                    running = false
                }
            }
    }
    val strip = with(LocalDensity.current) { height.toPx().toInt().toDp() }
    val progressStart = ViaTheme.colors.progressStart
    val progressEnd = ViaTheme.colors.progressEnd
    val gradient = remember(progressStart, progressEnd) { Brush.horizontalGradient(listOf(progressStart, progressEnd)) }
    Canvas(modifier.fillMaxWidth().height(strip)) {
        val width = size.width * position / full
        val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
        clipRect(left = left, right = left + width) {
            drawRoundRect(gradient, cornerRadius = CornerRadius(2.dp.toPx()), alpha = opacity)
        }
    }
}

// --- Custom Tab Toolbar ---

@Composable
fun ViaCustomTabToolbar(
    launch: Intent,
    url: String?,
    hasScripts: Boolean,
    contentColor: Color,
    onAction: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    @Suppress("DEPRECATION")
    val closeIcon: Bitmap? = remember(launch) { launch.extras?.getParcelable("android.support.customtabs.extra.CLOSE_BUTTON_ICON") }
    val suppliedAction: Bundle? = remember(launch) { launch.getBundleExtra("android.support.customtabs.extra.ACTION_BUTTON_BUNDLE") }
    val title = CustomTabToolbar.hostOf(url).ifEmpty { stringResource(R.string.untitled) }
    val dividerColor = ViaTheme.colors.controlStroke

    fun sendPending(pending: PendingIntent?) {
        val act = context.findActivity() ?: return
        if (pending == null) return
        runCatching {
            val fill = url?.takeIf(String::isNotEmpty)?.let { Intent().setData(it.toUri()) }
            if (Build.VERSION.SDK_INT < 34) pending.send(act, 0, fill)
            else {
                val opts = ActivityOptions.makeBasic()
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT <= 35) ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                else ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS
                opts.pendingIntentBackgroundActivityStartMode = mode
                pending.send(act, 0, fill, null, null, null, opts.toBundle())
            }
        }
    }

    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    val menuOffsetPx = with(LocalDensity.current) { 4.dp.roundToPx() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .drawBehind {
                drawRect(dividerColor, Offset(0f, size.height - 2f), Size(size.width, 2f))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            if (closeIcon != null) {
                Image(bitmap = closeIcon.asImageBitmap(), contentDescription = stringResource(R.string.navigation_up), colorFilter = ColorFilter.tint(contentColor), modifier = Modifier.size(22.dp))
            } else {
                ViaSkinIcon(R.drawable.close, stringResource(R.string.navigation_up), tint = contentColor, modifier = Modifier.size(22.dp))
            }
        }
        BasicText(
            text = title,
            style = ViaTheme.typography.toolbarTitle.copy(color = contentColor, fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (suppliedAction != null) {
            @Suppress("DEPRECATION")
            val iconBmp: Bitmap? = suppliedAction.getParcelable("android.support.customtabs.customaction.ICON")
            val desc = suppliedAction.getString("android.support.customtabs.customaction.DESCRIPTION")
            @Suppress("DEPRECATION")
            val callback: PendingIntent? = suppliedAction.getParcelable("android.support.customtabs.customaction.PENDING_INTENT")
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                    .clickable { sendPending(callback) },
                contentAlignment = Alignment.Center,
            ) {
                if (iconBmp != null) {
                    Image(bitmap = iconBmp.asImageBitmap(), contentDescription = desc, colorFilter = ColorFilter.tint(contentColor), modifier = Modifier.size(22.dp))
                } else if (!desc.isNullOrEmpty()) {
                    BasicText(text = desc.uppercase(), style = ViaTheme.typography.rowSummary.copy(color = contentColor))
                }
            }
        } else {
            ViaIconButton(
                iconRes = R.drawable.share_nodes,
                contentDescription = stringResource(R.string.action_share),
                tint = contentColor,
                onClick = { onAction(CustomTabToolbar.SHARE) },
            )
        }
        ViaIconButton(
            iconRes = R.drawable.dots_vertical,
            contentDescription = stringResource(R.string.more),
            tint = contentColor,
            modifier = Modifier.onGloballyPositioned {
                val b = it.boundsInWindow().roundToIntRect()
                menuAnchor = IntOffset(b.right, b.top + menuOffsetPx)
            },
            onClick = { showMenu = true },
        )
    }

    if (showMenu) {
        val entries = buildList<AddressMenuAction> {
            @Suppress("DEPRECATION")
            launch.getParcelableArrayListExtra<Bundle>("android.support.customtabs.extra.MENU_ITEMS")?.forEach { b ->
                val label = b.getString("android.support.customtabs.customaction.MENU_ITEM_TITLE")
                val cb: PendingIntent? = b.getParcelable("android.support.customtabs.customaction.PENDING_INTENT")
                if (label != null && cb != null) add(AddressMenuAction(label, { sendPending(cb) }))
            }
            if (suppliedAction != null) add(AddressMenuAction(stringResource(R.string.action_share), { onAction(CustomTabToolbar.SHARE) }))
            add(AddressMenuAction(stringResource(R.string.action_add_bookmark), { onAction(CustomTabToolbar.BOOKMARK) }))
            add(AddressMenuAction(stringResource(R.string.action_find), { onAction(CustomTabToolbar.FIND) }))
            add(AddressMenuAction(stringResource(R.string.action_translate), { onAction(CustomTabToolbar.TRANSLATE) }))
            if (hasScripts) add(AddressMenuAction(stringResource(R.string.view_scripts), { onAction(CustomTabToolbar.SCRIPTS) }))
            add(
                AddressMenuAction(
                    label = stringResource(R.string.action_copy),
                    onClick = { onAction(CustomTabToolbar.COPY) },
                    onLongClick = UrlClipboard.longPressAction(url.orEmpty()) { onAction(CustomTabToolbar.COPY_DECODED) },
                ),
            )
            add(AddressMenuAction(stringResource(R.string.open_in_via), { onAction(CustomTabToolbar.OPEN_IN_BROWSER) }))
        }
        ViaAlertDialog(
            onDismissRequest = { showMenu = false },
            anchoredAt = menuAnchor,
            items = entries.mapIndexed { i, e -> ViaDialogItem(i, e.label, onLongClick = e.onLongClick) },
            onItemClick = { idx -> entries.getOrNull(idx)?.onClick?.invoke() },
        )
    }
}

// --- Read Aloud Floating Bar ---

enum class ReadAloudAction {
    PLAY,
    PAUSE,
    STOP,
    OPEN_PANEL,
}

enum class FloatingButtonDirection {
    LEFT,
    RIGHT,
    UP,
    DOWN,
}

@Composable
fun BoxScope.ViaReadAloudFloatingBar(
    visible: Boolean,
    playing: Boolean,
    onAction: (ReadAloudAction) -> Unit,
) {
    val density = LocalDensity.current
    var parentHeightPx by remember { mutableFloatStateOf(1200f) }
    var offsetY by remember { mutableFloatStateOf(400f) }
    val reservePx = with(density) { 88.dp.toPx() }

    val infiniteTransition = rememberInfiniteTransition(label = "readAloudSpin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart),
        label = "discRotation",
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(100)),
        exit = fadeOut(tween(100)),
        modifier = Modifier
            .align(Alignment.TopStart)
            .offset { IntOffset(0, offsetY.coerceIn(reservePx, (parentHeightPx - reservePx).coerceAtLeast(reservePx)).roundToInt()) },
    ) {
        val shape = RoundedCornerShape(topEnd = ViaDimensions.CornerRadius, bottomEnd = ViaDimensions.CornerRadius)
        Row(
            modifier = Modifier
                .clip(shape)
                .background(ViaTheme.colors.background)
                .border(1.dp, ViaTheme.colors.controlStroke, shape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offsetY += dragAmount.y
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(36.dp).clickable { onAction(ReadAloudAction.OPEN_PANEL) },
                contentAlignment = Alignment.Center,
            ) {
                ViaSkinIcon(
                    resId = R.drawable.bars_circle,
                    contentDescription = stringResource(R.string.read_aloud_panel),
                    tint = ViaTheme.colors.subtle,
                    modifier = Modifier.size(22.dp).rotate(if (playing) rotation else 0f),
                )
            }
            Box(
                modifier = Modifier.size(36.dp).clickable { onAction(if (playing) ReadAloudAction.PAUSE else ReadAloudAction.PLAY) },
                contentAlignment = Alignment.Center,
            ) {
                ViaSkinIcon(
                    resId = if (playing) R.drawable.reader_pause else R.drawable.reader_play,
                    contentDescription = stringResource(if (playing) R.string.download_action_pause else R.string.download_action_resume),
                    tint = ViaTheme.colors.subtle,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (!playing) {
                Box(
                    modifier = Modifier.size(36.dp).clickable { onAction(ReadAloudAction.STOP) },
                    contentAlignment = Alignment.Center,
                ) {
                    ViaSkinIcon(
                        resId = R.drawable.close,
                        contentDescription = stringResource(R.string.stop_reading_aloud),
                        tint = ViaTheme.colors.subtle,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

// --- Floating Toolbar Button (Fullscreen Reveal + 4-way Swipe) ---

@Composable
fun BoxScope.ViaFloatingToolbarButton(
    visible: Boolean,
    safeInsets: () -> BrowserInsetsPolicy.EdgeInsets,
    preferences: BrowserPreferences,
    onTap: () -> Unit,
    onSwipe: (FloatingButtonDirection) -> Unit,
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var fabGravity by remember { mutableIntStateOf(preferences.fabSize) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var swipeDirection by remember { mutableStateOf<FloatingButtonDirection?>(null) }
    val thresholdPx = with(density) { 30.dp.toPx() }

    val alignment = when {
        fabGravity and Gravity.LEFT == Gravity.LEFT && fabGravity and Gravity.BOTTOM == Gravity.BOTTOM -> Alignment.BottomStart
        fabGravity and Gravity.RIGHT == Gravity.RIGHT && fabGravity and Gravity.BOTTOM == Gravity.BOTTOM -> Alignment.BottomEnd
        fabGravity and Gravity.LEFT == Gravity.LEFT -> Alignment.CenterStart
        fabGravity and Gravity.RIGHT == Gravity.RIGHT -> Alignment.CenterEnd
        else -> Alignment.BottomCenter
    }

    val iconRes = when (swipeDirection) {
        FloatingButtonDirection.LEFT -> R.drawable.chevron_left
        FloatingButtonDirection.RIGHT -> R.drawable.chevron_right
        FloatingButtonDirection.UP -> R.drawable.tab_square
        FloatingButtonDirection.DOWN -> R.drawable.reload
        null -> R.drawable.menu
    }

    val marginDp = 36.dp

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(160)),
        modifier = Modifier
            .align(alignment)
            .layout { measurable, constraints ->
                val safe = safeInsets()
                val marginPx = marginDp.roundToPx()
                val left = marginPx + safe.left
                val top = marginPx + safe.top
                val right = marginPx + safe.right
                val bottom = marginPx + safe.bottom
                val placeable = measurable.measure(constraints.offset(-left - right, -top - bottom))
                val width = constraints.constrainWidth(placeable.width + left + right)
                val height = constraints.constrainHeight(placeable.height + top + bottom)
                layout(width, height) { placeable.place(left, top) }
            }
            .offset { IntOffset(dragOffsetX.roundToInt(), dragOffsetY.roundToInt()) },
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x99333333))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            fabGravity = when {
                                fabGravity and Gravity.RIGHT == Gravity.RIGHT -> Gravity.LEFT or Gravity.BOTTOM
                                fabGravity and Gravity.LEFT == Gravity.LEFT -> Gravity.BOTTOM
                                else -> Gravity.RIGHT or Gravity.BOTTOM
                            }
                            preferences.fabSize = fabGravity
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            val dir = swipeDirection
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            swipeDirection = null
                            if (dir != null) onSwipe(dir)
                        },
                        onDragCancel = {
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            swipeDirection = null
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            dragOffsetX = (dragOffsetX + amount.x * 0.75f).coerceIn(-thresholdPx * 1.5f, thresholdPx * 1.5f)
                            dragOffsetY = (dragOffsetY + amount.y * 0.75f).coerceIn(-thresholdPx * 1.5f, thresholdPx * 1.5f)
                            swipeDirection = when {
                                abs(dragOffsetX) > thresholdPx && abs(dragOffsetX) >= abs(dragOffsetY) ->
                                    if (dragOffsetX > 0) FloatingButtonDirection.RIGHT else FloatingButtonDirection.LEFT
                                abs(dragOffsetY) > thresholdPx ->
                                    if (dragOffsetY > 0) FloatingButtonDirection.DOWN else FloatingButtonDirection.UP
                                else -> null
                            }
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            ViaSkinIcon(
                resId = iconRes,
                contentDescription = stringResource(R.string.toast_fullscreen_off),
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// --- Fullscreen Container & Video Controls Overlay ---

@Composable
fun ViaFullscreenContainer(
    videoView: View,
    isVideo: Boolean,
    videoIsLandscape: Boolean,
    title: String?,
    controller: FullscreenVideoActions?,
    inPip: Boolean,
    gestures: Set<VideoGesture>,
    systemOrientation: Int,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val audio = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember(audio) { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val pipSupported = remember(context) { VideoPictureInPicture.supported(context) }
    val orientationSupported = remember(context) { VideoWindowPolicy.orientationSupported(context) }

    var chromeVisible by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }
    var rate by remember(controller) { mutableFloatStateOf(controller?.playbackRate ?: 1f) }
    var noteText by remember { mutableStateOf<String?>(null) }
    var noteIcon by remember { mutableIntStateOf(0) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showOrientationMenu by remember { mutableStateOf(false) }
    var hideCounter by remember { mutableIntStateOf(0) }

    var startVolume by remember { mutableIntStateOf(0) }
    var startBrightness by remember { mutableFloatStateOf(-1f) }
    var seekOffset by remember { mutableIntStateOf(0) }

    val speeds = remember { floatArrayOf(5f, 3f, 2f, 1.5f, 1.25f, 1f, 0.75f, 0.5f) }

    fun applyVideoOrientation(isLocked: Boolean = locked) {
        if (!isVideo || !orientationSupported) return
        val choice = preferences.videoOrientation
        if (choice == VideoOrientation.FOLLOW_SYSTEM) {
            VideoWindowPolicy.requestOrientation(context, systemOrientation)
            return
        }
        val landscape = when (choice) {
            VideoOrientation.LANDSCAPE -> true
            VideoOrientation.PORTRAIT -> false
            VideoOrientation.AUTO, VideoOrientation.FOLLOW_SYSTEM -> videoIsLandscape
        }
        val requested = if (isLocked) {
            val current = VideoWindowPolicy.currentOrientation(context)
            if (landscape) {
                if (current == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE || current == ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE) current
                else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            } else {
                if (current == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT || current == ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT) current
                else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        } else {
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        VideoWindowPolicy.requestOrientation(context, requested)
    }

    LaunchedEffect(chromeVisible, hideCounter, inPip, showSpeedMenu, showOrientationMenu) {
        if (inPip) {
            chromeVisible = false
        } else if (chromeVisible && !showSpeedMenu && !showOrientationMenu) {
            delay(3000L.milliseconds)
            chromeVisible = false
        }
    }

    val currentController by rememberUpdatedState(controller)
    val currentGestures by rememberUpdatedState(gestures)
    val currentIsVideo by rememberUpdatedState(isVideo)
    val currentLocked by rememberUpdatedState(locked)

    DisposableEffect(Unit) {
        onDispose {
            VideoWindowPolicy.setBrightness(context, -1f)
            currentController?.holdPlaybackRate(0f)
        }
    }

    var speedAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var orientationAnchor by remember { mutableStateOf(IntOffset.Zero) }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                FullscreenVideoTouchHost(ctx, pipSupported).apply {
                    attachContent(videoView)
                    onTap = {
                        chromeVisible = !chromeVisible
                        if (chromeVisible) hideCounter++
                    }
                    onGestureStart = { mode ->
                        seekOffset = 0
                        when (mode) {
                            FullscreenVideoTouchHost.GESTURE_BRIGHTNESS -> {
                                startBrightness = if (startBrightness < 0f) {
                                    VideoWindowPolicy.systemBrightness(ctx)
                                } else {
                                    VideoWindowPolicy.windowBrightness(ctx).takeIf { it >= 0f }
                                        ?: VideoWindowPolicy.systemBrightness(ctx)
                                }
                                noteIcon = R.drawable.video_brightness
                            }
                            FullscreenVideoTouchHost.GESTURE_VOLUME -> {
                                startVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                                noteIcon = R.drawable.video_volume
                            }
                            FullscreenVideoTouchHost.GESTURE_SEEK -> {
                                noteIcon = 0
                            }
                            FullscreenVideoTouchHost.GESTURE_HOLD -> {
                                val boost = maxOf(2f, rate * 2f).coerceAtMost(4f)
                                currentController?.holdPlaybackRate(boost)
                                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                noteIcon = 0
                                noteText = resources.getString(R.string.playing_at_increased_speed)
                            }
                        }
                    }
                    onGestureMove = { mode, dx, dy, width, height ->
                        val h = height.coerceAtLeast(1).toFloat()
                        val w = width.coerceAtLeast(1).toFloat()
                        when (mode) {
                            FullscreenVideoTouchHost.GESTURE_BRIGHTNESS -> {
                                val next = (startBrightness - dy * 2f / h).coerceIn(0.01f, 1f)
                                VideoWindowPolicy.setBrightness(ctx, next)
                                noteIcon = R.drawable.video_brightness
                                noteText = "${(next * 100f).toInt()}%"
                            }
                            FullscreenVideoTouchHost.GESTURE_VOLUME -> {
                                val frac = (startVolume.toFloat() / maxVolume - dy * 2f / h).coerceIn(0f, 1f)
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVolume * frac).toInt(), 0)
                                noteIcon = R.drawable.video_volume
                                noteText = "${(frac * 100f).toInt()}%"
                            }
                            FullscreenVideoTouchHost.GESTURE_SEEK -> {
                                val dur = currentController?.duration ?: 0f
                                if (dur > 0f) {
                                    seekOffset = (dx / w * min(dur, 300f)).toInt()
                                    val sign = if (seekOffset >= 0) "+" else "-"
                                    noteIcon = 0
                                    noteText = String.format(
                                        Locale.ROOT,
                                        "%s%02d:%02d",
                                        sign,
                                        abs(seekOffset / 60),
                                        abs(seekOffset % 60),
                                    )
                                }
                            }
                        }
                    }
                    onGestureEnd = { mode, completed ->
                        if (mode == FullscreenVideoTouchHost.GESTURE_HOLD) {
                            currentController?.holdPlaybackRate(0f)
                        } else if (completed && mode == FullscreenVideoTouchHost.GESTURE_SEEK && seekOffset != 0) {
                            currentController?.seekBy(seekOffset)
                        }
                        seekOffset = 0
                        noteText = null
                        noteIcon = 0
                    }
                }
            },
            update = { host ->
                host.attachContent(videoView)
                host.isVideo = currentIsVideo
                host.locked = currentLocked
                host.gestures = currentGestures
                host.canSeek = (currentController?.duration ?: 0f) > 0f
            },
            onRelease = { host ->
                if (videoView.parent === host) host.removeView(videoView)
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isVideo && !inPip) {
            AnimatedVisibility(
                visible = chromeVisible && !locked && !title.isNullOrEmpty(),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0x90000000), Color.Transparent)))
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(16.dp),
                ) {
                    BasicText(
                        text = title.orEmpty(),
                        style = ViaTheme.typography.toolbarTitle.copy(color = Color.White),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Start))
                    .padding(start = 16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VideoControlChip(
                        iconRes = if (locked) R.drawable.video_lock_locked else R.drawable.video_lock,
                        description = stringResource(if (locked) R.string.unlock else R.string.lock),
                        onClick = {
                            locked = !locked
                            applyVideoOrientation(locked)
                            hideCounter++
                        },
                    )
                    if (!locked && pipSupported) {
                        VideoControlChip(
                            iconRes = R.drawable.video_pip,
                            description = "PiP",
                            onClick = {
                                if (!VideoPictureInPicture.canEnter(context)) {
                                    toast.show(resources.getString(R.string.title_permission_denied))
                                } else {
                                    onEnterPip()
                                }
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = chromeVisible && !locked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    .padding(end = 16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if ((controller?.duration ?: 0f) > 0f) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .onGloballyPositioned { speedAnchor = it.popupAnchor() }
                                .clip(CircleShape)
                                .background(Color(0x55000000))
                                .clickable { showSpeedMenu = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = String.format(Locale.ROOT, "%sX", rate),
                                style = ViaTheme.typography.menuLabel.copy(color = Color.White, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                    if (orientationSupported) {
                        VideoControlChip(
                            iconRes = R.drawable.video_orientation,
                            description = stringResource(R.string.orientation),
                            onClick = { showOrientationMenu = true },
                            modifier = Modifier.onGloballyPositioned { orientationAnchor = it.popupAnchor() },
                        )
                    }
                }
            }

            noteText?.let { note ->
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                        .background(Color(0x80000000))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (noteIcon != 0) {
                        ViaSkinIcon(noteIcon, null, tint = Color.White, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    BasicText(text = note, style = ViaTheme.typography.toolbarTitle.copy(color = Color.White))
                }
            }
        }
    }

    if (isVideo && showSpeedMenu) {
        ViaAlertDialog(
            onDismissRequest = { showSpeedMenu = false; hideCounter++ },
            anchoredAt = speedAnchor,
            maxWidthDp = 96.dp,
            singleChoiceItems = speeds.map { it.toString() },
            selectedSingleChoice = speeds.indexOfFirst { it == rate },
            highlightOnlyChoice = true,
            onSingleChoiceSelect = { idx ->
                rate = speeds[idx]
                controller?.setPlaybackRate(rate)
            },
        )
    }

    if (isVideo && showOrientationMenu) {
        val orientationChoices = VideoOrientation.entries
        val labels = listOf(
            stringResource(R.string.orientation_auto),
            stringResource(R.string.orientation_landscape),
            stringResource(R.string.orientation_portrait),
            stringResource(R.string.follow_system),
        )
        ViaAlertDialog(
            onDismissRequest = { showOrientationMenu = false; hideCounter++ },
            anchoredAt = orientationAnchor,
            maxWidthDp = 140.dp,
            singleChoiceItems = labels,
            selectedSingleChoice = orientationChoices.indexOf(preferences.videoOrientation).coerceAtLeast(0),
            highlightOnlyChoice = true,
            onSingleChoiceSelect = { which ->
                preferences.videoOrientation = orientationChoices.getOrNull(which) ?: return@ViaAlertDialog
                applyVideoOrientation(locked)
            },
        )
    }
}

/**
 * Wraps the engine's fullscreen view so non-video fullscreen pages receive 100% raw touch
 * interaction, while fullscreen `<video>` players let taps and edge drags reach HTML5 player
 * controls and only intercept mid-screen brightness/volume/seek gestures (or all touches when locked).
 */
private class FullscreenVideoTouchHost(
    context: Context,
    pipSupported: Boolean,
) : FrameLayout(context) {
    var isVideo = false
    var locked = false
    var gestures: Set<VideoGesture> = emptySet()
    var canSeek = false

    var onTap: () -> Unit = {}
    var onGestureStart: (Int) -> Unit = {}
    var onGestureMove: (Int, Float, Float, Int, Int) -> Unit = { _, _, _, _, _ -> }
    var onGestureEnd: (Int, Boolean) -> Unit = { _, _ -> }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.coerceAtLeast(12)
    private val longPressTimeoutMs = ViewConfiguration.getLongPressTimeout().toLong().coerceAtLeast(350L)
    private val edgePx = (48f * resources.displayMetrics.density + 0.5f)
    private var downX = 0f
    private var downY = 0f
    private var lastDownEvent: MotionEvent? = null
    private var lockedMoved = false
    private var gesture = GESTURE_IDLE
    private val visibleRect = Rect()
    private val holdRunnable = Runnable {
        if (gesture == GESTURE_IDLE && isVideo && !locked && canSeek && VideoGesture.HOLD in gestures) {
            gesture = GESTURE_HOLD
            lastDownEvent?.let { down ->
                val cancel = MotionEvent.obtain(down).apply { action = MotionEvent.ACTION_CANCEL }
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
            }
            onGestureStart(GESTURE_HOLD)
        }
    }

    private fun clearHoldTimer() {
        removeCallbacks(holdRunnable)
        lastDownEvent?.recycle()
        lastDownEvent = null
    }

    init {
        if (pipSupported) {
            addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob ->
                if (isVideo && (l != ol || r != or || t != ot || b != ob)) {
                    if (getGlobalVisibleRect(visibleRect)) {
                        VideoPictureInPicture.updateSourceRect(context, visibleRect)
                    }
                }
            }
        }
    }

    fun attachContent(view: View) {
        if (view.parent === this) return
        (view.parent as? ViewGroup)?.removeView(view)
        removeAllViews()
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!isVideo) return super.dispatchTouchEvent(ev)

        if (locked) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downY = ev.y
                    lockedMoved = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    lockedMoved = true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(ev.x - downX) > touchSlop || abs(ev.y - downY) > touchSlop) {
                        lockedMoved = true
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (!lockedMoved) onTap()
                }
            }
            return true
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                clearHoldTimer()
                downX = ev.x
                downY = ev.y
                val lowerEdge = edgePx * 1.5f
                val leftEdge = edgePx * 0.5f
                gesture = if (downY >= edgePx && downY <= height - lowerEdge &&
                    downX >= leftEdge && downX <= width - edgePx
                ) {
                    if (canSeek && VideoGesture.HOLD in gestures) {
                        lastDownEvent = MotionEvent.obtain(ev)
                        postDelayed(holdRunnable, longPressTimeoutMs)
                    }
                    GESTURE_IDLE
                } else {
                    GESTURE_PASSTHROUGH
                }
                return super.dispatchTouchEvent(ev)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                clearHoldTimer()
                if (gesture == GESTURE_IDLE) gesture = GESTURE_PASSTHROUGH
                return super.dispatchTouchEvent(ev)
            }
            MotionEvent.ACTION_MOVE -> {
                if (gesture == GESTURE_HOLD) return true
                if (gesture == GESTURE_PASSTHROUGH) return super.dispatchTouchEvent(ev)
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (gesture == GESTURE_IDLE && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    clearHoldTimer()
                    gesture = when {
                        abs(dy) > abs(dx) * 1.4f -> {
                            val third = width / 3f
                            when {
                                downX < third && VideoGesture.BRIGHTNESS in gestures -> GESTURE_BRIGHTNESS
                                downX > third * 2f && VideoGesture.VOLUME in gestures -> GESTURE_VOLUME
                                else -> GESTURE_PASSTHROUGH
                            }
                        }
                        canSeek && VideoGesture.SEEK in gestures && abs(dx) > abs(dy) * 3f -> GESTURE_SEEK
                        else -> GESTURE_PASSTHROUGH
                    }
                    if (gesture >= GESTURE_BRIGHTNESS) {
                        val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                        onGestureStart(gesture)
                    }
                }
                if (gesture >= GESTURE_BRIGHTNESS) {
                    onGestureMove(gesture, dx, dy, width, height)
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                clearHoldTimer()
                val active = gesture
                gesture = GESTURE_IDLE
                if (active >= GESTURE_BRIGHTNESS) {
                    onGestureEnd(active, ev.actionMasked == MotionEvent.ACTION_UP)
                    return true
                }
                if (active == GESTURE_IDLE && ev.actionMasked == MotionEvent.ACTION_UP) {
                    onTap()
                }
                return super.dispatchTouchEvent(ev)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onDetachedFromWindow() {
        clearHoldTimer()
        super.onDetachedFromWindow()
    }

    companion object {
        const val GESTURE_IDLE = 0
        const val GESTURE_PASSTHROUGH = 1
        const val GESTURE_BRIGHTNESS = 2
        const val GESTURE_VOLUME = 3
        const val GESTURE_SEEK = 4
        const val GESTURE_HOLD = 5
    }
}

@Composable
private fun VideoControlChip(
    iconRes: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(0x55000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ViaSkinIcon(iconRes, description, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

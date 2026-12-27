package dev.ujhhgtg.via.ui.screens.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.viewinterop.AndroidView
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.ui.BrowserInsetsPolicy.EdgeInsets
import dev.ujhhgtg.via.ui.components.ViaBrowserOverlay
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSystemBarIcons
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaTextButton
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.screens.home.FavoriteEditorDialog
import dev.ujhhgtg.via.ui.screens.reader.PageScriptsDialog
import dev.ujhhgtg.via.ui.screens.reader.ReaderPageToolsOverlay
import dev.ujhhgtg.via.ui.screens.reader.ViaBookmarkEditDialog
import dev.ujhhgtg.via.ui.screens.reader.ViaReadAloudDialog
import dev.ujhhgtg.via.ui.screens.tools.AdMarkerOverlay
import dev.ujhhgtg.via.ui.screens.tools.TextTranslationOverlay
import dev.ujhhgtg.via.ui.theme.ViaTheme
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun BrowserScreen(controller: BrowserController) = with(controller) {
    val active = LocalNavigator.current.current() == ViaRoute.Browser
    BackHandler(enabled = active && !shouldYieldPredictiveBack) { goBack() }
    if (active) {
        if (fullscreenIsVideo) ViaSystemBarIcons(lightStatus = false, lightNavigation = false)
        else ViaSystemBarIcons(lightSystemBars)
    }
    Box(Modifier.fillMaxSize().background(ViaTheme.colors.background).alpha(nightTransitionAlpha)) {
        val blur = if (preferences.blurEffect) Modifier.blur(20.dp) else Modifier
        Box(Modifier.fillMaxSize().then(blur).drawBehind {
            backgroundVersion
            nativeBackgroundDrawable?.let { drawable ->
                drawable.imageVersion
                drawable.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
                drawIntoCanvas { drawable.draw(it.nativeCanvas) }
            }
        })
        EngineViewport(controller)
        if (!inPipMode) {
            BrowserChrome(controller)
            // The toolbar and IME both occlude the bottom edge. Keep the toolbar's
            // footprint until the animated IME overtakes it, including during dismissal.
            // Defer animated toolbar progress reads to layout so BrowserScreen does not recompose per frame.
            val imeInsets = WindowInsets.ime
            Box(Modifier.fillMaxSize().layout { measurable, constraints ->
                val left = topInsetPadding.left
                val right = topInsetPadding.right
                val top = maxOf(topInsetPadding.top, visibleTopHeightPx)
                val bottom = maxOf(bottomInsetPadding.bottom, visibleBottomHeightPx, imeInsets.getBottom(this))
                val maxW = (constraints.maxWidth - left - right).coerceAtLeast(0)
                val maxH = (constraints.maxHeight - top - bottom).coerceAtLeast(0)
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = (constraints.minWidth - left - right).coerceIn(0, maxW),
                        maxWidth = maxW,
                        minHeight = (constraints.minHeight - top - bottom).coerceIn(0, maxH),
                        maxHeight = maxH,
                    ),
                )
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.place(left, top)
                }
            }) {
                BrowserPanels(controller)
                ViaReadAloudFloatingBar(readAloudVisible, readAloudPlaying, ::onReadAloudFloatingAction)
                AdMarkerOverlay(adMarkerVisible, adMarkerSelection, adMarker::expand, adMarker::shrink,
                    adMarker::requestRule, adMarker::copySelection, adMarker::close)
            }
            ViaFloatingToolbarButton(floatingButtonVisible, { safeAreaInsets }, preferences, ::onFloatingButtonTap, ::onFloatingButtonSwipe)
            if (edgeGestureDirection != 0) {
                Box(Modifier.align(Alignment.CenterStart).offset { IntOffset(edgeGestureTranslationX.roundToInt() - 73.dp.roundToPx(), 0) }
                    .size(72.dp, 60.dp).alpha(edgeGestureAlpha).background(Color(0xAA000000), RoundedCornerShape(30.dp)),
                    contentAlignment = Alignment.Center) {
                    ViaSkinIcon(if (edgeGestureDirection == 1) R.drawable.chevron_left else R.drawable.chevron_right,
                        null, Modifier.size(22.dp), Color.White)
                }
            }
            if (active) BrowserDialogs(controller)
        }
        fullscreenVideoView?.let { video ->
            key(video) {
                ViaFullscreenContainer(
                    videoView = video,
                    isVideo = fullscreenIsVideo,
                    videoIsLandscape = fullscreenVideoIsLandscape,
                    title = fullscreenVideoTitle,
                    controller = fullscreenVideoActions,
                    inPip = inPipMode,
                    gestures = fullscreenVideoGestures,
                    systemOrientation = fullscreenVideoSystemOrientation,
                    onEnterPip = ::onEnterPip,
                )
            }
        }
    }
}

@Composable
private fun Modifier.edges(insets: EdgeInsets, extraTop: Int = 0, extraBottom: Int = 0): Modifier =
    with(LocalDensity.current) {
        absolutePadding(insets.left.toDp(), (insets.top + extraTop).toDp(),
            insets.right.toDp(), (insets.bottom + extraBottom).toDp())
    }

@Composable
private fun EngineViewport(controller: BrowserController) = with(controller) {
    // SoftInputAssist resized the underlying browser when the URL editor owned the IME.
    // For page inputs, keep forwarding the original insets to native-IME engines.
    val ime = when (LocalNavigator.current.current()) {
        is ViaRoute.UrlInput -> Modifier.windowInsetsPadding(WindowInsets.imeAnimationTarget)
        else -> if (needsImePadding) Modifier.imePadding() else Modifier
    }
    LaunchedEffect(showBottomToolbar, showSearchStrip, contentInsetPadding) {
        applyWebHostMargins()
    }
    AndroidView(
        factory = { webInsetsContainer },
        modifier = Modifier.fillMaxSize().then(ime),
    )
    if (webFilterColor != 0) {
        Box(Modifier.fillMaxSize().then(ime).drawBehind {
            val left = contentInsetPadding.left.toFloat()
            val top = contentTopMarginPx.toFloat()
            val right = size.width - contentInsetPadding.right.toFloat()
            val bottom = size.height - contentBottomMarginPx.toFloat()
            if (right > left && bottom > top) {
                drawRect(
                    color = Color(webFilterColor),
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                )
            }
        })
    }
    Box(Modifier.fillMaxSize().then(ime)) {
        val topAligned = geometry.topHeight > 0
        ViaBrowserProgressBar(
            pageProgress,
            Modifier
                .align(if (topAligned) Alignment.TopCenter else Alignment.BottomCenter)
                .graphicsLayer {
                    translationY = if (topAligned) contentTopMarginPx.toFloat() else -contentBottomMarginPx.toFloat()
                },
            tabId = selectedTabId,
        )
    }
}

@Composable
private fun BoxScope.BrowserChrome(controller: BrowserController) = with(controller) {
    val mode = geometry.mode
    if (geometry.topHeight > 0) {
        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()
            .graphicsLayer {
                translationY = (visibleTopHeightPx - effectiveTopHeightPx).toFloat()
                alpha = if (visibleTopHeightPx > 0) 1f else 0f
            }.edges(topInsetPadding)) {
            when (mode) {
                ToolbarLayoutMode.TRADITIONAL -> AddressBar(controller)
                ToolbarLayoutMode.SIMPLE_TOP -> {
                    NavigationBar(controller, embedded = true)
                    if (geometry.tabBar) TabStrip(controller)
                }
                ToolbarLayoutMode.CUSTOM_TAB -> ViaCustomTabToolbar(activity.intent, currentUrl, customTabHasScripts(), Color(iconColor),
                    ::onCustomTabAction, { activity.finish() })
                ToolbarLayoutMode.SIMPLE_BOTTOM, ToolbarLayoutMode.TWO_ROW_BOTTOM -> Unit
            }
        }
    }
    if (showBottomToolbar) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .graphicsLayer {
                translationY = (effectiveBottomHeightPx - visibleBottomHeightPx).toFloat()
                alpha = if (visibleBottomHeightPx > 0) 1f else 0f
            }
            .background(Color(toolbarBgColor)).edges(bottomInsetPadding)) {
            if (mode == ToolbarLayoutMode.SIMPLE_BOTTOM && geometry.tabBar) TabStrip(controller)
            if (mode == ToolbarLayoutMode.TWO_ROW_BOTTOM) AddressBar(controller)
            NavigationBar(controller, embedded = mode == ToolbarLayoutMode.SIMPLE_BOTTOM)
        }
    }
    if (showSearchStrip) {
        ViaBrowserSearchStrip(searchStripProviders, searchStripMatchedIndex, Color(iconColor), Color(textColor),
            ::onSearchStripEngineSelected, ::onSearchStripEditSelected,
            Modifier.align(Alignment.BottomCenter)
                .graphicsLayer { translationY = -visibleBottomHeightPx.toFloat() }
                .background(Color(toolbarBgColor))
                .layout { measurable, constraints ->
                    val left = bottomInsetPadding.left
                    val right = bottomInsetPadding.right
                    val bottom = searchStripBottomPadPx
                    val placeable = measurable.measure(constraints.offset(-left - right, -bottom))
                    val w = constraints.constrainWidth(placeable.width + left + right)
                    val h = constraints.constrainHeight(placeable.height + bottom)
                    layout(w, h) { placeable.place(left, 0) }
                })
    }
}

@Composable
private fun AddressBar(controller: BrowserController) = with(controller) {
    ViaBrowserAddressBar(
        title = addressTitle,
        siteInfoIconRes = siteInfoIconRes,
        siteInfoColor = Color(iconColor),
        isLoading = isPageLoading,
        isHome = isCurrentHome,
        showSniffer = showSniffer,
        pillStyle = geometry.mode.supportsTabBar,
        twoRowStyle = geometry.mode == ToolbarLayoutMode.TWO_ROW_BOTTOM,
        textColor = Color(textColor),
        iconColor = Color(iconColor),
        pillBackground = ViaTheme.colors.pillBackground,
        onSiteInfoClick = ::onSiteInfoClick,
        onSiteInfoLongClick = ::onSiteInfoLongClick,
        onAddressClick = ::onAddressClick,
        addressActions = ::addressActions,
        onSnifferClick = ::onSnifferClick,
        onSnifferLongClick = ::onSnifferLongClick,
        onReloadClick = ::onReloadClick,
    )
}

@Composable
private fun NavigationBar(controller: BrowserController, embedded: Boolean) = with(controller) {
    ViaBrowserNavigationBar(tabCount, tabBounceTrigger, swipeTabPosition, Color(iconColor),
        embeddedAddress = if (embedded) { { AddressBar(controller) } } else null,
        onItemClick = ::onNavItemClick,
        onItemLongClick = ::onNavItemLongClick,
        onToolbarSwipe = ::onToolbarSwipe,
    )
}

@Composable
private fun TabStrip(controller: BrowserController) = with(controller) {
    ViaBrowserTabStrip(tabsSnapshot, selectedTabId, Color(iconColor), Color(textColor),
        ::onTabStripSelect, ::onTabStripClose, ::onTabStripNewTab, ::onTabStripMove, ::onTabStripLongPress)
}

@Composable
private fun BrowserPanels(controller: BrowserController) = with(controller) {
    val bottom = geometry.mode != ToolbarLayoutMode.SIMPLE_TOP && geometry.mode != ToolbarLayoutMode.CUSTOM_TAB
    val rounded = roundOverlayCorners
    val overlay = activeOverlay
    val visible = overlay != BrowserOverlayState.None
    // Retain the sheet and its input state until ViaBrowserOverlay has finished exiting.
    var retained by remember { mutableStateOf<BrowserOverlayState>(BrowserOverlayState.None) }
    LaunchedEffect(overlay) {
        if (!visible) delay(160.milliseconds)
        retained = overlay
    }
    when (val panel = if (visible) overlay else retained) {
        BrowserOverlayState.None -> Unit
        BrowserOverlayState.FreeCopy -> {
            if (visible) {
                var origin by remember { mutableStateOf(Offset.Zero) }
                Box(Modifier.fillMaxSize()
                    .onGloballyPositioned { origin = it.localToScreen(Offset.Zero) }
                    .pointerInput(Unit) {
                        detectTapGestures { point -> onFreeCopyTap(origin.x + point.x, origin.y + point.y) }
                    })
            }
            ViaBrowserOverlay(
                visible = visible,
                onDismiss = ::dismissBrowserOverlay,
                alignment = Alignment.BottomCenter,
                scrimEnabled = false,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViaText(
                        text = stringResource(R.string.select_text_hint),
                        color = ViaTheme.colors.primaryText,
                        modifier = Modifier.weight(1f),
                    )
                    ViaTextButton(stringResource(android.R.string.cancel), onClick = ::dismissBrowserOverlay)
                }
            }
        }
        is BrowserOverlayState.Menu -> if (visible) ViaBrowserMenuSheet(panel.url, panel.runtimeState, geometry.mode,
            ::onMenuAction, ::exitBrowser, ::dismissBrowserOverlay)
        BrowserOverlayState.TabSheet -> ViaTabSheetOverlay(visible, geometry.mode, tabsSnapshot, tabsSnapshot.indexOfFirst { it.id == selectedTabId },
            bottom, rounded, ::onTabSheetSelect, ::onTabSheetDismiss, ::onTabSheetNewTab, ::onTabSheetNewTabLongClick,
            ::onTabSheetDuplicate, ::onTabSheetMenuAction, ::onTabStripMove, ::dismissBrowserOverlay)
        is BrowserOverlayState.FindInPage -> key(panel.nonce) {
            ViaFindInPageOverlay(visible, geometry.mode, panel.initialText, panel.activeMatch, panel.totalMatches, bottom, rounded,
                ::onFindQueryChange, ::onFindNext, ::onCloseFind)
        }
        is BrowserOverlayState.ReaderTools -> ReaderPageToolsOverlay(visible, panel.pageUrl, panel.pageTitle, panel.flags,
            panel.readerState, geometry.mode == ToolbarLayoutMode.SIMPLE_BOTTOM || geometry.mode == ToolbarLayoutMode.TWO_ROW_BOTTOM, panel.homepage, ::onReaderPageToolsAction, ::dismissBrowserOverlay)
        is BrowserOverlayState.TextTranslation -> key(panel.nonce) {
            TextTranslationOverlay(visible, panel.initialText, bottom, rounded, ::dismissBrowserOverlay)
        }
    }
}

@Composable
private fun BrowserDialogs(controller: BrowserController) = with(controller) {
    if (showReadAloudDialog) ViaReadAloudDialog(::dismissReadAloudDialog)
    if (showCompactBookmarks) ViaCompactBookmarksDialog(onSelectUrl = ::onCompactBookmarkSelected,
        onOpenManager = ::onCompactBookmarkManage, onDismiss = ::dismissCompactBookmarks)
    bookmarkEditRequest?.let {
        ViaBookmarkEditDialog(it.bookmarkId, it.initialUrl, it.initialTitle, ::dismissBookmarkEdit) { onBookmarkSaved() }
    }
    favoriteEditorRequest?.let {
        FavoriteEditorDialog(it.url, it.title, onDismiss = ::dismissFavoriteEditor) { onFavoriteSaved() }
    }
    pageScriptsRequest?.let { PageScriptsDialog(it.url, it.menusJson, ::onExecutePageScript, ::dismissPageScripts) }
    if (httpAuthRequest != null) ViaHttpAuthDialog(::dismissHttpAuth, ::submitHttpAuth)
}

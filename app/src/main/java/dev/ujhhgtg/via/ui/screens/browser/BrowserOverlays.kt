package dev.ujhhgtg.via.ui.screens.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.webkit.URLUtil
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.ujhhgtg.via.ui.components.ViaWindow
import kotlin.math.hypot
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.zIndex
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.github.promeg.pinyinhelper.Pinyin
import dev.ujhhgtg.via.R
import androidx.compose.ui.layout.onGloballyPositioned
import dev.ujhhgtg.via.browser.DocumentPolicy
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.browser.script.ScriptStore
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.FavoritesRepository
import dev.ujhhgtg.via.data.SiteConfigurationRepository
import dev.ujhhgtg.via.home.HomeIcons
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.reader.ReaderState
import dev.ujhhgtg.via.search.UrlInputText
import dev.ujhhgtg.via.data.settings.BookmarkOrder
import dev.ujhhgtg.via.data.settings.BrowserMenuItem
import dev.ujhhgtg.via.data.settings.ScreenOrientation
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.ui.BrowserMenu
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaBrowserOverlay
import dev.ujhhgtg.via.ui.components.ViaDialogHeader
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaDialogSurface
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaSettingsEmptyState
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlinx.coroutines.launch

@Composable
private fun browserPanelWidthPx(toolbarMode: ToolbarLayoutMode): Int {
    val view = LocalView.current
    val config = LocalConfiguration.current
    val resources = LocalResources.current
    val density = LocalDensity.current
    val metrics = resources.displayMetrics
    val shortSidePx = min(view.width, view.height).takeIf { it > 0 }
        ?: min(metrics.widthPixels, metrics.heightPixels)
    val screenSize = config.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
    val tablet = (screenSize == Configuration.SCREENLAYOUT_SIZE_LARGE || screenSize == Configuration.SCREENLAYOUT_SIZE_XLARGE) &&
        hypot(metrics.widthPixels / metrics.xdpi, metrics.heightPixels / metrics.ydpi) >= 7f
    return if (tablet && toolbarMode != ToolbarLayoutMode.TRADITIONAL) {
        with(density) { min(shortSidePx - 96.dp.roundToPx(), 384.dp.roundToPx()) }
    } else {
        shortSidePx
    }
}

@Composable
private fun browserPanelWidthDp(toolbarMode: ToolbarLayoutMode) =
    with(LocalDensity.current) { browserPanelWidthPx(toolbarMode).toDp() }

// --- Browser Menu Sheet ---

data class BrowserMenuRuntimeState(
    val incognito: Boolean = false,
    val fullscreen: Boolean = false,
    val gameMode: Boolean = false,
    val readerState: ReaderState = ReaderState.UNAVAILABLE,
)

enum class TabMenuAction {
    CLOSE_OTHER,
    CLOSE_RIGHT,
    CLOSE_LEFT,
    CLOSE_ALL,
    COPY_URL,
    DUPLICATE,
}

private data class BrowserMenuItemModel(
    val item: BrowserMenuItem,
    val icon: Int,
    val title: String,
    val enabled: Boolean = true,
    val active: Boolean = false,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViaBrowserMenuSheet(
    url: String,
    runtimeState: BrowserMenuRuntimeState,
    toolbarMode: ToolbarLayoutMode,
    onAction: (item: BrowserMenuItem, longPress: Boolean, active: Boolean) -> Unit,
    onExit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val config = LocalConfiguration.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }

    val fromBottom = toolbarMode != ToolbarLayoutMode.SIMPLE_TOP
    val bounce = remember { Animatable(0f) }
    val items = remember(url, runtimeState, config) {
        val displayed = preferences.displayedMenus ?: BrowserMenu.defaults
        val file = url.startsWith("file://", true)
        val network = URLUtil.isNetworkUrl(url)
        val generated = UrlInputText.isInternalDocument(url, context.filesDir.path)

        val db = BrowserDatabase.shared(context)
        val dbState = Triple(
            BookmarkRepository(db).findByUrl(url) != null,
            FavoritesRepository(db).findByUrl(url) != null,
            DocumentPolicy.authority(url).takeIf(String::isNotEmpty)?.let { SiteConfigurationRepository(db).get(it)?.isEnabled } == true,
        )
        val hasScripts = network && preferences.scriptsEnabled &&
            ScriptStore(context).use { s -> s.list().any { it.id >= 0 && it.appliesTo(url) } }

        val seen = HashSet<BrowserMenuItem>()
        displayed.mapNotNull { menuItem ->
            if (!seen.add(menuItem)) return@mapNotNull null
            val entry = BrowserMenu.entries[menuItem] ?: return@mapNotNull null
            var title = resources.getString(entry.titleRes)
            var enabled = true
            var active = false
            when (menuItem) {
                BrowserMenuItem.NIGHT_MODE -> active = preferences.isNightMode
                BrowserMenuItem.INCOGNITO -> active = runtimeState.incognito
                BrowserMenuItem.ADD_BOOKMARK -> {
                    active = dbState.first
                    title = resources.getString(if (active) R.string.bookmark_added else R.string.action_add_bookmark)
                }
                BrowserMenuItem.ADD_FAVORITE -> {
                    active = dbState.second
                    title = resources.getString(if (active) R.string.favorite_added else R.string.action_add_favorite)
                }
                BrowserMenuItem.SITE_SETTINGS -> active = dbState.third
                BrowserMenuItem.DESKTOP_MODE -> active = preferences.webFlags and WebFlags.DESKTOP_MODE != 0L
                BrowserMenuItem.SAVE_PAGE -> enabled = !file
                BrowserMenuItem.TRANSLATE -> enabled = network
                BrowserMenuItem.VIEW_SOURCE -> enabled = network || file
                BrowserMenuItem.FULLSCREEN -> active = runtimeState.fullscreen
                BrowserMenuItem.IMAGES -> {
                    val wifi = preferences.webFlags and WebFlags.IMAGES_WIFI_ONLY != 0L
                    val imgs = preferences.webFlags and WebFlags.IMAGES != 0L
                    active = wifi || !imgs
                    title = resources.getString(if (wifi) R.string.image_auto else if (!imgs) R.string.image_off else R.string.image_on)
                }
                BrowserMenuItem.USER_AGENT -> active = preferences.userAgentChoice != UserAgentId.DEFAULT
                BrowserMenuItem.SCRIPTS -> active = hasScripts
                BrowserMenuItem.TEXT_SIZE -> {
                    active = preferences.textSize != 100
                    enabled = !file
                }
                BrowserMenuItem.ORIENTATION -> {
                    enabled = Build.VERSION.SDK_INT < 36 || config.smallestScreenWidthDp < 600
                    val orientation = if (enabled) preferences.screenOrientation else ScreenOrientation.SYSTEM
                    active = orientation != ScreenOrientation.SYSTEM
                    title = resources.getString(
                        when (orientation) {
                            ScreenOrientation.PORTRAIT -> R.string.orientation_portrait
                            ScreenOrientation.LANDSCAPE -> R.string.orientation_landscape
                            ScreenOrientation.SYSTEM, ScreenOrientation.AUTO -> R.string.orientation
                        },
                    )
                }
                BrowserMenuItem.BLOCK_ADS -> active = preferences.adBlocking
                BrowserMenuItem.MARK -> enabled = preferences.adBlocking && preferences.javascriptEnabled() && network
                BrowserMenuItem.FREE_COPY -> enabled = network || file && !generated
                BrowserMenuItem.PRINT,
                BrowserMenuItem.READ_ALOUD,
                BrowserMenuItem.READER_MODE,
                BrowserMenuItem.OPEN_WITH,
                BrowserMenuItem.GAME_MODE -> {
                    enabled = !generated
                    if (menuItem == BrowserMenuItem.GAME_MODE) active = runtimeState.gameMode
                    if (menuItem == BrowserMenuItem.READER_MODE) active = runtimeState.readerState.isActive
                }
                else -> Unit
            }
            BrowserMenuItemModel(menuItem, entry.icon, title, enabled, active)
        }
    }

    val rowCount = if (items.size > 5) 2 else 1
    val pageSize = rowCount * 5
    val pageCount = ceil(items.size.toDouble() / pageSize).toInt().coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = 0) { pageCount }

    @Composable
    fun FooterBar() {
        Row(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.weight(3f))
            ViaIconButton(
                iconRes = R.drawable.power,
                contentDescription = stringResource(R.string.exit),
                size = null,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = {
                    onDismiss()
                    onExit()
                },
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                ViaSkinIcon(
                    R.drawable.menu_next,
                    stringResource(android.R.string.cancel),
                    tint = ViaTheme.colors.subtle,
                    modifier = Modifier.size(22.dp).rotate(if (fromBottom) 0f else 180f),
                )
            }
        }
    }

    @Composable
    fun PageIndicator() {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                top = if (fromBottom) 2.dp else 4.dp,
                bottom = if (fromBottom) 4.dp else 2.dp,
            ).height(4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pageCount > 1) repeat(pageCount) { i ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 2.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (i == pagerState.currentPage) ViaTheme.colors.disabledText else ViaTheme.colors.controlStroke),
                )
            }
        }
    }

    @Composable
    fun MenuGrid() {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) { page ->
            Column(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                repeat(rowCount) { row ->
                    Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        repeat(5) { col ->
                            val item = items.getOrNull(page * pageSize + row * 5 + col)
                            if (item == null) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                                        .combinedClickable(
                                            enabled = item.enabled,
                                            onClick = {
                                                if (item.item == BrowserMenuItem.TOOLS) {
                                                    if (pageCount <= 1) return@combinedClickable
                                                    val next = (pagerState.currentPage + 1) % pageCount
                                                    scope.launch {
                                                        pagerState.scrollToPage(next)
                                                        val offset = if (fromBottom) 10f else -10f
                                                        bounce.animateTo(offset, tween(140, easing = EaseInOutSine))
                                                        bounce.animateTo(0f, tween(140, easing = EaseInOutSine))
                                                    }
                                                } else {
                                                    onDismiss()
                                                    onAction(item.item, false, item.active)
                                                }
                                            },
                                            onLongClick = {
                                                onDismiss()
                                                onAction(item.item, true, item.active)
                                            },
                                        )
                                        .padding(horizontal = 5.dp, vertical = 15.dp)
                                        .alpha(if (item.enabled) 1f else 0.35f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    val description = when (item.item) {
                                        BrowserMenuItem.NIGHT_MODE,
                                        BrowserMenuItem.INCOGNITO,
                                        BrowserMenuItem.DESKTOP_MODE,
                                        BrowserMenuItem.FULLSCREEN,
                                        BrowserMenuItem.SITE_SETTINGS,
                                        BrowserMenuItem.SCRIPTS,
                                        BrowserMenuItem.BLOCK_ADS -> stringResource(
                                            if (item.active) R.string.is_on else R.string.is_off, item.title,
                                        )
                                        BrowserMenuItem.USER_AGENT,
                                        BrowserMenuItem.TEXT_SIZE -> if (item.active) stringResource(R.string.is_set, item.title) else item.title
                                        else -> item.title
                                    }
                                    BrowserMenuLabel(item.icon, item.title, description, item.active)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val widthPx = browserPanelWidthPx(toolbarMode)
    val shape = RoundedCornerShape(ViaDimensions.CornerRadius)
    val bouncePx = with(LocalDensity.current) { bounce.value.dp.toPx() }
    ViaWindow(
        onDismissRequest = onDismiss,
        decorTranslationY = bouncePx,
        menuGravity = if (fromBottom) Gravity.BOTTOM else Gravity.TOP,
        windowWidthPx = widthPx,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(shape),
        ) {
            if (fromBottom) {
                MenuGrid()
                PageIndicator()
                FooterBar()
            } else {
                FooterBar()
                PageIndicator()
                MenuGrid()
            }
        }
    }
}

@Composable
internal fun BrowserMenuLabel(icon: Int, title: String, description: String = title, active: Boolean = false) {
    val colors = ViaTheme.colors
    ViaSkinIcon(icon, null, tint = if (active) colors.accent else colors.subtle, modifier = Modifier.size(24.dp))
    Spacer(Modifier.height(2.dp))
    // The original two-line label centers a single line vertically in the same slot.
    Box(Modifier.height(with(LocalDensity.current) { 27.sp.toDp() }), contentAlignment = Alignment.Center) {
        BasicText(
            text = title,
            modifier = Modifier.clearAndSetSemantics { contentDescription = description },
            style = ViaTheme.typography.menuLabel.copy(
                color = if (active) colors.accent else colors.primaryText,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// --- Vertical Tab Sheet Overlay ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ViaTabSheetOverlay(
    visible: Boolean,
    toolbarMode: ToolbarLayoutMode,
    tabs: List<TabSnapshot>,
    selectedIndex: Int,
    fromBottom: Boolean,
    allCornersRounded: Boolean,
    onSelect: (Int) -> Unit,
    onDismissTab: (Int) -> Unit,
    onNewTab: () -> Unit,
    onNewTabLongClick: () -> Unit,
    onDuplicate: (Int) -> Unit,
    onMenuAction: (position: Int, action: TabMenuAction) -> Unit,
    onMove: (Int, Int) -> Boolean,
    onCloseOverlay: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val sheetWidth = browserPanelWidthDp(toolbarMode)
    val listState = rememberLazyListState()
    var rowMenuTarget by remember { mutableStateOf<Triple<Int, TabSnapshot, IntOffset>?>(null) }

    LaunchedEffect(visible) {
        if (visible && selectedIndex in tabs.indices) {
            runCatching { listState.scrollToItem(selectedIndex) }
        }
    }

    fun displayTitle(tab: TabSnapshot): String {
        val raw = tab.title
        val clean = if ((raw.length == 6 && raw == "网页无法打开") || (raw.length == 21 && raw == "Webpage not available")) {
            UrlResolver.host(tab.url).orEmpty()
        } else raw
        return clean.ifEmpty { tab.url }.ifEmpty { resources.getString(R.string.untitled) }
    }

    val rowHeightPx = with(density) { 48.dp.toPx() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val targetHeight = minOf((maxHeight - 80.dp).coerceAtLeast(0.dp), 48.dp * tabs.size)
        val listHeight by animateDpAsState(targetHeight, tween(175, delayMillis = 175, easing = LinearEasing), label = "tabListHeight")
        ViaBrowserOverlay(
            visible = visible,
            onDismiss = onCloseOverlay,
            alignment = if (fromBottom) Alignment.BottomEnd else Alignment.TopEnd,
            fromBottom = fromBottom,
            allCornersRounded = allCornersRounded,
        ) {
            Column(
                modifier = Modifier
                    .width(sheetWidth)
                    .padding(vertical = 8.dp),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(listHeight),
                    verticalArrangement = if (fromBottom) Arrangement.Bottom else Arrangement.Top,
                ) {
                    itemsIndexed(tabs, key = { _, t -> t.id }) { index, tab ->
                        val isSelected = index == selectedIndex
                        val title = displayTitle(tab)
                        var anchor by remember { mutableStateOf(IntOffset.Zero) }
                        var swipeX by remember(tab.id) { mutableFloatStateOf(0f) }
                        val drag = remember { TabDrag() }
                        val animation = if (drag.active) Modifier else Modifier.animateItem(
                            fadeInSpec = tween(100), placementSpec = tween(250), fadeOutSpec = tween(100),
                        )
                        var swiping by remember { mutableStateOf(false) }
                        val swipeOffset by animateFloatAsState(swipeX, tween(if (swiping) 0 else 250), label = "tabSwipe")

                        Row(
                            modifier = animation.zIndex(if (drag.active) 1f else 0f)
                                .graphicsLayer { translationY = drag.offset; translationX = swipeOffset }
                                .background(if (drag.active) ViaTheme.colors.highlight else Color.Transparent)
                                .fillMaxWidth()
                                .height(48.dp)
                                .onGloballyPositioned { anchor = it.popupAnchor() }
                                .pointerInput(tab.id, index) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { swiping = true },
                                        onDragEnd = {
                                            swiping = false
                                            if (abs(swipeX) >= size.width / 2f) onDismissTab(index)
                                            swipeX = 0f
                                        },
                                        onDragCancel = { swiping = false; swipeX = 0f },
                                        onHorizontalDrag = { change, delta ->
                                            change.consume()
                                            swipeX += delta
                                        },
                                    )
                                }
                                .combinedClickable(
                                    onClick = { onSelect(index) },
                                    onLongClick = { rowMenuTarget = Triple(index, tab, anchor) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val bmp = tabFavicon(tab)
                            Box(
                                modifier = Modifier.size(48.dp).then(drag.handle(index, tabs.size, rowHeightPx, false, onMove)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bmp != null) {
                                    Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(22.dp))
                                } else {
                                    ViaSkinIcon(R.drawable.globe, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                                }
                            }
                            BasicText(
                                text = title,
                                style = ViaTheme.typography.rowTitle.copy(
                                    color = if (isSelected) ViaTheme.colors.accent else ViaTheme.colors.primaryText,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            ViaIconButton(
                                iconRes = R.drawable.close,
                                contentDescription = stringResource(R.string.close_tab_description, title),
                                iconSize = 20.dp,
                                onClick = { onDismissTab(index) },
                            )
                        }
                    }
                }

                ViaIconButton(
                    iconRes = R.drawable.plus,
                    contentDescription = stringResource(R.string.action_new_tab),
                    size = null,
                    shape = RectangleShape,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    onClick = onNewTab,
                    onLongClick = onNewTabLongClick,
                )
            }
        }

    }

    rowMenuTarget?.let { (position, tab, anchor) ->
        val count = tabs.size
        val url = tab.url
        val opts = buildList {
            if (count > 1) {
                add(TabMenuAction.CLOSE_ALL to ViaDialogItem(TabMenuAction.CLOSE_ALL.ordinal, stringResource(R.string.action_close_all_tabs)))
                add(TabMenuAction.CLOSE_OTHER to ViaDialogItem(TabMenuAction.CLOSE_OTHER.ordinal, stringResource(R.string.action_close_other_tabs)))
            }
            if (position != 0 && position != count - 1) {
                add(TabMenuAction.CLOSE_LEFT to ViaDialogItem(TabMenuAction.CLOSE_LEFT.ordinal, stringResource(R.string.action_close_tabs_to_the_top)))
                add(TabMenuAction.CLOSE_RIGHT to ViaDialogItem(TabMenuAction.CLOSE_RIGHT.ordinal, stringResource(R.string.action_close_tabs_to_the_bottom)))
            }
            if (UrlResolver.isHttpUrl(url)) {
                add(TabMenuAction.DUPLICATE to ViaDialogItem(TabMenuAction.DUPLICATE.ordinal, stringResource(R.string.duplicate_tab)))
            }
            if (!UrlResolver.isLocalPage(url, context.filesDir.path)) {
                add(
                    TabMenuAction.COPY_URL to ViaDialogItem(
                        id = TabMenuAction.COPY_URL.ordinal,
                        text = stringResource(R.string.action_copy),
                        onLongClick = UrlClipboard.decodedCopyAction(context, url, toast = toast),
                    ),
                )
            }
        }
        if (opts.isNotEmpty()) {
            ViaAlertDialog(
                onDismissRequest = { rowMenuTarget = null },
                anchoredAt = anchor,
                items = opts.map { it.second },
                onItemClick = { idx ->
                    when (val action = opts[idx].first) {
                        TabMenuAction.CLOSE_OTHER,
                        TabMenuAction.CLOSE_RIGHT,
                        TabMenuAction.CLOSE_LEFT,
                        TabMenuAction.CLOSE_ALL -> onMenuAction(position, action)
                        TabMenuAction.COPY_URL -> UrlClipboard.copy(context, url, decoded = false, toast = toast)
                        TabMenuAction.DUPLICATE -> onDuplicate(position)
                    }
                },
            )
        }
    }
}

// --- Compact Bookmarks Dialog ---

private data class CompactBookmarkCache(val folder: String, val expires: Long)
private var compactBookmarkCache: CompactBookmarkCache? = null

@Composable
fun ViaCompactBookmarksDialog(
    initialFolder: String = "",
    restoreState: Boolean = true,
    onSelectUrl: (String) -> Unit,
    onOpenManager: (folder: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val repo = remember(context) { BookmarkRepository(BrowserDatabase.shared(context)) }
    val preferences = remember(context) { BrowserPreferences(context) }

    var folderId by remember {
        val cached = if (restoreState) compactBookmarkCache?.takeIf { it.expires >= SystemClock.elapsedRealtime() / 1000L }?.folder else null
        mutableStateOf(cached ?: initialFolder)
    }

    DisposableEffect(Unit) {
        onDispose { compactBookmarkCache = CompactBookmarkCache(folderId, SystemClock.elapsedRealtime() / 1000L + 180L) }
    }

    data class CompactRow(val title: String, val order: Int, val folder: String? = null, val url: String? = null, val parent: Boolean = false)

    fun compareTitles(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return a.length - b.length
        for (i in 0 until minOf(a.length, b.length)) {
            val o = Pinyin.toPinyin(a[i]).uppercase(Locale.ROOT).compareTo(Pinyin.toPinyin(b[i]).uppercase(Locale.ROOT))
            if (o != 0) return o
        }
        return a.length - b.length
    }

    val storedFolder = remember(folderId) { repo.findFolder(folderId) }
    val resolvedFolderId = storedFolder?.id.orEmpty()
    val headerTitle = if (resolvedFolderId.isEmpty()) stringResource(R.string.action_bookmarks)
    else storedFolder?.title?.takeIf(String::isNotBlank) ?: stringResource(R.string.untitled)

    val rows = remember(resolvedFolderId) {
        buildList {
            if (resolvedFolderId.isNotEmpty()) {
                val parentId = repo.findFolder(storedFolder?.parentFolderId.orEmpty())?.id.orEmpty()
                add(CompactRow("..", 0, folder = parentId, parent = true))
            }
            repo.listFolders(resolvedFolderId).forEach { add(CompactRow(it.title.orEmpty(), it.ordering, folder = it.id)) }
            repo.listItems(resolvedFolderId).forEach { add(CompactRow(it.title.orEmpty(), it.ordering, url = it.url)) }
        }.sortedWith { a, b ->
            when {
                a.parent != b.parent -> if (a.parent) -1 else 1
                (a.folder != null) != (b.folder != null) -> if (a.folder != null) -1 else 1
                preferences.bookmarkOrder == BookmarkOrder.NEWEST_FIRST -> b.order - a.order
                preferences.bookmarkOrder == BookmarkOrder.ALPHABETICAL -> compareTitles(a.title, b.title)
                else -> a.order - b.order
            }
        }
    }

    val shortSide = min(config.screenWidthDp, config.screenHeightDp)
    val w = min(shortSide * 4 / 5, 450).dp
    val h = min(shortSide * 4 / 5, 600).dp

    ViaDialogSurface(onDismissRequest = onDismiss, maxWidthDp = w) {
        Column(modifier = Modifier.fillMaxWidth().height(h).padding(top = 6.dp)) {
            ViaDialogHeader(
                title = headerTitle,
                maxLines = 1,
                contentPadding = PaddingValues(start = 16.dp, end = 2.dp),
                modifier = Modifier.height(48.dp),
                trailing = {
                    ViaIconButton(
                        iconRes = R.drawable.open_in_new,
                        contentDescription = stringResource(R.string.operation_openbookmark),
                        iconSize = 20.dp,
                        shape = CircleShape,
                        onClick = {
                            onDismiss()
                            onOpenManager(resolvedFolderId)
                        },
                    )
                },
            )
            if (rows.isEmpty()) {
                ViaSettingsEmptyState()
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(rows) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (row.folder != null) folderId = row.folder
                                    else if (row.url != null) {
                                        onDismiss()
                                        onSelectUrl(row.url)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val bmp = if (row.folder == null && row.url != null) {
                                remember(row.url) { HomeIcons.file(context, row.url)?.let { BitmapFactory.decodeFile(it.path) } }
                            } else null
                            if (bmp != null) {
                                Image(bitmap = bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.size(20.dp))
                            } else {
                                ViaSkinIcon(
                                    resId = if (row.folder != null) R.drawable.folder else R.drawable.star,
                                    contentDescription = null,
                                    tint = ViaTheme.colors.subtle,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            ViaText(
                                text = if (row.title.length > 256) row.title.substring(0, 256) + "..." else row.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- Find In Page Overlay ---

private var findCachedQuery = ""
private var findCacheExpiry = 0L

@Composable
fun ViaFindInPageOverlay(
    visible: Boolean,
    toolbarMode: ToolbarLayoutMode,
    initialText: String?,
    activeMatch: Int,
    totalMatches: Int,
    fromBottom: Boolean,
    allCornersRounded: Boolean,
    onQueryChange: (String) -> Unit,
    onFindNext: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    var query by remember {
        mutableStateOf(initialText?.takeIf(String::isNotEmpty)
            ?: findCachedQuery.takeIf { SystemClock.elapsedRealtime() < findCacheExpiry }.orEmpty())
    }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    fun close() {
        keyboard?.hide()
        onClose()
    }

    LaunchedEffect(visible) {
        if (visible) {
            if (query.isNotEmpty()) onQueryChange(query)
        } else {
            findCachedQuery = query
            findCacheExpiry = SystemClock.elapsedRealtime() + 180_000L
            onQueryChange("")
        }
    }

    ViaBrowserOverlay(
        visible = visible,
        onDismiss = ::close,
        modifier = Modifier.clipToBounds(),
        alignment = if (fromBottom) Alignment.BottomEnd else Alignment.TopEnd,
        fromBottom = fromBottom,
        allCornersRounded = allCornersRounded,
        scrimEnabled = false,
    ) {
        LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
        Row(
            modifier = Modifier
                .width(browserPanelWidthDp(toolbarMode))
                .height(48.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ViaTextField(
                value = query,
                onValueChange = {
                    query = it
                    onQueryChange(it)
                },
                hint = stringResource(R.string.action_find),
                singleLine = true,
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
                horizontalPadding = 4.dp,
            )
            if (query.isNotEmpty() && activeMatch >= 0) {
                BasicText(
                    text = "${if (totalMatches > 0) activeMatch + 1 else activeMatch}/$totalMatches",
                    style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                Spacer(Modifier.width(8.dp))
            }
            ViaIconButton(R.drawable.menu_previous, stringResource(R.string.find_pre), { onFindNext(false) }, iconKey = "ic_prev")
            ViaIconButton(R.drawable.menu_next, stringResource(R.string.find_next), { onFindNext(true) }, iconKey = "ic_next")
            ViaIconButton(R.drawable.close, stringResource(android.R.string.cancel), ::close, iconKey = "ic_close")
        }
    }
}

// --- HTTP Auth Dialog ---

@Composable
fun ViaHttpAuthDialog(
    onDismiss: () -> Unit,
    onSubmit: (username: String, password: String) -> Unit,
) {
    ViaInputDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.title_sign_in),
        fields = listOf(
            ViaInputFieldSpec(hint = stringResource(R.string.hint_username)),
            ViaInputFieldSpec(hint = stringResource(R.string.hint_password), isPassword = true),
        ),
        positiveText = stringResource(android.R.string.ok),
        negativeText = stringResource(android.R.string.cancel),
        dismissOnClickOutside = false,
        onActionDismiss = {},
        onNegativeClick = onDismiss,
        onConfirm = { values ->
            onSubmit(values.getOrElse(0) { "" }.trim(), values.getOrElse(1) { "" }.trim())
        },
    )
}

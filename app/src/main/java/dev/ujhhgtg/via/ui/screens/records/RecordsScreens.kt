package dev.ujhhgtg.via.ui.screens.records

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.ujhhgtg.via.BrowserFileProvider
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BookmarkFolder
import dev.ujhhgtg.via.data.BookmarkItem
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.Favorite
import dev.ujhhgtg.via.data.FavoritesRepository
import dev.ujhhgtg.via.data.HistoryEntry
import dev.ujhhgtg.via.data.HistoryRepository
import dev.ujhhgtg.via.data.SessionRepository
import dev.ujhhgtg.via.data.SessionTab
import dev.ujhhgtg.via.data.historyDeletionPeriods
import dev.ujhhgtg.via.data.settings.BookmarkOrder
import dev.ujhhgtg.via.data.settings.BookmarkViewMode
import dev.ujhhgtg.via.home.HomeIcons
import dev.ujhhgtg.via.records.bookmarkFolderTree
import dev.ujhhgtg.via.records.nextBookmarkFolderOrder
import dev.ujhhgtg.via.records.normalizeBookmarkTitle
import dev.ujhhgtg.via.records.recordDisplayUrl
import dev.ujhhgtg.via.records.saveEditedBookmark
import dev.ujhhgtg.via.tools.SavedPageTools
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaCheckBoxRow
import dev.ujhhgtg.via.ui.components.ViaCheckbox
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaFastScrollBar
import dev.ujhhgtg.via.ui.components.ViaSettingsBackground
import dev.ujhhgtg.via.ui.components.ViaSettingsEmptyState
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSystemBarIcons
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.navigation.LocalNavResultStore
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.NavResultKey
import dev.ujhhgtg.via.ui.navigation.ViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.io.File
import java.text.Collator
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.produceState
import kotlin.math.abs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// --- Shared Records UI Building Blocks ---

@Composable
internal fun ViaRecordsSearchPill(
    query: String,
    hint: String,
    onQueryChange: (String) -> Unit,
    listState: LazyListState,
    bottomMargin: Dp = 10.dp,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val state = rememberTextFieldState(initialText = query)
    val latestQuery by rememberUpdatedState(query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)
    LaunchedEffect(query) {
        if (state.text.toString() != query) state.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { current ->
            if (current != latestQuery) latestOnQueryChange(current)
        }
    }
    LaunchedEffect(listState, focused) {
        if (focused) {
            snapshotFlow { listState.isScrollInProgress }.first { it }
            focus.clearFocus()
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = bottomMargin)
            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
            .background(ViaTheme.colors.pillBackground)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (state.text.isEmpty()) {
                BasicText(
                    text = hint,
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.disabledText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                state = state,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { focus.clearFocus() },
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                cursorBrush = SolidColor(ViaTheme.colors.accent),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            )
        }
        if (state.text.isNotEmpty()) {
            Spacer(modifier = Modifier.width(12.dp))
            ViaSkinIcon(
                resId = R.drawable.close,
                contentDescription = stringResource(R.string.desc_clear_text),
                tint = ViaTheme.colors.subtle,
                modifier = Modifier
                    .size(18.dp)
                    .clickable {
                        state.clearText()
                        onQueryChange("")
                    },
            )
        }
    }
}

internal data class RecordsBottomAction(
    val title: String,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val onClick: (IntRect) -> Unit,
)

@Composable
internal fun ViaRecordsActionBar(
    left: List<RecordsBottomAction>,
    right: List<RecordsBottomAction>,
    bottomPadding: PaddingValues,
) {
    val strokeColor = ViaTheme.colors.controlStroke
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawRect(color = strokeColor, topLeft = Offset.Zero, size = Size(size.width, 2f))
            }
            .padding(bottomPadding)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        left.forEach { action -> RecordsActionButton(action) }
        Spacer(modifier = Modifier.weight(1f))
        right.forEach { action -> RecordsActionButton(action) }
    }
}

@Composable
private fun RecordsActionButton(action: RecordsBottomAction) {
    var bounds by remember { mutableStateOf(IntRect.Zero) }
    val color = when {
        !action.enabled -> ViaTheme.colors.primaryText.copy(alpha = 128f / 255f)
        action.danger -> ViaTheme.colors.warning
        else -> ViaTheme.colors.primaryText
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .onGloballyPositioned { bounds = it.boundsInWindow().roundToIntRect() }
            .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
            .clickable(enabled = action.enabled) { action.onClick(bounds) }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = action.title,
            style = ViaTheme.typography.rowTitle.copy(color = color),
            maxLines = 1,
        )
    }
}

@Composable
internal fun ViaDateSectionHeader(label: String) {
    Box(
        Modifier.fillMaxWidth().height(32.dp).background(ViaTheme.colors.background)
            .padding(horizontal = 18.dp).padding(top = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(label, style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText, fontSize = 11.sp))
    }
}

@Composable
internal fun formatDateHeader(timestampMillis: Long): String {
    val resources = LocalResources.current
    return remember(timestampMillis, resources) {
        val today = LocalDate.now()
        val day = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        when (day) {
            today -> resources.getString(R.string.today)
            today.minusDays(1) -> resources.getString(R.string.yesterday)
            else -> {
                val pattern = if (day.year == today.year) R.string.same_year_date_format else R.string.default_date_format
                SimpleDateFormat(resources.getString(pattern), Locale.getDefault()).format(Date(timestampMillis))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecordRowItem(
    title: String,
    subtitle: String? = null,
    fallbackIconRes: Int,
    modifier: Modifier = Modifier,
    bookmark: Boolean = false,
    iconSize: Dp = if (bookmark) 22.dp else 20.dp,
    faviconUrl: String? = null,
    tintFallback: Boolean = true,
    multilineTitle: Boolean = false,
    selected: Boolean? = null,
    onClick: () -> Unit,
    onLongClick: ((IntOffset) -> Unit)? = null,
    dragModifier: Modifier? = null,
    highlighted: Boolean = false,
) {
    val context = LocalContext.current
    val favicon by produceState<Bitmap?>(null, faviconUrl) {
        value = faviconUrl?.let { withContext(Dispatchers.IO) { HomeIcons.load(context, it) } }
    }
    var anchor by remember { mutableStateOf(IntOffset.Zero) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { anchor = it.popupAnchor() }
            .then(if (highlighted) Modifier.background(ViaTheme.colors.highlight) else Modifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { action -> { action(anchor) } },
            )
            .then(if (bookmark) Modifier.heightIn(min = 54.dp) else Modifier.padding(vertical = 10.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = favicon
        Box((dragModifier ?: Modifier).size(iconSize, if (bookmark) iconSize else 32.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Image(icon.asImageBitmap(), contentDescription = null, modifier = Modifier.size(iconSize))
            } else {
                ViaSkinIcon(fallbackIconRes, null, Modifier.size(iconSize), if (tintFallback) ViaTheme.colors.subtle else null)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = if (!multilineTitle && title.length > 256) title.take(256) + "..." else title,
                style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                maxLines = if (multilineTitle) Int.MAX_VALUE else 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                BasicText(
                    text = subtitle,
                    style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (dragModifier != null) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp).then(dragModifier).size(48.dp, 54.dp),
                contentAlignment = Alignment.Center,
            ) {
                ViaSkinIcon(
                    resId = R.drawable.drag_handle,
                    contentDescription = stringResource(R.string.hold_and_drag_to_rearrange_items),
                    tint = ViaTheme.colors.subtle,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (selected != null) {
            Box(Modifier.size(20.dp), contentAlignment = if (bookmark) Alignment.Center else Alignment.CenterStart) {
                ViaCheckbox(checked = selected)
            }
        }
    }
}

// --- Records Container (3-tab HorizontalPager) ---

@Composable
fun RecordsScreen(
    initialTab: Int = 0,
    initialFolder: String = "",
    initialQuery: String = "",
    onBack: () -> Unit,
) {
    ViaSystemBarIcons(lightStatus = !ViaTheme.isDark)
    val lists = List(3) { rememberLazyListState() }
    // Pager disposes offscreen pages. Keep selections here without serializing large sets.
    val bookmarks = remember { RecordSelection<String>() }
    val history = remember { RecordSelection<Int>() }
    val savedPages = remember { RecordSelection<String>() }
    val focus = LocalFocusManager.current
    var verticalGesture by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(initialPage = initialTab.coerceIn(0, 2)) { 3 }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pagerState.currentPage) { focus.clearFocus() }
    val tabLabels = listOf(
        stringResource(R.string.action_bookmarks),
        stringResource(R.string.action_history),
        stringResource(R.string.action_saved_pages),
    )

    val topSafe = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    val horizSafe = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    val bottomPadding = WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom).asPaddingValues()
    val strokeColor = ViaTheme.colors.controlStroke

    var backHandlers by remember { mutableStateOf(mapOf<Int, () -> Boolean>()) }

    fun handleBack() {
        focus.clearFocus()
        val handled = backHandlers[pagerState.currentPage]?.invoke() == true
        if (!handled) onBack()
    }

    ViaSettingsBackground(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Toolbar with inline tabs matching RecordsContainerFragment
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(color = strokeColor, topLeft = Offset(0f, size.height - 2f), size = Size(size.width, 2f))
                    }
                    .windowInsetsPadding(topSafe)
                    .windowInsetsPadding(horizSafe)
                    .height(ViaDimensions.ToolbarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViaToolbarIconAction(
                    iconRes = R.drawable.chevron_left,
                    contentDescription = stringResource(R.string.navigation_up),
                    onClick = ::handleBack,
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(bottom = 2.dp)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabLabels.forEachIndexed { idx, label ->
                        val selected = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = label,
                                style = ViaTheme.typography.toolbarTitle.copy(
                                    fontWeight = FontWeight.Normal,
                                    color = if (selected) ViaTheme.colors.primaryText else ViaTheme.colors.disabledText,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !verticalGesture && !lists[pagerState.currentPage].isScrollInProgress,
                modifier = Modifier
                    .pointerInput(pagerState) {
                        // Lock the whole gesture, even at a list boundary or when a down stops a fling.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            verticalGesture = lists[pagerState.currentPage].isScrollInProgress
                            var decided = verticalGesture
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!decided) {
                                    val delta = change.position - down.position
                                    if (delta.getDistance() >= viewConfiguration.touchSlop) {
                                        verticalGesture = abs(delta.y) >= abs(delta.x)
                                        decided = true
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                            verticalGesture = false
                        }
                    }
                    .fillMaxWidth()
                    .weight(1f)
                    .windowInsetsPadding(horizSafe),
            ) { page ->
                when (page) {
                    0 -> RecordsBookmarksTab(
                        selection = bookmarks,
                        initialFolder = initialFolder,
                        initialQuery = if (initialTab == 0) initialQuery else "",
                        bottomPadding = bottomPadding,
                        listState = lists[page],
                        active = page == pagerState.currentPage,
                        registerBack = { handler -> backHandlers = backHandlers + (0 to handler) },
                    )
                    1 -> RecordsHistoryTab(
                        selection = history,
                        initialQuery = if (initialTab == 1) initialQuery else "",
                        bottomPadding = bottomPadding,
                        listState = lists[page],
                        active = page == pagerState.currentPage,
                        registerBack = { handler -> backHandlers = backHandlers + (1 to handler) },
                    )
                    else -> RecordsSavedPagesTab(
                        selection = savedPages,
                        initialQuery = if (initialTab == 2) initialQuery else "",
                        bottomPadding = bottomPadding,
                        listState = lists[page],
                        active = page == pagerState.currentPage,
                        registerBack = { handler -> backHandlers = backHandlers + (2 to handler) },
                    )
                }
            }
        }
    }
}

private class RecordSelection<T> {
    var editing by mutableStateOf(false)
    val selected = mutableStateSetOf<T>()
}

// --- Tab 0: Bookmarks ---

private sealed interface BookmarkEntry {
    val dragKey: String?
    data class Parent(val targetFolderId: String) : BookmarkEntry { override val dragKey: String? = null }
    data class Folder(val item: BookmarkFolder, val count: Int) : BookmarkEntry { override val dragKey = "folder:${item.id}" }
    data class Item(val item: BookmarkItem) : BookmarkEntry { override val dragKey = "item:${item.id}" }
}

@Composable
private fun RecordsBookmarksTab(
    selection: RecordSelection<String>,
    initialFolder: String,
    initialQuery: String,
    bottomPadding: PaddingValues,
    listState: LazyListState,
    active: Boolean,
    registerBack: (() -> Boolean) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val database = remember(context) { BrowserDatabase.shared(context) }
    val repo = remember(database) { BookmarkRepository(database) }
    val preferences = remember(context) { BrowserPreferences(context) }
    val settings by preferences.flow.collectAsState()

    var folderId by rememberSaveable { mutableStateOf(initialFolder) }
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var editing by selection::editing
    val selected = selection.selected
    val rows = remember { mutableStateListOf<BookmarkEntry>() }
    var searchHint by remember { mutableStateOf(resources.getString(R.string.search_hint)) }
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }

    var showMoreMenu by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var bookmarkMenuTarget by remember { mutableStateOf<BookmarkItem?>(null) }
    var folderMenuTarget by remember { mutableStateOf<BookmarkFolder?>(null) }
    var deleteFolderTarget by remember { mutableStateOf<BookmarkFolder?>(null) }

    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val count = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { repo.importHtml(it) } ?: 0 }.getOrNull()
                }
                GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                if (count != null) {
                    toast.show(resources.getQuantityString(R.plurals.bookmarks_imported, count, count))
                } else {
                    toast.show(resources.getString(R.string.toast_operation_failed))
                }
            }
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openOutputStream(uri)?.use { repo.exportHtml(it) } != null }.getOrDefault(false)
                }
                toast.show(resources.getString(if (ok) R.string.bookmarks_exported_successfully else R.string.toast_operation_failed))
            }
        }
    }

    LaunchedEffect(folderId, query, settings.bookmarkViewMode, settings.bookmarkOrder) {
        val details = settings.bookmarkViewMode == BookmarkViewMode.DETAILED
        val order = settings.bookmarkOrder
        repo.observeChanges().collectLatest {
            val (loadedHint, loadedRows) = withContext(Dispatchers.IO) {
                val folderRec = repo.findFolder(folderId)
                val hint = if (folderId.isEmpty()) resources.getString(R.string.search_hint)
                else resources.getString(R.string.scoped_search, folderRec?.title.orEmpty())
                val list = mutableListOf<BookmarkEntry>()
                if (folderId.isNotEmpty() && query.isEmpty()) {
                    list += BookmarkEntry.Parent(folderRec?.parentFolderId.orEmpty())
                }
                val counts = if (details) repo.childCounts() else emptyMap()
                val collator = Collator.getInstance()
                val folders = (if (query.isEmpty()) repo.listFolders(folderId) else repo.searchFolders(query, folderId)).let { v ->
                    when (order) {
                        BookmarkOrder.NEWEST_FIRST -> v.sortedByDescending { it.ordering }
                        BookmarkOrder.ALPHABETICAL -> v.sortedWith { a, b -> collator.compare(a.title.orEmpty(), b.title.orEmpty()) }
                        BookmarkOrder.OLDEST_FIRST -> v
                    }
                }
                val items = (if (query.isEmpty()) repo.listItems(folderId) else repo.search(query, folderId)).let { v ->
                    when (order) {
                        BookmarkOrder.NEWEST_FIRST -> v.sortedByDescending { it.ordering }
                        BookmarkOrder.ALPHABETICAL -> v.sortedWith { a, b -> collator.compare(a.title.orEmpty(), b.title.orEmpty()) }
                        BookmarkOrder.OLDEST_FIRST -> v
                    }
                }
                folders.forEach { list += BookmarkEntry.Folder(it, counts[it.id] ?: 0) }
                items.forEach { item -> list += BookmarkEntry.Item(item) }
                hint to list
            }
            searchHint = loadedHint
            rows.clear()
            rows.addAll(loadedRows)
            val keys = loadedRows.mapNotNull { it.dragKey }.toSet()
            selected.retainAll(keys)
            if (keys.isEmpty()) editing = false
        }
    }

    fun finishEdit() {
        editing = false
        selected.clear()
    }

    fun deleteBookmarks(itemIds: List<String> = emptyList(), folderIds: List<String> = emptyList()) {
        applicationIoScope.launch {
            val backup = repo.deleteWithBackup(itemIds = itemIds, folderIds = folderIds)
            if (backup.isEmpty) return@launch
            GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
            val msg = when {
                folderIds.isEmpty() && itemIds.size == 1 -> resources.getString(R.string.bookmark_deleted)
                itemIds.isEmpty() && folderIds.size == 1 -> resources.getString(R.string.bookmark_folder_deleted)
                folderIds.isEmpty() -> resources.getQuantityString(R.plurals.bookmarks_deleted, backup.items.size, backup.items.size)
                else -> {
                    val count = itemIds.size + folderIds.size
                    resources.getQuantityString(R.plurals.items_deleted, count, count)
                }
            }
            withContext(Dispatchers.Main) {
                toast.show(
                    text = msg,
                    actionText = resources.getString(R.string.undo),
                    action = {
                        applicationIoScope.launch {
                            if (repo.restore(backup) > 0) {
                                GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                            }
                        }
                    },
                )
            }
        }
    }

    fun enterFolder(id: String) {
        listState.requestScrollToItem(0)
        folderId = id
        query = ""
        finishEdit()
    }

    fun persistOrder() {
        var fIds = rows.mapNotNull { (it as? BookmarkEntry.Folder)?.item?.id }
        var iIds = rows.mapNotNull { (it as? BookmarkEntry.Item)?.item?.id }
        if (preferences.bookmarkOrder == BookmarkOrder.NEWEST_FIRST) {
            fIds = fIds.reversed()
            iIds = iIds.reversed()
        }
        repo.reorderFolders(fIds)
        repo.reorderItems(iIds)
        GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
    }

    val handleBack: () -> Boolean = {
        when {
            editing -> { finishEdit(); true }
            query.isNotEmpty() -> { query = ""; true }
            folderId.isNotEmpty() -> { enterFolder(repo.findFolder(folderId)?.parentFolderId.orEmpty()); true }
            else -> false
        }
    }
    LaunchedEffect(editing, query, folderId) { registerBack(handleBack) }
    BackHandler(enabled = active && (editing || query.isNotEmpty() || folderId.isNotEmpty())) { handleBack() }

    val selectableKeys = rows.mapNotNull { it.dragKey }
    val details = settings.bookmarkViewMode == BookmarkViewMode.DETAILED
    val canDrag = editing && query.isEmpty() && settings.bookmarkOrder != BookmarkOrder.ALPHABETICAL
    val rowHeightPx = with(density) { 54.dp.roundToPx().toFloat() }
    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        ViaRecordsSearchPill(
            listState = listState,
            query = query,
            hint = searchHint,
            onQueryChange = {
                query = it
                editing = false
                selected.clear()
            },
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (rows.isEmpty()) {
                ViaSettingsEmptyState()
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(rows, key = { _, e -> e.dragKey ?: "__parent__" }) { index, entry ->
                        val dragMod = if (canDrag && entry.dragKey != null) {
                            Modifier.pointerInput(entry.dragKey) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingIndex = rows.indexOfFirst { it.dragKey == entry.dragKey }
                                        dragAccumY = 0f
                                    },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragAccumY = 0f
                                        persistOrder()
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragAccumY = 0f
                                        persistOrder()
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragAccumY += amount.y
                                        val cur = draggingIndex
                                        if (cur in rows.indices) {
                                            val target = when {
                                                dragAccumY > rowHeightPx * 0.7f && cur < rows.lastIndex -> cur + 1
                                                dragAccumY < -rowHeightPx * 0.7f && cur > 0 -> cur - 1
                                                else -> -1
                                            }
                                            if (target >= 0) {
                                                val fromPrefix = rows[cur].dragKey?.substringBefore(':')
                                                val toPrefix = rows[target].dragKey?.substringBefore(':')
                                                if (fromPrefix != null && fromPrefix == toPrefix) {
                                                    rows.add(target, rows.removeAt(cur))
                                                    draggingIndex = target
                                                    dragAccumY += if (target > cur) -rowHeightPx else rowHeightPx
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                        } else null

                        val dragging = draggingIndex == index
                        val placement = if (dragging) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = dragAccumY }
                        } else {
                            Modifier.animateItem(tween(120), tween(250), tween(120))
                        }
                        when (entry) {
                            is BookmarkEntry.Parent -> RecordRowItem(
                                modifier = placement,
                                bookmark = true,
                                title = "..",
                                fallbackIconRes = R.drawable.folder,
                                onClick = { enterFolder(entry.targetFolderId) },
                            )
                            is BookmarkEntry.Folder -> {
                                val key = entry.dragKey
                                RecordRowItem(
                                    modifier = placement,
                                    bookmark = true,
                                    title = entry.item.title.orEmpty(),
                                    subtitle = if (details) pluralStringResource(R.plurals.items, entry.count, entry.count) else null,
                                    fallbackIconRes = R.drawable.folder,
                                    selected = if (editing) key in selected else null,
                                    dragModifier = dragMod,
                                    highlighted = draggingIndex == index,
                                    onClick = {
                                        if (editing) {
                                            if (key in selected) selected.remove(key) else selected.add(key)
                                        } else enterFolder(entry.item.id)
                                    },
                                    onLongClick = { anchor ->
                                        menuAnchor = anchor
                                        if (editing) {
                                            if (key in selected) selected.remove(key) else selected.add(key)
                                        } else folderMenuTarget = entry.item
                                    },
                                )
                            }
                            is BookmarkEntry.Item -> {
                                val key = entry.dragKey
                                RecordRowItem(
                                    modifier = placement,
                                    bookmark = true,
                                    title = entry.item.title.orEmpty().ifEmpty { entry.item.url },
                                    subtitle = if (details) recordDisplayUrl(entry.item.url) else null,
                                    fallbackIconRes = R.drawable.star,
                                    faviconUrl = entry.item.url,
                                    selected = if (editing) key in selected else null,
                                    dragModifier = dragMod,
                                    highlighted = draggingIndex == index,
                                    onClick = {
                                        if (editing) {
                                            if (key in selected) selected.remove(key) else selected.add(key)
                                        } else bridge.openUrl(entry.item.url, 0)
                                    },
                                    onLongClick = { anchor ->
                                        menuAnchor = anchor
                                        if (editing) {
                                            if (key in selected) selected.remove(key) else selected.add(key)
                                        } else bookmarkMenuTarget = entry.item
                                    },
                                )
                            }
                        }
                    }
                }
                ViaFastScrollBar(listState = listState)
            }
        }

        if (!editing) {
            ViaRecordsActionBar(
                left = listOf(RecordsBottomAction(stringResource(R.string.more)) { bounds ->
                    menuAnchor = bounds.topLeft
                    showMoreMenu = true
                }),
                right = listOf(RecordsBottomAction(stringResource(R.string.action_edit), enabled = selectableKeys.isNotEmpty()) { editing = true }),
                bottomPadding = bottomPadding,
            )
        } else {
            val allSel = selected.size == selectableKeys.size && selectableKeys.isNotEmpty()
            ViaRecordsActionBar(
                left = listOf(
                    RecordsBottomAction(stringResource(if (allSel) R.string.cancel_all else R.string.select_all)) {
                        if (allSel) selected.clear() else {
                            selected.clear()
                            selected.addAll(selectableKeys)
                        }
                    },
                    RecordsBottomAction(stringResource(R.string.move), enabled = selected.isNotEmpty()) { showMoveFolderDialog = true },
                    RecordsBottomAction(
                        if (selected.isEmpty()) stringResource(R.string.action_delete) else stringResource(R.string.delete_hint, selected.size),
                        enabled = selected.isNotEmpty(),
                        danger = true,
                    ) {
                        val itemIds = selected.filter { it.startsWith("item:") }.map { it.substringAfter(':') }
                        val folderIds = selected.filter { it.startsWith("folder:") }.map { it.substringAfter(':') }
                        finishEdit()
                        deleteBookmarks(itemIds = itemIds, folderIds = folderIds)
                    },
                    RecordsBottomAction(stringResource(R.string.open), enabled = selected.isNotEmpty()) {
                        val urls = selected.flatMap { key ->
                            if (key.startsWith("item:")) listOfNotNull(repo.findItem(key.substringAfter(':'))?.url)
                            else repo.descendantFolderIds(key.substringAfter(':')).flatMap { repo.listItems(it).map(BookmarkItem::url) }
                        }.distinct()
                        urls.forEach { bridge.openUrl(it, 2) }
                        finishEdit()
                    },
                ),
                right = listOf(RecordsBottomAction(stringResource(R.string.done)) { finishEdit() }),
                bottomPadding = bottomPadding,
            )
        }
    }

    if (showMoreMenu) {
        val opts = buildList {
            add(ViaDialogItem(0, stringResource(R.string.action_add_bookmark)))
            add(ViaDialogItem(1, stringResource(R.string.new_folder)))
            add(ViaDialogItem(2, stringResource(R.string.sort_order)))
            add(ViaDialogItem(3, stringResource(if (details) R.string.hide_details else R.string.show_details)))
            if (folderId.isEmpty()) {
                add(ViaDialogItem(4, stringResource(R.string.import_bookmarks)))
                add(ViaDialogItem(5, stringResource(R.string.export_bookmarks)))
            }
        }
        ViaAlertDialog(
            onDismissRequest = { showMoreMenu = false },
            anchoredAt = menuAnchor,
            items = opts,
            onItemClick = { idx ->
                when (opts[idx].id) {
                    0 -> navigator.push(ViaRoute.BookmarkEditor(defaultFolder = folderId))
                    1 -> navigator.push(
                        ViaRoute.BookmarkFolderEditor(
                            parentFolderId = folderId,
                            creationEnabled = false,
                        ),
                    )
                    2 -> showSortDialog = true
                    3 -> preferences.bookmarkViewMode = if (details) BookmarkViewMode.COMPACT else BookmarkViewMode.DETAILED
                    4 -> importFile.launch(arrayOf("text/html"))
                    5 -> exportFile.launch(
                        "Via_${resources.getString(R.string.action_bookmarks)}_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.html",
                    )
                }
            },
        )
    }

    if (showSortDialog) {
        val orderChoices = BookmarkOrder.entries
        ViaAlertDialog(
            onDismissRequest = { showSortDialog = false },
            anchoredAt = menuAnchor,
            singleChoiceItems = listOf(
                stringResource(R.string.sort_by_oldest_first),
                stringResource(R.string.sort_by_newest_first),
                stringResource(R.string.sort_by_alphabetical_order),
            ),
            selectedSingleChoice = orderChoices.indexOf(settings.bookmarkOrder).coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                val order = orderChoices.getOrNull(idx) ?: return@ViaAlertDialog
                if (settings.bookmarkOrder != order) {
                    preferences.bookmarkOrder = order
                    GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                }
            },
        )
    }

    if (showMoveFolderDialog) {
        val excluded = selected.filter { it.startsWith("folder:") }
            .flatMap { repo.descendantFolderIds(it.substringAfter(':')) }.toSet()
        val folders = listOf(BookmarkFolder("", stringResource(R.string.root_folder))) +
            repo.listFolders().filter { it.id !in excluded }
        ViaAlertDialog(
            onDismissRequest = { showMoveFolderDialog = false },
            title = stringResource(R.string.select_folder),
            items = folders.mapIndexed { i, f -> ViaDialogItem(i, f.title.orEmpty()) },
            onItemClick = { idx ->
                val target = folders[idx].id
                var changed = false
                selected.forEach { key ->
                    val moved = if (key.startsWith("folder:")) repo.moveFolder(key.substringAfter(':'), target)
                    else repo.moveItem(key.substringAfter(':'), target)
                    changed = moved || changed
                }
                if (changed) GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                finishEdit()
            },
        )
    }

    bookmarkMenuTarget?.let { item ->
        ViaAlertDialog(
            onDismissRequest = { bookmarkMenuTarget = null },
            anchoredAt = menuAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_open_in_background)),
                ViaDialogItem(1, stringResource(R.string.action_open_in_new)),
                ViaDialogItem(2, stringResource(R.string.action_edit)),
                ViaDialogItem(3, stringResource(R.string.action_add_to_homepage)),
                copyUrlDialogItem(4, stringResource(R.string.action_copy), item.url, bridge),
                ViaDialogItem(5, stringResource(R.string.action_share)),
                ViaDialogItem(6, stringResource(R.string.action_delete)),
            ),
            onItemClick = { idx ->
                when (idx) {
                    0 -> bridge.openUrl(item.url, 2)
                    1 -> bridge.openUrl(item.url, 1)
                    2 -> navigator.push(ViaRoute.BookmarkEditor(item.id, item.folderId, item.title.orEmpty(), item.url))
                    3 -> {
                        FavoritesRepository(database).save(Favorite(url = item.url, title = item.title))
                        toast.show(resources.getString(R.string.added_favorite_hint))
                    }
                    4 -> bridge.copyUrl(item.url, decoded = false)
                    5 -> runCatching {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, item.url),
                                resources.getString(R.string.action_share),
                            ),
                        )
                    }
                    6 -> deleteBookmarks(itemIds = listOf(item.id))
                }
            },
        )
    }

    folderMenuTarget?.let { folder ->
        ViaAlertDialog(
            onDismissRequest = { folderMenuTarget = null },
            anchoredAt = menuAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_open_in_background)),
                ViaDialogItem(1, stringResource(R.string.action_open_in_new)),
                ViaDialogItem(2, stringResource(R.string.action_edit)),
                ViaDialogItem(3, stringResource(R.string.action_add_to_homepage)),
                ViaDialogItem(4, stringResource(R.string.action_delete)),
            ),
            onItemClick = { idx ->
                when (idx) {
                    0, 1 -> repo.descendantFolderIds(folder.id).flatMap { repo.listItems(it) }
                        .forEach { bridge.openUrl(it.url, if (idx == 0) 2 else 1) }
                    2 -> navigator.push(
                        ViaRoute.BookmarkFolderEditor(
                            folder.id,
                            folder.parentFolderId,
                            creationEnabled = true,
                        ),
                    )
                    3 -> {
                        FavoritesRepository(database).save(
                            Favorite(
                                url = "v://bookmarks/?folder=${folder.id}&folderName=${Uri.encode(folder.title.orEmpty())}",
                                title = folder.title,
                            ),
                        )
                        toast.show(resources.getString(R.string.added_favorite_hint))
                    }
                    4 -> deleteFolderTarget = folder
                }
            },
        )
    }

    deleteFolderTarget?.let { folder ->
        ViaAlertDialog(
            onDismissRequest = { deleteFolderTarget = null },
            title = stringResource(R.string.msg_delete_folder),
            message = stringResource(R.string.delete_bookmark_folder_message, folder.title.orEmpty()),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ -> deleteBookmarks(folderIds = listOf(folder.id)) },
        )
    }
}

// --- Tab 1: History ---

@Composable
private fun RecordsHistoryTab(
    selection: RecordSelection<Int>,
    initialQuery: String,
    bottomPadding: PaddingValues,
    listState: LazyListState,
    active: Boolean,
    registerBack: (() -> Boolean) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val history = remember(context) { HistoryRepository(BrowserDatabase.shared(context)) }

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var editing by selection::editing
    val selected = selection.selected
    var entries by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var sections by remember { mutableStateOf<Map<LocalDate, List<HistoryEntry>>?>(null) }

    var actionTarget by remember { mutableStateOf<HistoryEntry?>(null) }
    var rangeChoices by remember { mutableStateOf<List<Pair<Long, String>>?>(null) }

    LaunchedEffect(query) {
        history.observeChanges().collectLatest {
            val (loaded, groups) = withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                val rows = history.search(query)
                rows to rows.groupBy { Instant.ofEpochSecond(it.updatedAt).atZone(zone).toLocalDate() }
            }
            entries = loaded
            sections = groups
            if (selected.isNotEmpty()) selected.retainAll(loaded.mapTo(hashSetOf()) { it.id })
            if (loaded.isEmpty()) editing = false
        }
    }

    fun finishEdit() {
        editing = false
        selected.clear()
    }

    fun showHistoryDeletedToast(backup: List<HistoryEntry>) {
        val msg = if (backup.size == 1) resources.getString(R.string.history_deleted)
        else resources.getQuantityString(R.plurals.history_items_deleted, backup.size, backup.size)
        toast.show(
            text = msg,
            actionText = resources.getString(R.string.undo),
            action = {
                applicationIoScope.launch {
                    if (history.restore(backup) > 0) GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
                }
            },
        )
    }

    fun deleteHistoryEntries(targets: List<HistoryEntry>) {
        val ids = targets.map { it.id }
        if (ids.isEmpty()) return
        applicationIoScope.launch {
            val backup = history.deleteIdsWithBackup(ids)
            if (backup.isEmpty()) return@launch
            GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
            withContext(Dispatchers.Main) { showHistoryDeletedToast(backup) }
        }
    }

    val handleBack: () -> Boolean = {
        when {
            editing -> { finishEdit(); true }
            query.isNotEmpty() -> { query = ""; true }
            else -> false
        }
    }
    LaunchedEffect(editing, query) { registerBack(handleBack) }
    BackHandler(enabled = active && (editing || query.isNotEmpty())) { handleBack() }

    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        ViaRecordsSearchPill(
            listState = listState,
            query = query,
            hint = stringResource(R.string.search_hint),
            onQueryChange = {
                query = it
                editing = false
                selected.clear()
            },
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (entries.isEmpty()) {
                if (sections != null) ViaSettingsEmptyState()
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    sections.orEmpty().forEach { (day, rows) ->
                        stickyHeader(key = day.toEpochDay(), contentType = "date") {
                            ViaDateSectionHeader(formatDateHeader(rows.first().updatedAt * 1000L))
                        }
                        items(rows, key = { it.id }, contentType = { "history" }) { item ->
                            RecordRowItem(
                                title = item.title.orEmpty(),
                                subtitle = recordDisplayUrl(item.url.orEmpty()),
                                fallbackIconRes = R.drawable.clock,
                                faviconUrl = item.url,
                                selected = if (editing) item.id in selected else null,
                                onClick = {
                                    if (editing) {
                                        if (item.id in selected) selected.remove(item.id) else selected.add(item.id)
                                    } else bridge.openUrl(item.url.orEmpty(), 0)
                                },
                                onLongClick = { anchor ->
                                    menuAnchor = anchor
                                    if (editing) {
                                        if (item.id in selected) selected.remove(item.id) else selected.add(item.id)
                                    } else actionTarget = item
                                },
                            )
                        }
                    }
                }
                ViaFastScrollBar(listState = listState)
            }
        }

        if (!editing) {
            ViaRecordsActionBar(
                left = listOf(RecordsBottomAction(stringResource(R.string.tabs)) { navigator.push(ViaRoute.ClosedTabs) }),
                right = listOf(
                    RecordsBottomAction(stringResource(R.string.action_delete_all), enabled = entries.isNotEmpty()) { bounds ->
                        menuAnchor = IntOffset(bounds.right, bounds.center.y)
                        if (query.isNotEmpty()) {
                            deleteHistoryEntries(entries)
                        } else {
                            scope.launch {
                                val periods = withContext(Dispatchers.IO) {
                                    val now = System.currentTimeMillis() / 1000L
                                    historyDeletionPeriods(history.ranges(now), now, TimeZone.getDefault().rawOffset / 1000)
                                }
                                val titles = intArrayOf(R.string.last_hour, R.string.today, R.string.today_and_yesterday, R.string.last_seven_days, R.string.all_time)
                                var prevCount = 0
                                val ranges = periods.mapIndexedNotNull { idx, p ->
                                    if (p.count == 0 || p.count == prevCount) null else {
                                        prevCount = p.count
                                        p.since to resources.getString(R.string.description_with_number, resources.getString(titles[idx]), p.count)
                                    }
                                }.reversed()
                                if (ranges.isNotEmpty()) rangeChoices = ranges
                            }
                        }
                    },
                    RecordsBottomAction(stringResource(R.string.action_edit), enabled = entries.isNotEmpty()) { editing = true },
                ),
                bottomPadding = bottomPadding,
            )
        } else {
            val allSel = selected.size == entries.size && entries.isNotEmpty()
            ViaRecordsActionBar(
                left = listOf(
                    RecordsBottomAction(stringResource(if (allSel) R.string.cancel_all else R.string.select_all)) {
                        if (allSel) selected.clear() else {
                            selected.clear()
                            selected.addAll(entries.map { it.id })
                        }
                    },
                    RecordsBottomAction(
                        if (selected.isEmpty()) stringResource(R.string.action_delete) else stringResource(R.string.delete_hint, selected.size),
                        enabled = selected.isNotEmpty(),
                        danger = true,
                    ) {
                        val targets = entries.filter { it.id in selected }
                        finishEdit()
                        deleteHistoryEntries(targets)
                    },
                ),
                right = listOf(RecordsBottomAction(stringResource(R.string.done)) { finishEdit() }),
                bottomPadding = bottomPadding,
            )
        }
    }

    actionTarget?.let { item ->
        val url = item.url.orEmpty()
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = menuAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_open_in_background)),
                ViaDialogItem(1, stringResource(R.string.action_open_in_new)),
                ViaDialogItem(2, stringResource(R.string.action_delete)),
                copyUrlDialogItem(3, stringResource(R.string.action_copy), url, bridge),
                ViaDialogItem(4, stringResource(R.string.action_share)),
            ),
            onItemClick = { which ->
                when (which) {
                    0 -> bridge.openUrl(url, 2)
                    1 -> bridge.openUrl(url, 1)
                    2 -> deleteHistoryEntries(listOf(item))
                    3 -> bridge.copyUrl(url, decoded = false)
                    4 -> runCatching {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, item.url),
                                resources.getString(R.string.action_share),
                            ),
                        )
                    }
                }
            },
        )
    }

    rangeChoices?.let { ranges ->
        ViaAlertDialog(
            onDismissRequest = { rangeChoices = null },
            anchoredAt = menuAnchor,
            title = stringResource(R.string.delete_history_from),
            items = ranges.mapIndexed { i, r -> ViaDialogItem(i, r.second) },
            onItemClick = { idx ->
                val since = ranges[idx].first
                applicationIoScope.launch {
                    val backup = history.clearSinceWithBackup(since)
                    if (backup.isEmpty()) return@launch
                    GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
                    withContext(Dispatchers.Main) { showHistoryDeletedToast(backup) }
                }
            },
        )
    }
}

// --- Tab 2: Saved Pages ---

private data class SavedPageRow(val file: File, val modified: Long, val size: String)

@Composable
private fun RecordsSavedPagesTab(
    selection: RecordSelection<String>,
    initialQuery: String,
    bottomPadding: PaddingValues,
    listState: LazyListState,
    active: Boolean,
    registerBack: (() -> Boolean) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf(initialQuery) }
    var editing by selection::editing
    val selected = selection.selected
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var sections by remember { mutableStateOf<Map<LocalDate, List<SavedPageRow>>?>(null) }
    var pendingExport by rememberSaveable { mutableStateOf<List<File>>(emptyList()) }

    var actionTarget by remember { mutableStateOf<File?>(null) }

    fun mimeOf(file: File) = if (file.extension.equals("pdf", true)) "application/pdf" else "multipart/related"

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (res.resultCode == Activity.RESULT_OK && uri != null) {
            val targets = pendingExport.toList()
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = context.contentResolver.openOutputStream(uri) ?: return@runCatching false
                        out.use { stream ->
                            if (targets.size == 1) targets[0].inputStream().use { it.copyTo(stream) }
                            else ZipOutputStream(stream).use { zip ->
                                val used = mutableSetOf<String>()
                                targets.forEach { file ->
                                    var name = file.name
                                    var suffix = 1
                                    while (!used.add(name)) name = "${file.nameWithoutExtension} (${suffix++}).${file.extension}"
                                    zip.putNextEntry(ZipEntry(name).apply { time = file.lastModified() })
                                    file.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        }
                        true
                    }.getOrDefault(false)
                }
                toast.show(resources.getString(if (ok) R.string.export_successfully else R.string.toast_operation_failed))
            }
        }
    }

    fun chooseExport(targets: List<File>) {
        if (targets.isEmpty()) return
        pendingExport = targets
        val name = if (targets.size == 1) targets[0].name
        else "${resources.getString(R.string.action_saved_pages)}_${SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date())}.zip"
        exportLauncher.launch(
            Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(if (targets.size == 1) mimeOf(targets[0]) else "application/zip")
                .putExtra(Intent.EXTRA_TITLE, name),
        )
    }

    fun openFile(file: File, mode: Int = 0) {
        if (file.extension.equals("pdf", true)) {
            navigator.push(ViaRoute.PdfViewer(Uri.fromFile(file).toString(), file.name))
        } else {
            bridge.openUrl(Uri.fromFile(file).toString(), mode)
        }
    }

    fun externalOpen(file: File, share: Boolean) {
        val uri = BrowserFileProvider.uri(context, file)
        val intent = if (share) Intent(Intent.ACTION_SEND).setType(mimeOf(file)).putExtra(Intent.EXTRA_STREAM, uri)
        else Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(file))
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newRawUri(file.name, uri)
        runCatching {
            context.startActivity(Intent.createChooser(intent, resources.getString(if (share) R.string.action_share else R.string.open_with)))
        }.onFailure { toast.show(resources.getString(R.string.toast_operation_failed)) }
    }

    fun fileSize(bytes: Long): String {
        val (div, unit) = when {
            bytes >= 858993459.2 -> 1073741824.0 to "GB"
            bytes >= 838860.8 -> 1048576.0 to "MB"
            bytes >= 819.2 -> 1024.0 to "KB"
            else -> 1.0 to "B"
        }
        return String.format(Locale.ROOT, "%.1f %s", bytes / div, unit)
    }

    LaunchedEffect(query) {
        SavedPageTools.changes.collectLatest {
            val (loaded, groups) = withContext(Dispatchers.IO) {
                val zone = ZoneId.systemDefault()
                val matched = SavedPageTools.list(context).filter {
                    (it.extension.equals("mht", true) || it.extension.equals("pdf", true)) &&
                        it.nameWithoutExtension.contains(query, true)
                }
                matched to matched.map { SavedPageRow(it, it.lastModified(), fileSize(it.length())) }
                    .groupBy { Instant.ofEpochMilli(it.modified).atZone(zone).toLocalDate() }
            }
            files = loaded
            sections = groups
            selected.retainAll(loaded.map { it.path }.toSet())
            if (loaded.isEmpty()) editing = false
        }
    }

    fun finishEdit() {
        editing = false
        selected.clear()
    }

    fun deleteSavedPages(targets: List<File>) {
        if (targets.isEmpty()) return
        applicationIoScope.launch {
            val deletion = SavedPageTools.stageDelete(targets)
            if (deletion.isEmpty) return@launch
            val msg = if (deletion.size == 1) resources.getString(R.string.saved_page_deleted)
            else resources.getQuantityString(R.plurals.saved_pages_deleted, deletion.size, deletion.size)
            withContext(Dispatchers.Main) {
                toast.show(
                    text = msg,
                    actionText = resources.getString(R.string.undo),
                    onCancel = { applicationIoScope.launch { SavedPageTools.commitDelete(deletion) } },
                    action = { applicationIoScope.launch { SavedPageTools.restore(deletion) } },
                )
            }
        }
    }

    val handleBack: () -> Boolean = {
        when {
            editing -> { finishEdit(); true }
            query.isNotEmpty() -> { query = ""; true }
            else -> false
        }
    }
    LaunchedEffect(editing, query) { registerBack(handleBack) }
    BackHandler(enabled = active && (editing || query.isNotEmpty())) { handleBack() }

    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        ViaRecordsSearchPill(
            listState = listState,
            query = query,
            hint = stringResource(R.string.search_hint),
            onQueryChange = {
                query = it
                editing = false
                selected.clear()
            },
        )
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (files.isEmpty()) {
                if (sections != null) ViaSettingsEmptyState()
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    sections.orEmpty().forEach { (day, rows) ->
                        stickyHeader(key = day.toEpochDay(), contentType = "date") {
                            ViaDateSectionHeader(formatDateHeader(rows.first().modified))
                        }
                        items(rows, key = { it.file.path }) { row ->
                            val file = row.file
                            RecordRowItem(
                                iconSize = 24.dp,
                                title = file.nameWithoutExtension,
                                subtitle = row.size,
                                fallbackIconRes = if (file.extension.equals("pdf", true)) R.drawable.document else R.drawable.page,
                                multilineTitle = true,
                                selected = if (editing) file.path in selected else null,
                                onClick = {
                                    if (editing) {
                                        if (file.path in selected) selected.remove(file.path) else selected.add(file.path)
                                    } else openFile(file)
                                },
                                onLongClick = { anchor ->
                                    menuAnchor = anchor
                                    if (editing) {
                                        if (file.path in selected) selected.remove(file.path) else selected.add(file.path)
                                    } else actionTarget = file
                                },
                            )
                        }
                    }
                }
                ViaFastScrollBar(listState = listState)
            }
        }

        if (!editing) {
            ViaRecordsActionBar(
                left = emptyList(),
                right = listOf(RecordsBottomAction(stringResource(R.string.action_edit), enabled = files.isNotEmpty()) { editing = true }),
                bottomPadding = bottomPadding,
            )
        } else {
            val allSel = selected.size == files.size && files.isNotEmpty()
            ViaRecordsActionBar(
                left = listOf(
                    RecordsBottomAction(stringResource(if (allSel) R.string.cancel_all else R.string.select_all)) {
                        if (allSel) selected.clear() else {
                            selected.clear()
                            selected.addAll(files.map { it.path })
                        }
                    },
                    RecordsBottomAction(
                        if (selected.isEmpty()) stringResource(R.string.action_delete) else stringResource(R.string.delete_hint, selected.size),
                        enabled = selected.isNotEmpty(),
                        danger = true,
                    ) {
                        val targets = files.filter { it.path in selected }
                        finishEdit()
                        deleteSavedPages(targets)
                    },
                    RecordsBottomAction(stringResource(R.string.export), enabled = selected.isNotEmpty()) {
                        chooseExport(files.filter { it.path in selected })
                    },
                ),
                right = listOf(RecordsBottomAction(stringResource(R.string.done)) { finishEdit() }),
                bottomPadding = bottomPadding,
            )
        }
    }

    actionTarget?.let { file ->
        val pdf = file.extension.equals("pdf", true)
        val labels = if (pdf) listOf(
            ViaDialogItem(0, stringResource(R.string.action_preview)),
            ViaDialogItem(1, stringResource(R.string.open_with)),
            ViaDialogItem(2, stringResource(R.string.action_share)),
            ViaDialogItem(3, stringResource(R.string.export)),
            ViaDialogItem(4, stringResource(R.string.action_delete)),
        ) else listOf(
            ViaDialogItem(0, stringResource(R.string.action_open_in_background)),
            ViaDialogItem(1, stringResource(R.string.action_open_in_new)),
            ViaDialogItem(2, stringResource(R.string.action_share)),
            ViaDialogItem(3, stringResource(R.string.export)),
            ViaDialogItem(4, stringResource(R.string.action_delete)),
        )
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = menuAnchor,
            items = labels,
            onItemClick = { which ->
                when (which) {
                    0 -> openFile(file, if (pdf) 0 else 2)
                    1 -> if (pdf) externalOpen(file, false) else openFile(file, 1)
                    2 -> externalOpen(file, true)
                    3 -> chooseExport(listOf(file))
                    4 -> deleteSavedPages(listOf(file))
                }
            },
        )
    }
}

// --- Closed Tabs ---

@Composable
fun ClosedTabsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val sessions = remember(context) { SessionRepository(BrowserDatabase.shared(context)) }

    var query by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    var records by remember { mutableStateOf<List<SessionTab>>(emptyList()) }
    var showDeleteAll by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var actionTarget by remember { mutableStateOf<SessionTab?>(null) }

    LaunchedEffect(query) {
        sessions.observeClosed().collectLatest { allClosed ->
            records = allClosed.filter {
                query.isBlank() || (it.title ?: "").contains(query, true) || (it.url ?: "").contains(query, true)
            }
        }
    }

    BackHandler(enabled = query.isNotEmpty()) { query = "" }

    ViaSettingsScaffold(
        title = stringResource(R.string.recently_closed_tabs),
        onBack = {
            focus.clearFocus()
            if (query.isNotEmpty()) query = "" else onBack()
        },
    ) { bottomPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
            ViaRecordsSearchPill(
                listState = listState,
                query = query,
                hint = stringResource(R.string.search_hint),
                onQueryChange = { query = it },
            )
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                if (records.isEmpty()) {
                    ViaSettingsEmptyState()
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(records, key = { it.id }) { tab ->
                            val url = tab.url.orEmpty()
                            RecordRowItem(
                                title = (tab.title ?: "").take(256).ifBlank { stringResource(R.string.untitled) },
                                subtitle = recordDisplayUrl(url),
                                fallbackIconRes = R.drawable.clock,
                                faviconUrl = url,
                                onClick = { bridge.openClosedTab(tab.id, 1) },
                                onLongClick = { menuAnchor = it; actionTarget = tab },
                            )
                        }
                    }
                }
                ViaFastScrollBar(listState)
            }
            ViaRecordsActionBar(
                left = listOf(RecordsBottomAction(stringResource(R.string.more)) { navigator.push(ViaRoute.TabSettings) }),
                right = listOf(RecordsBottomAction(stringResource(R.string.action_delete_all), enabled = records.isNotEmpty()) { showDeleteAll = true }),
                bottomPadding = bottomPadding,
            )
        }
    }

    fun showClosedTabsDeletedToast(backup: List<SessionTab>) {
        val msg = if (backup.size == 1) resources.getString(R.string.closed_tab_deleted)
        else resources.getQuantityString(R.plurals.closed_tabs_deleted, backup.size, backup.size)
        toast.show(
            text = msg,
            actionText = resources.getString(R.string.undo),
            action = { applicationIoScope.launch { sessions.restore(backup) } },
        )
    }

    if (showDeleteAll) {
        ViaAlertDialog(
            onDismissRequest = { showDeleteAll = false },
            title = stringResource(R.string.action_delete_all),
            message = stringResource(R.string.dialog_sure),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                applicationIoScope.launch {
                    val backup = sessions.clearClosedWithBackup()
                    if (backup.isNotEmpty()) {
                        withContext(Dispatchers.Main) { showClosedTabsDeletedToast(backup) }
                    }
                }
            },
        )
    }

    actionTarget?.let { tab ->
        val url = tab.url.orEmpty()
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = menuAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_open_in_background)),
                ViaDialogItem(1, stringResource(R.string.action_open_in_new)),
                ViaDialogItem(2, stringResource(R.string.action_delete)),
                copyUrlDialogItem(3, stringResource(R.string.action_copy), url, bridge),
                ViaDialogItem(4, stringResource(R.string.action_share)),
            ),
            onItemClick = { which ->
                when (which) {
                    0 -> bridge.openClosedTab(tab.id, 2)
                    1 -> bridge.openClosedTab(tab.id, 1)
                    2 -> applicationIoScope.launch {
                        val backup = sessions.deleteWithBackup(tab.id) ?: return@launch
                        withContext(Dispatchers.Main) { showClosedTabsDeletedToast(listOf(backup)) }
                    }
                    3 -> bridge.copyUrl(url, decoded = false)
                    4 -> runCatching {
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url),
                                resources.getString(R.string.action_share),
                            ),
                        )
                    }
                }
            },
        )
    }
}

private fun copyUrlDialogItem(id: Int, text: String, url: String, bridge: ViaBrowserBridge) =
    ViaDialogItem(
        id = id,
        text = text,
        onLongClick = UrlClipboard.longPressAction(url) { bridge.copyUrl(url, decoded = true) },
    )

// --- Bookmark Editor & Bookmark Folder Editor ---

@Composable
fun BookmarkEditorScreen(
    bookmarkId: String,
    defaultFolder: String,
    initialTitle: String,
    initialUrl: String,
    favoriteEnabled: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val resultStore = LocalNavResultStore.current
    val database = remember(context) { BrowserDatabase.shared(context) }
    val repo = remember(database) { BookmarkRepository(database) }
    val preferences = remember(context) { BrowserPreferences(context) }

    val existing = remember(bookmarkId) { bookmarkId.takeIf(String::isNotEmpty)?.let(repo::findItem) }
    val initialFolderId = existing?.folderId?.takeIf(String::isNotEmpty) ?: defaultFolder
    var folder by remember { mutableStateOf(repo.findFolder(initialFolderId) ?: BookmarkFolder("", null)) }
    var title by remember { mutableStateOf(existing?.title ?: initialTitle) }
    var url by remember { mutableStateOf(existing?.url ?: initialUrl.ifEmpty { "https://" }) }
    var addHome by remember { mutableStateOf(false) }
    var treeExpanded by remember { mutableStateOf(false) }
    val allFolders by remember(repo) { repo.observeFolders() }
        .collectAsState(initial = remember(repo) { repo.listFolders() })
    val folderResultToken = rememberSaveable { UUID.randomUUID().toString() }

    resultStore.Collect(NavResultKey.BookmarkFolderCreated(folderResultToken)) { createdId ->
        repo.findFolder(createdId)?.let { folder = it }
    }

    val folderRows = remember(allFolders, folder.id) {
        bookmarkFolderTree(allFolders, folder.id, preferences.bookmarkOrder)
    }

    fun save() {
        val cleanUrl = url.trim()
        if (title.isEmpty()) {
            toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_title)))
            return
        }
        if (cleanUrl.isEmpty()) {
            toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_url)))
            return
        }
        saveEditedBookmark(context, database, existing, folder.id, cleanUrl, title, favoriteEnabled && addHome) ?: return
        onBack()
    }

    ViaSettingsScaffold(
        title = stringResource(if (existing == null) R.string.action_add_bookmark else R.string.title_edit_bookmark),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.done), onClick = ::save)
        },
    ) { bottomPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(16.dp),
        ) {
            ViaTextField(
                value = title,
                onValueChange = { title = it },
                hint = stringResource(R.string.hint_title),
                singleLine = true,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            ViaTextField(
                value = url,
                onValueChange = { url = it },
                hint = stringResource(R.string.hint_url),
                singleLine = true,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { treeExpanded = !treeExpanded }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViaSkinIcon(R.drawable.folder, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(12.dp))
                BasicText(
                    text = if (folder.id.isEmpty()) stringResource(R.string.root_folder) else folder.title.orEmpty(),
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    modifier = Modifier.weight(1f),
                )
            }
            if (treeExpanded) {
                folderRows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (row.selected) Modifier.background(ViaTheme.colors.highlight) else Modifier)
                            .clickable {
                                folder = row.folder
                                treeExpanded = false
                            }
                            .padding(
                                start = (16 * minOf(10, row.depth + 1)).dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 12.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ViaSkinIcon(R.drawable.folder, null, tint = ViaTheme.colors.primaryText, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        BasicText(
                            text = if (row.folder.id.isEmpty()) stringResource(R.string.root_folder) else row.folder.title.orEmpty(),
                            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            navigator.push(
                                ViaRoute.BookmarkFolderEditor(
                                    parentFolderId = folder.id,
                                    creationEnabled = true,
                                    resultToken = folderResultToken,
                                ),
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViaSkinIcon(R.drawable.bookmark_new_folder, null, tint = ViaTheme.colors.primaryText, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    BasicText(
                        text = stringResource(R.string.new_folder),
                        style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    )
                }
            }
            if (favoriteEnabled) {
                ViaCheckBoxRow(
                    label = stringResource(R.string.action_add_to_homepage),
                    checked = addHome,
                    onCheckedChange = { addHome = it },
                )
            }
        }
    }
}

@Composable
fun BookmarkFolderEditorScreen(
    folderId: String?,
    parentFolderId: String,
    creationEnabled: Boolean,
    onSaved: ((String) -> Unit)? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val resultStore = LocalNavResultStore.current
    val database = remember(context) { BrowserDatabase.shared(context) }
    val repo = remember(database) { BookmarkRepository(database) }
    val preferences = remember(context) { BrowserPreferences(context) }

    val editing = remember(folderId) { folderId?.let(repo::findFolder) }
    var parentFolder by remember {
        mutableStateOf(repo.findFolder(parentFolderId.ifEmpty { editing?.parentFolderId.orEmpty() }) ?: BookmarkFolder("", null))
    }
    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var treeExpanded by remember { mutableStateOf(false) }
    val allFolders by remember(repo) { repo.observeFolders() }
        .collectAsState(initial = remember(repo) { repo.listFolders() })
    val childResultToken = rememberSaveable { UUID.randomUUID().toString() }

    resultStore.Collect(NavResultKey.BookmarkFolderCreated(childResultToken)) { createdId ->
        repo.findFolder(createdId)?.let { parentFolder = it }
    }

    val folderRows = remember(allFolders, parentFolder.id) {
        bookmarkFolderTree(allFolders, parentFolder.id, preferences.bookmarkOrder)
    }

    fun save() {
        if (title.isEmpty()) {
            toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_title)))
            return
        }
        val now = System.currentTimeMillis() / 100L
        val chosenParent = if (editing != null && parentFolder.id in repo.descendantFolderIds(editing.id)) {
            editing.parentFolderId
        } else parentFolder.id
        val folder = editing?.copy(
            title = normalizeBookmarkTitle(title),
            parentFolderId = chosenParent,
            lastUpdatedAt = now,
        ) ?: BookmarkFolder(
            UUID.randomUUID().toString(),
            normalizeBookmarkTitle(title),
            chosenParent,
            ordering = nextBookmarkFolderOrder(database),
            createdAt = now,
            lastUpdatedAt = now,
        )
        if (!repo.saveFolder(folder)) return
        GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
        onSaved?.invoke(folder.id)
        onBack()
    }

    ViaSettingsScaffold(
        title = stringResource(if (editing == null) R.string.new_folder else R.string.title_edit_folder),
        onBack = onBack,
        toolbarActions = { ViaToolbarTextAction(text = stringResource(R.string.done), onClick = ::save) },
    ) { bottomPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(16.dp),
        ) {
            ViaTextField(
                value = title,
                onValueChange = { title = it },
                hint = stringResource(R.string.hint_title),
                singleLine = true,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { treeExpanded = !treeExpanded }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViaSkinIcon(R.drawable.folder, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(12.dp))
                BasicText(
                    text = if (parentFolder.id.isEmpty()) stringResource(R.string.root_folder) else parentFolder.title.orEmpty(),
                    style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                    modifier = Modifier.weight(1f),
                )
            }
            if (treeExpanded) {
                folderRows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (row.selected) Modifier.background(ViaTheme.colors.highlight) else Modifier)
                            .clickable {
                                parentFolder = row.folder
                                treeExpanded = false
                            }
                            .padding(
                                start = (16 * minOf(10, row.depth + 1)).dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 12.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ViaSkinIcon(R.drawable.folder, null, tint = ViaTheme.colors.primaryText, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        BasicText(
                            text = if (row.folder.id.isEmpty()) stringResource(R.string.root_folder) else row.folder.title.orEmpty(),
                            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (creationEnabled) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                navigator.push(
                                    ViaRoute.BookmarkFolderEditor(
                                        parentFolderId = parentFolder.id,
                                        creationEnabled = true,
                                        resultToken = childResultToken,
                                    ),
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ViaSkinIcon(R.drawable.bookmark_new_folder, null, tint = ViaTheme.colors.primaryText, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        BasicText(
                            text = stringResource(R.string.new_folder),
                            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                        )
                    }
                }
            }
        }
    }
}

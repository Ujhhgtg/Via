package dev.ujhhgtg.via.ui.screens.search

import android.graphics.Color as AndroidColor
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.SearchProviderId
import dev.ujhhgtg.via.data.settings.SearchSuggestionSource
import dev.ujhhgtg.via.search.RemoteSuggestions
import dev.ujhhgtg.via.search.SearchCalculator
import dev.ujhhgtg.via.search.SearchProviders
import dev.ujhhgtg.via.search.SearchSuggestion
import dev.ujhhgtg.via.search.SuggestionRepository
import dev.ujhhgtg.via.search.UrlInputText
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSystemBarIcons
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.theme.viaColors
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class UrlInputDraft(
    val text: String,
    val activeEngine: SearchProviderId?,
    val expiresAtMs: Long,
)

private data class UrlInputDraftKey(val tabId: Long, val baseline: String)

private object UrlInputDraftCache {
    private val drafts = mutableMapOf<UrlInputDraftKey, UrlInputDraft>()

    fun get(tabId: Long, baseline: String): UrlInputDraft? {
        val now = SystemClock.elapsedRealtime()
        drafts.entries.removeAll { it.value.expiresAtMs <= now }
        val key = UrlInputDraftKey(tabId, baseline)
        return drafts[key]
    }

    fun put(tabId: Long, baseline: String, text: String, activeEngine: SearchProviderId?) {
        val now = SystemClock.elapsedRealtime()
        drafts.entries.removeAll { it.value.expiresAtMs <= now }
        drafts[UrlInputDraftKey(tabId, baseline)] =
            UrlInputDraft(text, activeEngine, now + 180_000L)
    }

    fun clear(tabId: Long, baseline: String) = drafts.remove(UrlInputDraftKey(tabId, baseline))
}

sealed interface UrlInputResult {
    val tabId: Long
    data class Navigate(val input: String, override val tabId: Long) : UrlInputResult
    data class SearchWithEngine(val engine: SearchProviderId, val query: String, override val tabId: Long) : UrlInputResult
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UrlInputScreen(
    route: ViaRoute.UrlInput,
    onSubmit: (UrlInputResult) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val density = LocalDensity.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current

    val database = remember(context) { BrowserDatabase.shared(context) }
    val preferences = remember(context) { BrowserPreferences(context) }
    val repository = remember(database) { SuggestionRepository(database) }
    val providers = remember(context, preferences, database) { SearchProviders(context, preferences, database) }
    val remote = remember { RemoteSuggestions() }

    val baseline = remember(route) {
        when {
            route.title.isNotEmpty() -> route.title
            route.keyword.isNotEmpty() -> route.keyword
            else -> route.url.let { url ->
                if (url.isEmpty() || UrlInputText.isInternalDocument(url, context.filesDir.path)) ""
                else UrlInputText.extractSearch(url, preferences.effectiveSearchUrl()) ?: UrlInputText.display(url)
            }
        }
    }

    val draft = remember(route.tabId, baseline) {
        UrlInputDraftCache.get(route.tabId, baseline)
    }

    var activeEngine by remember {
        val initEngine = draft?.activeEngine
            ?: route.searchEngine?.takeIf { it != preferences.searchProvider }
        mutableStateOf<SearchProviderId?>(initEngine)
    }

    val initialString = remember(draft, baseline) {
        draft?.text?.takeIf(String::isNotEmpty) ?: baseline
    }
    val fieldState = rememberTextFieldState(
        initialText = initialString,
        initialSelection = TextRange(0, initialString.length),
    )

    var expanded by remember { mutableStateOf(false) }
    val expandProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = 450f,
            visibilityThreshold = 0.0005f,
        ),
        visibilityThreshold = 0.0005f,
        label = "urlBarExpand",
    )

    val suggestions = remember { mutableStateListOf<SearchSuggestion>() }
    val listState = rememberLazyListState()
    val compactScrollState = rememberScrollState()
    val editorScrollState = rememberScrollState()
    val multilineInternalScrollState = rememberScrollState()
    var compactEditorWidthPx by remember { mutableIntStateOf(0) }
    var expandedTextWidthPx by remember { mutableIntStateOf(0) }
    var capturedExpandScrollX by remember { mutableFloatStateOf(0f) }
    var capturedCollapseScrollY by remember { mutableFloatStateOf(0f) }
    var preExpandScrollX by remember { mutableIntStateOf(0) }
    var preExpandSelection by remember { mutableStateOf(TextRange.Zero) }
    var preExpandText by remember { mutableStateOf("") }
    var collapseTargetScrollX by remember { mutableStateOf<Int?>(null) }
    var morphSourceText by remember { mutableStateOf<String?>(null) }
    val stripNewlines = remember {
        InputTransformation {
            var i = length - 1
            while (i >= 0) {
                val ch = charAt(i)
                if (ch == '\n' || ch == '\r') replace(i, i + 1, "")
                i--
            }
        }
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val active = navigator.current() == route
    var showEngineChooser by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    fun hideKeyboardForExit() {
        // NavDisplay clears focus on pop. Keep the current input connection until the
        // fading bar leaves composition so the IME doesn't change layouts mid-dismissal.
        if (!route.barAtTop && navigator.current() == route) {
            runCatching { focusRequester.captureFocus() }
        }
        keyboard?.hide()
    }

    fun chooseEngine() {
        showEngineChooser = true
    }

    fun emitEngine(id: SearchProviderId, query: String) {
        onSubmit(UrlInputResult.SearchWithEngine(id, query, route.tabId))
        hideKeyboardForExit()
        navigator.popUntil { it !is ViaRoute.UrlInput }
    }

    fun emitInput(input: String) {
        val trimmed = UrlResolver.trimInput(input)
        if (trimmed.isNotEmpty()) {
            onSubmit(UrlInputResult.Navigate(trimmed, route.tabId))
        }
        hideKeyboardForExit()
        navigator.popUntil { it !is ViaRoute.UrlInput }
    }

    fun submit(value: String = fieldState.text.toString()) {
        UrlInputDraftCache.clear(route.tabId, baseline)
        val trimmed = UrlResolver.trimInput(value)
        val engine = activeEngine
        if (engine != null && trimmed.isNotEmpty()) emitEngine(engine, trimmed)
        else emitInput(trimmed)
    }

    fun dismissKeepingDraft() {
        val value = fieldState.text.toString()
        if (value.isEmpty() || value == baseline) {
            UrlInputDraftCache.clear(route.tabId, baseline)
        } else {
            UrlInputDraftCache.put(route.tabId, baseline, value, activeEngine)
        }
        hideKeyboardForExit()
        onBack()
    }

    LaunchedEffect(active) {
        if (active) runCatching { focusRequester.requestFocus() }
    }

    val urlBarHeightPx = with(density) { 48.dp.roundToPx() }
    DisposableEffect(toast, active, route.barAtTop, expanded, urlBarHeightPx) {
        toast.imeAttachedBarPx = if (active && (!route.barAtTop || expanded)) urlBarHeightPx else 0
        onDispose { toast.imeAttachedBarPx = 0 }
    }

    val settledCompact = !expanded && expandProgress <= 0.0001f
    val settledExpanded = expanded && expandProgress >= 0.9999f
    LaunchedEffect(expanded, settledCompact, settledExpanded, collapseTargetScrollX) {
        if (!expanded) {
            val target = collapseTargetScrollX
            if (target != null) {
                // Wait for BasicTextField's SingleLine measure/layout pass (which updates maxValue
                // and runs TextFieldCoreModifierNode.updateScrollState) while alpha=0 before
                // restoring the compact scroll offset so non-collapsed selections don't jump to 0.
                withFrameNanos { }
                val clamped = target.coerceIn(0, compactScrollState.maxValue)
                if (compactScrollState.value != clamped) {
                    compactScrollState.scrollTo(clamped)
                }
                if (settledCompact) {
                    // Wait one frame at expandProgress == 0f so BasicTextField is measured at its
                    // exact final compactEditorWidthPx before clearing morphing and revealing it.
                    withFrameNanos { }
                    val settledClamped = target.coerceIn(0, compactScrollState.maxValue)
                    if (compactScrollState.value != settledClamped) {
                        compactScrollState.scrollTo(settledClamped)
                    }
                    if (editorScrollState.value != 0) editorScrollState.scrollTo(0)
                    collapseTargetScrollX = null
                    morphSourceText = null
                    capturedCollapseScrollY = 0f
                }
            } else if (settledCompact) {
                morphSourceText = null
                capturedCollapseScrollY = 0f
                if (editorScrollState.value != 0) editorScrollState.scrollTo(0)
            }
        } else if (settledExpanded) {
            morphSourceText = null
            capturedExpandScrollX = 0f
        }
    }

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.collect {
            if (collapseTargetScrollX != null && it != morphSourceText) {
                collapseTargetScrollX = null
            }
        }
    }

    // Debounced local + remote + calculator suggestions
    LaunchedEffect(fieldState, activeEngine) {
        snapshotFlow { fieldState.text.toString() }.collectLatest { raw ->
            if (activeEngine == null) {
                val sc = providers.shortcut(raw)
                if (sc != null) {
                    activeEngine = sc.first
                    fieldState.setTextAndPlaceCursorAtEnd(sc.second)
                    return@collectLatest
                }
            }
            delay(200L)
            SearchCalculator.evaluate(raw)?.let { calc ->
                suggestions.clear()
                suggestions.add(SearchSuggestion(calc, type = SearchSuggestion.CALCULATION))
                listState.requestScrollToItem(0)
                return@collectLatest
            }
            val sources = preferences.searchSuggestions
            val provider = providers.suggestionProvider(activeEngine ?: preferences.searchProvider)
            val openTabs = bridge.openTabsForSearch()
            val lang = Locale.getDefault().toLanguageTag()
            var firstArrived = false
            var firstWasEmpty = false
            try {
                coroutineScope {
                    launch {
                        val local = withContext(Dispatchers.IO) { repository.local(raw, sources, openTabs) }
                        if (!firstArrived) {
                            firstArrived = true
                            if (local.isEmpty()) {
                                firstWasEmpty = true
                                return@launch
                            }
                            suggestions.clear()
                        } else if (firstWasEmpty) {
                            suggestions.clear()
                            firstWasEmpty = false
                        }
                        suggestions.addAll(local)
                        listState.requestScrollToItem(0)
                    }
                    launch {
                        val rem = withContext(Dispatchers.IO) {
                            remote.query(raw, provider, SearchSuggestionSource.REMOTE in sources, lang)
                                .map { SearchSuggestion(it, type = SearchSuggestion.REMOTE) }
                        }
                        if (!firstArrived) {
                            firstArrived = true
                            if (rem.isEmpty()) {
                                firstWasEmpty = true
                                return@launch
                            }
                            suggestions.clear()
                        } else if (firstWasEmpty) {
                            suggestions.clear()
                            firstWasEmpty = false
                        }
                        suggestions.addAll(rem)
                        listState.requestScrollToItem(0)
                    }
                }
                if (firstWasEmpty) suggestions.clear()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    val barBgColor: Color
    val barTextColor: Color
    val barIconColor: Color
    val lightStatus: Boolean
    if (route.colored) {
        val bg = route.backgroundColor
        val light = AndroidColor.red(bg) * 0.299 + AndroidColor.green(bg) * 0.587 + AndroidColor.blue(bg) * 0.114 >= 192
        val lightColors = if (light) context.viaColors(false) else null
        barBgColor = Color(bg)
        barTextColor = lightColors?.primaryText ?: Color.White
        barIconColor = lightColors?.subtle ?: Color.White
        lightStatus = light
    } else {
        barBgColor = ViaTheme.colors.background
        barTextColor = ViaTheme.colors.primaryText
        barIconColor = ViaTheme.colors.subtle
        lightStatus = !ViaTheme.isDark
    }

    if (expandProgress > 0.5f) {
        ViaSystemBarIcons(lightStatus = !ViaTheme.isDark, lightNavigation = !ViaTheme.isDark)
    } else if (route.barAtTop && !route.rounded) {
        ViaSystemBarIcons(lightStatus = lightStatus, lightNavigation = !ViaTheme.isDark)
    }

    val badgeLabel = remember(activeEngine) {
        val engine = activeEngine ?: return@remember ""
        providers.list().firstOrNull { it.id == engine }?.name.orEmpty().let {
            if (it.length > 16) it.substring(0, 16) + "..." else it
        }
    }

    val inputTextSize = 16.sp
    val badgeTextSize = 11.sp
    val surfaceBgColor = lerp(barBgColor, ViaTheme.colors.background, expandProgress)
    val activeTextColor = lerp(barTextColor, ViaTheme.colors.primaryText, expandProgress)
    val activeIconColor = lerp(barIconColor, ViaTheme.colors.subtle, expandProgress)
    val compactFade = (1f - expandProgress * 2.5f).coerceIn(0f, 1f)

    val corner = if (route.rounded) ViaDimensions.CornerRadius else 0.dp
    val animatedTopCorner = lerp(if (route.barAtTop || suggestions.isEmpty()) corner else 0.dp, 0.dp, expandProgress)
    val animatedBottomCorner = lerp(if (!route.barAtTop || suggestions.isEmpty()) corner else 0.dp, 0.dp, expandProgress)
    val surfaceShape = RoundedCornerShape(
        topStart = animatedTopCorner,
        topEnd = animatedTopCorner,
        bottomStart = animatedBottomCorner,
        bottomEnd = animatedBottomCorner,
    )
    val listShape = RoundedCornerShape(
        topStart = if (route.barAtTop) 0.dp else ViaDimensions.CornerRadius,
        topEnd = if (route.barAtTop) 0.dp else ViaDimensions.CornerRadius,
        bottomStart = if (route.barAtTop) ViaDimensions.CornerRadius else 0.dp,
        bottomEnd = if (route.barAtTop) ViaDimensions.CornerRadius else 0.dp,
    )

    val textStyle = ViaTheme.typography.rowTitle.copy(
        fontSize = inputTextSize,
        lineHeight = (inputTextSize.value * 1.2f).sp,
        color = activeTextColor,
    )
    val textMeasurer = rememberTextMeasurer()
    val singleLineHeightPx = remember(textStyle, density) {
        textMeasurer.measure("Ag", style = textStyle, maxLines = 1).size.height
    }

    val topSafe = WindowInsets.statusBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top)
    val bottomSafe = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom)
    val horizSafe = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    val imeInsets = WindowInsets.ime

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentText = fieldState.text.toString()
    val awaitingCollapseScrollRestore = !expanded && collapseTargetScrollX != null
    val morphing = morphSourceText != null &&
        morphSourceText == currentText &&
        currentText.isNotEmpty() &&
        expandedTextWidthPx > 0 &&
        (!(settledCompact || settledExpanded) || awaitingCollapseScrollRestore)

    data class MorphLine(
        val layout: TextLayoutResult,
        val startIndex: Int,
        val endIndex: Int,
        val singleLeftX: Float,
        val multiLeftX: Float,
        val multiTopY: Float,
        val multiSelTopY: Float,
        val multiLineHeight: Float,
    )

    val morphMeasureStyle = remember(textStyle.fontFamily, textStyle.fontSize, textStyle.lineHeight, textStyle.fontWeight) {
        textStyle.copy(color = Color.Unspecified)
    }
    val morphLines = remember(morphSourceText, expandedTextWidthPx, morphMeasureStyle, density, isRtl) {
        val text = morphSourceText?.takeIf { it.isNotEmpty() } ?: return@remember emptyList()
        if (expandedTextWidthPx <= 0) return@remember emptyList()
        val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        val singleLayout = textMeasurer.measure(
            text = text,
            style = morphMeasureStyle,
            maxLines = 1,
            softWrap = false,
            layoutDirection = dir,
        )
        val multiLayout = textMeasurer.measure(
            text = text,
            style = morphMeasureStyle,
            constraints = Constraints(maxWidth = expandedTextWidthPx),
            layoutDirection = dir,
        )
        val maxLinesToDraw = multiLayout.lineCount.coerceAtMost(32)
        buildList(maxLinesToDraw) {
            for (i in 0 until maxLinesToDraw) {
                val start = multiLayout.getLineStart(i)
                val end = multiLayout.getLineEnd(i, visibleEnd = true).coerceIn(start, text.length)
                if (start >= end) continue
                val slice = text.substring(start, end)
                val lineLayout = textMeasurer.measure(
                    text = slice,
                    style = morphMeasureStyle,
                    maxLines = 1,
                    softWrap = false,
                    layoutDirection = dir,
                )
                val singleLeft = singleLayout.getBoundingBox(start).left
                // Align every sliced line by exact baseline so includeFontPadding's first-line
                // topPadding on the standalone slice never shifts lines 2+ downward at settle.
                val baselineAlignedTop = multiLayout.getLineBaseline(i) - lineLayout.getLineBaseline(0)
                add(
                    MorphLine(
                        layout = lineLayout,
                        startIndex = start,
                        endIndex = end,
                        singleLeftX = singleLeft,
                        multiLeftX = multiLayout.getLineLeft(i),
                        multiTopY = baselineAlignedTop,
                        multiSelTopY = multiLayout.getLineTop(i),
                        multiLineHeight = multiLayout.getLineBottom(i) - multiLayout.getLineTop(i),
                    ),
                )
            }
        }
    }

    fun computeCompactScrollX(
        text: String,
        selection: TextRange,
        preferredScrollX: Int,
    ): Int {
        if (text.isEmpty() || compactEditorWidthPx <= 0) return 0
        val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        val singleLayout = textMeasurer.measure(
            text = text,
            style = morphMeasureStyle,
            maxLines = 1,
            softWrap = false,
            layoutDirection = dir,
        )
        val textLayoutWidth = singleLayout.size.width
        val maxScroll = (textLayoutWidth - compactEditorWidthPx).coerceAtLeast(0)
        if (maxScroll == 0) return 0
        val anchorOffset = selection.end.coerceIn(0, text.length)
        val rawCursor = singleLayout.getCursorRect(anchorOffset)
        val thickness = with(density) { 2.dp.roundToPx() }
        val cursorStart = if (isRtl) textLayoutWidth - rawCursor.right else rawCursor.left
        val cursorEnd = (cursorStart + thickness).coerceAtMost(textLayoutWidth.toFloat())
        val base = preferredScrollX.coerceIn(0, maxScroll)
        val visibleEnd = base + compactEditorWidthPx
        val delta = when {
            cursorEnd > visibleEnd -> cursorEnd - visibleEnd
            cursorStart < base && cursorEnd - cursorStart > compactEditorWidthPx -> cursorEnd - visibleEnd
            cursorStart < base -> cursorStart - base
            else -> 0f
        }
        val adjusted = base + if (delta > 0f) ceil(delta).toInt() else floor(delta).toInt()
        return adjusted.coerceIn(0, maxScroll)
    }

    fun toggleExpanded() {
        val text = fieldState.text.toString()
        if (!expanded) {
            if (expandProgress <= 0.001f) {
                capturedExpandScrollX = compactScrollState.value.toFloat()
                preExpandScrollX = compactScrollState.value
                preExpandSelection = fieldState.selection
                preExpandText = text
            } else if (collapseTargetScrollX != null) {
                capturedExpandScrollX = collapseTargetScrollX!!.toFloat()
            }
            collapseTargetScrollX = null
            capturedCollapseScrollY = 0f
            morphSourceText = text.takeIf { it.isNotEmpty() }
            expanded = true
        } else {
            val preferredScroll = if (text == preExpandText && fieldState.selection == preExpandSelection) {
                preExpandScrollX
            } else {
                compactScrollState.value
            }
            collapseTargetScrollX = computeCompactScrollX(
                text = text,
                selection = fieldState.selection,
                preferredScrollX = preferredScroll,
            )
            capturedCollapseScrollY = editorScrollState.value.toFloat()
            morphSourceText = text.takeIf { it.isNotEmpty() }
            expanded = false
        }
    }

    BackHandler(enabled = active) {
        if (expanded) toggleExpanded() else dismissKeepingDraft()
    }

    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            // 1. Scrim behind the compact bar & suggestion list
            Box(
                modifier = Modifier
                    .layoutId("scrim")
                    .fillMaxSize()
                    .graphicsLayer { alpha = (1f - expandProgress).coerceIn(0f, 1f) }
                    .background(ViaTheme.colors.popupScrim.copy(alpha = 0.25f))
                    .then(
                        if (!expanded) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = ::dismissKeepingDraft,
                            )
                        } else Modifier,
                    ),
            )

            // 2. Suggestion list (fades cleanly out when expanding)
            Box(
                modifier = Modifier
                    .layoutId("suggestions")
                    .graphicsLayer { alpha = compactFade },
                contentAlignment = if (route.barAtTop) Alignment.TopCenter else Alignment.BottomCenter,
            ) {
                if (suggestions.isNotEmpty() && compactFade > 0.01f) {
                    LazyColumn(
                        state = listState,
                        reverseLayout = !route.barAtTop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(horizSafe)
                            .clip(listShape)
                            .background(ViaTheme.colors.background),
                    ) {
                        items(suggestions) { row ->
                            val iconRes = when (row.type) {
                                SearchSuggestion.BOOKMARK -> R.drawable.star
                                SearchSuggestion.HISTORY, SearchSuggestion.QUERY_HISTORY -> R.drawable.clock
                                SearchSuggestion.TAB -> R.drawable.search_tab
                                SearchSuggestion.FAVORITE -> R.drawable.search_favorite
                                else -> R.drawable.search
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        enabled = !expanded,
                                        onClick = {
                                            when {
                                                row.type == SearchSuggestion.TAB -> emitInput("VIA-SWITCH-TAB:${row.tabId}")
                                                row.type == SearchSuggestion.CALCULATION -> fieldState.setTextAndPlaceCursorAtEnd(row.input)
                                                activeEngine != null && (row.type == SearchSuggestion.REMOTE || row.type == SearchSuggestion.QUERY_HISTORY) -> emitEngine(activeEngine!!, row.input)
                                                else -> emitInput(row.input)
                                            }
                                        },
                                        onLongClick = {
                                            if (row.type == SearchSuggestion.QUERY_HISTORY) showClearHistoryDialog = true
                                        },
                                    )
                                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ViaSkinIcon(iconRes, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    BasicText(
                                        text = row.title.ifEmpty { row.input },
                                        style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val rowUrl = row.url.orEmpty()
                                    if (rowUrl.isNotEmpty()) {
                                        val displayRowUrl = UrlInputText.display(rowUrl)
                                        BasicText(
                                            text = if (displayRowUrl.length > 256) displayRowUrl.substring(0, 256) + "..." else displayRowUrl,
                                            style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                                        .clickable(
                                            enabled = !expanded,
                                            onClick = { if (row.input.isNotEmpty()) fieldState.setTextAndPlaceCursorAtEnd(UrlInputText.display(row.input)) },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ViaSkinIcon(
                                        R.drawable.search_fill,
                                        null,
                                        tint = ViaTheme.colors.subtle,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .rotate(if (route.barAtTop) 0f else -90f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Morphing shared container surface (bar -> full-screen editor)
            Box(
                modifier = Modifier
                    .layoutId("surface")
                    .clip(surfaceShape)
                    .background(surfaceBgColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            )

            // 4. Compact-only leading Search Engine icon
            ViaIconButton(
                iconRes = R.drawable.search,
                contentDescription = stringResource(R.string.search),
                tint = barIconColor,
                enabled = !expanded,
                onClick = ::chooseEngine,
                onLongClick = ::chooseEngine,
                modifier = Modifier
                    .layoutId("searchIcon")
                    .graphicsLayer {
                        alpha = compactFade
                        val scale = lerp(0.85f, 1f, compactFade)
                        scaleX = scale
                        scaleY = scale
                    },
            )

            // 5. Compact-only active search engine badge
            Box(
                modifier = Modifier
                    .layoutId("badge")
                    .graphicsLayer { alpha = compactFade },
                contentAlignment = Alignment.Center,
            ) {
                if (badgeLabel.isNotEmpty()) {
                    BasicText(
                        text = badgeLabel,
                        style = ViaTheme.typography.rowSummary.copy(fontSize = badgeTextSize, color = barIconColor),
                        maxLines = 1,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .border(1.dp, barIconColor, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // 6. Shared BasicTextField (single instance across compact & expanded — zero IME interruption)
            // During expand/collapse transitions, BasicTextField immediately adopts its target lineLimits &
            // width at alpha=0 (so compactScrollState settles to its exact ground-truth offset) while a
            // lightweight line-by-line Canvas morph unfolds/folds wrapped lines seamlessly into place.
            val fadeStrength = (1f - expandProgress).coerceIn(0f, 1f)
            val activeCompactScrollX = when {
                expanded -> capturedExpandScrollX
                collapseTargetScrollX != null -> collapseTargetScrollX!!.toFloat()
                else -> compactScrollState.value.toFloat()
            }
            val selectionBg = LocalTextSelectionColors.current.backgroundColor
            val showFadeLayer = fadeStrength > 0.01f && (
                (!expanded && !morphing && (compactScrollState.canScrollBackward || compactScrollState.canScrollForward)) ||
                    (morphing && morphLines.isNotEmpty())
                )
            BoxWithConstraints(
                modifier = Modifier
                    .layoutId("editor")
                    .clipToBounds()
                    .then(
                        if (showFadeLayer) {
                            Modifier
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                .drawWithContent {
                                    drawContent()
                                    val fadePx = 12.dp.toPx().coerceAtMost(size.width / 2f)
                                    if (fadePx <= 0f) return@drawWithContent
                                    val padStartPx = lerp(0.dp, 16.dp, expandProgress).toPx()
                                    val fadeLeft: Boolean
                                    val fadeRight: Boolean
                                    if (!morphing) {
                                        val fadeStart = compactScrollState.canScrollBackward
                                        val fadeEnd = compactScrollState.canScrollForward
                                        fadeLeft = if (isRtl) fadeEnd else fadeStart
                                        fadeRight = if (isRtl) fadeStart else fadeEnd
                                    } else {
                                        var minX = Float.POSITIVE_INFINITY
                                        var maxX = Float.NEGATIVE_INFINITY
                                        morphLines.forEach { line ->
                                            val startX = if (isRtl) line.singleLeftX + activeCompactScrollX else line.singleLeftX - activeCompactScrollX
                                            val x = padStartPx + lerp(startX, line.multiLeftX, expandProgress)
                                            if (x < minX) minX = x
                                            val right = x + line.layout.size.width
                                            if (right > maxX) maxX = right
                                        }
                                        fadeLeft = minX < -1f
                                        fadeRight = maxX > size.width + 1f
                                    }
                                    val edgeColor = Color.Black.copy(alpha = 1f - fadeStrength)
                                    if (fadeLeft) {
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(edgeColor, Color.Black),
                                                startX = 0f,
                                                endX = fadePx,
                                            ),
                                            topLeft = Offset.Zero,
                                            size = Size(fadePx, size.height),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                    if (fadeRight) {
                                        drawRect(
                                            brush = Brush.horizontalGradient(
                                                colors = listOf(Color.Black, edgeColor),
                                                startX = size.width - fadePx,
                                                endX = size.width,
                                            ),
                                            topLeft = Offset(size.width - fadePx, 0f),
                                            size = Size(fadePx, size.height),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    }
                                }
                        } else Modifier,
                    ),
            ) {
                val viewportH = maxHeight
                val compactVertPad = with(density) { ((48.dp.toPx() - singleLineHeightPx) / 2f).coerceAtLeast(0f).toDp() }
                val padStart = lerp(0.dp, 16.dp, expandProgress)
                val padEnd = lerp(0.dp, 16.dp, expandProgress)
                val padTop = lerp(compactVertPad, 16.dp, expandProgress)
                val padBottom = lerp(0.dp, 16.dp, expandProgress)
                val innerMinH = (viewportH - padTop - padBottom).coerceAtLeast(0.dp)
                // Always measure BasicTextField at its target mode width (expanded or compact) during the morph
                // so SingleLine scrollState settles to the exact final pixel on frame 1 of collapse.
                val textWidthModifier = when {
                    expanded && expandedTextWidthPx > 0 -> {
                        Modifier.layout { measurable, constraints ->
                            val w = expandedTextWidthPx
                            val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                            layout(constraints.constrainWidth(placeable.width), placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    }
                    !expanded && !settledCompact && compactEditorWidthPx > 0 -> {
                        Modifier.layout { measurable, constraints ->
                            val w = compactEditorWidthPx
                            val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                            layout(constraints.constrainWidth(placeable.width), placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    }
                    else -> Modifier.fillMaxWidth()
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(editorScrollState, enabled = expanded && !morphing),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = viewportH)
                            .padding(start = padStart, top = padTop, end = padEnd, bottom = padBottom),
                    ) {
                        if (fieldState.text.isEmpty()) {
                            BasicText(
                                text = stringResource(R.string.search_hint),
                                style = textStyle,
                                maxLines = 1,
                            )
                        }
                        BasicTextField(
                            state = fieldState,
                            scrollState = if (expanded) multilineInternalScrollState else compactScrollState,
                            inputTransformation = if (expanded) stripNewlines else null,
                            lineLimits = if (expanded) TextFieldLineLimits.MultiLine() else TextFieldLineLimits.SingleLine,
                            textStyle = textStyle,
                            cursorBrush = SolidColor(ViaTheme.colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            onKeyboardAction = { submit() },
                            modifier = textWidthModifier
                                .heightIn(min = innerMinH)
                                .graphicsLayer { alpha = if (morphing) 0f else 1f }
                                .focusRequester(focusRequester)
                                .onPreviewKeyEvent { event ->
                                    when {
                                        event.type == KeyEventType.KeyDown &&
                                            event.key == Key.Backspace &&
                                            fieldState.selection.start == 0 &&
                                            fieldState.selection.end == 0 &&
                                            activeEngine != null -> {
                                            activeEngine = null
                                            true
                                        }
                                        event.type == KeyEventType.KeyDown &&
                                            (event.key == Key.Enter || event.key == Key.NumPadEnter) -> {
                                            submit()
                                            true
                                        }
                                        else -> false
                                    }
                                },
                        )
                    }
                }
                if (morphing && morphLines.isNotEmpty()) {
                    val sel = fieldState.selection
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padStartPx = padStart.toPx()
                        val padTopPx = padTop.toPx()
                        val p = expandProgress
                        val scrollX = activeCompactScrollX
                        morphLines.forEach { line ->
                            val startX = if (isRtl) line.singleLeftX + scrollX else line.singleLeftX - scrollX
                            val x = padStartPx + lerp(startX, line.multiLeftX, p)
                            val y = padTopPx + lerp(0f, line.multiTopY - capturedCollapseScrollY, p)
                            if (!sel.collapsed) {
                                val s0 = maxOf(sel.min, line.startIndex) - line.startIndex
                                val s1 = minOf(sel.max, line.endIndex) - line.startIndex
                                if (s1 > s0) {
                                    val sliceLen = line.endIndex - line.startIndex
                                    val p0 = line.layout.getHorizontalPosition(s0.coerceIn(0, sliceLen), usePrimaryDirection = true)
                                    val p1 = line.layout.getHorizontalPosition(s1.coerceIn(0, sliceLen), usePrimaryDirection = true)
                                    val left = minOf(p0, p1)
                                    val right = maxOf(p0, p1)
                                    val selY = padTopPx + lerp(0f, line.multiSelTopY - capturedCollapseScrollY, p)
                                    val selH = lerp(line.layout.size.height.toFloat(), line.multiLineHeight, p)
                                    drawRect(
                                        color = selectionBg,
                                        topLeft = Offset(x + left, selY),
                                        size = Size((right - left).coerceAtLeast(0f), selH),
                                    )
                                }
                            }
                            drawText(
                                textLayoutResult = line.layout,
                                color = activeTextColor,
                                topLeft = Offset(x, y),
                            )
                        }
                    }
                }
            }

            // 7. Compact-only Clear button
            Box(
                modifier = Modifier
                    .layoutId("clearIcon")
                    .graphicsLayer {
                        alpha = compactFade
                        val scale = lerp(0.85f, 1f, compactFade)
                        scaleX = scale
                        scaleY = scale
                    },
            ) {
                if (fieldState.text.isNotEmpty()) {
                    ViaIconButton(
                        iconRes = R.drawable.close,
                        contentDescription = stringResource(R.string.desc_clear_text),
                        tint = barIconColor,
                        enabled = !expanded,
                        onClick = {
                            suggestions.clear()
                            fieldState.clearText()
                        },
                    )
                }
            }

            // 8. Shared Expand <-> Collapse toggle button (glides smoothly across the bar & morphs icon)
            Box(
                modifier = Modifier
                    .layoutId("toggleIcon")
                    .size(48.dp)
                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                    .clickable(onClick = ::toggleExpanded),
                contentAlignment = Alignment.Center,
            ) {
                val expandAlpha = (1f - expandProgress * 2f).coerceIn(0f, 1f)
                val collapseAlpha = ((expandProgress - 0.5f) * 2f).coerceIn(0f, 1f)
                if (expandAlpha > 0f) {
                    ViaSkinIcon(
                        resId = R.drawable.search_expand,
                        contentDescription = stringResource(R.string.desc_expand_text),
                        tint = activeIconColor,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                alpha = expandAlpha
                                val s = lerp(0.8f, 1f, expandAlpha)
                                scaleX = s
                                scaleY = s
                            },
                    )
                }
                if (collapseAlpha > 0f) {
                    ViaSkinIcon(
                        resId = R.drawable.search_collapse,
                        contentDescription = stringResource(R.string.desc_collapse_text),
                        tint = activeIconColor,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                alpha = collapseAlpha
                                val s = lerp(0.8f, 1f, collapseAlpha)
                                scaleX = s
                                scaleY = s
                            },
                    )
                }
            }

            // 9. Shared Go button (glides smoothly from compact bar to expanded action row)
            Box(modifier = Modifier.layoutId("goIcon")) {
                ViaIconButton(
                    iconRes = R.drawable.search_go,
                    contentDescription = stringResource(R.string.search_hint),
                    tint = activeIconColor,
                    onClick = { submit() },
                )
            }
        },
    ) { measurables, constraints ->
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val rtl = layoutDirection == LayoutDirection.Rtl

        val statusTopPx = topSafe.getTop(this)
        val navBottomPx = bottomSafe.getBottom(this)
        val imeBottomPx = imeInsets.getBottom(this)
        val safeLeftPx = horizSafe.getLeft(this, layoutDirection)
        val safeRightPx = horizSafe.getRight(this, layoutDirection)
        val startInsetPx = if (rtl) safeRightPx else safeLeftPx
        val endInsetPx = if (rtl) safeLeftPx else safeRightPx

        val barH = 48.dp.roundToPx()
        val actionMarginPx = 3.dp.roundToPx()
        val listReservePx = 72.dp.roundToPx()
        val bottomOccupiedPx = maxOf(imeBottomPx, navBottomPx)

        // Compact bar vertical geometry
        val compactBarTop: Int
        val compactSurfaceTop: Int
        val compactSurfaceBottom: Int
        if (route.barAtTop) {
            compactBarTop = statusTopPx
            compactSurfaceTop = if (route.rounded) statusTopPx else 0
            compactSurfaceBottom = statusTopPx + barH
        } else {
            val compactBottomEdge = if (route.rounded) totalH - bottomOccupiedPx else totalH - imeBottomPx
            compactBarTop = totalH - bottomOccupiedPx - barH
            compactSurfaceTop = compactBarTop
            compactSurfaceBottom = compactBottomEdge
        }

        // Expanded editor vertical geometry
        val expandedBarTop = (totalH - bottomOccupiedPx - barH).coerceAtLeast(statusTopPx)
        val expandedSurfaceTop = 0
        val expandedSurfaceBottom = totalH

        val p = expandProgress
        val surfaceTop = lerp(compactSurfaceTop, expandedSurfaceTop, p)
        val surfaceBottom = lerp(compactSurfaceBottom, expandedSurfaceBottom, p)
        val surfaceH = (surfaceBottom - surfaceTop).coerceAtLeast(barH)

        // Measure fixed-size & content-sized children
        val byId = measurables.associateBy { it.layoutId }
        val scrimP = byId.getValue("scrim").measure(Constraints.fixed(totalW, totalH))
        val surfaceP = byId.getValue("surface").measure(Constraints.fixed(totalW, surfaceH))
        val searchIconP = byId.getValue("searchIcon").measure(Constraints.fixed(barH, barH))
        val badgeP = byId.getValue("badge").measure(Constraints(maxWidth = (totalW / 2).coerceAtLeast(0), maxHeight = barH))
        val clearIconP = byId.getValue("clearIcon").measure(Constraints(maxWidth = barH, maxHeight = barH))
        val toggleIconP = byId.getValue("toggleIcon").measure(Constraints.fixed(barH, barH))
        val goIconP = byId.getValue("goIcon").measure(Constraints.fixed(barH, barH))

        // Suggestion list bounds in compact mode
        val suggTop: Int
        val suggMaxH: Int
        if (route.barAtTop) {
            suggTop = compactSurfaceBottom
            suggMaxH = (totalH - imeBottomPx - compactSurfaceBottom - listReservePx).coerceAtLeast(0)
        } else {
            suggTop = statusTopPx + listReservePx
            suggMaxH = (compactBarTop - suggTop).coerceAtLeast(0)
        }
        val suggestionsP = byId.getValue("suggestions").measure(
            Constraints(minWidth = totalW, maxWidth = totalW, minHeight = 0, maxHeight = suggMaxH),
        )

        // Shared editor bounds: compact text slot -> full expanded editor region
        val compactStartX = startInsetPx + barH + badgeP.width
        val compactEndMargin = endInsetPx + goIconP.width + toggleIconP.width + clearIconP.width
        val compactEditorW = (totalW - compactStartX - compactEndMargin).coerceAtLeast(0)
        if (compactEditorWidthPx != compactEditorW) compactEditorWidthPx = compactEditorW

        val expandedStartX = startInsetPx
        val expandedEditorW = (totalW - startInsetPx - endInsetPx).coerceAtLeast(0)
        val expandedTextW = (expandedEditorW - 32.dp.roundToPx()).coerceAtLeast(compactEditorW)
        if (expandedTextWidthPx != expandedTextW) expandedTextWidthPx = expandedTextW
        val expandedEditorTop = statusTopPx
        val expandedEditorH = (expandedBarTop - expandedEditorTop).coerceAtLeast(barH)

        val editorStartX = lerp(compactStartX, expandedStartX, p)
        val editorW = lerp(compactEditorW, expandedEditorW, p).coerceAtLeast(0)
        val editorTop = lerp(compactBarTop, expandedEditorTop, p)
        val editorH = lerp(barH, expandedEditorH, p).coerceAtLeast(barH)
        val editorP = byId.getValue("editor").measure(Constraints.fixed(editorW, editorH))

        // Shared action button trajectories (keep expand/collapse next to Go for easy one-handed reach)
        val compactGoStartX = totalW - endInsetPx - goIconP.width
        val expandedGoStartX = totalW - endInsetPx - actionMarginPx - goIconP.width
        val goStartX = lerp(compactGoStartX, expandedGoStartX, p)
        val goTop = lerp(compactBarTop, expandedBarTop, p)

        val compactToggleStartX = compactGoStartX - toggleIconP.width
        val expandedToggleStartX = expandedGoStartX - toggleIconP.width
        val toggleStartX = lerp(compactToggleStartX, expandedToggleStartX, p)
        val toggleTop = lerp(compactBarTop, expandedBarTop, p)

        val clearStartX = compactToggleStartX - clearIconP.width

        fun xFor(startX: Int, width: Int): Int = if (rtl) totalW - startX - width else startX

        layout(totalW, totalH) {
            scrimP.place(0, 0)
            if (route.barAtTop) {
                suggestionsP.place(0, suggTop)
            } else {
                suggestionsP.place(0, (compactBarTop - suggestionsP.height).coerceAtLeast(suggTop))
            }
            surfaceP.place(0, surfaceTop)
            if (compactFade > 0f) {
                searchIconP.place(xFor(startInsetPx, searchIconP.width), compactBarTop)
                if (badgeP.width > 0) {
                    badgeP.place(
                        xFor(startInsetPx + barH, badgeP.width),
                        compactBarTop + (barH - badgeP.height) / 2,
                    )
                }
                if (clearIconP.width > 0) {
                    clearIconP.place(xFor(clearStartX, clearIconP.width), compactBarTop)
                }
            }
            editorP.place(xFor(editorStartX, editorW), editorTop)
            toggleIconP.place(xFor(toggleStartX, toggleIconP.width), toggleTop)
            goIconP.place(xFor(goStartX, goIconP.width), goTop)
        }
    }

    if (showEngineChooser) {
        val options = providers.list()
        val current = preferences.searchProvider
        ViaAlertDialog(
            onDismissRequest = { showEngineChooser = false },
            showAboveIme = true,
            title = stringResource(R.string.search),
            singleChoiceItems = options.map { it.name },
            selectedSingleChoice = options.indexOfFirst { it.id == current },
            onSingleChoiceSelect = { idx ->
                if (options[idx].id != current) {
                    providers.selectDefault(options[idx].id)
                    remote.clearCache()
                }
            },
        )
    }

    if (showClearHistoryDialog) {
        ViaAlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = stringResource(R.string.clear_search_history),
            message = stringResource(R.string.clear_search_history_message),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                repository.clearQueries()
                fieldState.clearText()
                suggestions.clear()
            },
        )
    }
}

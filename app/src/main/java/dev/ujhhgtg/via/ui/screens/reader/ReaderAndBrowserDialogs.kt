package dev.ujhhgtg.via.ui.screens.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.AddressTitleFormatter
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.browser.script.ScriptStore
import dev.ujhhgtg.via.browser.script.UserScript
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.data.BookmarkFolder
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.reader.ReadAloudController
import dev.ujhhgtg.via.reader.ReadAloudTask
import dev.ujhhgtg.via.reader.ReaderState
import dev.ujhhgtg.via.records.BookmarkDialogFolderCache
import dev.ujhhgtg.via.records.bookmarkFolderTree
import dev.ujhhgtg.via.records.saveEditedBookmark
import dev.ujhhgtg.via.search.UrlInputText
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaBrowserOverlay
import dev.ujhhgtg.via.ui.components.ViaCheckBoxRow
import dev.ujhhgtg.via.ui.components.ViaDialogButtonRow
import dev.ujhhgtg.via.ui.components.ViaDialogHeader
import dev.ujhhgtg.via.ui.components.ViaDialogSurface
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaSettingsEmptyState
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaSlider
import dev.ujhhgtg.via.ui.components.ViaSplitToggleRow
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.screens.settings.ViaReaderColorPalette
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// --- Read Aloud Dialog ---

@Composable
fun ViaReadAloudDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val config = LocalConfiguration.current
    val controller = remember(context) { ReadAloudController.get(context) }

    val initialTask = remember { controller.task }
    val taskId = initialTask?.id
    val sentences = remember { initialTask?.sentences.orEmpty().toList() }
    var selected by remember { mutableIntStateOf(initialTask?.index ?: 0) }
    var playing by remember { mutableStateOf(initialTask != null && !initialTask.isFinished && initialTask.isPlaying) }
    var speedExpanded by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(controller.speed) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, (sentences.size - 1).coerceAtLeast(0)))

    DisposableEffect(controller) {
        val listener: (ReadAloudTask?) -> Unit = { task ->
            if (task != null) {
                if (task.id == taskId) selected = task.index
                playing = !task.isFinished && task.isPlaying
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    LaunchedEffect(selected) {
        if (selected in sentences.indices) {
            runCatching { listState.animateScrollToItem(selected) }
        }
    }

    val dim = (min(config.screenWidthDp, config.screenHeightDp) * 4 / 5)
    val maxW = min(dim, 450).dp
    val maxH = min(dim, 600).dp

    ViaDialogSurface(onDismissRequest = onDismiss, blurMode = 2, maxWidthDp = maxW) {
        Column(modifier = Modifier.fillMaxWidth().height(maxH)) {
            if (sentences.isEmpty()) {
                ViaSettingsEmptyState(text = stringResource(R.string.empty_hint))
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 8.dp),
                ) {
                    itemsIndexed(sentences) { idx, line ->
                        val active = idx == selected
                        BasicText(
                            text = line,
                            style = ViaTheme.typography.rowTitle.copy(
                                color = if (active) ViaTheme.colors.accent else ViaTheme.colors.disabledText,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                textAlign = TextAlign.Center,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { if (controller.task?.id == taskId) controller.play(idx) },
                                    onLongClick = {
                                        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                            .setPrimaryClip(ClipData.newPlainText("", line))
                                        toast.show(resources.getString(R.string.toast_copy_text_successful))
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (speedExpanded) {
                        ViaSlider(
                            value = speed,
                            onValueChange = { speed = ((it / 0.25f).roundToInt() * 0.25f).coerceIn(0.25f, 3.5f) },
                            valueRange = 0.25f..3.5f,
                            steps = 12,
                            onValueChangeFinished = {
                                controller.speed = speed
                                if (controller.task?.id == taskId && controller.task?.isPlaying == true) {
                                    controller.play(selected)
                                }
                            },
                            modifier = Modifier.weight(4f).padding(horizontal = 12.dp),
                        )
                    } else {
                        ViaIconButton(R.drawable.settings, stringResource(R.string.settings), {
                            if (controller.task?.id == taskId && controller.task?.isPlaying == true) controller.pause()
                            runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                .onFailure { toast.show(resources.getString(R.string.toast_operation_failed)) }
                        }, modifier = Modifier.weight(1f).height(48.dp), size = null)
                        ViaIconButton(R.drawable.reader_rewind, stringResource(R.string.rewind), {
                            val next = (selected - 1).coerceAtLeast(0)
                            selected = next
                            if (controller.task?.id == taskId) controller.play(next)
                        }, modifier = Modifier.weight(1f).height(48.dp), size = null)
                        ViaIconButton(
                            if (playing) R.drawable.reader_pause else R.drawable.reader_play,
                            stringResource(if (playing) R.string.download_action_pause else R.string.download_action_resume),
                            {
                                val t = controller.task?.takeIf { it.id == taskId } ?: return@ViaIconButton
                                if (t.isPlaying) controller.pause() else controller.play()
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            size = null,
                        )
                        ViaIconButton(R.drawable.reader_forward, stringResource(R.string.fastforward), {
                            val next = (selected + 1).coerceAtMost(sentences.lastIndex)
                            selected = next
                            if (controller.task?.id == taskId) controller.play(next)
                        }, modifier = Modifier.weight(1f).height(48.dp), size = null)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clickable { speedExpanded = !speedExpanded },
                        contentAlignment = Alignment.Center,
                    ) {
                        ViaText(
                            text = String.format(Locale.ROOT, "%.2fx", speed),
                            color = if (speedExpanded) ViaTheme.colors.accent else ViaTheme.colors.primaryText,
                            fontWeight = if (speedExpanded) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}

// --- Reader / Page Info Tools Overlay ---

enum class PageToolsAction {
    VIEW_CERTIFICATE,
    VIEW_COOKIES,
    SITE_SETTINGS,
    VIEW_SCRIPTS,
    SITE_HISTORY,
    QR_CODE,
    TOGGLE_READER,
    STYLE_CHANGED,
    EDIT_CSS,
}

object PageToolsFlags {
    const val HAS_SSL = 1 shl 0
    const val SITE_CONFIG_ENABLED = 1 shl 1
}

object ReaderPageTools {
    fun isNetworkPage(url: String?): Boolean = url != null &&
        (url.length > 6 && url.startsWith("http://", true) || url.length > 7 && url.startsWith("https://", true))

    fun historyQuery(url: String): String {
        val separator = url.indexOf("://")
        if (separator < 0) return ""
        val host = url.substring(separator + 3).substringBefore('/').substringBefore(':')
        if (host.isEmpty() || host.startsWith('[') || ':' in host || (host.count { it == '.' } == 3 && host.all { it == '.' || it in '0'..'9' })) return host
        val last = host.lastIndexOf('.')
        val before = host.lastIndexOf('.', last - 1)
        if (last < 0 || before < 0) return host
        val suffix = host.substring(last + 1).lowercase(Locale.ROOT)
        val second = host.substring(before + 1, last).lowercase(Locale.ROOT)
        if (suffix != "io" || second != "github") {
            if (suffix in setOf("com", "net", "org", "gov", "co", "edu")) return host.substring(before + 1)
        }
        val third = host.lastIndexOf('.', before - 1)
        return if (third >= 0) host.substring(third + 1) else host
    }
}

@Composable
fun ReaderPageToolsOverlay(
    visible: Boolean,
    pageUrl: String,
    pageTitle: String,
    flags: Int,
    readerState: ReaderState,
    fromBottom: Boolean,
    allCornersRounded: Boolean,
    onAction: (action: PageToolsAction, showReader: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }

    var more by remember(visible, pageUrl) { mutableStateOf(false) }
    var urlExpanded by remember(visible, pageUrl) { mutableStateOf(false) }
    var readerColor by remember(visible) { mutableIntStateOf(preferences.readerThemeColor) }
    var readerTextSize by remember(visible) { mutableIntStateOf(preferences.readerTextSize) }

    val hasScripts = remember(pageUrl, visible) {
        visible && preferences.scriptsEnabled && ReaderPageTools.isNetworkPage(pageUrl) &&
            ScriptStore(context).use { s -> s.list().any { it.id >= 0 && it.appliesTo(pageUrl) } }
    }
    val isInternal = UrlResolver.isLocalPage(pageUrl, context.filesDir.path) ||
        UrlInputText.isInternalDocument(pageUrl, context.filesDir.path)
    val showReaderControls = !more && readerState.isActive

    fun copy(value: String, msgRes: Int) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("", value))
        toast.show(resources.getString(msgRes))
    }

    ViaBrowserOverlay(
        visible = visible,
        onDismiss = onDismiss,
        alignment = if (fromBottom) Alignment.BottomCenter else Alignment.TopCenter,
        fromBottom = fromBottom,
        allCornersRounded = allCornersRounded,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = pageTitle.ifEmpty { stringResource(R.string.untitled) },
                        style = ViaTheme.typography.toolbarTitle.copy(color = ViaTheme.colors.primaryText, fontWeight = FontWeight.Normal),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = { if (pageTitle.isNotEmpty()) copy(pageTitle, R.string.toast_copy_text_successful) },
                        ),
                    )
                    if (!isInternal) {
                        val display = UrlInputText.display(pageUrl).take(8192)
                        val primaryColor = ViaTheme.colors.primaryText
                        val annotated = remember(display, flags, primaryColor) {
                            buildAnnotatedString {
                                append(display)
                                if (flags and PageToolsFlags.HAS_SSL != 0 && display.startsWith("https://", true)) {
                                    addStyle(SpanStyle(color = Color(0xFF238E45)), 0, 5)
                                }
                                val begin = display.indexOf("://") + 3
                                val end = display.indexOf('/', begin)
                                if (begin in 3 until end) {
                                    addStyle(SpanStyle(color = primaryColor), begin, end)
                                }
                            }
                        }
                        val lines = if (!urlExpanded) 2 else minOf(12, maxOf(3, ceil(display.length / 40.0).toInt()))
                        val textSp = if (!urlExpanded) 14.sp else if (lines >= 8) 12.sp else if (lines >= 5) 13.sp else 14.sp
                        BasicText(
                            text = annotated,
                            style = ViaTheme.typography.rowTitle.copy(fontSize = textSp, color = ViaTheme.colors.secondaryText),
                            maxLines = lines,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .combinedClickable(
                                    onClick = { urlExpanded = !urlExpanded },
                                    onLongClick = {
                                        UrlClipboard.copy(context, pageUrl, decoded = false, toast = toast, label = "", showHint = false)
                                    },
                                ),
                        )
                    }
                }
                if (!isInternal) {
                    ViaIconButton(
                        iconRes = R.drawable.clock,
                        contentDescription = stringResource(R.string.action_history),
                        shape = CircleShape,
                        onClick = { onAction(PageToolsAction.SITE_HISTORY, !readerState.isActive) },
                    )
                    ViaIconButton(
                        iconRes = R.drawable.reader_page_qr,
                        contentDescription = stringResource(R.string.qr_code),
                        shape = CircleShape,
                        onClick = { onAction(PageToolsAction.QR_CODE, !readerState.isActive) },
                    )
                }
            }

            if (showReaderControls) {
                ViaReaderColorPalette(
                    selectedColor = readerColor,
                    onColorSelected = {
                        readerColor = it
                        preferences.readerThemeColor = it
                        onAction(PageToolsAction.STYLE_CHANGED, false)
                    },
                )
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = "${readerTextSize}px",
                        style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                        modifier = Modifier.width(42.dp),
                    )
                    ViaSlider(
                        value = readerTextSize.toFloat(),
                        onValueChange = { readerTextSize = it.roundToInt().coerceIn(10, 30) },
                        valueRange = 10f..30f,
                        steps = 19,
                        onValueChangeFinished = {
                            preferences.readerTextSize = readerTextSize
                            onAction(PageToolsAction.STYLE_CHANGED, false)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                if (flags and PageToolsFlags.HAS_SSL != 0) {
                    PageToolsActionRow(stringResource(R.string.view_certificate), onClick = { onAction(PageToolsAction.VIEW_CERTIFICATE, !readerState.isActive) })
                }
                if (ReaderPageTools.isNetworkPage(pageUrl)) {
                    PageToolsActionRow(stringResource(R.string.action_view_cookies), onClick = { onAction(PageToolsAction.VIEW_COOKIES, !readerState.isActive) })
                }
                PageToolsActionRow(
                    stringResource(if (flags and PageToolsFlags.SITE_CONFIG_ENABLED != 0) R.string.site_conf_enabled else R.string.site_conf),
                    onClick = { onAction(PageToolsAction.SITE_SETTINGS, !readerState.isActive) },
                )
                if (hasScripts) {
                    PageToolsActionRow(stringResource(R.string.view_scripts), onClick = { onAction(PageToolsAction.VIEW_SCRIPTS, !readerState.isActive) })
                }
            }

            if (readerState.isAvailable) {
                PageToolsActionRow(stringResource(if (readerState.isActive) R.string.hide_reader else R.string.show_reader), onClick = {
                    onAction(PageToolsAction.TOGGLE_READER, !readerState.isActive)
                })
            }
            if (showReaderControls) {
                PageToolsActionRow(
                    title = stringResource(R.string.more_options),
                    onClick = { more = true },
                    onLongClick = { onAction(PageToolsAction.EDIT_CSS, false) },
                )
            }
        }
    }
}

@Composable
private fun PageToolsActionRow(
    title: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    ViaText(
        text = title,
        color = ViaTheme.colors.accent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

// --- Page Scripts Dialog ---

@Composable
fun PageScriptsDialog(
    url: String,
    menusJson: String,
    onExecuteCommand: (scriptId: String, command: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()

    var scripts by remember { mutableStateOf<List<UserScript>>(emptyList()) }
    var selectedScript by remember { mutableStateOf<UserScript?>(null) }
    val menus = remember(menusJson) {
        val map = HashMap<String, List<String>>()
        runCatching {
            val root = JSONObject(menusJson)
            root.keys().forEach { id ->
                val arr = root.getJSONArray(id)
                if (arr.length() > 0) map[id] = List(arr.length()) { arr.getString(it) }.sorted()
            }
        }
        map
    }

    LaunchedEffect(url) {
        scripts = withContext(Dispatchers.IO) {
            ScriptStore(context).use { store ->
                store.list().filter { url.isEmpty() || it.appliesTo(url) }
                    .sortedWith(compareByDescending<UserScript> { it.enabled }.thenByDescending { it.createdAt })
            }
        }
    }

    val isNet = url.startsWith("http://", true) || url.startsWith("https://", true)

    ViaDialogSurface(onDismissRequest = onDismiss) {
        val sel = selectedScript
        if (sel == null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ViaDialogHeader(
                    title = stringResource(R.string.view_scripts),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    trailing = {
                        ViaToolbarIconAction(
                            iconRes = R.drawable.plus,
                            contentDescription = stringResource(R.string.add_script),
                            onClick = {
                                onDismiss()
                                navigator.push(ViaRoute.ScriptEditor(scriptId = -1, initialUrl = url))
                            },
                            modifier = Modifier.height(36.dp),
                        )
                    },
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    items(scripts, key = { it.id }) { s ->
                        ViaSplitToggleRow(
                            title = s.name,
                            summary = s.version?.takeIf(String::isNotEmpty),
                            checked = s.enabled,
                            verticalPadding = 12.dp,
                            onRowClick = { selectedScript = s },
                            onToggle = { next ->
                                scripts = scripts.map { if (it.id == s.id) it.copy(enabled = next) else it }
                                scope.launch(Dispatchers.IO) { ScriptStore(context).use { it.setEnabled(s.id, next) } }
                            },
                        )
                    }
                }
            }
        } else {
            val commands = menus[sel.scriptId].orEmpty()
            Column(modifier = Modifier.fillMaxWidth()) {
                ViaDialogHeader(
                    title = sel.name,
                    maxLines = 1,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    leading = {
                        ViaToolbarIconAction(
                            iconRes = R.drawable.chevron_left,
                            contentDescription = stringResource(R.string.navigation_up),
                            onClick = { selectedScript = null },
                            modifier = Modifier.height(40.dp),
                        )
                    },
                )
                ViaCheckBoxRow(
                    label = stringResource(R.string.enabled),
                    checked = sel.enabled,
                    onCheckedChange = { next ->
                        selectedScript = sel.copy(enabled = next)
                        scripts = scripts.map { if (it.id == sel.id) it.copy(enabled = next) else it }
                        scope.launch(Dispatchers.IO) { ScriptStore(context).use { it.setEnabled(sel.id, next) } }
                    },
                )
                commands.forEach { cmd ->
                    PageToolsActionRow(title = cmd, onClick = {
                        onDismiss()
                        onExecuteCommand(sel.scriptId, cmd)
                    })
                }
                PageToolsActionRow(title = stringResource(R.string.action_edit), onClick = {
                    onDismiss()
                    navigator.push(ViaRoute.ScriptDetails(scriptId = sel.id))
                })
                val host = if (sel.enabled && isNet) AddressTitleFormatter.domain(url) else ""
                if (sel.id > 0 && host.length > 3) {
                    PageToolsActionRow(title = stringResource(R.string.exclude_domain, host), onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                val scheme = url.indexOf("://")
                                val host = AddressTitleFormatter.domain(url)
                                if (scheme < 0 || host.isEmpty()) false
                                else ScriptStore(context).use { store ->
                                    val pattern = url.substring(0, scheme + 3) + host + "/*"
                                    val existing = store.find(sel.id)?.userOverrides?.takeIf(String::isNotEmpty)
                                        ?.let { runCatching { JSONObject(it) }.getOrNull() }
                                    val exMatches = existing?.optString("excludeMatches")
                                    val exclusions = (UserScript.jsonStrings(exMatches) + UserScript.jsonStrings(existing?.optString("excludes"))).toMutableList()
                                    if (pattern !in exclusions) exclusions += pattern
                                    val overrides = JSONObject()
                                    existing?.optInt("runAt", 0)?.takeIf { it != 0 }?.let { overrides.put("runAt", it) }
                                    if (existing != null) {
                                        overrides.put("matches", existing.optString("matches"))
                                        overrides.put("excludeMatches", exMatches)
                                        overrides.put("includes", existing.optString("includes"))
                                    }
                                    overrides.put("excludes", JSONArray(exclusions.filter(String::isNotEmpty)).toString())
                                    store.setUserOverrides(sel.id, overrides.toString())
                                }
                            }
                            if (ok) {
                                onDismiss()
                                toast.show(resources.getString(R.string.exclude_domain_from_script_toast, sel.name, AddressTitleFormatter.domain(url)))
                            }
                        }
                    })
                }
                PageToolsActionRow(title = stringResource(R.string.settings_script), onClick = {
                    onDismiss()
                    navigator.push(ViaRoute.ScriptSettings(highlightId = sel.id))
                })
            }
        }
    }
}

// --- Bookmark Quick Edit Dialog ---

@Composable
fun ViaBookmarkEditDialog(
    bookmarkId: String? = null,
    initialUrl: String? = null,
    initialTitle: String? = null,
    onDismiss: () -> Unit,
    onChanged: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val database = remember(context) { BrowserDatabase.shared(context) }
    val repo = remember(database) { BookmarkRepository(database) }
    val preferences = remember(context) { BrowserPreferences(context) }

    val existing = remember(bookmarkId, initialUrl) {
        if (bookmarkId != null) repo.findItem(bookmarkId) else initialUrl?.let(repo::findByUrl)
    }
    var title by remember { mutableStateOf(existing?.title ?: initialTitle.orEmpty()) }
    var url by remember { mutableStateOf(existing?.url ?: initialUrl ?: "https://") }
    var folder by remember {
        val initFolder = existing?.folderId?.takeIf(String::isNotEmpty)?.let(repo::findFolder)
            ?: BookmarkDialogFolderCache.get()?.let(repo::findFolder)
            ?: BookmarkFolder("", null)
        mutableStateOf(initFolder)
    }
    var addHome by remember { mutableStateOf(false) }
    var choosingFolder by remember { mutableStateOf(false) }
    var folderQuery by remember { mutableStateOf("") }

    ViaDialogSurface(onDismissRequest = onDismiss, inputMode = true) {
        if (!choosingFolder) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                ViaDialogHeader(
                    title = stringResource(if (existing == null) R.string.action_add_bookmark else R.string.title_edit_bookmark),
                    maxLines = 1,
                )
                ViaTextField(value = title, onValueChange = { title = it }, hint = stringResource(R.string.hint_title), singleLine = true, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp))
                ViaTextField(value = url, onValueChange = { url = it }, hint = stringResource(R.string.hint_url), singleLine = true, modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                        .clickable { choosingFolder = true }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ViaSkinIcon(R.drawable.folder, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    ViaText(
                        text = if (folder.id.isEmpty()) stringResource(R.string.root_folder) else folder.title.orEmpty(),
                    )
                }
                ViaCheckBoxRow(label = stringResource(R.string.action_add_to_homepage), checked = addHome, onCheckedChange = { addHome = it })
                ViaDialogButtonRow(
                    neutralText = if (existing != null) stringResource(R.string.action_delete) else null,
                    neutralColor = ViaTheme.colors.warning,
                    onNeutralClick = {
                        if (existing != null) {
                            val backup = repo.deleteWithBackup(itemIds = listOf(existing.id))
                            if (!backup.isEmpty) {
                                GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                                toast.show(
                                    text = resources.getString(R.string.bookmark_deleted),
                                    actionText = resources.getString(R.string.undo),
                                    action = {
                                        if (repo.restore(backup) > 0) {
                                            GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                                            onChanged(existing.id)
                                        }
                                    },
                                )
                                onChanged(existing.id)
                                onDismiss()
                            }
                        }
                    },
                    negativeText = stringResource(android.R.string.cancel),
                    onNegativeClick = onDismiss,
                    positiveText = stringResource(android.R.string.ok),
                    onPositiveClick = {
                        val label = title.trim()
                        val target = url.trim()
                        if (label.isEmpty()) {
                            toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_title)))
                            return@ViaDialogButtonRow
                        }
                        if (target.isEmpty()) {
                            toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_url)))
                            return@ViaDialogButtonRow
                        }
                        val saved = saveEditedBookmark(context, database, existing, folder.id, target, label, addHome) ?: return@ViaDialogButtonRow
                        if (existing == null) BookmarkDialogFolderCache.set(folder.id)
                        toast.show(resources.getString(R.string.message_add_bookmark))
                        onChanged(saved.id)
                        onDismiss()
                    },
                )
            }
        } else {
            val allFolders = remember(folder.id, folderQuery) {
                val tree = bookmarkFolderTree(repo.listFolders(), folder.id, preferences.bookmarkOrder)
                if (folderQuery.isBlank()) tree
                else tree.filter {
                    val label = if (it.folder.id.isEmpty()) resources.getString(R.string.root_folder) else it.folder.title.orEmpty()
                    label.contains(folderQuery, ignoreCase = true)
                }
            }
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                ViaDialogHeader(
                    title = stringResource(R.string.select_folder),
                    maxLines = 1,
                    contentPadding = PaddingValues(0.dp),
                    leading = {
                        ViaToolbarIconAction(
                            iconRes = R.drawable.chevron_left,
                            contentDescription = stringResource(R.string.navigation_up),
                            onClick = { choosingFolder = false },
                            modifier = Modifier.height(40.dp),
                        )
                    },
                )
                ViaTextField(
                    value = folderQuery,
                    onValueChange = { folderQuery = it },
                    hint = stringResource(R.string.search_hint),
                    singleLine = true,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(allFolders, key = { it.folder.id.ifEmpty { "__root__" } }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                                .then(if (row.selected) Modifier.background(ViaTheme.colors.highlight) else Modifier)
                                .clickable {
                                    folder = row.folder
                                    choosingFolder = false
                                }
                                .padding(
                                    start = (12 * minOf(8, row.depth + 1)).dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 12.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ViaSkinIcon(R.drawable.folder, null, tint = ViaTheme.colors.primaryText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            BasicText(
                                text = if (row.folder.id.isEmpty()) stringResource(R.string.root_folder) else row.folder.title.orEmpty(),
                                style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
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

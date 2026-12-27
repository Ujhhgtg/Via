package dev.ujhhgtg.via.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import dev.ujhhgtg.via.ui.screens.browser.BrowserMenuLabel
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.browser.UserAgentPolicy
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SettingsData
import dev.ujhhgtg.via.data.SettingsDataRepository
import dev.ujhhgtg.via.data.settings.AppFlags
import dev.ujhhgtg.via.data.settings.BrowserAction
import dev.ujhhgtg.via.data.settings.BrowserMenuItem
import dev.ujhhgtg.via.data.settings.BuiltinUserAgent
import dev.ujhhgtg.via.data.settings.ContextMenuItem
import dev.ujhhgtg.via.data.settings.SearchProviderId
import dev.ujhhgtg.via.data.settings.SearchSuggestionSource
import dev.ujhhgtg.via.data.settings.ShortcutSlot
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.data.settings.VideoGesture
import dev.ujhhgtg.via.search.BuiltinSearchProviders
import dev.ujhhgtg.via.search.SearchProvider
import dev.ujhhgtg.via.search.SearchProviders
import dev.ujhhgtg.via.ui.BrowserMenu
import dev.ujhhgtg.via.ui.behavior.BehaviorPreferences
import dev.ujhhgtg.via.ui.behavior.BrowserActions
import dev.ujhhgtg.via.ui.behavior.labelRes
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaCheckbox
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaDocumentEditor
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.ViaSettingsChoiceRow
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.components.ViaUnsavedChangesDialog
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private fun sha256Digest(vararg values: String?): String {
    val source = values.joinToString("") { it ?: "__NULL__" }
    if (source.isEmpty()) return ""
    return MessageDigest.getInstance("SHA-256").digest(source.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02X".format(it) }
}

// --- Search Settings ---

@Composable
fun SearchSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val settingsRepo = remember(database) { SettingsDataRepository(database) }
    var showSuggestionsDialog by remember { mutableStateOf(false) }

    val settings by preferences.flow.collectAsState()
    val customProviders by remember(settingsRepo) { settingsRepo.observe(SettingsData.SEARCH_ENGINE) }
        .collectAsState(initial = remember(settingsRepo) { settingsRepo.list(SettingsData.SEARCH_ENGINE) })

    val providerName = remember(settings.searchProvider, customProviders, context) {
        when (val id = settings.searchProvider) {
            is SearchProviderId.Custom -> customProviders.firstOrNull { it.id == id.dbId }?.title.orEmpty()
            else -> SearchProviders(context, preferences, database).name(id)
        }
    }
    val suggestionItems = remember {
        listOf(
            SearchSuggestionSource.FAVORITES to R.string.action_favorites,
            SearchSuggestionSource.BOOKMARKS to R.string.action_bookmarks,
            SearchSuggestionSource.OPEN_TABS to R.string.title_open_tabs,
            SearchSuggestionSource.HISTORY to R.string.action_history,
            SearchSuggestionSource.REMOTE to R.string.search,
            SearchSuggestionSource.SEARCH_HISTORY to R.string.search_history,
        )
    }
    val suggestionLabels = suggestionItems.map { stringResource(it.second) }
    val enabledSuggestions = settings.searchSuggestions
    val suggestionSummary = suggestionItems
        .mapIndexedNotNull { idx, (source, _) -> if (source in enabledSuggestions) suggestionLabels[idx] else null }
        .joinToString("/")
        .ifEmpty { null }
    val toolbarEnabled = settings.appFlags and AppFlags.DISABLE_SEARCH_TOOLBAR == 0

    ViaSettingsScaffold(title = stringResource(R.string.search_settings), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.search),
                    summary = providerName,
                    onClick = { navigator.push(ViaRoute.SearchProviders) },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.title_search_suggestions),
                    summary = suggestionSummary,
                    onClick = { showSuggestionsDialog = true },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.search_toolbar),
                    summary = stringResource(if (toolbarEnabled) R.string.enabled else R.string.disabled),
                    onClick = { navigator.push(ViaRoute.SearchToolbarSettings) },
                )
            }
        }
    }

    if (showSuggestionsDialog) {
        ViaAlertDialog(
            onDismissRequest = { showSuggestionsDialog = false },
            title = stringResource(R.string.title_search_suggestions),
            message = stringResource(R.string.message_search_suggestions),
            multiChoiceItems = suggestionLabels,
            initialMultiChoice = suggestionItems.indices.filter { suggestionItems[it].first in enabledSuggestions }.toSet(),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { selected, _ ->
                preferences.searchSuggestions = buildSet {
                    for (idx in selected) suggestionItems.getOrNull(idx)?.first?.let(::add)
                }
            },
        )
    }
}

// --- Search Providers ---

@Composable
fun SearchProvidersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val settingsRepo = remember(database) { SettingsDataRepository(database) }

    var values by remember { mutableStateOf(emptyList<SearchProvider>()) }
    var shortcuts by remember { mutableStateOf(emptyMap<SearchProviderId, String>()) }
    var selectedProvider by remember { mutableStateOf(preferences.searchProvider) }
    var actionTarget by remember { mutableStateOf<SearchProvider?>(null) }

    LaunchedEffect(settingsRepo, preferences) {
        combine(
            settingsRepo.observe(SettingsData.SEARCH_ENGINE),
            preferences.flow.map { it.searchProvider to it.searchShortcuts }.distinctUntilChanged(),
        ) { _, _ -> Unit }.collectLatest {
            val (loadedValues, loadedShortcuts, loadedSelected) = withContext(Dispatchers.IO) {
                val providers = SearchProviders(context, preferences, database)
                Triple(providers.list(), providers.shortcuts(), preferences.searchProvider)
            }
            values = loadedValues
            shortcuts = loadedShortcuts
            selectedProvider = loadedSelected
        }
    }

    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }

    ViaSettingsScaffold(
        title = stringResource(R.string.search),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.action_new),
                onClick = { navigator.push(ViaRoute.SearchProviderEditor(null)) },
            )
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(values, key = { it.id.serialized }) { provider ->
                var rowAnchor by remember { mutableStateOf(IntOffset.Zero) }
                ViaSettingsChoiceRow(
                    title = provider.name,
                    summary = shortcuts[provider.id],
                    checked = provider.id == selectedProvider,
                    onClick = {
                        SearchProviders(context, preferences, database).selectDefault(provider.id)
                        selectedProvider = provider.id
                    },
                    onLongClick = {
                        if (provider.id is SearchProviderId.Builtin) {
                            navigator.push(ViaRoute.SearchProviderEditor(provider.id))
                        } else {
                            actionAnchor = rowAnchor
                            actionTarget = provider
                        }
                    },
                    modifier = Modifier.onGloballyPositioned { rowAnchor = it.popupAnchor() },
                )
            }
        }
    }

    actionTarget?.let { provider ->
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = actionAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_edit)),
                ViaDialogItem(1, stringResource(R.string.action_delete)),
            ),
            onItemClick = { idx ->
                if (idx == 0) {
                    navigator.push(ViaRoute.SearchProviderEditor(provider.id))
                } else {
                    val customId = provider.id as? SearchProviderId.Custom ?: return@ViaAlertDialog
                    val backup = settingsRepo.find(customId.dbId) ?: return@ViaAlertDialog
                    val providers = SearchProviders(context, preferences, database)
                    val wasSelected = preferences.searchProvider == provider.id
                    val oldShortcut = providers.shortcuts()[provider.id]
                    if (wasSelected) providers.selectDefault(BuiltinSearchProviders.DEFAULT)
                    if (settingsRepo.delete(customId.dbId)) {
                        preferences.searchShortcuts = providers.shortcuts().toMutableMap().apply { remove(provider.id) }
                        toast.show(
                            text = resources.getString(R.string.search_engine_deleted),
                            actionText = resources.getString(R.string.undo),
                            action = {
                                if (settingsRepo.restore(backup)) {
                                    if (oldShortcut != null) {
                                        val nextShortcuts = providers.shortcuts().toMutableMap()
                                        if (oldShortcut !in nextShortcuts.values) {
                                            nextShortcuts[provider.id] = oldShortcut
                                            preferences.searchShortcuts = nextShortcuts
                                        }
                                    }
                                    if (wasSelected) providers.selectDefault(provider.id)
                                }
                            },
                        )
                    }
                }
            },
        )
    }
}

// --- Search Provider Editor ---

@Composable
fun SearchProviderEditorScreen(
    editId: SearchProviderId?,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }
    val isBuiltin = editId is SearchProviderId.Builtin

    var item by remember { mutableStateOf(SettingsData()) }
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var shortcut by remember { mutableStateOf("") }
    var shortcuts by remember { mutableStateOf(emptyMap<SearchProviderId, String>()) }
    var initialDigest by remember { mutableStateOf<String?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(editId) {
        val appCtx = context.applicationContext
        val (existing, map) = withContext(Dispatchers.IO) {
            val db = BrowserDatabase.shared(appCtx)
            val providers = SearchProviders(appCtx, preferences, db)
            val found = when (editId) {
                is SearchProviderId.Custom -> SettingsDataRepository(db).find(editId.dbId)
                is SearchProviderId.Builtin -> providers.list().firstOrNull { it.id == editId }
                    ?.let { SettingsData(id = 0, title = it.name) }
                else -> null
            }
            found to providers.shortcuts()
        }
        shortcuts = map
        if (existing != null && editId != null) {
            item = existing
            title = existing.title.orEmpty()
            url = existing.content.orEmpty()
            shortcut = shortcuts[editId].orEmpty()
            initialDigest = sha256Digest(existing.title, existing.content, shortcuts[editId].orEmpty())
        }
    }

    fun cleanTitle() = title.replace(Regex("[\\t\\n\\r\\u00a0]+"), " ").trim()
    fun cleanUrl(): String? = if (isBuiltin) null else url.trim().let {
        if (it.isNotEmpty() && ':' !in it) UrlResolver.normalizeInput(it) else it
    }
    fun cleanShortcut() = shortcut.trim().lowercase(Locale.ROOT)
    fun isUnchanged(): Boolean {
        val d = sha256Digest(cleanTitle(), cleanUrl(), cleanShortcut())
        return (initialDigest == null && d.isEmpty()) || d == initialDigest
    }

    fun finishSave(id: SearchProviderId, sc: String) {
        shortcuts = shortcuts + (id to sc)
        preferences.searchShortcuts = shortcuts
        if (id is SearchProviderId.Custom && preferences.searchProvider == id) {
            SearchProviders(context, preferences, BrowserDatabase.shared(context)).selectDefault(id)
        }
        onBack()
    }

    fun save(confirm: Boolean) {
        if (isUnchanged()) {
            onBack()
            return
        }
        if (confirm) {
            showUnsavedDialog = true
            return
        }
        val sc = cleanShortcut()
        if (sc.codePointCount(0, sc.length) > 16 || sc.any(Character::isWhitespace)) {
            toast.show(resources.getString(R.string.search_shortcut_invalid))
            return
        }
        if (sc.isNotEmpty() && shortcuts.any { it.key != editId && it.value == sc }) {
            toast.show(resources.getString(R.string.search_shortcut_duplicate))
            return
        }
        if (editId is SearchProviderId.Builtin) {
            finishSave(editId, sc)
            return
        }
        val t = cleanTitle()
        val u = cleanUrl().orEmpty()
        if (t.isEmpty()) {
            toast.show(resources.getString(R.string.title_can_not_be_empty))
            return
        }
        if (u.isEmpty()) {
            toast.show(resources.getString(R.string.is_required, resources.getString(R.string.info_url)))
            return
        }
        val lower = u.lowercase(Locale.ROOT)
        if (u.length >= 10 && listOf("via.search", "v://search", "via://search").any(lower::contains)) {
            toast.show(resources.getString(R.string.url_is_invalid))
            return
        }
        val appCtx = context.applicationContext
        scope.launch {
            val savedId = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val updated = item.copy(
                    title = t,
                    content = u,
                    lastUpdatedAt = now,
                    createdAt = if (item.id > 0) item.createdAt else now,
                    type = SettingsData.SEARCH_ENGINE,
                )
                SettingsDataRepository(BrowserDatabase.shared(appCtx)).save(updated)
            }
            finishSave(SearchProviderId.Custom(savedId), sc)
        }
    }

    BackHandler(enabled = !isUnchanged()) { save(true) }

    ViaSettingsScaffold(
        title = stringResource(if (editId != null) R.string.action_edit else R.string.action_new),
        onBack = { save(true) },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.action_save), onClick = { save(false) })
        },
    ) { bottomPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            ViaTextField(
                value = title,
                onValueChange = { title = it },
                hint = stringResource(R.string.hint_title),
                enabled = !isBuiltin,
                singleLine = true,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            if (!isBuiltin) {
                ViaTextField(
                    value = url,
                    onValueChange = { url = it },
                    hint = stringResource(R.string.info_url),
                    singleLine = false,
                    minLines = 5,
                    maxLines = 5,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            ViaTextField(
                value = shortcut,
                onValueChange = { shortcut = it },
                hint = stringResource(R.string.search_shortcut),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save(false) }),
            )
            Spacer(modifier = Modifier.height(6.dp))
            BasicText(
                text = stringResource(R.string.search_shortcut_description),
                style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
            )
        }
    }

    if (showUnsavedDialog) {
        ViaAlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = stringResource(R.string.message),
            message = stringResource(R.string.modified_content_has_not_been_saved_message),
            positiveText = stringResource(R.string.save_and_exit),
            negativeText = stringResource(R.string.exit),
            onPositiveClick = { _, _ -> save(false) },
            onNegativeClick = onBack,
        )
    }
}

// --- Search Toolbar Settings (with drag-handle reordering) ---

@Composable
fun SearchToolbarSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val density = LocalDensity.current

    var enabled by remember { mutableStateOf(preferences.appFlags and AppFlags.DISABLE_SEARCH_TOOLBAR == 0) }
    val excluded = remember {
        mutableStateListOf<SearchProviderId>().apply { addAll(preferences.searchToolBarDisabled) }
    }
    val engines = remember {
        mutableStateListOf<SearchProvider>().apply {
            val order = preferences.searchToolBarOrder
            addAll(
                SearchProviders(context, preferences, BrowserDatabase.shared(context)).list()
                    .sortedBy { order.indexOf(it.id).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE },
            )
        }
    }

    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumY by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(density) { 64.dp.toPx() }

    fun persistOrder() {
        preferences.searchToolBarOrder = engines.map { it.id }
    }

    fun persistExcluded() {
        preferences.searchToolBarDisabled = engines
            .filter { it.id != preferences.searchProvider && it.id in excluded }
            .mapTo(LinkedHashSet()) { it.id }
    }

    ViaSettingsScaffold(title = stringResource(R.string.search_toolbar), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item(key = "enable") {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.enable_search_toobar),
                    checked = enabled,
                    onClick = {
                        enabled = !enabled
                        preferences.appFlags = preferences.appFlags xor AppFlags.DISABLE_SEARCH_TOOLBAR
                    },
                )
            }
            item(key = "heading") { ViaSettingsHeading(stringResource(R.string.search_engines)) }
            itemsIndexed(engines, key = { _, p -> p.id.serialized }) { index, provider ->
                val isDefault = provider.id == preferences.searchProvider
                val isChecked = isDefault || provider.id !in excluded
                val isDragging = draggingIndex == index

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (isDragging) Modifier.background(ViaTheme.colors.highlight) else Modifier)
                        .clickable(enabled = enabled) {
                            if (!isDefault) {
                                if (isChecked) excluded.add(provider.id) else excluded.remove(provider.id)
                                persistExcluded()
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                        .alpha(if (enabled) 1f else 0.5f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = provider.name,
                            style = ViaTheme.typography.rowTitle.copy(color = ViaTheme.colors.primaryText),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isDefault) {
                            BasicText(
                                text = stringResource(R.string.default_set),
                                style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .padding(end = 16.dp)
                            .pointerInput(enabled) {
                                if (!enabled) return@pointerInput
                                detectDragGestures(
                                    onDragStart = {
                                        draggingIndex = engines.indexOfFirst { it.id == provider.id }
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
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumY += dragAmount.y
                                        val cur = draggingIndex
                                        if (cur in engines.indices) {
                                            if (dragAccumY > rowHeightPx * 0.7f && cur < engines.lastIndex) {
                                                engines.add(cur + 1, engines.removeAt(cur))
                                                draggingIndex = cur + 1
                                                dragAccumY -= rowHeightPx
                                            } else if (dragAccumY < -rowHeightPx * 0.7f && cur > 0) {
                                                engines.add(cur - 1, engines.removeAt(cur))
                                                draggingIndex = cur - 1
                                                dragAccumY += rowHeightPx
                                            }
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        ViaSkinIcon(
                            resId = R.drawable.drag_handle,
                            contentDescription = null,
                            tint = ViaTheme.colors.subtle,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    ViaCheckbox(checked = isChecked, enabled = enabled)
                }
            }
        }
    }
}

// --- Gestures & Action Picker & Keyboard Shortcuts ---

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GesturesSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val behavior = remember(context) { BehaviorPreferences(BrowserPreferences(context)) }

    var backForward by remember { mutableStateOf(behavior.backForwardGesture) }
    var volumeScroll by remember { mutableStateOf(behavior.volumeScroll) }
    var enabledVideoGestures by remember { mutableStateOf(behavior.videoGestures) }
    var showVideoGesturesDialog by remember { mutableStateOf(false) }
    var swipeOffsetX by remember { mutableFloatStateOf(0f) }

    fun openPicker(slot: ShortcutSlot) {
        navigator.push(ViaRoute.GestureAction(selectedAction = behavior.longPressAction(slot), slot = slot))
    }

    ViaSettingsScaffold(title = stringResource(R.string.settings_operation), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.back_forward_gesture),
                    checked = backForward,
                    onClick = {
                        backForward = !backForward
                        behavior.backForwardGesture = backForward
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.volume),
                    checked = volumeScroll,
                    onClick = {
                        volumeScroll = !volumeScroll
                        behavior.volumeScroll = volumeScroll
                    },
                )
            }
            item {
                val enabledLabels = VideoGesture.entries
                    .filter { it in enabledVideoGestures }
                    .map { stringResource(it.labelRes) }
                ViaSettingsRow(
                    title = stringResource(R.string.video_player_gestures),
                    summary = if (enabledLabels.isEmpty()) stringResource(R.string.disabled) else enabledLabels.joinToString(", "),
                    onClick = { showVideoGesturesDialog = true },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.keyboard_shortcuts),
                    onClick = { navigator.push(ViaRoute.KeyboardShortcuts) },
                )
            }
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    BasicText(
                        text = stringResource(R.string.toolbar_settings_hint),
                        style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    val swipeLimitPx = with(LocalDensity.current) { 72.dp.toPx() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        val fraction = (swipeOffsetX / swipeLimitPx).coerceIn(-1f, 1f)
                                        if (abs(fraction) >= 0.8f) {
                                            openPicker(if (fraction > 0f) ShortcutSlot.TOOLBAR_SWIPE_LEFT else ShortcutSlot.TOOLBAR_SWIPE_RIGHT)
                                        }
                                        swipeOffsetX = 0f
                                    },
                                    onDragCancel = { swipeOffsetX = 0f },
                                    onHorizontalDrag = { _, delta ->
                                        swipeOffsetX = (swipeOffsetX + delta).coerceIn(-swipeLimitPx, swipeLimitPx)
                                    },
                                )
                            }
                            .offset { IntOffset(swipeOffsetX.roundToInt(), 0) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icons = listOf(
                            ShortcutSlot.BACK to R.drawable.chevron_left,
                            ShortcutSlot.FORWARD to R.drawable.chevron_right,
                            ShortcutSlot.HOME to R.drawable.house,
                            ShortcutSlot.TABS to R.drawable.tab_square,
                            ShortcutSlot.MENU to R.drawable.menu,
                        )
                        icons.forEach { (slot, iconRes) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                                    .combinedClickable(
                                        onClick = { openPicker(slot) },
                                        onLongClick = {
                                            val label = BrowserActions.title(context, behavior.longPressAction(slot))
                                            toast.show(
                                                text = label,
                                                actionText = resources.getString(R.string.action_modify),
                                                action = { openPicker(slot) },
                                            )
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                ViaSkinIcon(iconRes, null, tint = ViaTheme.colors.subtle, modifier = Modifier.size(22.dp))
                                if (slot == ShortcutSlot.TABS) {
                                    BasicText(
                                        text = "1",
                                        style = ViaTheme.typography.menuLabel.copy(
                                            color = ViaTheme.colors.subtle,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVideoGesturesDialog) {
        val allGestures = VideoGesture.entries
        val initialSelected = allGestures.indices.filter { allGestures[it] in enabledVideoGestures }.toSet()
        ViaAlertDialog(
            onDismissRequest = { showVideoGesturesDialog = false },
            title = stringResource(R.string.video_player_gestures),
            multiChoiceItems = allGestures.map { stringResource(it.labelRes) },
            initialMultiChoice = initialSelected,
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { selected, _ ->
                val next = buildSet {
                    for (idx in selected) allGestures.getOrNull(idx)?.let(::add)
                }
                enabledVideoGestures = next
                behavior.videoGestures = next
            },
        )
    }
}

private sealed interface GestureActionEntry {
    data class Heading(val title: String) : GestureActionEntry
    data class Choice(val action: BrowserAction, val title: String) : GestureActionEntry
}

@Composable
fun GestureActionScreen(
    selectedAction: BrowserAction,
    slot: ShortcutSlot,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val behavior = remember(context) { BehaviorPreferences(BrowserPreferences(context)) }

    val entries = remember(context) {
        buildList {
            fun addAction(action: BrowserAction) {
                add(GestureActionEntry.Choice(action, BrowserActions.title(context, action)))
            }
            addAction(BrowserAction.NONE)
            add(GestureActionEntry.Heading(resources.getString(R.string.tab_actions)))
            listOf(
                BrowserAction.NEW_TAB, BrowserAction.PREVIOUS_TAB, BrowserAction.NEXT_TAB,
                BrowserAction.GO_BACK, BrowserAction.GO_FORWARD, BrowserAction.CLOSE_TAB,
                BrowserAction.CLOSE_ALL_TABS, BrowserAction.DUPLICATE_TAB,
            ).forEach(::addAction)
            add(GestureActionEntry.Heading(resources.getString(R.string.feature_actions)))
            listOf(
                BrowserAction.BOOKMARKS, BrowserAction.BOOKMARKS_DIALOG, BrowserAction.HISTORY,
                BrowserAction.DOWNLOADS, BrowserAction.SETTINGS, BrowserAction.FIND,
                BrowserAction.TRANSLATE, BrowserAction.READ_ALOUD, BrowserAction.READER_MODE,
            ).forEach(::addAction)
            add(GestureActionEntry.Heading(resources.getString(R.string.address_bar_actions)))
            addAction(BrowserAction.ADDRESS_INPUT)
            add(GestureActionEntry.Heading(resources.getString(R.string.webpage_actions)))
            listOf(
                BrowserAction.SAVE_PAGE, BrowserAction.RELOAD, BrowserAction.VIEW_SOURCE,
                BrowserAction.ADD_BOOKMARK, BrowserAction.PAGE_DOWN, BrowserAction.PAGE_UP,
                BrowserAction.SCROLL_TOP, BrowserAction.SCROLL_BOTTOM,
            ).forEach(::addAction)
        }
    }

    val initialIdx = remember(entries, selectedAction) {
        entries.indexOfFirst { it is GestureActionEntry.Choice && it.action == selectedAction }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIdx)

    ViaSettingsScaffold(title = stringResource(R.string.select_action), onBack = onBack) { bottomPadding ->
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(entries) { entry ->
                when (entry) {
                    is GestureActionEntry.Heading -> ViaSettingsHeading(entry.title)
                    is GestureActionEntry.Choice -> ViaSettingsChoiceRow(
                        title = entry.title,
                        checked = entry.action == selectedAction,
                        onClick = {
                            behavior.setLongPressAction(slot, entry.action)
                            onBack()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun KeyboardShortcutsScreen(onBack: () -> Unit) {
    val shortcuts = remember {
        listOf(
            "Ctrl + t" to R.string.action_new_tab,
            "Ctrl + Tab" to R.string.operation_nexttab,
            "Ctrl + Shift + Tab" to R.string.operation_lasttab,
            "Alt + ←" to R.string.operation_goback,
            "Alt + →" to R.string.operation_goforward,
            "Ctrl + w" to R.string.operation_closetab,
            "Alt + f" to R.string.desc_menu,
            "Ctrl + Shift + b" to R.string.action_bookmarks,
            "Ctrl + h" to R.string.action_history,
            "Ctrl + f" to R.string.action_find,
            "Ctrl + l" to R.string.operation_input,
            "F5 / Ctrl + r" to R.string.operation_reload,
            "Ctrl + u" to R.string.action_source,
            "Ctrl + d" to R.string.action_add_bookmark,
        )
    }

    ViaSettingsScaffold(title = stringResource(R.string.keyboard_shortcuts), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(shortcuts) { (chord, labelRes) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = chord,
                        style = ViaTheme.typography.rowTitle.copy(
                            color = ViaTheme.colors.primaryText,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    BasicText(
                        text = stringResource(labelRes),
                        style = ViaTheme.typography.rowTitle.copy(
                            color = ViaTheme.colors.primaryText,
                            textAlign = TextAlign.End,
                        ),
                    )
                }
            }
        }
    }
}

// --- Menu Customization & Context Menu ---

@Composable
fun MenuCustomizationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val behavior = remember(preferences) { BehaviorPreferences(preferences) }

    val displayed = remember { mutableStateListOf<BrowserMenuItem>() }
    val hidden = remember { mutableStateListOf<BrowserMenuItem>() }
    var showResetDialog by remember { mutableStateOf(false) }

    fun loadMenus() {
        displayed.clear()
        hidden.clear()
        val available = BrowserMenu.entries.keys.toMutableSet()
        val shown = preferences.displayedMenus ?: BrowserMenu.defaults
        for (item in shown) if (available.remove(item)) displayed.add(item)
        for (item in preferences.hiddenMenus.orEmpty()) {
            if (available.remove(item)) hidden.add(item)
        }
        hidden.addAll(available)
        if (hidden.remove(BrowserMenuItem.SETTINGS) || BrowserMenuItem.SETTINGS !in displayed) {
            displayed.add(BrowserMenuItem.SETTINGS)
        }
    }

    val grid = rememberLazyGridState()
    var draggedItem by remember { mutableStateOf<BrowserMenuItem?>(null) }
    var dragCenter by remember { mutableStateOf(Offset.Zero) }
    fun cellAt(point: Offset) = grid.layoutInfo.visibleItemsInfo.firstOrNull { cell ->
        point.x.toInt() in cell.offset.x until cell.offset.x + cell.size.width &&
            point.y.toInt() in cell.offset.y until cell.offset.y + cell.size.height
    }

    fun move(item: BrowserMenuItem, target: Int) {
        if (target == 0 || item == BrowserMenuItem.SETTINGS && target > displayed.size) return
        val shown = displayed.remove(item)
        if (!shown) hidden.remove(item)
        val separator = displayed.size + 1
        if (target < separator || target == separator && shown) {
            displayed.add((target - 1).coerceIn(0, displayed.size), item)
        } else {
            hidden.add((target - separator - 1).coerceIn(0, hidden.size), item)
        }
    }

    fun save() = behavior.reorderMenus(displayed.toList(), hidden.toList())
    LaunchedEffect(Unit) { loadMenus() }
    DisposableEffect(Unit) { onDispose { save() } }

    @Composable
    fun MenuCell(item: BrowserMenuItem, modifier: Modifier) {
        val entry = BrowserMenu.entries.getValue(item)
        val dragging = item == draggedItem
        Column(
            modifier = modifier.fillMaxWidth().zIndex(if (dragging) 1f else 0f)
                .graphicsLayer {
                    if (dragging) {
                        grid.layoutInfo.visibleItemsInfo.firstOrNull { it.key == item.id }?.let {
                            translationX = dragCenter.x - it.offset.x - it.size.width / 2f
                            translationY = dragCenter.y - it.offset.y - it.size.height / 2f
                        }
                    }
                }
                .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                .clickable(enabled = item != BrowserMenuItem.SETTINGS) {
                    if (displayed.remove(item)) hidden.add(0, item)
                    else if (hidden.remove(item)) displayed.add(item)
                    save()
                }
                .padding(horizontal = 5.dp, vertical = 15.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BrowserMenuLabel(entry.icon, entry.title(context))
        }
    }

    ViaSettingsScaffold(
        title = stringResource(R.string.customize_menu),
        onBack = {
            behavior.reorderMenus(displayed.toList(), hidden.toList())
            onBack()
        },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.action_reset), onClick = { showResetDialog = true })
        },
    ) { bottomPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            state = grid,
            modifier = Modifier.fillMaxSize().pointerInput(grid) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { point ->
                        cellAt(point)?.let { cell ->
                            draggedItem = (cell.key as? String)?.let(BrowserMenuItem::fromId)
                            dragCenter = Offset(cell.offset.x + cell.size.width / 2f, cell.offset.y + cell.size.height / 2f)
                        }
                    },
                    onDragCancel = { draggedItem = null },
                    onDragEnd = { draggedItem = null; save() },
                ) { change, delta ->
                    draggedItem?.let { item ->
                        change.consume()
                        dragCenter += delta
                        val target = cellAt(dragCenter)
                        if (target != null && target.key != item.id) move(item, target.index)
                    }
                }
            },
            contentPadding = bottomPadding,
        ) {
            item(span = { GridItemSpan(5) }) {
                BasicText(
                    text = stringResource(R.string.hold_and_drag_to_rearrange_items),
                    style = ViaTheme.typography.rowTitle.copy(
                        color = ViaTheme.colors.secondaryText,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }
            items(displayed, key = { it.id }) { item ->
                MenuCell(item, if (item == draggedItem) Modifier else Modifier.animateItem())
            }
            item(span = { GridItemSpan(5) }) {
                BasicText(
                    text = stringResource(R.string.hold_and_drag_or_tap_to_add_item),
                    style = ViaTheme.typography.rowTitle.copy(
                        color = ViaTheme.colors.secondaryText,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }
            items(hidden, key = { it.id }) { item ->
                MenuCell(item, if (item == draggedItem) Modifier else Modifier.animateItem())
            }
        }
    }

    if (showResetDialog) {
        ViaAlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = stringResource(R.string.reset_to_default_settings),
            message = stringResource(R.string.dialog_sure),
            positiveText = stringResource(R.string.action_reset),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                behavior.resetMenus()
                loadMenus()
            },
        )
    }
}

@Composable
fun ContextMenuSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val behavior = remember(context) { BehaviorPreferences(BrowserPreferences(context)) }
    val entries = remember {
        listOf(
            ContextMenuItem.OPEN_IN_BACKGROUND to R.string.action_open_in_background,
            ContextMenuItem.OPEN_IN_NEW to R.string.action_open_in_new,
            ContextMenuItem.VIEW_IMAGE to R.string.action_view_image,
            ContextMenuItem.SAVE_IMAGE to R.string.action_save_img,
            ContextMenuItem.DOWNLOAD_IMAGE to R.string.action_download_image,
            ContextMenuItem.COPY_IMAGE to R.string.copy_image,
            ContextMenuItem.SHARE_IMAGE to R.string.share_image,
            ContextMenuItem.SEARCH_BY_IMAGE to R.string.search_by_image,
            ContextMenuItem.PICTURE_MODE to R.string.action_pic_mode,
            ContextMenuItem.PAGE_INFO to R.string.action_page_info,
            ContextMenuItem.MARK to R.string.action_mark,
            ContextMenuItem.COPY_LINK_TEXT to R.string.action_copy_link_text,
            ContextMenuItem.SCAN_QR to R.string.scan_qr_code,
            ContextMenuItem.COPY_LINK to R.string.action_copy,
            ContextMenuItem.SHARE_LINK to R.string.action_share,
        )
    }
    var tick by remember { mutableIntStateOf(0) }
    var showReset by remember { mutableStateOf(false) }

    ViaSettingsScaffold(
        title = stringResource(R.string.customize_context_menu),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.action_reset), onClick = { showReset = true })
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(entries, key = { it.first.id }) { (item, labelRes) ->
                val checked = remember(tick) { behavior.contextMenuVisible(item) }
                ViaSettingsToggleRow(
                    title = stringResource(labelRes),
                    checked = checked,
                    onClick = {
                        behavior.setContextMenuVisible(item, !checked)
                        tick++
                    },
                )
            }
        }
    }

    if (showReset) {
        ViaAlertDialog(
            onDismissRequest = { showReset = false },
            title = stringResource(R.string.reset_to_default_settings),
            message = stringResource(R.string.dialog_sure),
            positiveText = stringResource(R.string.action_reset),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                behavior.resetContextMenus()
                tick++
            },
        )
    }
}

// --- User Agent Settings & Editor ---

private data class UserAgentRow(val id: UserAgentId, val title: String, val content: String?)

@Composable
fun UserAgentSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val settingsRepo = remember(database) { SettingsDataRepository(database) }

    val builtins = remember(resources) {
        BuiltinUserAgent.entries.map { preset ->
            UserAgentRow(
                id = UserAgentId.Builtin(preset),
                title = resources.getString(UserAgentPolicy.labelRes(preset)),
                content = UserAgentPolicy.presetValue(preset),
            )
        }
    }
    val customEntries by remember(settingsRepo) {
        settingsRepo.observe(SettingsData.USER_AGENT)
    }.collectAsState(initial = remember(settingsRepo) { settingsRepo.list(SettingsData.USER_AGENT) })
    val agents = remember(builtins, customEntries) {
        builtins + customEntries.map { entry ->
            UserAgentRow(UserAgentId.Custom(entry.id), entry.title.orEmpty(), entry.content)
        }
    }
    var selected by remember { mutableStateOf(preferences.userAgentChoice) }
    var duaChoice by remember { mutableStateOf(preferences.duaChoice) }
    var uaReduction by remember { mutableStateOf(preferences.userAgentReduction) }
    var showDesktopDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<UserAgentRow?>(null) }

    fun select(item: UserAgentRow) {
        selected = item.id
        preferences.userAgentChoice = item.id
        if (item.id !is UserAgentId.Builtin) preferences.userAgent = item.content.orEmpty()
    }

    fun selectDesktop(item: UserAgentRow) {
        duaChoice = item.id
        preferences.duaChoice = item.id
        if (item.id !is UserAgentId.Builtin) preferences.duaString = item.content
    }

    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }

    ViaSettingsScaffold(
        title = stringResource(R.string.agent),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.action_new),
                onClick = { navigator.push(ViaRoute.UserAgentEditor(0)) },
            )
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            items(agents, key = { it.id.serialized }) { item ->
                var rowAnchor by remember { mutableStateOf(IntOffset.Zero) }
                ViaSettingsChoiceRow(
                    title = item.title,
                    checked = item.id == selected,
                    onClick = { if (item.id != selected) select(item) },
                    onLongClick = if (item.id is UserAgentId.Custom) {
                        {
                            actionAnchor = rowAnchor
                            actionTarget = item
                        }
                    } else null,
                    modifier = Modifier.onGloballyPositioned { rowAnchor = it.popupAnchor() },
                )
            }
            item { ViaSettingsHeading(stringResource(R.string.settings_advanced)) }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.user_agent_in_desktop_mode),
                    summary = agents.firstOrNull { it.id == duaChoice }?.title.orEmpty(),
                    onClick = { showDesktopDialog = true },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.user_agent_reduction),
                    summary = stringResource(R.string.user_agent_reduction_description),
                    checked = uaReduction,
                    onClick = {
                        uaReduction = !uaReduction
                        preferences.userAgentReduction = uaReduction
                    },
                )
            }
        }
    }

    if (showDesktopDialog) {
        val choices = agents.filter {
            it.id is UserAgentId.Custom || (it.id is UserAgentId.Builtin && it.id.preset in BuiltinUserAgent.DESKTOP_PRESETS)
        }
        ViaAlertDialog(
            onDismissRequest = { showDesktopDialog = false },
            title = stringResource(R.string.user_agent_in_desktop_mode),
            singleChoiceItems = choices.map { it.title },
            selectedSingleChoice = choices.indexOfFirst { it.id == duaChoice }.coerceAtLeast(0),
            onSingleChoiceSelect = { pos -> selectDesktop(choices[pos]) },
        )
    }

    actionTarget?.let { target ->
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = actionAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_edit)),
                ViaDialogItem(1, stringResource(R.string.action_delete)),
            ),
            onItemClick = { pos ->
                val customId = target.id as? UserAgentId.Custom ?: return@ViaAlertDialog
                if (pos == 0) navigator.push(ViaRoute.UserAgentEditor(customId.dbId))
                else {
                    val backup = settingsRepo.find(customId.dbId) ?: return@ViaAlertDialog
                    val wasSelected = target.id == selected
                    val wasDesktopSelected = target.id == duaChoice
                    val oldDuaString = preferences.duaString
                    val fallback = agents.firstOrNull { it.id == UserAgentId.DEFAULT } ?: agents.firstOrNull()
                    if (wasSelected && fallback != null) select(fallback)
                    if (wasDesktopSelected && fallback != null) {
                        selectDesktop(fallback)
                        preferences.duaString = null
                    }
                    if (settingsRepo.delete(customId.dbId)) {
                        toast.show(
                            text = resources.getString(R.string.user_agent_deleted),
                            actionText = resources.getString(R.string.undo),
                            action = {
                                if (settingsRepo.restore(backup)) {
                                    if (wasSelected) select(target)
                                    if (wasDesktopSelected) {
                                        selectDesktop(target)
                                        if (oldDuaString != null) preferences.duaString = oldDuaString
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )
    }
}

@Composable
fun UserAgentEditorScreen(
    editId: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val scope = rememberCoroutineScope()

    var item by remember { mutableStateOf(SettingsData()) }
    var title by remember { mutableStateOf("") }
    var agent by remember { mutableStateOf("") }
    var initialDigest by remember { mutableStateOf<String?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(editId) {
        if (editId > 0) {
            val appCtx = context.applicationContext
            val existing = withContext(Dispatchers.IO) {
                SettingsDataRepository(BrowserDatabase.shared(appCtx)).find(editId)
            }
            if (existing != null) {
                item = existing
                title = existing.title.orEmpty()
                agent = existing.content.orEmpty()
                initialDigest = sha256Digest(existing.title, existing.content)
            }
        }
    }

    fun cleanTitle() = buildString {
        title.forEach { ch ->
            if (!Character.isWhitespace(ch)) append(if (ch.code == 160) ' ' else ch)
            else if (ch != '\r') append(' ')
        }
    }.trim()

    fun cleanAgent() = agent.replace(Regex("[\\t\\n\\r]+"), " ").trim()
    fun isUnchanged(): Boolean {
        val d = sha256Digest(cleanTitle(), cleanAgent())
        return (initialDigest == null && d.isEmpty()) || d == initialDigest
    }

    fun save(confirm: Boolean) {
        if (isUnchanged()) {
            onBack()
            return
        }
        if (confirm) {
            showUnsavedDialog = true
            return
        }
        val t = cleanTitle()
        val a = cleanAgent()
        if (t.isEmpty()) {
            toast.show(resources.getString(R.string.title_can_not_be_empty))
            return
        }
        if (a.isEmpty()) {
            toast.show(resources.getString(R.string.user_agent_can_not_be_empty))
            return
        }
        val appCtx = context.applicationContext
        scope.launch {
            val savedId = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val repo = SettingsDataRepository(BrowserDatabase.shared(appCtx))
                val toSave = if (item.id > 0) {
                    item.copy(title = t, content = a, lastUpdatedAt = now)
                } else {
                    item.copy(title = t, content = a, lastUpdatedAt = now, createdAt = now, type = SettingsData.USER_AGENT)
                }
                repo.save(toSave)
            }
            if (savedId > 0) {
                val targetId = UserAgentId.Custom(savedId)
                if (preferences.userAgentChoice == targetId) preferences.userAgent = a
                if (preferences.duaChoice == targetId) preferences.duaString = a
            }
            onBack()
        }
    }

    BackHandler(enabled = !isUnchanged()) { save(true) }

    ViaSettingsScaffold(
        title = stringResource(if (editId > 0) R.string.action_edit else R.string.action_new),
        onBack = { save(true) },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.action_save), onClick = { save(false) })
        },
    ) { bottomPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            ViaTextField(
                value = title,
                onValueChange = { title = it },
                hint = stringResource(R.string.hint_title),
                singleLine = true,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            ViaTextField(
                value = agent,
                onValueChange = { agent = it },
                hint = stringResource(R.string.agent),
                singleLine = false,
                minLines = 5,
                maxLines = 5,
            )
        }
    }

    if (showUnsavedDialog) {
        ViaAlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = stringResource(R.string.message),
            message = stringResource(R.string.modified_content_has_not_been_saved_message),
            positiveText = stringResource(R.string.save_and_exit),
            negativeText = stringResource(R.string.exit),
            onPositiveClick = { _, _ -> save(false) },
            onNegativeClick = onBack,
        )
    }
}

// --- Text Editor ---

@Composable
fun TextEditorScreen(
    title: String,
    initialText: String,
    hint: String,
    monospace: Boolean,
    onSave: (String) -> Unit,
    onBack: () -> Unit,
) {
    val textState = remember(initialText) { TextFieldState(initialText) }
    val initialDigest = remember(initialText) { sha256Digest(initialText) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    fun isUnchanged() = sha256Digest(textState.text.toString()) == initialDigest

    fun save(confirm: Boolean) {
        val currentText = textState.text.toString()
        if (isUnchanged()) {
            if (!confirm) onSave(currentText)
            onBack()
            return
        }
        if (confirm) {
            showUnsavedDialog = true
        } else {
            onSave(currentText)
            onBack()
        }
    }

    BackHandler(enabled = !isUnchanged()) { save(true) }

    ViaSettingsScaffold(
        title = title.ifEmpty { stringResource(R.string.untitled) },
        onBack = { save(true) },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.action_save), onClick = { save(false) })
        },
    ) { bottomPadding ->
        ViaDocumentEditor(
            state = textState,
            hint = hint,
            contentPadding = PaddingValues(16.dp),
            bottomPadding = bottomPadding,
            monospace = monospace,
        )
    }

    if (showUnsavedDialog) {
        ViaUnsavedChangesDialog(
            onDismissRequest = { showUnsavedDialog = false },
            onSaveAndExit = { save(false) },
            onDiscardAndExit = onBack,
        )
    }
}

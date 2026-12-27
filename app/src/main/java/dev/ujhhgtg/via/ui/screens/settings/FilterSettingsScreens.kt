package dev.ujhhgtg.via.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.browser.UrlParser
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.browser.filter.FilterEngine
import dev.ujhhgtg.via.browser.filter.FilterStore
import dev.ujhhgtg.via.browser.filter.FilterSubscriptionUpdater
import dev.ujhhgtg.via.browser.script.BuiltinExpandScript
import dev.ujhhgtg.via.common.StagedDeletion
import dev.ujhhgtg.via.common.StagedFileTrash
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.AppFlags
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaDocumentEditor
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.ViaFastScrollBar
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaSettingsEmptyState
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.components.ViaUnsavedChangesDialog
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BlockAdsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val preferences = remember(context) { BrowserPreferences(context) }

    var adBlocking by remember { mutableStateOf(preferences.adBlocking) }
    var builtInFilters by remember { mutableStateOf(preferences.appFlags and AppFlags.BUILTIN_FILTERS != 0) }
    var expandContent by remember { mutableStateOf(BuiltinExpandScript.enabled(context)) }

    val savedData = remember(adBlocking) {
        val bytes = preferences.savedDataKiB * 1024.0
        val (amount, unit) = when {
            bytes >= 858993459.2 -> bytes / 1073741824.0 to "GB"
            bytes >= 838860.8 -> bytes / 1048576.0 to "MB"
            bytes >= 819.2 -> bytes / 1024.0 to "KB"
            else -> bytes to "B"
        }
        String.format(Locale.ROOT, "%.1f %s", amount, unit)
    }

    ViaSettingsScaffold(title = stringResource(R.string.block_ads), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.block_ads),
                    summary = if (adBlocking) {
                        pluralStringResource(R.plurals.adblock_info, preferences.adBlockedTimes, preferences.adBlockedTimes, savedData)
                    } else {
                        stringResource(R.string.disable)
                    },
                    checked = adBlocking,
                    onClick = {
                        adBlocking = !adBlocking
                        preferences.adBlocking = adBlocking
                        bridge.reloadPreferences()
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.enable_built_in_filters),
                    summary = stringResource(R.string.enable_built_in_filters_description),
                    checked = builtInFilters,
                    disabled = !adBlocking,
                    onClick = {
                        builtInFilters = !builtInFilters
                        preferences.appFlags = preferences.appFlags xor AppFlags.BUILTIN_FILTERS
                        bridge.reloadPreferences()
                    },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.custom_filters),
                    summary = stringResource(R.string.custom_filters_description),
                    disabled = !adBlocking,
                    onClick = { navigator.push(ViaRoute.CustomFilters) },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.filter_subscriptions),
                    summary = stringResource(R.string.filter_subscriptions_description),
                    disabled = !adBlocking,
                    onClick = { navigator.push(ViaRoute.FilterSubscriptions) },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.expand_web_content_automatically),
                    summary = stringResource(R.string.expand_web_content_automatically_description),
                    checked = expandContent,
                    disabled = !adBlocking || preferences.webFlags and WebFlags.DISABLE_SCRIPTS != 0L,
                    onClick = {
                        expandContent = !expandContent
                        BuiltinExpandScript.setEnabled(context, expandContent)
                        bridge.reloadPreferences()
                    },
                )
            }
        }
    }
}

@Composable
fun FilterSubscriptionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val store = remember(context) { FilterStore(context) }
    val preferences = remember(context) { BrowserPreferences(context) }

    val intervals = remember { longArrayOf(0, 1, 3, 7, 15) }
    val intervalLabels = listOf(
        stringResource(R.string.never),
        stringResource(R.string.every_day),
        stringResource(R.string.every_3_days),
        stringResource(R.string.every_week),
        stringResource(R.string.every_15_days),
    )

    var records by remember {
        mutableStateOf(if (store.hasSavedSubscriptions) store.readSubscriptions() else store.defaultSubscriptions())
    }
    var intervalIdx by remember {
        mutableIntStateOf(
            intervals.indexOfLast { preferences.filterSubscriptionUpdateInterval >= it * 86_400_000L }
                .coerceAtLeast(0),
        )
    }
    var updating by remember { mutableStateOf(false) }

    var showIntervalDialog by remember { mutableStateOf(false) }
    var showAddChooser by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<Pair<Boolean, FilterStore.Subscription?>?>(null) }
    var actionTarget by remember { mutableStateOf<FilterStore.Subscription?>(null) }
    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }

    fun persist(next: List<FilterStore.Subscription>) {
        records = next
        store.writeSubscriptions(next)
        bridge.reloadPreferences()
    }

    fun runUpdate(selected: List<FilterStore.Subscription>, all: Boolean) {
        if (selected.isEmpty() || (all && updating)) return
        if (all) {
            updating = true
            preferences.filterSubscriptionLastUpdated = System.currentTimeMillis()
        }
        toast.show(resources.getString(if (all) R.string.download_pending else R.string.update_pending))
        applicationIoScope.launch {
            var anyUpdated = false
            for (item in selected) {
                val updated = try {
                    FilterSubscriptionUpdater.update(store, item)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    continue
                }
                withContext(Dispatchers.Main) {
                    val idx = records.indexOfFirst { it.url.equals(item.url, true) }
                    if (idx >= 0) {
                        val next = records.toMutableList().apply {
                            this[idx] = updated.copy(enabled = this[idx].enabled)
                        }
                        persist(next)
                    }
                }
                anyUpdated = true
            }
            withContext(Dispatchers.Main) {
                if (all) updating = false
                if (all && anyUpdated) {
                    toast.show(resources.getString(R.string.update_filter_subscriptions_completed))
                }
            }
        }
    }

    ViaSettingsScaffold(
        title = stringResource(R.string.filter_subscriptions),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.action_new),
                onClick = {
                    val available = store.defaultSubscriptions().filter { c -> records.none { it.url == c.url } }
                    if (available.isEmpty()) editTarget = true to null else showAddChooser = true
                },
            )
            ViaToolbarTextAction(
                text = stringResource(R.string.update),
                onClick = { runUpdate(records.filter { it.enabled }, all = true) },
            )
        },
    ) { bottomPadding ->
        if (records.isEmpty()) {
            ViaSettingsEmptyState()
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
                item(key = "interval") {
                    ViaSettingsRow(
                        title = stringResource(R.string.update_interval),
                        summary = intervalLabels[intervalIdx],
                        onClick = { showIntervalDialog = true },
                    )
                }
                item(key = "heading") { ViaSettingsHeading(stringResource(R.string.filter_subscriptions)) }
                items(records, key = { it.url }) { item ->
                    val title = item.title?.takeIf(String::isNotEmpty) ?: item.url.substringAfter("://")
                    val modified = item.filePath?.let { File(it).lastModified() } ?: 0L
                    val updated = if (modified == 0L) {
                        stringResource(R.string.has_not_been_updated)
                    } else {
                        val rel = if ((System.currentTimeMillis() - modified) / 60_000 < 1) {
                            stringResource(R.string.just_now)
                        } else {
                            DateUtils.getRelativeTimeSpanString(modified, System.currentTimeMillis(), 60_000, 65552).toString()
                        }
                        stringResource(R.string.updated_, rel)
                    }
                    val summary = stringResource(
                        R.string.filter_subscription_info,
                        pluralStringResource(R.plurals.filters, item.size, item.size),
                        updated,
                    )
                    var rowAnchor by remember { mutableStateOf(IntOffset.Zero) }
                    ViaSettingsToggleRow(
                        title = title,
                        summary = summary,
                        checked = item.enabled,
                        onClick = {
                            persist(records.map { if (it.url == item.url) it.copy(enabled = !it.enabled) else it })
                        },
                        onLongClick = {
                            actionAnchor = rowAnchor
                            actionTarget = item
                        },
                        modifier = Modifier.onGloballyPositioned { rowAnchor = it.popupAnchor() },
                    )
                }
            }
        }
    }

    if (showIntervalDialog) {
        ViaAlertDialog(
            onDismissRequest = { showIntervalDialog = false },
            title = stringResource(R.string.update_interval),
            singleChoiceItems = intervalLabels,
            selectedSingleChoice = intervalIdx,
            onSingleChoiceSelect = { idx ->
                intervalIdx = idx
                preferences.filterSubscriptionUpdateInterval = intervals[idx] * 86_400_000L
            },
        )
    }

    if (showAddChooser) {
        val available = store.defaultSubscriptions().filter { c -> records.none { it.url == c.url } }
        val items = available.mapIndexed { i, s -> ViaDialogItem(i, s.title.orEmpty()) } +
            ViaDialogItem(available.size, stringResource(R.string.custom_url))
        ViaAlertDialog(
            onDismissRequest = { showAddChooser = false },
            title = stringResource(R.string.add_filter_subscription),
            items = items,
            onItemClick = { pos ->
                if (pos == available.size) editTarget = true to null
                else persist(records + available[pos])
            },
        )
    }

    editTarget?.let { (_, existing) ->
        ViaInputDialog(
            onDismissRequest = { editTarget = null },
            title = stringResource(if (existing == null) R.string.add_filter_subscription else R.string.edit_filter_subscription),
            fields = listOf(ViaInputFieldSpec(existing?.url ?: "https://", stringResource(R.string.hint_url), 3)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { values ->
                val source = values.firstOrNull().orEmpty()
                if (!UrlParser(source).isValid) {
                    toast.show(resources.getString(R.string.url_is_invalid))
                    return@ViaInputDialog
                }
                val url = UrlResolver.normalizeInput(source).orEmpty()
                if (records.any { it.url.equals(url, true) }) {
                    toast.show(resources.getString(R.string.filter_subscription_exist))
                    return@ViaInputDialog
                }
                val nextItem = existing?.copy(url = url)
                    ?: FilterStore.Subscription(url, filePath = File(store.root, "${UUID.randomUUID()}.txt").path)
                val pos = records.indexOfFirst { it.url.equals(existing?.url, true) }
                val next = records.toMutableList().apply { if (pos < 0) add(nextItem) else this[pos] = nextItem }
                persist(next)
            },
        )
    }

    actionTarget?.let { item ->
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = actionAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_preview)),
                ViaDialogItem(1, stringResource(R.string.update)),
                ViaDialogItem(2, stringResource(R.string.action_edit)),
                ViaDialogItem(
                    id = 3,
                    text = stringResource(R.string.action_copy),
                    onLongClick = UrlClipboard.decodedCopyAction(context, item.url, toast = toast, label = null),
                ),
                ViaDialogItem(4, stringResource(R.string.action_delete)),
            ),
            onItemClick = { choice ->
                when (choice) {
                    0 -> navigator.push(ViaRoute.SubscriptionFilters(item.filePath, item.title))
                    1 -> runUpdate(listOf(item), all = false)
                    2 -> editTarget = true to item
                    3 -> UrlClipboard.copy(context, item.url, decoded = false, toast = toast, label = null)
                    4 -> {
                        val index = records.indexOfFirst { it.url.equals(item.url, true) }
                        if (index >= 0) {
                            val staged = item.filePath?.let { StagedFileTrash.stageDelete(File(it)) } ?: StagedDeletion(emptyList())
                            persist(records.filterNot { it.url.equals(item.url, true) })
                            toast.show(
                                text = resources.getString(R.string.filter_subscription_deleted),
                                actionText = resources.getString(R.string.undo),
                                onCancel = {
                                    if (!staged.isEmpty) applicationIoScope.launch { StagedFileTrash.commitDelete(staged) }
                                },
                                action = {
                                    applicationIoScope.launch {
                                        val restoredPath = if (!staged.isEmpty) {
                                            StagedFileTrash.restore(staged).firstOrNull()?.absolutePath ?: item.filePath
                                        } else item.filePath
                                        val restoredItem = item.copy(filePath = restoredPath)
                                        val current = store.readSubscriptions().toMutableList()
                                        if (current.none { it.url.equals(restoredItem.url, true) }) {
                                            current.add(index.coerceIn(0, current.size), restoredItem)
                                            store.writeSubscriptions(current)
                                            withContext(Dispatchers.Main) {
                                                records = current
                                                bridge.reloadPreferences()
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            },
        )
    }
}

@Composable
fun CustomFiltersScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val bridge = LocalViaBrowserBridge.current
    val scope = rememberCoroutineScope()
    val store = remember(context) { FilterStore(context) }

    val textState = rememberTextFieldState()
    var initialDigest by remember { mutableStateOf("") }
    var showUnsavedDialog by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var invalidErrors by remember { mutableStateOf<List<String>?>(null) }
    var pendingAfterInvalid by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun digest(v: String) = if (v.isEmpty()) "" else MessageDigest.getInstance("SHA-256")
        .digest(v.toByteArray(Charsets.UTF_8)).joinToString("") { "%02X".format(it) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) { store.readCustom().trim() }
        textState.setTextAndPlaceCursorAtEnd(loaded)
        initialDigest = digest(loaded)
    }

    fun isUnchanged() = digest(textState.text.toString()) == initialDigest

    fun save(done: () -> Unit) {
        val source = textState.text.toString()
        scope.launch {
            val errors = withContext(Dispatchers.IO) {
                store.writeCustom(source)
                source.split('\n').filter { it.isNotEmpty() && it[0] != '!' && FilterEngine().addList(it) == 0 }
            }
            initialDigest = digest(source)
            bridge.reloadPreferences()
            bridge.onFiltersChanged()
            if (errors.isEmpty()) done()
            else {
                invalidErrors = errors
                pendingAfterInvalid = done
            }
        }
    }

    fun confirmLeave(done: () -> Unit) {
        if (isUnchanged()) done() else showUnsavedDialog = done
    }

    BackHandler(enabled = !isUnchanged()) { confirmLeave(onBack) }

    val fontSize = 14.sp

    ViaSettingsScaffold(
        title = stringResource(R.string.custom_filters),
        onBack = { confirmLeave(onBack) },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.help), onClick = { showHelpDialog = true })
            ViaToolbarTextAction(
                text = stringResource(R.string.action_save),
                onClick = { if (isUnchanged()) onBack() else save(onBack) },
            )
        },
    ) { bottomPadding ->
        ViaDocumentEditor(
            state = textState,
            hint = stringResource(R.string.one_filter_per_line),
            bottomPadding = bottomPadding,
            fontSize = fontSize,
        )
    }

    showUnsavedDialog?.let { done ->
        ViaUnsavedChangesDialog(
            onDismissRequest = { showUnsavedDialog = null },
            onSaveAndExit = { save(done) },
            onDiscardAndExit = done,
        )
    }

    if (showHelpDialog) {
        ViaAlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = stringResource(R.string.help),
            message = stringResource(R.string.simple_guide_of_writing_rule),
            positiveText = stringResource(android.R.string.ok),
            neutralText = stringResource(R.string.learn_more),
            onNeutralClick = {
                confirmLeave {
                    bridge.openUrl("https://help.eyeo.com/en/adblockplus/how-to-write-filters", 0)
                }
            },
        )
    }

    invalidErrors?.let { errors ->
        ViaAlertDialog(
            onDismissRequest = {},
            cancelable = false,
            dismissOnClickOutside = false,
            title = stringResource(R.string.title_warning),
            message = (listOf(stringResource(R.string.following_filters_invalid_message)) + errors).joinToString("\n"),
            positiveText = stringResource(android.R.string.ok),
            onPositiveClick = { _, _ ->
                val done = pendingAfterInvalid
                invalidErrors = null
                pendingAfterInvalid = null
                done?.invoke()
            },
        )
    }
}

@Composable
fun SubscriptionFiltersScreen(
    filePath: String?,
    title: String?,
    onBack: () -> Unit,
) {
    var lines by remember { mutableStateOf<List<String>?>(null) }
    var previewLine by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(filePath) {
        lines = withContext(Dispatchers.IO) {
            filePath?.let { runCatching { File(it).readLines().filter(String::isNotEmpty) }.getOrDefault(emptyList()) }
                .orEmpty()
        }
    }

    ViaSettingsScaffold(
        title = title?.takeIf(String::isNotEmpty) ?: stringResource(R.string.action_preview),
        onBack = onBack,
    ) { bottomPadding ->
        val items = lines
        if (items != null && items.isEmpty()) {
            ViaSettingsEmptyState()
        } else if (items != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
                    items(items) { line ->
                        ViaText(
                            text = line,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewLine = line }
                                .padding(16.dp),
                        )
                    }
                }
                ViaFastScrollBar(listState = listState)
            }
        }
    }

    previewLine?.let { line ->
        ViaAlertDialog(
            onDismissRequest = { previewLine = null },
            title = stringResource(R.string.action_preview),
            message = line,
            positiveText = stringResource(android.R.string.ok),
        )
    }
}

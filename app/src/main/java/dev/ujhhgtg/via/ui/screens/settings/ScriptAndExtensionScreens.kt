package dev.ujhhgtg.via.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.Html
import android.text.format.DateUtils
import android.webkit.URLUtil
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.browser.script.ScriptManager
import dev.ujhhgtg.via.browser.script.ScriptResources
import dev.ujhhgtg.via.browser.script.ScriptStore
import dev.ujhhgtg.via.browser.script.UserScript
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.LabFlags
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.downloads.DownloadFiles
import dev.ujhhgtg.via.engine.DisabledReason
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.engine.ExtensionInfo
import dev.ujhhgtg.via.engine.ExtensionInstallError
import dev.ujhhgtg.via.extensions.ExtensionFiles
import dev.ujhhgtg.via.extensions.ExtensionHost
import dev.ujhhgtg.via.extensions.ExtensionPermissions
import dev.ujhhgtg.via.settings.ScriptOverrides
import dev.ujhhgtg.via.settings.ScriptPattern
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaDocumentEditor
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaLoadingBar
import dev.ujhhgtg.via.ui.components.ViaProgressSpinner
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaSplitToggleRow
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.components.ViaUnsavedChangesDialog
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.io.File
import java.io.InputStream
import java.util.Locale
import java.util.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SCRIPT_DAY = 86_400_000L
private val SCRIPT_INTERVAL_DAYS = longArrayOf(0, 1, 3, 7, 15)
private const val SCRIPT_METADATA_TEMPLATE =
    "// ==UserScript==\n// @name         New Userscript\n// @namespace    https://viayoo.com/\n// @version      0.1\n// @description  try to take over the world!\n// @author       You\n// @run-at       document-end\n// @match        https://*/*\n// @grant        none\n// ==/UserScript==\n\n"

private fun readImportedUserScript(input: InputStream?): String? {
    if (input == null) return null
    var found = false
    val text = StringBuilder()
    input.bufferedReader().use { reader ->
        var count = 0
        while (true) {
            val line = reader.readLine() ?: break
            count++
            if (!found && line.startsWith("// ==UserScript==")) found = true
            if (!found && count > 32) break
            text.append(line).append('\n')
        }
    }
    return if (found) text.toString() else ""
}

private fun formatScriptSize(size: Long): String {
    val (value, unit) = when {
        size >= 858_993_459.2 -> size / 1073741824.0 to "GB"
        size >= 838_860.8 -> size / 1048576.0 to "MB"
        size >= 819.2 -> size / 1024.0 to "KB"
        else -> size.toDouble() to "B"
    }
    return String.format(Locale.ROOT, "%.1f %s", value, unit)
}

// --- Script Settings ---

@Composable
fun ScriptSettingsScreen(
    highlightId: Int = 0,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }
    val settings by preferences.flow.collectAsState()

    val scriptsEnabled = settings.webFlags and WebFlags.DISABLE_SCRIPTS == 0L
    var scripts by remember { mutableStateOf<List<UserScript>>(emptyList()) }
    var updating by remember { mutableStateOf(false) }
    val intervalIdx = SCRIPT_INTERVAL_DAYS.indexOfLast { settings.scriptUpdateInterval >= it * SCRIPT_DAY }.coerceAtLeast(0)

    var showAddMenu by remember { mutableStateOf(false) }
    var addMenuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var showImportUrlDialog by remember { mutableStateOf(false) }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showBatchUpdateDialog by remember { mutableStateOf(false) }
    var downloadFullPrompt by remember { mutableStateOf<UserScript?>(null) }
    var actionTarget by remember { mutableStateOf<UserScript?>(null) }
    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var pendingInstall by remember { mutableStateOf<Pair<UserScript, UserScript?>?>(null) }

    val listState = rememberLazyListState()
    var scrolledInitial by remember { mutableStateOf(false) }

    fun importFromNetwork(url: String, existingId: Int = 0) {
        toast.show(resources.getString(R.string.toast_parsing_script))
        val appCtx = context.applicationContext
        scope.launch {
            val result: Pair<UserScript?, UserScript?> = withContext(Dispatchers.IO) {
                ScriptStore(appCtx).use { store ->
                    val mgr = ScriptManager(store)
                    val fetched: String? = runCatching { mgr.fetchSource(url) }.getOrNull()
                    val parsed: UserScript? = fetched?.let { UserScript.parse(it, url) }
                    val existing: UserScript? = parsed?.let {
                        if (existingId > 0) store.find(existingId) else store.findByScriptId(it.scriptId)
                    }
                    Pair(parsed, existing)
                }
            }
            val parsed = result.first
            if (parsed == null) {
                toast.show(resources.getString(R.string.toast_install_script_failed_parse_error))
            } else {
                pendingInstall = Pair(parsed, result.second)
            }
        }
    }

    val openDocContract = remember {
        object : ActivityResultContracts.OpenDocument() {
            override fun createIntent(context: Context, input: Array<String>): Intent =
                super.createIntent(context, input).putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    "content://com.android.externalstorage.documents/document/primary:Download".toUri(),
                )
        }
    }
    val fileImporter = rememberLauncherForActivityResult(openDocContract) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        toast.show(resources.getString(R.string.toast_parsing_script))
        val appCtx = context.applicationContext
        scope.launch {
            val (parsed, existing) = withContext(Dispatchers.IO) {
                val src = runCatching { readImportedUserScript(appCtx.contentResolver.openInputStream(uri)) }.getOrNull()
                val p = src?.let { UserScript.parse(it) }
                val e = p?.let { ScriptStore(appCtx).use { s -> s.findByScriptId(it.scriptId) } }
                p to e
            }
            if (parsed == null) {
                toast.show(resources.getString(R.string.toast_install_script_failed_parse_error))
            } else {
                pendingInstall = parsed to existing
            }
        }
    }

    LaunchedEffect(context) {
        ScriptStore(context.applicationContext).observeAll().collect { loaded ->
            scripts = loaded
            if (!scrolledInitial && highlightId > 0) {
                scrolledInitial = true
                val pos = loaded.indexOfFirst { it.id == highlightId }
                if (pos >= 0) listState.scrollToItem(pos + 3)
            }
        }
    }

    val intervalLabels = listOf(
        stringResource(R.string.never),
        stringResource(R.string.every_day),
        stringResource(R.string.every_3_days),
        stringResource(R.string.every_week),
        stringResource(R.string.every_15_days),
    )

    ViaSettingsScaffold(
        title = stringResource(R.string.settings_script),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.add_script),
                onClick = { showAddMenu = true },
                modifier = Modifier.onGloballyPositioned { addMenuAnchor = it.popupAnchor() },
            )
            if (scripts.any { it.downloadUrl != null }) {
                ViaToolbarTextAction(
                    text = stringResource(R.string.update),
                    onClick = {
                        if (!updating && scripts.any { it.enabled && it.downloadUrl?.let(URLUtil::isNetworkUrl) == true }) {
                            showBatchUpdateDialog = true
                        }
                    },
                )
            }
        },
    ) { bottomPadding ->
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item(key = "master") {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.enable_scripts),
                    checked = scriptsEnabled,
                    onClick = {
                        preferences.scriptsEnabled = !scriptsEnabled
                        bridge.reloadPreferences()
                    },
                )
            }
            item(key = "interval") {
                ViaSettingsRow(
                    title = stringResource(R.string.update_interval),
                    summary = intervalLabels[intervalIdx],
                    onClick = { showIntervalDialog = true },
                )
            }
            if (scripts.isNotEmpty()) {
                item(key = "heading") { ViaSettingsHeading(stringResource(R.string.settings_script)) }
                items(scripts, key = { it.id }) { script ->
                    ViaSplitToggleRow(
                        title = script.name,
                        summary = script.version?.takeIf(String::isNotEmpty),
                        checked = script.enabled,
                        rowEnabled = scriptsEnabled,
                        checkboxEnabled = scriptsEnabled,
                        onRowClick = {
                            if (script.content.isEmpty()) downloadFullPrompt = script
                            else navigator.push(ViaRoute.ScriptDetails(scriptId = script.id))
                        },
                        onRowLongClick = { anchor ->
                            actionAnchor = anchor
                            actionTarget = script
                        },
                        onToggle = { enabled ->
                            val appCtx = context.applicationContext
                            scripts = scripts.map { if (it.id == script.id) it.copy(enabled = enabled) else it }
                            scope.launch(Dispatchers.IO) {
                                ScriptStore(appCtx).use { it.setEnabled(script.id, enabled) }
                            }
                        },
                    )
                }
            }
        }
    }

    if (showAddMenu) {
        ViaAlertDialog(
            onDismissRequest = { showAddMenu = false },
            anchoredAt = addMenuAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.add_script)),
                ViaDialogItem(1, stringResource(R.string.import_script_from_url)),
                ViaDialogItem(2, stringResource(R.string.import_script_from_file)),
            ),
            onItemClick = { choice ->
                when (choice) {
                    0 -> navigator.push(ViaRoute.ScriptEditor(scriptId = -1))
                    1 -> showImportUrlDialog = true
                    2 -> try {
                        fileImporter.launch(arrayOf("text/plain", "application/javascript", "text/javascript"))
                    } catch (_: ActivityNotFoundException) {
                        toast.show(resources.getString(R.string.toast_operation_failed))
                    }
                }
            },
        )
    }

    if (showImportUrlDialog) {
        ViaInputDialog(
            onDismissRequest = { showImportUrlDialog = false },
            title = stringResource(R.string.import_script_from_url),
            fields = listOf(ViaInputFieldSpec("", stringResource(R.string.info_url), 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { values ->
                val url = values.firstOrNull()?.trim().orEmpty()
                if (URLUtil.isNetworkUrl(url)) importFromNetwork(url)
                else toast.show(resources.getString(R.string.url_is_invalid))
            },
        )
    }

    if (showIntervalDialog) {
        ViaAlertDialog(
            onDismissRequest = { showIntervalDialog = false },
            title = stringResource(R.string.update_interval),
            singleChoiceItems = intervalLabels,
            selectedSingleChoice = intervalIdx,
            onSingleChoiceSelect = { idx ->
                preferences.scriptUpdateInterval = SCRIPT_INTERVAL_DAYS[idx] * SCRIPT_DAY
            },
        )
    }

    if (showBatchUpdateDialog) {
        val candidates = scripts.filter { it.enabled && it.downloadUrl?.let(URLUtil::isNetworkUrl) == true }
        ViaAlertDialog(
            onDismissRequest = { showBatchUpdateDialog = false },
            title = stringResource(R.string.update),
            message = if (candidates.size == 1) stringResource(R.string.request_item_update, candidates[0].name) else null,
            multiChoiceItems = if (candidates.size > 1) candidates.map { it.name } else null,
            initialMultiChoice = candidates.indices.toSet(),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { selectedIdx, _ ->
                val targets = if (candidates.size == 1) candidates else selectedIdx.toList().mapNotNull(candidates::getOrNull)
                if (targets.isNotEmpty()) {
                    updating = true
                    toast.show(resources.getString(R.string.update_pending))
                    val appCtx = context.applicationContext
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            ScriptStore(appCtx).use { store ->
                                val mgr = ScriptManager(store)
                                targets.forEach { s ->
                                    val updated = runCatching { mgr.updateFromNetwork(s.id) }.getOrNull()
                                    if (updated != null) {
                                        withContext(Dispatchers.Main) {
                                            scripts = scripts.map { if (it.id == updated.id) updated else it }
                                        }
                                    }
                                }
                                mgr.cleanupResources()
                            }
                        }
                        updating = false
                        toast.show(resources.getString(R.string.update_scripts_completed))
                    }
                }
            },
        )
    }

    downloadFullPrompt?.let { script ->
        ViaAlertDialog(
            onDismissRequest = { downloadFullPrompt = null },
            title = script.name,
            message = stringResource(R.string.request_to_download_full_script),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ -> script.downloadUrl?.let { importFromNetwork(it, script.id) } },
        )
    }

    actionTarget?.let { script ->
        val scriptUrl = script.downloadUrl.orEmpty()
        val actions = buildList {
            add(ViaDialogItem(1, stringResource(R.string.action_edit)))
            if (scriptUrl.isNotEmpty()) add(ViaDialogItem(2, stringResource(R.string.update)))
            if (!script.homepageUrl.isNullOrEmpty()) add(ViaDialogItem(3, stringResource(R.string.home)))
            add(
                ViaDialogItem(
                    id = 4,
                    text = stringResource(R.string.action_copy),
                    onLongClick = UrlClipboard.decodedCopyAction(context, scriptUrl, toast = toast, label = ""),
                ),
            )
            add(ViaDialogItem(5, stringResource(R.string.action_delete)))
        }
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = actionAnchor,
            items = actions,
            onItemClick = { pos ->
                when (actions[pos].id) {
                    1 -> navigator.push(ViaRoute.ScriptDetails(scriptId = script.id))
                    2 -> script.downloadUrl?.let { importFromNetwork(it, script.id) }
                    3 -> script.homepageUrl?.let { bridge.openUrl(it, 0) }
                    4 -> script.downloadUrl?.takeIf(String::isNotEmpty)?.let { url ->
                        UrlClipboard.copy(context, url, decoded = false, toast = toast, label = "")
                    }
                    5 -> {
                        val appCtx = context.applicationContext
                        applicationIoScope.launch {
                            val backup = ScriptStore(appCtx).use { ScriptManager(it).removeWithBackup(script.id) } ?: return@launch
                            withContext(Dispatchers.Main) {
                                toast.show(
                                    text = resources.getString(R.string.script_deleted),
                                    actionText = resources.getString(R.string.undo),
                                    onCancel = {
                                        applicationIoScope.launch {
                                            ScriptStore(appCtx).use { ScriptManager(it).cleanupResources() }
                                        }
                                    },
                                    action = {
                                        applicationIoScope.launch {
                                            ScriptStore(appCtx).use { it.restore(backup) }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            },
        )
    }

    pendingInstall?.let { (parsed, existing) ->
        val version = parsed.version ?: existing?.version ?: "0.1"
        val summary = buildString {
            append(parsed.name)
            if (version.isNotEmpty()) append(" ($version)")
            if (!parsed.description.isNullOrEmpty()) append("\n\n").append(parsed.description)
        }
        ViaAlertDialog(
            onDismissRequest = { pendingInstall = null },
            title = stringResource(if (existing != null) R.string.update else R.string.install),
            message = summary,
            positiveText = stringResource(if (existing != null) R.string.update else R.string.install),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                val appCtx = context.applicationContext
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        ScriptStore(appCtx).use { store ->
                            val value = parsed.copy(
                                id = existing?.id ?: -1,
                                enabled = existing?.enabled ?: true,
                            )
                            val savedId = if (existing == null) store.insert(value) else store.save(value)
                            val stored = store.find(savedId)
                            if (stored != null) ScriptManager(store).ensureDependencies(stored)
                            stored
                        }
                    }
                    if (saved != null) {
                        val exists = scripts.any { it.id == saved.id }
                        scripts = if (exists) scripts.map { if (it.id == saved.id) saved else it }
                        else listOf(saved) + scripts
                        toast.show(resources.getString(R.string.toast_install_script_successfully, saved.name))
                    } else {
                        toast.show(resources.getString(R.string.toast_install_script_failed_unknown, parsed.name))
                    }
                }
            },
        )
    }
}

// --- Script Details ---

@Composable
fun ScriptDetailsScreen(
    scriptId: Int,
    scriptKey: String?,
    viewDependencies: Boolean,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val resourcesCache = remember(context) { ScriptResources(context) }

    var script by remember { mutableStateOf<UserScript?>(null) }
    val downloadedResources = remember { mutableStateSetOf<String>() }

    var showInfoDialog by remember { mutableStateOf(false) }
    var showRunAtDialog by remember { mutableStateOf(false) }
    var addPatternInclude by remember { mutableStateOf<Boolean?>(null) }
    var editPattern by remember { mutableStateOf<ScriptPattern?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var inspectingResourceUrl by remember { mutableStateOf<String?>(null) }

    val currentScript = script
    val currentOverrides = remember(currentScript) { currentScript?.let(::ScriptOverrides) }

    fun persist() {
        val current = script ?: return
        val value = currentOverrides?.serialize()
        val appCtx = context.applicationContext
        script = current.copy(userOverrides = value)
        scope.launch(Dispatchers.IO) {
            ScriptStore(appCtx).use { it.setUserOverrides(current.id, value) }
        }
    }

    LaunchedEffect(scriptId, scriptKey) {
        val store = ScriptStore(context.applicationContext)
        val flow = if (scriptKey != null) store.observeByScriptId(scriptKey) else store.observeById(scriptId)
        flow.collect { loaded ->
            script = loaded
        }
    }

    fun runAtLabel(v: Int) = when (v) {
        1 -> "document-start"
        2 -> "document-end"
        4 -> "document-idle"
        8 -> "context-menu"
        else -> ""
    }

    fun defaultRunAt(s: UserScript): String = runAtLabel(s.runAt.value).let {
        if (it.isEmpty()) resources.getString(R.string.default_set)
        else resources.getString(R.string.default_description, it)
    }

    fun resourceLabel(url: String): String {
        val start = if (URLUtil.isNetworkUrl(url)) url.indexOf("://") + 3 else 0
        val end = if (URLUtil.isNetworkUrl(url) && url.indexOf('/', start) == url.length - 1) url.length - 1 else url.length
        return url.substring(start, minOf(start + 256, end))
    }

    ViaSettingsScaffold(title = stringResource(R.string.action_edit), onBack = onBack) { bottomPadding ->
        if (currentScript != null && currentOverrides != null) {
            val matches = remember(currentOverrides) { currentOverrides.rows(true) }
            val excludes = remember(currentOverrides) { currentOverrides.rows(false) }

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
                item { ViaSettingsRow(currentScript.name, currentScript.version, onClick = { showInfoDialog = true }) }
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.run_at),
                        summary = runAtLabel(currentOverrides.runAt).ifEmpty { defaultRunAt(currentScript) },
                        onClick = { showRunAtDialog = true },
                    )
                }
                item { ViaSettingsHeading(stringResource(R.string.matches)) }
                items(matches) { pattern ->
                    ViaSettingsRow(title = pattern.text, onClick = { editPattern = pattern })
                }
                item { ViaAddExceptionRow(stringResource(R.string.add_match), onClick = { addPatternInclude = true }) }

                item { ViaSettingsHeading(stringResource(R.string.excludes)) }
                items(excludes) { pattern ->
                    ViaSettingsRow(title = pattern.text, onClick = { editPattern = pattern })
                }
                item { ViaAddExceptionRow(stringResource(R.string.add_exclude), onClick = { addPatternInclude = false }) }

                if (currentScript.requires.isNotEmpty()) {
                    item { ViaSettingsHeading(stringResource(R.string.requires)) }
                    items(currentScript.requires.sorted()) { url ->
                        val path = resourcesCache.path(url)
                        val available = path.isNullOrEmpty() || url in downloadedResources || File(path).isFile
                        ViaSettingsRow(
                            title = resourceLabel(url),
                            summary = if (available) null else stringResource(R.string.resource_does_not_exist_message),
                            onClick = { inspectingResourceUrl = url },
                        )
                    }
                }
                if (currentScript.resources.isNotEmpty()) {
                    item { ViaSettingsHeading(stringResource(R.string.resources)) }
                    items(currentScript.resources.values.sorted()) { url ->
                        val path = resourcesCache.path(url)
                        val available = path.isNullOrEmpty() || url in downloadedResources || File(path).isFile
                        ViaSettingsRow(
                            title = resourceLabel(url),
                            summary = if (available) null else stringResource(R.string.resource_does_not_exist_message),
                            onClick = { inspectingResourceUrl = url },
                        )
                    }
                }
                item { ViaSettingsHeading(stringResource(R.string.settings_advanced)) }
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.edit_source_code),
                        onClick = {
                            navigator.push(ViaRoute.ScriptEditor(scriptId = currentScript.id))
                        },
                    )
                }
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.action_reset),
                        onClick = { showResetDialog = true },
                    )
                }
            }
        }
    }

    if (showInfoDialog && currentScript != null) {
        fun relTime(time: Long) = if ((System.currentTimeMillis() - time) / 60_000 < 1) resources.getString(R.string.just_now)
        else DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), 60_000, 65552).toString()

        val lines = buildList {
            add("${resources.getString(R.string.info_name)}\n${currentScript.name}")
            add("${resources.getString(R.string.info_version)}\n${currentScript.version}")
            currentScript.homepageUrl?.takeIf(String::isNotEmpty)?.let { add("${resources.getString(R.string.info_homepage_url)}\n$it") }
            currentScript.supportUrl?.takeIf(String::isNotEmpty)?.let { add("${resources.getString(R.string.info_support_url)}\n$it") }
            currentScript.downloadUrl?.takeIf(String::isNotEmpty)?.let { add("${resources.getString(R.string.info_download_url)}\n$it") }
            add("${resources.getString(R.string.info_updated)}\n${relTime(currentScript.lastUpdatedAt)}")
            add("${resources.getString(R.string.info_created)}\n${relTime(currentScript.createdAt)}")
            if (currentScript.content.isNotEmpty()) add("${resources.getString(R.string.info_size)}\n${formatScriptSize(currentScript.content.length.toLong())}")
        }.joinToString("\n\n")
        ViaAlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = stringResource(R.string.script_info),
            message = lines,
            positiveText = stringResource(android.R.string.ok),
        )
    }

    if (showRunAtDialog && currentScript != null && currentOverrides != null) {
        val values = intArrayOf(0, 1, 2, 4)
        val labels = values.map { if (it == 0) defaultRunAt(currentScript) else runAtLabel(it) }
        ViaAlertDialog(
            onDismissRequest = { showRunAtDialog = false },
            title = stringResource(R.string.run_at),
            singleChoiceItems = labels,
            selectedSingleChoice = values.indexOf(currentOverrides.runAt).coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                currentOverrides.runAt = values[idx]
                persist()
            },
        )
    }

    addPatternInclude?.let { include ->
        ViaInputDialog(
            onDismissRequest = { addPatternInclude = null },
            title = stringResource(if (include) R.string.add_match else R.string.add_exclude),
            fields = listOf(ViaInputFieldSpec("https://*/*", stringResource(if (include) R.string.match else R.string.exclude), 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                currentOverrides?.add(vals.firstOrNull(), include)
                persist()
            },
        )
    }

    editPattern?.let { pattern ->
        if (pattern.custom) {
            ViaInputDialog(
                onDismissRequest = { editPattern = null },
                title = stringResource(R.string.action_edit),
                fields = listOf(ViaInputFieldSpec(pattern.text, stringResource(if (pattern.include) R.string.match else R.string.exclude), 1)),
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                neutralText = stringResource(R.string.action_delete),
                onConfirm = { vals ->
                    currentOverrides?.edit(pattern, vals.firstOrNull())
                    persist()
                },
                onNeutralClick = {
                    currentOverrides?.delete(pattern)
                    persist()
                },
            )
        } else {
            ViaAlertDialog(
                onDismissRequest = { editPattern = null },
                title = stringResource(R.string.action_edit),
                message = pattern.text,
                positiveText = stringResource(android.R.string.ok),
                neutralText = stringResource(R.string.action_delete),
                onNeutralClick = {
                    currentOverrides?.delete(pattern)
                    persist()
                },
            )
        }
    }

    if (showResetDialog) {
        ViaAlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = stringResource(R.string.action_reset),
            message = stringResource(R.string.reset_script_message),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                currentOverrides?.reset()
                persist()
            },
        )
    }

    inspectingResourceUrl?.let { url ->
        val path = resourcesCache.path(url)
        val file = path?.takeIf(String::isNotEmpty)?.let(::File)
        if (file != null && !file.exists()) {
            ViaAlertDialog(
                onDismissRequest = { inspectingResourceUrl = null },
                title = stringResource(R.string.resource_info),
                message = stringResource(R.string.resource_does_not_exist_message),
                positiveText = stringResource(R.string.menu_download),
                negativeText = stringResource(android.R.string.cancel),
                neutralText = stringResource(R.string.action_copy),
                onPositiveClick = { _, _ ->
                    toast.show(resources.getString(R.string.download_pending))
                    applicationIoScope.launch {
                        val ok = resourcesCache.ensure(url)
                        withContext(Dispatchers.Main) {
                            if (ok) {
                                downloadedResources.add(url)
                            } else {
                                toast.show(resources.getString(R.string.file_download_failed, DownloadFiles.name(url, null, null)))
                            }
                        }
                    }
                },
                onNeutralClick = {
                    UrlClipboard.copy(context, url, decoded = false, toast = toast, label = "")
                },
                onNeutralLongClick = UrlClipboard.decodedCopyAction(context, url, toast = toast, label = ""),
            )
        } else {
            val info = buildList {
                add("${resources.getString(R.string.info_url)}\n$url")
                if (file != null) {
                    add("${resources.getString(R.string.info_file_path)}\n${file.absolutePath}")
                    add("${resources.getString(R.string.info_size)}\n${formatScriptSize(file.length())}")
                }
            }.joinToString("\n\n")
            ViaAlertDialog(
                onDismissRequest = { inspectingResourceUrl = null },
                title = stringResource(R.string.resource_info),
                message = info,
                positiveText = stringResource(android.R.string.ok),
                neutralText = if (file != null) stringResource(R.string.view_downloads) else null,
                onNeutralClick = {
                    file?.let { navigator.push(ViaRoute.ScriptResourceViewer(it.absolutePath)) }
                },
            )
        }
    }
}

// --- Script Editor ---

@Composable
fun ScriptEditorScreen(
    scriptId: Int,
    initialUrl: String? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()

    var currentId by remember { mutableIntStateOf(scriptId) }
    val textState = rememberTextFieldState()
    var initial by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(scriptId > 0) }
    var showUnsavedDialog by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAddMetadataDialog by remember { mutableStateOf(false) }

    LaunchedEffect(scriptId, initialUrl) {
        if (scriptId > 0) {
            loading = true
            val appCtx = context.applicationContext
            val src = withContext(Dispatchers.IO) {
                runCatching { ScriptStore(appCtx).use { it.find(scriptId)?.content.orEmpty() } }.getOrDefault("")
            }
            textState.setTextAndPlaceCursorAtEnd(src)
            initial = src
            loading = false
        } else {
            val rnd = Random()
            val suffix = buildString { repeat(6) { append("abcdefghijklmnopqrstuvwxyz0123456789"[rnd.nextInt(36)]) } }
            var template = SCRIPT_METADATA_TEMPLATE + "(function() {\n    'use strict';\n\n    // Your code here...\n})();"
            initialUrl?.takeIf(URLUtil::isNetworkUrl)?.let { template = template.replace("https://*/*", it) }
            template = template.replace("https://viayoo.com/", "https://viayoo.com/$suffix")
            textState.setTextAndPlaceCursorAtEnd(template)
            initial = template
            loading = false
        }
    }

    fun isUnchanged() = loading || textState.text.isEmpty() || textState.text.toString() == initial

    fun save(after: () -> Unit) {
        if (loading) {
            after()
            return
        }
        val appCtx = context.applicationContext
        val source = textState.text.toString()
        val existing = ScriptStore(appCtx).use { it.find(currentId) }
        val parsed = UserScript.parse(source, existing?.downloadUrl)
        if (parsed == null) {
            showAddMetadataDialog = true
            return
        }
        scope.launch {
            val savedId = withContext(Dispatchers.IO) {
                runCatching {
                    ScriptStore(appCtx).use { store ->
                        val value = parsed.copy(id = currentId, enabled = existing?.enabled ?: parsed.enabled)
                        if (existing == null) store.insert(value) else store.save(value)
                    }
                }.getOrDefault(0)
            }
            if (savedId > 0) {
                currentId = savedId
                initial = source
                applicationIoScope.launch {
                    ScriptStore(appCtx).use { store ->
                        store.find(savedId)?.let { ScriptManager(store).ensureDependencies(it) }
                    }
                }
                after()
            } else {
                toast.show(resources.getString(R.string.toast_install_script_failed_unknown, parsed.name))
            }
        }
    }

    fun leave(action: () -> Unit) {
        if (isUnchanged()) action() else showUnsavedDialog = action
    }

    BackHandler(enabled = !isUnchanged()) { leave(onBack) }

    ViaSettingsScaffold(
        title = stringResource(if (currentId > 0) R.string.action_edit else R.string.add_script),
        onBack = { leave(onBack) },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.help), onClick = { showHelpDialog = true })
            ViaToolbarTextAction(text = stringResource(R.string.action_save), onClick = { save(onBack) })
        },
    ) { bottomPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            ViaDocumentEditor(
                state = textState,
                hint = stringResource(R.string.script_code),
                bottomPadding = bottomPadding,
                enabled = !loading,
            )
            if (loading) {
                ViaLoadingBar(
                    fraction = 0.3f,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }

    showUnsavedDialog?.let { action ->
        ViaUnsavedChangesDialog(
            onDismissRequest = { showUnsavedDialog = null },
            onSaveAndExit = { save(action) },
            onDiscardAndExit = action,
        )
    }

    if (showHelpDialog) {
        val helpText = remember(context) {
            Html.fromHtml(resources.getString(R.string.simple_guide_of_writing_userscript), Html.FROM_HTML_MODE_LEGACY).toString()
        }
        ViaAlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = stringResource(R.string.help),
            message = helpText,
            positiveText = stringResource(android.R.string.ok),
            neutralText = stringResource(R.string.learn_more),
            onNeutralClick = {
                leave { bridge.openUrl("https://www.tampermonkey.net/documentation.php", 0) }
            },
        )
    }

    if (showAddMetadataDialog) {
        ViaAlertDialog(
            onDismissRequest = { showAddMetadataDialog = false },
            title = stringResource(R.string.title_add_metadata_block),
            message = stringResource(R.string.message_add_metadata_block),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ -> textState.setTextAndPlaceCursorAtEnd(SCRIPT_METADATA_TEMPLATE + textState.text) },
        )
    }
}

// --- Script Resource Viewer ---

@Composable
fun ScriptResourceViewerScreen(
    filePath: String,
    onBack: () -> Unit,
) {
    var title by remember { mutableStateOf<String?>(null) }
    var content by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(filePath) {
        delay(120L)
        val (name, loaded) = withContext(Dispatchers.IO) {
            val file = filePath.takeIf(String::isNotEmpty)?.let(::File)
            val txt = runCatching {
                file?.bufferedReader()?.use { r -> buildString { r.forEachLine { append(it).append('\n') } } }
            }.getOrNull()
            file?.name to (txt ?: "Cannot read file at: $filePath")
        }
        title = name?.takeIf(String::isNotEmpty)
        content = loaded
    }

    ViaSettingsScaffold(
        title = title ?: stringResource(R.string.view_downloads),
        onBack = onBack,
    ) { bottomPadding ->
        val loaded = content
        if (loaded == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ViaProgressSpinner()
            }
        } else {
            SelectionContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottomPadding)
                    .padding(16.dp),
            ) {
                ViaText(
                    text = loaded,
                    style = ViaTheme.typography.rowSummary,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

// --- Extension Settings & Details (Gecko) ---

@Composable
fun ExtensionSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }
    val settings by preferences.flow.collectAsState()
    val manager = remember { Engines.backend.extensions }

    if (manager == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val extensionsEnabled = settings.extensionsEnabled
    val allowUnsigned = settings.labFlags and LabFlags.ALLOW_UNSIGNED_EXTENSIONS != 0
    val intervalIdx = SCRIPT_INTERVAL_DAYS.indexOfLast { settings.extensionUpdateInterval >= it * SCRIPT_DAY }.coerceAtLeast(0)
    var extensions by remember { mutableStateOf<List<ExtensionInfo>>(emptyList()) }
    var updating by remember { mutableStateOf(false) }

    var showAddMenu by remember { mutableStateOf(false) }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showBatchUpdateDialog by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ExtensionInfo?>(null) }
    var uninstallTarget by remember { mutableStateOf<ExtensionInfo?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            extensions = runCatching { manager.list() }.getOrDefault(emptyList())
        }
    }

    DisposableEffect(manager) {
        val listener: () -> Unit = { load() }
        manager.addListener(listener)
        load()
        onDispose { manager.removeListener(listener) }
    }

    val fileImporter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val appCtx = context.applicationContext
        scope.launch {
            try {
                val installed = ExtensionHost.installFile(appCtx, manager, uri)
                toast.show(resources.getString(R.string.extension_installed, installed.name))
            } catch (error: ExtensionInstallError) {
                if (error.kind != ExtensionInstallError.Kind.CANCELED) {
                    errorMessage = ExtensionHost.errorMessage(context, error)
                }
            } catch (error: Throwable) {
                errorMessage = ExtensionHost.errorMessage(context, ExtensionInstallError(ExtensionInstallError.Kind.CORRUPT, null, error))
            }
            load()
        }
    }

    fun updateSelected(selected: List<ExtensionInfo>) {
        if (selected.isEmpty() || updating) return
        updating = true
        toast.show(resources.getString(R.string.update_pending))
        scope.launch {
            var count = 0
            selected.forEach { ext ->
                try {
                    if (manager.update(ext.id) != null) count++
                } catch (e: ExtensionInstallError) {
                    if (e.kind != ExtensionInstallError.Kind.CANCELED) {
                        errorMessage = ExtensionHost.errorMessage(context, e)
                    }
                }
            }
            updating = false
            if (count == 0 && selected.size == 1) {
                toast.show(resources.getString(R.string.extension_up_to_date, selected[0].name))
            } else {
                toast.show(resources.getString(R.string.update_extensions_completed))
            }
            load()
        }
    }

    val intervalLabels = listOf(
        stringResource(R.string.never),
        stringResource(R.string.every_day),
        stringResource(R.string.every_3_days),
        stringResource(R.string.every_week),
        stringResource(R.string.every_15_days),
    )

    var addMenuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }

    ViaSettingsScaffold(
        title = stringResource(R.string.settings_extensions),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.find_extensions),
                onClick = { showAddMenu = true },
                modifier = Modifier.onGloballyPositioned { addMenuAnchor = it.popupAnchor() },
            )
            if (extensions.isNotEmpty()) {
                ViaToolbarTextAction(
                    text = stringResource(R.string.update),
                    onClick = { if (!updating && extensions.any { it.userEnabled }) showBatchUpdateDialog = true },
                )
            }
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item(key = "toggle") {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.enable_extensions),
                    checked = extensionsEnabled,
                    onClick = {
                        val next = !extensionsEnabled
                        preferences.extensionsEnabled = next
                        manager.configure(next, allowUnsigned)
                    },
                )
            }
            item(key = "interval") {
                ViaSettingsRow(
                    title = stringResource(R.string.update_interval),
                    summary = intervalLabels[intervalIdx],
                    onClick = { showIntervalDialog = true },
                )
            }
            if (manager.storeInfo.supportsUnsignedSetting) {
                item(key = "unsigned") {
                    ViaSettingsToggleRow(
                        title = stringResource(R.string.allow_unsigned_extensions),
                        summary = stringResource(R.string.allow_unsigned_extensions_description),
                        checked = allowUnsigned,
                        onClick = {
                            val next = !allowUnsigned
                            preferences.allowUnsignedExtensions = next
                            manager.configure(extensionsEnabled, next)
                        },
                    )
                }
            }
            if (extensions.isNotEmpty()) {
                item(key = "heading") { ViaSettingsHeading(stringResource(R.string.settings_extensions)) }
                items(extensions, key = { it.id }) { ext ->
                    val summary = when (ext.disabledReason) {
                        DisabledReason.UNSIGNED -> stringResource(R.string.extension_disabled_unsigned)
                        DisabledReason.BLOCKLISTED -> stringResource(R.string.extension_disabled_blocklisted)
                        DisabledReason.INCOMPATIBLE -> stringResource(R.string.extension_disabled_incompatible)
                        null -> ext.version
                    }
                    ViaSplitToggleRow(
                        title = ext.name,
                        summary = summary,
                        checked = ext.userEnabled,
                        rowEnabled = extensionsEnabled,
                        checkboxEnabled = extensionsEnabled && ext.disabledReason == null,
                        onRowClick = { navigator.push(ViaRoute.ExtensionDetails(ext.id)) },
                        onRowLongClick = { anchor ->
                            actionAnchor = anchor
                            actionTarget = ext
                        },
                        onToggle = { enabled ->
                            scope.launch {
                                runCatching { manager.setEnabled(ext.id, enabled) }
                                load()
                            }
                        },
                    )
                }
            }
        }
    }

    if (showAddMenu) {
        ViaAlertDialog(
            onDismissRequest = { showAddMenu = false },
            anchoredAt = addMenuAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.find_extensions)),
                ViaDialogItem(1, stringResource(R.string.install_extension_from_file)),
            ),
            onItemClick = { item ->
                when (item) {
                    0 -> bridge.openUrl(manager.storeInfo.storeUrl, 1)
                    1 -> try {
                        fileImporter.launch(arrayOf(manager.storeInfo.primaryMimeType, "application/zip", "application/octet-stream"))
                    } catch (_: ActivityNotFoundException) {
                        toast.show(resources.getString(R.string.toast_operation_failed))
                    }
                }
            },
        )
    }

    if (showIntervalDialog) {
        ViaAlertDialog(
            onDismissRequest = { showIntervalDialog = false },
            title = stringResource(R.string.update_interval),
            singleChoiceItems = intervalLabels,
            selectedSingleChoice = intervalIdx,
            onSingleChoiceSelect = { idx ->
                preferences.extensionUpdateInterval = SCRIPT_INTERVAL_DAYS[idx] * SCRIPT_DAY
            },
        )
    }

    if (showBatchUpdateDialog) {
        val candidates = extensions.filter { it.userEnabled }
        ViaAlertDialog(
            onDismissRequest = { showBatchUpdateDialog = false },
            title = stringResource(R.string.update),
            message = if (candidates.size == 1) stringResource(R.string.request_item_update, candidates[0].name) else null,
            multiChoiceItems = if (candidates.size > 1) candidates.map { it.name } else null,
            initialMultiChoice = candidates.indices.toSet(),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { idx, _ ->
                val selected = if (candidates.size == 1) candidates else idx.toList().mapNotNull(candidates::getOrNull)
                updateSelected(selected)
            },
        )
    }

    actionTarget?.let { ext ->
        val actions = buildList {
            add(ViaDialogItem(1, stringResource(R.string.action_edit)))
            add(ViaDialogItem(2, stringResource(R.string.update)))
            if (ext.enabled && ext.optionsUrl != null) add(ViaDialogItem(3, stringResource(R.string.extension_options)))
            if (ext.homepageUrl != null) add(ViaDialogItem(4, stringResource(R.string.home)))
            ext.storeUrl?.let { url ->
                add(
                    ViaDialogItem(
                        id = 5,
                        text = stringResource(R.string.action_copy),
                        onLongClick = UrlClipboard.decodedCopyAction(context, url, toast = toast, label = ""),
                    ),
                )
            }
            add(ViaDialogItem(6, stringResource(R.string.uninstall)))
        }
        ViaAlertDialog(
            onDismissRequest = { actionTarget = null },
            anchoredAt = actionAnchor,
            items = actions,
            onItemClick = { pos ->
                when (actions[pos].id) {
                    1 -> navigator.push(ViaRoute.ExtensionDetails(ext.id))
                    2 -> updateSelected(listOf(ext))
                    3 -> manager.openOptions(ext.id)
                    4 -> ext.homepageUrl?.let { bridge.openUrl(it, 1) }
                    5 -> ext.storeUrl?.let { url ->
                        UrlClipboard.copy(context, url, decoded = false, toast = toast, label = "")
                    }
                    6 -> uninstallTarget = ext
                }
            },
        )
    }

    uninstallTarget?.let { ext ->
        ViaAlertDialog(
            onDismissRequest = { uninstallTarget = null },
            title = stringResource(R.string.uninstall),
            message = stringResource(R.string.uninstall_item_message, ext.name),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                scope.launch {
                    runCatching { manager.uninstall(ext.id) }
                    load()
                }
            },
        )
    }

    errorMessage?.let { msg ->
        ViaAlertDialog(
            onDismissRequest = { errorMessage = null },
            title = stringResource(R.string.extension_install_failed),
            message = msg,
            positiveText = stringResource(android.R.string.ok),
        )
    }
}

@Composable
fun ExtensionDetailsScreen(
    extensionId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val bridge = LocalViaBrowserBridge.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val manager = remember { Engines.backend.extensions }

    if (manager == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var extension by remember { mutableStateOf<ExtensionInfo?>(null) }
    var closing by remember { mutableStateOf(false) }
    var showUninstall by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            val found = runCatching { manager.list() }.getOrDefault(emptyList()).firstOrNull { it.id == extensionId }
            extension = found
            if (found == null && !closing) {
                closing = true
                onBack()
            }
        }
    }

    DisposableEffect(manager, extensionId) {
        val listener: () -> Unit = { load() }
        manager.addListener(listener)
        load()
        onDispose { manager.removeListener(listener) }
    }

    val ext = extension

    ViaSettingsScaffold(
        title = ext?.name ?: stringResource(R.string.settings_extensions),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarTextAction(
                text = stringResource(R.string.update),
                onClick = {
                    val current = ext ?: return@ViaToolbarTextAction
                    toast.show(resources.getString(R.string.update_pending))
                    scope.launch {
                        try {
                            val updated = manager.update(current.id)
                            toast.show(
                                if (updated == null) resources.getString(R.string.extension_up_to_date, current.name)
                                else resources.getString(R.string.update_extensions_completed),
                            )
                        } catch (error: ExtensionInstallError) {
                            if (error.kind != ExtensionInstallError.Kind.CANCELED) {
                                errorMessage = ExtensionHost.errorMessage(context, error)
                            }
                        }
                        load()
                    }
                },
            )
            ViaToolbarTextAction(
                text = stringResource(R.string.uninstall),
                onClick = { if (ext != null) showUninstall = true },
            )
        },
    ) { bottomPadding ->
        if (ext != null) {
            val required = remember(ext) { ExtensionPermissions.lines(context, ext.permissions, ext.origins) }
            val optionalPerms = remember(ext) {
                ext.optionalPermissions.mapNotNull { name ->
                    ExtensionPermissions.lines(context, listOf(name), emptyList()).firstOrNull()?.let { Triple(name, 0, it) }
                } + ext.optionalOrigins.map { origin ->
                    Triple(origin, 1, ExtensionPermissions.lines(context, emptyList(), listOf(origin)).first())
                } + ext.optionalDataCollection.mapNotNull { name ->
                    ExtensionPermissions.dataLines(context, listOf(name)).firstOrNull()?.let { Triple(name, 2, it) }
                }
            }

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
                item {
                    ViaSettingsRow(
                        title = ext.name,
                        summary = listOfNotNull(ext.version.takeIf(String::isNotEmpty), ext.creator)
                            .joinToString(" · ").ifEmpty { null },
                    )
                }
                ext.description?.let { desc ->
                    item { ViaSettingsRow(title = desc, wrapTitle = true) }
                }
                if (ext.enabled && ext.optionsUrl != null) {
                    item { ViaSettingsRow(stringResource(R.string.extension_options), onClick = { manager.openOptions(ext.id) }) }
                }
                ext.homepageUrl?.let { url ->
                    item { ViaSettingsRow(stringResource(R.string.info_homepage_url), url, onClick = { bridge.openUrl(url, 1) }) }
                }
                ext.storeUrl?.let { url ->
                    item {
                        ViaSettingsRow(
                            stringResource(R.string.extension_store_page, manager.storeInfo.storeName),
                            onClick = { bridge.openUrl(url, 1) },
                        )
                    }
                }
                if (required.isNotEmpty()) {
                    item { ViaSettingsHeading(stringResource(R.string.extension_permissions)) }
                    items(required) { line -> ViaSettingsRow(title = line, wrapTitle = true) }
                }
                if (optionalPerms.isNotEmpty()) {
                    item { ViaSettingsHeading(stringResource(R.string.extension_optional_permissions)) }
                    items(optionalPerms) { (name, kind, label) ->
                        val granted = name in when (kind) {
                            0 -> ext.grantedOptionalPermissions
                            1 -> ext.grantedOptionalOrigins
                            else -> ext.grantedOptionalDataCollection
                        }
                        ViaSettingsToggleRow(
                            title = label,
                            checked = granted,
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        manager.setOptionalPermission(
                                            ext.id,
                                            name.takeIf { kind == 0 },
                                            name.takeIf { kind == 1 },
                                            !granted,
                                            name.takeIf { kind == 2 },
                                        )
                                    }
                                    load()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showUninstall && ext != null) {
        ViaAlertDialog(
            onDismissRequest = { showUninstall = false },
            title = stringResource(R.string.uninstall),
            message = stringResource(R.string.uninstall_item_message, ext.name),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                scope.launch {
                    runCatching { manager.uninstall(ext.id) }
                    load()
                }
            },
        )
    }

    errorMessage?.let { msg ->
        ViaAlertDialog(
            onDismissRequest = { errorMessage = null },
            title = stringResource(R.string.extension_install_failed),
            message = msg,
            positiveText = stringResource(android.R.string.ok),
        )
    }
}

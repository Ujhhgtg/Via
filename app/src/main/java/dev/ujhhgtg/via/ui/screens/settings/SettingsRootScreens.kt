package dev.ujhhgtg.via.ui.screens.settings

import android.annotation.SuppressLint
import android.app.Activity
import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.util.withJson
import dev.ujhhgtg.via.BuildConfig
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.Shell
import dev.ujhhgtg.via.browser.BrowserDataCleaner
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.browser.script.ScriptResources
import dev.ujhhgtg.via.browser.script.ScriptStore
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDataBackup
import dev.ujhhgtg.via.browser.UserAgentPolicy
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SettingsData
import dev.ujhhgtg.via.data.SettingsDataRepository
import dev.ujhhgtg.via.data.settings.BackupSections
import dev.ujhhgtg.via.data.settings.ClearDataCategory
import dev.ujhhgtg.via.data.settings.RestoreTabsMode
import dev.ujhhgtg.via.data.settings.ScreenOrientation
import dev.ujhhgtg.via.data.settings.SslWarningType
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.settings.ExternalDownloadManagers
import dev.ujhhgtg.via.settings.ExternalVideoPlayers
import dev.ujhhgtg.via.settings.SettingsRecordsCodec
import dev.ujhhgtg.via.sync.LegacyCloudData
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaFastScrollBar
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaProgressDialog
import dev.ujhhgtg.via.ui.components.ViaSettingsChoiceRow
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.components.findActivity
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.navigation.predictiveBackSupported
import dev.ujhhgtg.via.ui.theme.LocalViaThemeState
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val navigator = LocalNavigator.current
    val hasExtensions = remember { Engines.backend.extensions != null }

    ViaSettingsScaffold(title = stringResource(R.string.settings), onBack = onBack) { bottomPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = bottomPadding,
        ) {
            item { ViaSettingsRow(stringResource(R.string.settings_general), onClick = { navigator.push(ViaRoute.GeneralSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.settings_skin), onClick = { navigator.push(ViaRoute.HomeCustomization) }) }
            item { ViaSettingsRow(stringResource(R.string.settings_privacy), onClick = { navigator.push(ViaRoute.PrivacySettings) }) }
            item { ViaSettingsRow(stringResource(R.string.settings_advanced), onClick = { navigator.push(ViaRoute.AdvancedSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.settings_script), onClick = { navigator.push(ViaRoute.ScriptSettings()) }) }
            if (hasExtensions) {
                item { ViaSettingsRow(stringResource(R.string.settings_extensions), onClick = { navigator.push(ViaRoute.ExtensionSettings) }) }
            }
            item { ViaSettingsRow(stringResource(R.string.settings_about), onClick = { navigator.push(ViaRoute.AboutSettings) }) }
        }
    }
}

private enum class GeneralDialog {
    NONE, HOMEPAGE, CUSTOM_HOMEPAGE, LANGUAGE, RESTART_LANGUAGE, ORIENTATION,
    DOWNLOAD_LOCATION, DOWNLOAD_MANAGER, VIDEO_PLAYER, CLEAR_DATA, CLEAR_ON_EXIT,
    BOOKMARK_TRANSFER, EXPORT_BACKUP, RESTORE_TABS,
}

@SuppressLint("SdCardPath")
@Composable
fun GeneralSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val preferences = remember(context) { BrowserPreferences(context) }

    var refreshTick by remember { mutableIntStateOf(0) }
    var managers by remember { mutableStateOf<List<ExternalDownloadManagers.Choice>?>(null) }
    var players by remember { mutableStateOf<List<ExternalVideoPlayers.Choice>?>(null) }
    var agentTitle by remember { mutableStateOf<String?>(null) }
    var activeDialog by remember { mutableStateOf(GeneralDialog.NONE) }
    var transferBusy by remember { mutableStateOf(false) }
    var backupSections by remember { mutableIntStateOf(31) }
    var defaultBrowserFallback by remember { mutableStateOf(false) }

    val requestDefaultBrowserLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val roleManager = context.getSystemService(RoleManager::class.java)
        val held = roleManager?.isRoleHeld(RoleManager.ROLE_BROWSER) == true
        defaultBrowserFallback = !held && res.resultCode == Activity.RESULT_CANCELED
    }

    fun requestDefaultBrowser() {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_BROWSER)) {
            if (roleManager.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                defaultBrowserFallback = false
                toast.show(resources.getString(R.string.already_default_browser))
                return
            }
            if (!defaultBrowserFallback) {
                val launched = try {
                    requestDefaultBrowserLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                    true
                } catch (_: ActivityNotFoundException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
                if (launched) return
            }
        }
        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    }

    LaunchedEffect(preferences) {
        preferences.flow.collect { refreshTick++ }
    }

    LaunchedEffect(refreshTick) {
        val appContext = context.applicationContext
        val selectedUa = preferences.userAgentChoice
        val (m, p, ua) = withContext(Dispatchers.IO) {
            val dm = runCatching { ExternalDownloadManagers.choices(appContext) }.getOrNull()
            val vp = runCatching { ExternalVideoPlayers.choices(appContext) }.getOrNull()
            val title = runCatching {
                when (selectedUa) {
                    is UserAgentId.Builtin -> appContext.getString(UserAgentPolicy.labelRes(selectedUa.preset))
                    is UserAgentId.Custom -> SettingsDataRepository(BrowserDatabase.shared(appContext)).find(selectedUa.dbId)
                        ?.takeIf { it.type == SettingsData.USER_AGENT }?.title.orEmpty()
                    UserAgentId.InlineCustom -> appContext.getString(R.string.agent_custom)
                }
            }.getOrNull()
            Triple(dm, vp, title)
        }
        managers = m
        players = p
        agentTitle = ua
    }

    fun exportDate(): String {
        val locale = Locale.getDefault()
        val pattern = when (locale.country) {
            "US" -> "MMddyyyy"
            "UK" -> "ddMMyyyy"
            else -> "yyyyMMdd"
        }
        return SimpleDateFormat(pattern, locale).format(Date())
    }

    fun <T> runTransfer(work: () -> T, onDone: (T) -> Unit) {
        transferBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching(work) }
            transferBusy = false
            result.onSuccess(onDone)
        }
    }

    val chooseDirLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.data ?: return@rememberLauncherForActivityResult
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            preferences.downloadDirectory = uri.toString()
            refreshTick++
        }
    }

    val importBookmarksLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.data ?: return@rememberLauncherForActivityResult
            val appCtx = context.applicationContext
            runTransfer({
                runCatching {
                    appCtx.contentResolver.openInputStream(uri)?.use {
                        BookmarkRepository(BrowserDatabase.shared(appCtx)).importHtml(it)
                    } ?: 0
                }.getOrDefault(0)
            }) { count ->
                GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                toast.show(
                    if (count <= 0) resources.getString(R.string.import_bookmark_error)
                    else resources.getQuantityString(R.plurals.bookmarks_imported, count, count),
                )
            }
        }
    }

    val exportBookmarksLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.data ?: return@rememberLauncherForActivityResult
            val appCtx = context.applicationContext
            runTransfer({
                runCatching {
                    appCtx.contentResolver.openOutputStream(uri)?.use {
                        BookmarkRepository(BrowserDatabase.shared(appCtx)).exportHtml(it)
                    } ?: 0
                }.getOrDefault(0)
            }) { count ->
                toast.show(resources.getString(if (count == 0) R.string.no_bookmark else R.string.bookmarks_exported_successfully))
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.data ?: return@rememberLauncherForActivityResult
            val appCtx = context.applicationContext
            runTransfer({
                var name: String? = null
                var size = 0L
                if (uri.scheme.equals("file", true)) {
                    uri.path?.let { File(it).let { f -> name = f.name; size = f.length() } }
                } else {
                    appCtx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            name = c.getString(0)
                            size = c.getLong(1)
                        }
                    }
                }
                if (name == null || size <= 0L) return@runTransfer 2
                if (size > 67_108_864L) return@runTransfer 3
                val db = BrowserDatabase.shared(appCtx)
                val restored = appCtx.contentResolver.openInputStream(uri)?.use { input ->
                    if (name!!.lowercase(Locale.ROOT).endsWith(".zip")) {
                        val entries = linkedMapOf<String, ByteArray>()
                        BrowserDataBackup(db).importZip(input) { file, bytes -> entries[file] = bytes }
                        entries["settings.txt"]?.let {
                            require(SettingsRecordsCodec(appCtx, db).importRecords(it.toString(Charsets.UTF_8), entries = entries))
                        }
                        true
                    } else {
                        val source = input.bufferedReader().use { it.lineSequence().joinToString("") }
                        LegacyCloudData(appCtx, db).restore(source)
                    }
                } ?: false
                if (restored) 0 else 1
            }) { status ->
                toast.show(
                    resources.getString(
                        when (status) {
                            0 -> R.string.import_data_succeed
                            3 -> R.string.import_data_failed_file_too_large
                            else -> R.string.import_data_failed
                        },
                    ),
                )
                if (status == 0) {
                    context.findActivity()?.requestedOrientation = preferences.resolvedScreenOrientation()
                    applicationIoScope.launch {
                        val scripts = ScriptStore(appCtx).use { it.list() }
                        val deps = scripts.filter { it.requires.isNotEmpty() || it.resources.isNotEmpty() }
                        if (deps.isNotEmpty()) {
                            val resources = ScriptResources(appCtx)
                            deps.filterNot { resources.ensure(it) }
                        }
                    }
                    refreshTick++
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri = res.data?.data ?: return@rememberLauncherForActivityResult
            val appCtx = context.applicationContext
            val sections = backupSections
            runTransfer({
                val db = BrowserDatabase.shared(appCtx)
                val extraEntries = linkedMapOf<String, ByteArray>()
                if (sections and BackupSections.SETTINGS != 0) extraEntries.putAll(SettingsRecordsCodec(appCtx, db).exportArchiveEntries())
                appCtx.contentResolver.openOutputStream(uri)?.use {
                    BrowserDataBackup(db).exportZip(it, extraEntries, sections)
                } != null
            }) { success ->
                if (success) toast.show(resources.getString(R.string.data_exported_successfully))
            }
        }
    }

    fun launchChooseDir() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            if (preferences.downloadDirectory.startsWith("content://")) {
                putExtra(DocumentsContract.EXTRA_INITIAL_URI, preferences.downloadDirectory.toUri())
            }
        }
        chooseDirLauncher.launch(intent)
    }

    val orientationAllowed = Build.VERSION.SDK_INT < 36 || config.smallestScreenWidthDp < 600
    val orientationChoices = ScreenOrientation.entries
    val orientationLabels = intArrayOf(R.string.follow_system, R.string.orientation_auto, R.string.orientation_portrait, R.string.orientation_landscape)
    val restoreChoices = RestoreTabsMode.entries
    val restoreLabels = intArrayOf(R.string.disable_restore, R.string.always_restore, R.string.ask_first)

    // Trigger recomposition cleanly from refreshTick
    val currentLanguage = remember(refreshTick) {
        val lang = preferences.language.orEmpty()
        if (lang.isEmpty()) resources.getString(R.string.follow_system)
        else {
            val loc = Locale.forLanguageTag(lang)
            val n = loc.getDisplayLanguage(loc)
            val c = loc.getDisplayCountry(loc)
            (if (c.isEmpty()) n else "$n($c)").takeUnless { it == lang } ?: resources.getString(R.string.follow_system)
        }
    }
    val currentHome = remember(refreshTick) {
        when (preferences.home) {
            "about:home", "about:links" -> resources.getString(R.string.default_set)
            "about:blank" -> resources.getString(R.string.action_blank)
            "about:bookmarks" -> resources.getString(R.string.action_bookmarks)
            else -> preferences.home
        }
    }
    val currentDownloadDir = remember(refreshTick) {
        val dir = preferences.downloadDirectory
        if (!dir.startsWith("content://")) "/sdcard/$dir"
        else {
            val uri = dir.toUri()
            val direct = runCatching {
                context.contentResolver.query(uri, arrayOf("_data"), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0)?.takeIf(String::isNotEmpty) else null
                }
            }.getOrNull()
            if (direct != null) direct
            else {
                val doc = runCatching { DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri)) }.getOrDefault(uri)
                runCatching {
                    context.contentResolver.query(doc, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) c.getString(0) else null
                    }
                }.getOrNull() ?: dir
            }
        }
    }

    val currentManager = managers?.firstOrNull { it.id == preferences.downloadManager.orEmpty() } ?: managers?.firstOrNull()
    val currentPlayer = players?.firstOrNull { it.packageName == preferences.videoPlayer.orEmpty() } ?: players?.firstOrNull()
    val showUndoClose = remember(refreshTick) { preferences.showUndoCloseTab }
    val currentOrientationIdx = remember(refreshTick, orientationAllowed) {
        if (orientationAllowed) orientationChoices.indexOf(preferences.screenOrientation).coerceAtLeast(0) else 0
    }
    val currentRestoreIdx = remember(refreshTick) { restoreChoices.indexOf(preferences.restoreClosedTabs).coerceAtLeast(0) }
    val currentUiFont = remember(refreshTick) { preferences.uiFont }

    ViaSettingsScaffold(title = stringResource(R.string.settings_general), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item { ViaSettingsRow(stringResource(R.string.sync), onClick = { navigator.push(ViaRoute.SyncSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.agent), agentTitle, onClick = { navigator.push(ViaRoute.UserAgentSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.clear_data), onClick = { activeDialog = GeneralDialog.CLEAR_DATA }) }
            item { ViaSettingsRow(stringResource(R.string.block_ads), onClick = { navigator.push(ViaRoute.BlockAdsSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.site_conf), onClick = { navigator.push(ViaRoute.GlobalSiteSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.action_night), onClick = { navigator.push(ViaRoute.NightModeSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.reader_mode), onClick = { navigator.push(ViaRoute.ReaderSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.toolbars_settings), onClick = { navigator.push(ViaRoute.ToolbarSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.customize_menu), onClick = { navigator.push(ViaRoute.MenuCustomization) }) }
            item { ViaSettingsRow(stringResource(R.string.customize_context_menu), onClick = { navigator.push(ViaRoute.ContextMenuSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.language), currentLanguage, onClick = { activeDialog = GeneralDialog.LANGUAGE }) }
            item { ViaSettingsRow(stringResource(R.string.home), currentHome, onClick = { activeDialog = GeneralDialog.HOMEPAGE }) }
            item { ViaSettingsRow(stringResource(R.string.search_settings), onClick = { navigator.push(ViaRoute.SearchSettings) }) }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.orientation),
                    summary = stringResource(orientationLabels[currentOrientationIdx]),
                    disabled = !orientationAllowed,
                    onClick = { activeDialog = GeneralDialog.ORIENTATION },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.download),
                    summary = currentDownloadDir,
                    onClick = {
                        if (preferences.downloadDirectory == Environment.DIRECTORY_DOWNLOADS) launchChooseDir()
                        else activeDialog = GeneralDialog.DOWNLOAD_LOCATION
                    },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.addon_download),
                    summary = currentManager?.label ?: stringResource(R.string.built_in_download_manager),
                    disabled = managers == null,
                    onClick = { activeDialog = GeneralDialog.DOWNLOAD_MANAGER },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.external_video_player),
                    summary = currentPlayer?.label ?: stringResource(R.string.player_system_sharing),
                    disabled = players == null,
                    onClick = { activeDialog = GeneralDialog.VIDEO_PLAYER },
                )
            }
            item { ViaSettingsRow(stringResource(R.string.clear_data_on_exit), onClick = { activeDialog = GeneralDialog.CLEAR_ON_EXIT }) }
            item { ViaSettingsRow(stringResource(R.string.font), currentUiFont.ifEmpty { null }, onClick = { navigator.push(ViaRoute.FontSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.settings_operation), stringResource(R.string.operation_hint), onClick = { navigator.push(ViaRoute.GesturesSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.import_or_export_bookmarks), onClick = { activeDialog = GeneralDialog.BOOKMARK_TRANSFER }) }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.import_data),
                    onClick = {
                        importBackupLauncher.launch(
                            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                type = "*/*"
                                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "text/plain"))
                                addCategory(Intent.CATEGORY_OPENABLE)
                            },
                        )
                    },
                )
            }
            item { ViaSettingsRow(stringResource(R.string.export_data), stringResource(R.string.export_data_description), onClick = { activeDialog = GeneralDialog.EXPORT_BACKUP }) }
            item { ViaSettingsRow(stringResource(R.string.restore_tabs), stringResource(restoreLabels[currentRestoreIdx]), onClick = { activeDialog = GeneralDialog.RESTORE_TABS }) }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.show_toast_to_undo_closing_tab),
                    summary = stringResource(R.string.show_toast_to_undo_closing_tab_description),
                    checked = showUndoClose,
                    onClick = {
                        preferences.showUndoCloseTab = !showUndoClose
                        refreshTick++
                    },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.setting_default),
                    summary = if (defaultBrowserFallback) stringResource(R.string.operation_opensettings) else null,
                    onClick = { requestDefaultBrowser() },
                )
            }
        }
    }

    val dataCategories = ClearDataCategory.entries
    val dataLabels = dataCategories.map { category ->
        stringResource(
            when (category) {
                ClearDataCategory.CACHE -> R.string.data_cache
                ClearDataCategory.FORM_DATA -> R.string.data_form_data
                ClearDataCategory.HISTORY -> R.string.data_history
                ClearDataCategory.CLOSED_TABS -> R.string.recently_closed_tabs
                ClearDataCategory.STORAGE -> R.string.data_storage
                ClearDataCategory.COOKIES -> R.string.data_cookies
                ClearDataCategory.APP_CACHE -> R.string.data_app_cache
            },
        )
    }

    when (activeDialog) {
        GeneralDialog.NONE -> Unit
        GeneralDialog.HOMEPAGE -> {
            val current = when (preferences.home) {
                "about:home", "about:links" -> 0
                "about:blank" -> 1
                "about:bookmarks" -> 2
                else -> 3
            }
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.home),
                singleChoiceItems = listOf(
                    stringResource(R.string.default_set),
                    stringResource(R.string.action_blank),
                    stringResource(R.string.action_bookmarks),
                    stringResource(R.string.action_webpage),
                ),
                selectedSingleChoice = current,
                onSingleChoiceSelect = { which ->
                    if (which < 3) {
                        preferences.home = arrayOf("about:home", "about:blank", "about:bookmarks")[which]
                        refreshTick++
                        activeDialog = GeneralDialog.NONE
                    } else {
                        activeDialog = GeneralDialog.CUSTOM_HOMEPAGE
                    }
                },
            )
        }
        GeneralDialog.CUSTOM_HOMEPAGE -> {
            ViaInputDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.title_custom_homepage),
                fields = listOf(
                    ViaInputFieldSpec(
                        initialText = preferences.home.takeUnless { it.startsWith("about:") } ?: "https://m.baidu.com/",
                        hint = stringResource(R.string.title_custom_homepage),
                        lines = 3,
                    ),
                ),
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onConfirm = { values ->
                    val raw = values.firstOrNull()?.trim().orEmpty()
                    val normalized = UrlResolver.normalizeInput(raw, null)
                    if (normalized != null && normalized.contains("://")) {
                        preferences.home = normalized
                        refreshTick++
                    }
                },
            )
        }
        GeneralDialog.LANGUAGE -> {
            val tags = remember(context) {
                buildList {
                    val parser = resources.getXml(R.xml.locales_config)
                    parser.use { p ->
                        while (p.eventType != XmlPullParser.END_DOCUMENT) {
                            if (p.eventType == XmlPullParser.START_TAG && p.name == "locale") {
                                p.getAttributeValue("http://schemas.android.com/apk/res/android", "name")?.let(::add)
                            }
                            p.next()
                        }
                    }
                }.sorted()
            }
            val labels = listOf(stringResource(R.string.follow_system)) + tags.map { tag ->
                Locale.forLanguageTag(tag).let { it.getDisplayName(it) }
            }
            val selectedTag = preferences.language?.let { Locale.forLanguageTag(it).toLanguageTag() }
            val currentIdx = tags.indexOfFirst { Locale.forLanguageTag(it).toLanguageTag() == selectedTag } + 1
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.language),
                singleChoiceItems = labels,
                selectedSingleChoice = currentIdx,
                onSingleChoiceSelect = { which ->
                    if (which != currentIdx) {
                        preferences.language = tags.getOrNull(which - 1)
                        refreshTick++
                        activeDialog = GeneralDialog.RESTART_LANGUAGE
                    } else {
                        activeDialog = GeneralDialog.NONE
                    }
                },
            )
        }
        GeneralDialog.RESTART_LANGUAGE -> {
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.language),
                message = stringResource(R.string.restart_to_take_effect),
                positiveText = stringResource(R.string.crash_restart),
                negativeText = stringResource(android.R.string.cancel),
                onPositiveClick = { _, _ ->
                    context.startActivity(
                        Intent.makeRestartActivityTask(ComponentName(context, Shell::class.java))
                            .setPackage(context.packageName),
                    )
                    exitProcess(0)
                },
            )
        }
        GeneralDialog.ORIENTATION -> {
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.orientation),
                singleChoiceItems = orientationLabels.map { stringResource(it) },
                selectedSingleChoice = orientationChoices.indexOf(preferences.screenOrientation).coerceAtLeast(0),
                onSingleChoiceSelect = { which ->
                    val chosen = orientationChoices.getOrNull(which) ?: return@ViaAlertDialog
                    preferences.screenOrientation = chosen
                    if (orientationAllowed) {
                        context.findActivity()?.requestedOrientation = preferences.resolvedScreenOrientation()
                    }
                    refreshTick++
                },
            )
        }
        GeneralDialog.DOWNLOAD_LOCATION -> {
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.download),
                items = listOf(
                    ViaDialogItem(0, stringResource(R.string.action_default_location)),
                    ViaDialogItem(1, stringResource(R.string.action_choose_folder)),
                ),
                onItemClick = { which ->
                    if (which == 0) {
                        preferences.downloadDirectory = Environment.DIRECTORY_DOWNLOADS
                        refreshTick++
                    } else {
                        launchChooseDir()
                    }
                },
            )
        }
        GeneralDialog.DOWNLOAD_MANAGER -> {
            val list = managers.orEmpty()
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.addon_download),
                singleChoiceItems = list.map { it.label },
                selectedSingleChoice = list.indexOfFirst { it.id == preferences.downloadManager.orEmpty() }.coerceAtLeast(0),
                onSingleChoiceSelect = { idx ->
                    list.getOrNull(idx)?.let {
                        preferences.downloadManager = it.id
                        refreshTick++
                    }
                },
            )
        }
        GeneralDialog.VIDEO_PLAYER -> {
            val list = players.orEmpty()
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.external_video_player),
                message = stringResource(R.string.external_video_player_description),
                singleChoiceItems = list.map { it.label },
                selectedSingleChoice = list.indexOfFirst { it.packageName == preferences.videoPlayer.orEmpty() }.coerceAtLeast(0),
                onSingleChoiceSelect = { idx ->
                    list.getOrNull(idx)?.let {
                        preferences.videoPlayer = it.packageName
                        refreshTick++
                    }
                },
            )
        }
        GeneralDialog.CLEAR_DATA -> {
            val initial = dataCategories.indices.filter { dataCategories[it] in preferences.clearData }.toSet()
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.clear_data),
                multiChoiceItems = dataLabels,
                initialMultiChoice = initial,
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onPositiveClick = { selected, _ ->
                    val chosen = buildSet {
                        for (i in selected) dataCategories.getOrNull(i)?.let(::add)
                    }
                    preferences.clearData = chosen
                    if (BrowserDataCleaner(context, BrowserDatabase.shared(context)).clearManual(chosen)) {
                        toast.show(resources.getString(R.string.data_cleared))
                    }
                },
            )
        }
        GeneralDialog.CLEAR_ON_EXIT -> {
            val initial = dataCategories.indices.filter { dataCategories[it] in preferences.clearDataOnExit }.toSet()
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.clear_data_on_exit),
                multiChoiceItems = dataLabels,
                initialMultiChoice = initial,
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onPositiveClick = { selected, _ ->
                    preferences.clearDataOnExit = buildSet {
                        for (i in selected) dataCategories.getOrNull(i)?.let(::add)
                    }
                },
            )
        }
        GeneralDialog.BOOKMARK_TRANSFER -> {
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.import_or_export_bookmarks),
                items = listOf(
                    ViaDialogItem(0, stringResource(R.string.export_bookmarks)),
                    ViaDialogItem(1, stringResource(R.string.import_bookmarks)),
                ),
                onItemClick = { which ->
                    if (which == 0) {
                        exportBookmarksLauncher.launch(
                            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                type = "text/html"
                                putExtra(
                                    Intent.EXTRA_TITLE,
                                    "${resources.getString(R.string.app_name)}_${resources.getString(R.string.action_bookmarks)}_${exportDate()}.html",
                                )
                            },
                        )
                    } else {
                        importBookmarksLauncher.launch(
                            Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                                type = "*/*"
                                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/html"))
                                addCategory(Intent.CATEGORY_OPENABLE)
                            },
                        )
                    }
                },
            )
        }
        GeneralDialog.EXPORT_BACKUP -> {
            val labels = listOf(
                stringResource(R.string.action_bookmarks),
                stringResource(R.string.action_favorites),
                stringResource(R.string.action_history),
                stringResource(R.string.recently_closed_tabs),
                stringResource(R.string.settings),
            )
            val masks = intArrayOf(
                BackupSections.BOOKMARKS,
                BackupSections.FAVORITES,
                BackupSections.HISTORY,
                BackupSections.CLOSED_TABS,
                BackupSections.SETTINGS,
            )
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.export_data),
                multiChoiceItems = labels,
                initialMultiChoice = setOf(0, 1, 2, 3, 4),
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onPositiveClick = { selected, _ ->
                    val mask = selected.fold(0) { acc, i -> acc or masks[i] }
                    if (mask != 0) {
                        backupSections = mask
                        exportBackupLauncher.launch(
                            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                type = "application/zip"
                                putExtra(
                                    Intent.EXTRA_TITLE,
                                    "${resources.getString(R.string.app_name)}_${resources.getString(R.string.data_file)}_${exportDate()}.zip",
                                )
                            },
                        )
                    }
                },
            )
        }
        GeneralDialog.RESTORE_TABS -> {
            ViaAlertDialog(
                onDismissRequest = { activeDialog = GeneralDialog.NONE },
                title = stringResource(R.string.restore_tabs),
                singleChoiceItems = restoreLabels.map { stringResource(it) },
                selectedSingleChoice = currentRestoreIdx,
                onSingleChoiceSelect = { which ->
                    val chosen = restoreChoices.getOrNull(which) ?: return@ViaAlertDialog
                    preferences.restoreClosedTabs = chosen
                    if (chosen != RestoreTabsMode.NEVER) toast.show(resources.getString(R.string.restore_tabs_hint_settings))
                    refreshTick++
                },
            )
        }
    }

    if (transferBusy) {
        ViaProgressDialog(text = stringResource(R.string.wait_a_moment), cancelable = false)
    }
}

@Composable
fun PrivacySettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }
    var doNotTrack by remember { mutableStateOf(preferences.doNotTrack) }
    var disableWebRtc by remember { mutableStateOf(preferences.disableWebRtc) }
    var doNotSell by remember { mutableStateOf(preferences.doNotSellOrShare) }

    ViaSettingsScaffold(title = stringResource(R.string.settings_privacy), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.do_not_track),
                    checked = doNotTrack,
                    onClick = {
                        doNotTrack = !doNotTrack
                        preferences.doNotTrack = doNotTrack
                        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.disable_webrtc),
                    checked = disableWebRtc,
                    onClick = {
                        disableWebRtc = !disableWebRtc
                        preferences.disableWebRtc = disableWebRtc
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.do_not_sell_or_share),
                    summary = stringResource(R.string.do_not_sell_or_share_description),
                    checked = doNotSell,
                    onClick = {
                        doNotSell = !doNotSell
                        preferences.doNotSellOrShare = doNotSell
                        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                    },
                )
            }
        }
    }
}

@Composable
fun AdvancedSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val bridge = LocalViaBrowserBridge.current
    val themeState = LocalViaThemeState.current
    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }
    var saveData by remember { mutableStateOf(preferences.saveData) }
    var showSniffer by remember { mutableStateOf(preferences.showSnifferButton) }
    var webPageDebug by remember { mutableStateOf(preferences.webPageDebug) }
    var disablePredictive by remember { mutableStateOf(preferences.disablePredictiveBack) }
    var disableCustomTabs by remember { mutableStateOf(preferences.disableCustomTabs) }
    var disableSafeBrowsing by remember { mutableStateOf(!preferences.safeBrowsing) }
    var showDebugInfoDialog by remember { mutableStateOf(false) }
    var showSslConfirmDialog by remember { mutableStateOf(false) }

    ViaSettingsScaffold(title = stringResource(R.string.settings_advanced), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.save_data),
                    summary = stringResource(R.string.save_data_description),
                    checked = saveData,
                    onClick = {
                        saveData = !saveData
                        preferences.saveData = saveData
                        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.show_sniffer_btn_automatically),
                    checked = showSniffer,
                    onClick = {
                        showSniffer = !showSniffer
                        preferences.showSnifferButton = showSniffer
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.web_page_debug),
                    checked = webPageDebug,
                    onClick = {
                        webPageDebug = !webPageDebug
                        preferences.webPageDebug = webPageDebug
                        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                        if (webPageDebug) showDebugInfoDialog = true
                    },
                )
            }
            if (predictiveBackSupported) {
                item {
                    ViaSettingsToggleRow(
                        title = stringResource(R.string.disable_predictive_back_gesture),
                        checked = disablePredictive,
                        onClick = {
                            disablePredictive = !disablePredictive
                            preferences.disablePredictiveBack = disablePredictive
                            themeState?.disablePredictiveBack = disablePredictive
                        },
                    )
                }
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.disable_custom_tabs),
                    summary = stringResource(R.string.disable_custom_tabs_description),
                    checked = disableCustomTabs,
                    onClick = {
                        disableCustomTabs = !disableCustomTabs
                        preferences.disableCustomTabs = disableCustomTabs
                    },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.title_disable_safe_browsing),
                    summary = stringResource(R.string.title_disable_safe_browsing_description),
                    checked = disableSafeBrowsing,
                    onClick = {
                        disableSafeBrowsing = !disableSafeBrowsing
                        preferences.safeBrowsing = !disableSafeBrowsing
                        GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
                    },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.title_ignore_ssl_warnings),
                    summary = stringResource(R.string.title_ignore_ssl_warnings_description),
                    onClick = {
                        if (preferences.ignoredSslWarning.isNotEmpty()) {
                            navigator.push(ViaRoute.SslWarningsSettings)
                        } else {
                            showSslConfirmDialog = true
                        }
                    },
                )
            }
            item { ViaSettingsHeading(stringResource(R.string.debug_tools)) }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.css_insets_test_page),
                    summary = stringResource(R.string.css_insets_test_page_description),
                    onClick = { bridge.openUrl(UrlResolver.INSETS_TEST, 0) },
                )
            }
        }
    }

    if (showDebugInfoDialog) {
        ViaAlertDialog(
            onDismissRequest = { showDebugInfoDialog = false },
            title = stringResource(R.string.web_page_debug),
            message = stringResource(R.string.web_page_debug_info),
            positiveText = stringResource(android.R.string.ok),
        )
    }

    if (showSslConfirmDialog) {
        ViaAlertDialog(
            onDismissRequest = { showSslConfirmDialog = false },
            title = stringResource(R.string.title_ignore_ssl_warnings),
            message = stringResource(R.string.message_ignore_ssl_warnings),
            checkLabel = stringResource(R.string.title_ignore_ssl_warnings_confirmation),
            initialChecked = false,
            requireCheck = true,
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ -> navigator.push(ViaRoute.SslWarningsSettings) },
        )
    }
}

@Composable
fun SslWarningsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { BrowserPreferences(context) }
    var ignored by remember { mutableStateOf(preferences.ignoredSslWarning) }
    var showHelp by remember { mutableStateOf(false) }

    val items = remember {
        listOf(
            SslWarningType.UNTRUSTED to R.string.ssl_warning_certificate_untrusted,
            SslWarningType.DATE_INVALID to R.string.ssl_warning_certificate_date_invalid,
            SslWarningType.EXPIRED to R.string.ssl_warning_certificate_expired,
            SslWarningType.DOMAIN_MISMATCH to R.string.ssl_warning_certificate_domain_mismatch,
            SslWarningType.NOT_YET_VALID to R.string.ssl_warning_certificate_not_yet_valid,
            SslWarningType.INVALID to R.string.ssl_warning_certificate_invalid,
        )
    }

    ViaSettingsScaffold(
        title = stringResource(R.string.title_ignore_ssl_warnings),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.help), onClick = { showHelp = true })
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            itemsIndexed(items) { _, (warningType, labelRes) ->
                ViaSettingsChoiceRow(
                    title = stringResource(labelRes),
                    checked = warningType in ignored,
                    onClick = {
                        ignored = if (warningType in ignored) ignored - warningType else ignored + warningType
                        preferences.ignoredSslWarning = ignored
                    },
                )
            }
        }
    }

    if (showHelp) {
        ViaAlertDialog(
            onDismissRequest = { showHelp = false },
            title = stringResource(R.string.title_ignore_ssl_warnings),
            message = stringResource(R.string.message_ignore_ssl_warnings),
            positiveText = stringResource(android.R.string.ok),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AboutSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    var showEasterEgg by remember { mutableStateOf(false) }

    ViaSettingsScaffold(title = stringResource(R.string.settings_about), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.settings_about_logo),
                        contentDescription = stringResource(R.string.debugging_info),
                        modifier = Modifier
                            .size(60.dp)
                            .combinedClickable(
                                onClick = { navigator.push(ViaRoute.DebuggingInfo) },
                                onLongClick = { runCatching { context.startActivity(Intent("com.android.webview.SHOW_DEV_UI")) } },
                            ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    BasicText(
                        text = stringResource(R.string.app_name),
                        style = ViaTheme.typography.toolbarTitle.copy(
                            color = ViaTheme.colors.primaryText,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    BasicText(
                        text = BuildConfig.VERSION_NAME,
                        style = ViaTheme.typography.rowTitle.copy(
                            color = ViaTheme.colors.primaryText,
                            fontFamily = FontFamily.SansSerif,
                        ),
                        modifier = Modifier.clickable { showEasterEgg = true },
                    )
                }
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.open_source_repository),
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/Ujhhgtg/Via".toUri())) } },
                )
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.open_source_licenses),
                    onClick = { navigator.push(ViaRoute.OpenSourceLicenses) },
                )
            }
        }
    }

    if (showEasterEgg) {
        val quote = if (LocalConfiguration.current.locales[0].country.equals("CN", true)) {
            "莫忧世事兼身事，须著人间比梦间。"
        } else {
            "Less is more."
        }
        ViaAlertDialog(
            onDismissRequest = { showEasterEgg = false },
            title = BuildConfig.VERSION_NAME,
            message = quote,
            positiveText = stringResource(android.R.string.ok),
        )
    }
}

@Composable
fun DebuggingInfoScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val info = remember(context) {
        val metrics = resources.displayMetrics
        buildString {
            append("Device: ${Build.BRAND} ${Build.MODEL}(${Build.PRODUCT})\n")
            append("Package Name: ${context.packageName}\n")
            append("App Version: ${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})\n")
            append("Snapshot Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}\n")
            append("Supported ABIs: ${Build.SUPPORTED_ABIS.joinToString(" ")}\n")
            append("Display Size: ${metrics.heightPixels}x${metrics.widthPixels}\n")
            append("Android Version: ${Build.VERSION.RELEASE} API${Build.VERSION.SDK_INT}\n")
            append("Language: ${Locale.getDefault().toLanguageTag()}\n")
            Engines.backend.versionInfo().forEach { (label, value) -> append("$label: $value\n") }
        }.trim() + "\n\n"
    }

    ViaSettingsScaffold(title = stringResource(R.string.debugging_info), onBack = onBack) { bottomPadding ->
        SelectionContainer(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottomPadding)
                .padding(16.dp),
        ) {
            BasicText(
                text = info,
                style = ViaTheme.typography.rowSummary.copy(
                    color = ViaTheme.colors.primaryText,
                    fontFamily = FontFamily.Monospace,
                ),
            )
        }
    }
}

@Composable
fun OpenSourceLicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val libraries = remember(context) {
        Libs.Builder().withJson(context, R.raw.aboutlibraries).build().libraries
            .sortedBy { it.name.lowercase() }
    }

    ViaSettingsScaffold(title = stringResource(R.string.open_source_licenses), onBack = onBack) { bottomPadding ->
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            itemsIndexed(libraries) { _, lib ->
                val author = lib.organization?.name ?: lib.developers.firstOrNull()?.name
                val title = if (author != null) "${lib.name} - $author" else lib.name
                val summary = lib.licenses.joinToString { it.name }.ifEmpty { null }
                val url = lib.website ?: lib.scm?.url ?: lib.licenses.firstOrNull()?.url
                ViaSettingsRow(
                    title = title,
                    summary = summary,
                    onClick = {
                        if (url != null) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                    },
                )
            }
        }
        ViaFastScrollBar(listState = listState)
    }
}

@Composable
fun TabSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val restoreChoices = RestoreTabsMode.entries
    var restoreMode by remember { mutableStateOf(preferences.restoreClosedTabs) }
    var undoClose by remember { mutableStateOf(preferences.showUndoCloseTab) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    val restoreLabels = listOf(
        stringResource(R.string.disable_restore),
        stringResource(R.string.always_restore),
        stringResource(R.string.ask_first),
    )

    ViaSettingsScaffold(title = stringResource(R.string.tab_settings), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.restore_tabs),
                    summary = restoreLabels[restoreChoices.indexOf(restoreMode).coerceAtLeast(0)],
                    onClick = { showRestoreDialog = true },
                )
            }
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.show_toast_to_undo_closing_tab),
                    summary = stringResource(R.string.show_toast_to_undo_closing_tab_description),
                    checked = undoClose,
                    onClick = {
                        undoClose = !undoClose
                        preferences.showUndoCloseTab = undoClose
                    },
                )
            }
        }
    }

    if (showRestoreDialog) {
        ViaAlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            title = stringResource(R.string.restore_tabs),
            singleChoiceItems = restoreLabels,
            selectedSingleChoice = restoreChoices.indexOf(restoreMode).coerceAtLeast(0),
            onSingleChoiceSelect = { which ->
                val chosen = restoreChoices.getOrNull(which) ?: return@ViaAlertDialog
                restoreMode = chosen
                preferences.restoreClosedTabs = chosen
                if (chosen != RestoreTabsMode.NEVER) toast.show(resources.getString(R.string.restore_tabs_hint_settings))
            },
        )
    }
}

package dev.ujhhgtg.via.ui.screens.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.CloudServerRegion
import dev.ujhhgtg.via.data.settings.SyncProvider
import dev.ujhhgtg.via.downloads.DownloadNetwork
import dev.ujhhgtg.via.sync.BookmarkSyncConflict
import dev.ujhhgtg.via.sync.CloudAccountClient
import dev.ujhhgtg.via.sync.LegacyCloudData
import dev.ujhhgtg.via.sync.SyncConfiguration
import dev.ujhhgtg.via.sync.SyncConfigurationStore
import dev.ujhhgtg.via.sync.WebDavErrorFormatter
import dev.ujhhgtg.via.sync.WebDavSync
import dev.ujhhgtg.via.sync.WebDavSyncRuntime
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaCheckBoxRow
import dev.ujhhgtg.via.ui.components.ViaDialogButtonRow
import dev.ujhhgtg.via.ui.components.ViaDialogHeader
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.ViaDialogSurface
import dev.ujhhgtg.via.ui.components.ViaFormDialog
import dev.ujhhgtg.via.ui.components.ViaIconButton
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaProgressDialog
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaSkinIcon
import dev.ujhhgtg.via.ui.components.ViaText
import dev.ujhhgtg.via.ui.components.ViaTextField
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.theme.ViaDimensions
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface CloudFeedback {
    data object None : CloudFeedback
    data class Toast(val text: String) : CloudFeedback
    data class Dialog(val title: String, val message: String) : CloudFeedback
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SyncSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { BrowserPreferences(context) }
    val settings by preferences.flow.collectAsState()
    val store = remember(context) { SyncConfigurationStore(context) }

    val mode = settings.syncingChoice
    var savedWebDav by remember(store) { mutableStateOf(store.read()) }
    var lastSyncedAt by remember(context) { mutableLongStateOf(WebDavSyncRuntime.lastSynced(context)) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var busy by remember { mutableStateOf(false) }
    var lastSyncRequest by remember { mutableLongStateOf(0L) }

    var showCloudLogin by remember { mutableStateOf(false) }
    var showWebDavConfig by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showDeleteAccount by remember { mutableStateOf(false) }
    var showSectionsDialog by remember { mutableStateOf<WebDavSync.Operation?>(null) }
    var showManualOpDialog by remember { mutableStateOf(false) }
    var confirmDialog by remember { mutableStateOf<Triple<String?, String, () -> Unit>?>(null) }
    var messageDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var bookmarkConflictDialog by remember { mutableStateOf<Pair<BookmarkSyncConflict, String>?>(null) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                nowMs = System.currentTimeMillis()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    fun cloudClient() = CloudAccountClient(CloudAccountClient.Endpoints.original(preferences.cloudServer != CloudServerRegion.CHINA))
    fun passwordHash() = preferences.passwordHash

    fun runCloudWork(requiresNetwork: Boolean = true, task: suspend () -> CloudFeedback) {
        if (busy) return
        if (!DownloadNetwork.isAvailable(context)) {
            if (!requiresNetwork) {
                messageDialog = resources.getString(R.string.dialog_message) to resources.getString(R.string.conn_timeout)
            }
            return
        }
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { task() } }
            busy = false
            result.onSuccess { fb ->
                when (fb) {
                    is CloudFeedback.Toast -> toast.show(fb.text)
                    is CloudFeedback.Dialog -> messageDialog = fb.title to fb.message
                    CloudFeedback.None -> Unit
                }
            }.onFailure { err ->
                messageDialog = resources.getString(R.string.dialog_message) to resources.getString(
                    if (err is CloudAccountClient.ServiceUnavailable) R.string.code_500 else R.string.conn_timeout,
                )
            }
        }
    }

    fun handleSyncOutcome(outcome: WebDavSync.Outcome) {
        lastSyncedAt = WebDavSyncRuntime.lastSynced(context)
        nowMs = System.currentTimeMillis()
        if (outcome.isSuccess) {
            toast.show(
                resources.getString(
                    if (outcome.isConflictResolution) R.string.bookmarks_updated else R.string.sync_done,
                ),
            )
            return
        }
        val extraErrors = WebDavErrorFormatter.formatOutcomeErrors(
            context = context,
            failures = outcome.failures,
            hadSuccess = outcome.succeeded.isNotEmpty(),
            hasConflict = outcome.conflict != null,
        )
        val conflict = outcome.conflict
        if (conflict != null) {
            bookmarkConflictDialog = conflict to extraErrors
            return
        }
        val titleRes = if (outcome.isPartialFailure) R.string.sync_partially_failed else R.string.sync_failed
        messageDialog = resources.getString(titleRes) to extraErrors.ifEmpty { resources.getString(R.string.webdav_error_sync) }
    }

    fun syncWebDav(op: WebDavSync.Operation) {
        val saved = store.read()?.takeIf { it.isConfigured } ?: return
        if (System.currentTimeMillis() - lastSyncRequest < 1000L) return
        lastSyncRequest = System.currentTimeMillis()
        if (saved.sections == 0) {
            showSectionsDialog = op
            return
        }
        if (busy) return
        busy = true
        WebDavSyncRuntime.run(context, op) { result ->
            busy = false
            result.onSuccess(::handleSyncOutcome).onFailure { err ->
                messageDialog = resources.getString(R.string.sync_failed) to WebDavErrorFormatter.format(context, err, op)
            }
        }
    }

    fun resolveConflict(resolution: WebDavSync.Operation, conflict: BookmarkSyncConflict) {
        if (busy) return
        busy = true
        WebDavSyncRuntime.resolveBookmarkConflict(context, resolution, conflict) { result ->
            busy = false
            result.onSuccess(::handleSyncOutcome).onFailure { err ->
                messageDialog = resources.getString(R.string.sync_failed) to WebDavErrorFormatter.format(context, err, resolution)
            }
        }
    }

    val loggedIn = settings.login
    val userName = settings.username
    val cloudServer = settings.cloudServer ?: if (java.util.Locale.getDefault().country.equals("CN", true)) {
        CloudServerRegion.CHINA
    } else {
        CloudServerRegion.GLOBAL
    }

    fun selectedSectionsLabel(flags: Int): String = buildList {
        if (flags and 64 != 0) add(resources.getString(R.string.sync_data_favorites))
        if (flags and 16 != 0) add(resources.getString(R.string.sync_data_bookmarks))
        if (flags and 32 != 0) add(resources.getString(R.string.sync_data_settings))
    }.joinToString(resources.getString(R.string.delimiter)).ifEmpty { resources.getString(R.string.sync_data_none) }

    ViaSettingsScaffold(
        title = stringResource(R.string.sync),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarTextAction(
                text = stringResource(if (mode == SyncProvider.CLOUD) R.string.sync_webdav else R.string.settings_cloud),
                onClick = {
                    val nextMode = if (mode == SyncProvider.CLOUD) SyncProvider.WEBDAV else SyncProvider.CLOUD
                    preferences.syncingChoice = nextMode
                    if (nextMode == SyncProvider.WEBDAV) {
                        savedWebDav = store.read()
                        lastSyncedAt = WebDavSyncRuntime.lastSynced(context)
                        nowMs = System.currentTimeMillis()
                    }
                },
            )
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            if (mode == SyncProvider.CLOUD) {
                if (!loggedIn) {
                    item { ViaSettingsRow(stringResource(R.string.user), onClick = { showCloudLogin = true }) }
                } else {
                    item {
                        ViaSettingsRow(
                            title = userName,
                            onClick = {
                                confirmDialog = Triple(userName, resources.getString(R.string.log_out)) {
                                    preferences.login = false
                                }
                            },
                        )
                    }
                    item {
                        ViaSettingsRow(
                            title = stringResource(R.string.user_syns),
                            onClick = {
                                confirmDialog = Triple(resources.getString(R.string.user_syns), resources.getString(R.string.sync_prompt)) {
                                    val appCtx = context.applicationContext
                                    runCloudWork(requiresNetwork = false) {
                                        val source = cloudClient().pull(preferences.languageUserName, passwordHash())
                                        if (source.isEmpty()) CloudFeedback.Dialog(appCtx.getString(R.string.user_syns), appCtx.getString(R.string.code_500))
                                        else {
                                            LegacyCloudData(appCtx, BrowserDatabase.shared(appCtx)).restore(source)
                                            CloudFeedback.Dialog(appCtx.getString(R.string.user_syns), appCtx.getString(R.string.syns_success))
                                        }
                                    }
                                }
                            },
                        )
                    }
                    item {
                        ViaSettingsRow(
                            title = stringResource(R.string.user_update),
                            onClick = {
                                confirmDialog = Triple(resources.getString(R.string.user_update), resources.getString(R.string.upload_prompt)) {
                                    val appCtx = context.applicationContext
                                    val sections = LegacyCloudData(appCtx, BrowserDatabase.shared(appCtx)).uploadSections()
                                    if (sections["bookmark"].orEmpty().length > 48_000) {
                                        confirmDialog = Triple(
                                            appCtx.getString(R.string.user_update),
                                            appCtx.getString(R.string.bookmarks_data_to_long),
                                        ) {
                                            runCloudWork {
                                                cloudClient().push(preferences.languageUserName, passwordHash(), sections + ("bookmark" to null))
                                                CloudFeedback.Dialog(appCtx.getString(R.string.dialog_message), appCtx.getString(R.string.upload_success))
                                            }
                                        }
                                    } else {
                                        runCloudWork {
                                            cloudClient().push(preferences.languageUserName, passwordHash(), sections)
                                            CloudFeedback.Dialog(appCtx.getString(R.string.dialog_message), appCtx.getString(R.string.upload_success))
                                        }
                                    }
                                }
                            },
                        )
                    }
                    item {
                        ViaSettingsRow(
                            title = stringResource(R.string.delete_account),
                            summary = stringResource(R.string.delete_account_hint),
                            onClick = { showDeleteAccount = true },
                        )
                    }
                }
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.cloud_data_server),
                        summary = stringResource(if (cloudServer == CloudServerRegion.CHINA) R.string.chinese_server else R.string.global_server),
                        onClick = { showServerDialog = true },
                    )
                }
            } else {
                val currentWebDav = savedWebDav
                val configured = currentWebDav?.isConfigured == true
                val title = if (configured) {
                    val u = currentWebDav.username
                    resources.getString(R.string.sync_webdav_user, u.take(3) + "*".repeat((u.length - 3).coerceAtLeast(0)))
                } else resources.getString(R.string.sync_webdav)
                val synced = lastSyncedAt
                val summary = if (!configured) resources.getString(R.string.no_configuration)
                else if (synced == 0L) resources.getString(R.string.has_never_been_synced)
                else {
                    val rel = if ((nowMs - synced) / 60_000 < 1) resources.getString(R.string.just_now)
                    else DateUtils.getRelativeTimeSpanString(synced, nowMs, 60_000, 65552)
                    resources.getString(R.string.synced_, rel)
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWebDavConfig = true }
                            .padding(start = 16.dp, top = 20.dp, bottom = 20.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ViaText(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ViaText(
                                text = summary,
                                style = ViaTheme.typography.rowSummary,
                                color = ViaTheme.colors.secondaryText,
                            )
                        }
                        if (configured) {
                            ViaIconButton(
                                iconRes = R.drawable.reload,
                                contentDescription = stringResource(R.string.sync_manually),
                                size = 46.dp,
                                onClick = { syncWebDav(WebDavSync.Operation.SYNC) },
                                onLongClick = { showManualOpDialog = true },
                            )
                        }
                    }
                }
                item { ViaSettingsHeading(stringResource(R.string.auto_sync)) }
                item {
                    ViaSettingsToggleRow(
                        title = stringResource(R.string.auto_sync),
                        checked = savedWebDav?.autoSync == true,
                        disabled = !configured,
                        onClick = {
                            savedWebDav?.let {
                                val updated = it.copy(flags = it.flags xor 1)
                                store.save(updated)
                                savedWebDav = updated
                            }
                        },
                    )
                }
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.sync_data),
                        summary = selectedSectionsLabel(savedWebDav?.sections ?: 0),
                        disabled = !configured,
                        onClick = { showSectionsDialog = WebDavSync.Operation.SYNC },
                    )
                }
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.sync_manually),
                        disabled = !configured,
                        onClick = { showManualOpDialog = true },
                    )
                }
            }
        }
    }

    if (showCloudLogin) {
        CloudLoginDialog(
            initialUsername = preferences.languageUserName,
            onDismiss = { showCloudLogin = false },
            onSubmit = { name, secret ->
                showCloudLogin = false
                val hash = CloudAccountClient.passwordHash(secret)
                preferences.languageUserName = name
                preferences.passwordHash = hash
                runCloudWork(requiresNetwork = false) {
                    when (cloudClient().login(name, hash)) {
                        CloudAccountClient.LoginResult.SIGNED_IN -> {
                            preferences.login = true
                            CloudFeedback.None
                        }
                        CloudAccountClient.LoginResult.ACCOUNT_CREATED -> {
                            preferences.login = true
                            CloudFeedback.Toast(resources.getString(R.string.sign_up_success))
                        }
                        CloudAccountClient.LoginResult.PASSWORD_REJECTED -> {
                            preferences.login = false
                            CloudFeedback.Toast(resources.getString(R.string.wrong_psw))
                        }
                        CloudAccountClient.LoginResult.UNKNOWN_RESPONSE -> {
                            preferences.login = false
                            CloudFeedback.Toast(resources.getString(R.string.code_500))
                        }
                    }
                }
            },
        )
    }

    if (showWebDavConfig) {
        WebDavConfigDialog(
            saved = savedWebDav,
            onDismiss = { showWebDavConfig = false },
            onSave = { url, username, password, digestAuth, trustSelfSigned, path ->
                showWebDavConfig = false
                val currentWebDav = savedWebDav
                val server = url.let { if (it.isNotEmpty() && !it.endsWith('/')) "$it/" else it }
                val same = currentWebDav != null && currentWebDav.baseUrl == server && currentWebDav.username == username
                val id = if (same) currentWebDav.id else generateSequence {
                    (0 until 4).map { ('a'..'z').random() }.joinToString("")
                }.first { it != currentWebDav?.id }
                val updated = SyncConfiguration(
                    id = id,
                    url = server,
                    username = username,
                    password = password,
                    digestAuth = digestAuth,
                    trustSelfSigned = trustSelfSigned,
                    path = path,
                    flags = currentWebDav?.flags ?: 81,
                )
                store.save(updated)
                savedWebDav = updated
            },
        )
    }

    if (showServerDialog) {
        val serverChoices = CloudServerRegion.entries
        ViaAlertDialog(
            onDismissRequest = { showServerDialog = false },
            title = stringResource(R.string.cloud_data_server),
            checkLabel = stringResource(R.string.server_message),
            singleChoiceItems = listOf(stringResource(R.string.global_server), stringResource(R.string.chinese_server)),
            selectedSingleChoice = serverChoices.indexOf(cloudServer).coerceAtLeast(0),
            onSingleChoiceSelect = { idx ->
                val chosen = serverChoices.getOrNull(idx) ?: return@ViaAlertDialog
                if (chosen != cloudServer) {
                    preferences.cloudServer = chosen
                    preferences.login = false
                }
            },
        )
    }

    if (showDeleteAccount) {
        ViaInputDialog(
            onDismissRequest = { showDeleteAccount = false },
            title = stringResource(R.string.delete_account),
            message = stringResource(R.string.delete_account_message),
            fields = listOf(ViaInputFieldSpec("", stringResource(R.string.hint_password), 1, isPassword = true)),
            positiveText = stringResource(R.string.confirm_to_delete),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                val pwd = vals.firstOrNull().orEmpty()
                if (pwd.isEmpty()) toast.show(resources.getString(R.string.empty_password_info))
                else if (CloudAccountClient.passwordHash(pwd) != passwordHash()) toast.show(resources.getString(R.string.wrong_psw))
                else {
                    val appCtx = context.applicationContext
                    runCloudWork {
                        cloudClient().requestDeletion(preferences.languageUserName, passwordHash())
                        preferences.login = false
                        CloudFeedback.Dialog(appCtx.getString(R.string.delete_account), appCtx.getString(R.string.delete_account_request_submitted))
                    }
                }
            },
        )
    }

    showSectionsDialog?.let { op ->
        val saved = savedWebDav
        if (saved != null) {
            val bits = intArrayOf(64, 16, 32)
            ViaAlertDialog(
                onDismissRequest = { showSectionsDialog = null },
                title = stringResource(R.string.sync_data),
                multiChoiceItems = listOf(
                    stringResource(R.string.sync_data_favorites),
                    stringResource(R.string.sync_data_bookmarks),
                    stringResource(R.string.sync_data_settings),
                ),
                initialMultiChoice = bits.indices.filter { saved.flags and bits[it] != 0 }.toSet(),
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onPositiveClick = { chosen, _ ->
                    val nextFlags = chosen.fold(saved.flags and 112.inv()) { acc, i -> acc or bits[i] }
                    val updated = saved.copy(flags = nextFlags)
                    store.save(updated)
                    savedWebDav = updated
                    if (nextFlags and 112 != 0) syncWebDav(op)
                },
            )
        }
    }

    if (showManualOpDialog) {
        ViaAlertDialog(
            onDismissRequest = { showManualOpDialog = false },
            title = stringResource(R.string.sync_manually),
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.sync_push_description)),
                ViaDialogItem(1, stringResource(R.string.sync_pull_description)),
                ViaDialogItem(2, stringResource(R.string.sync_merge_description)),
            ),
            onItemClick = { idx ->
                when (idx) {
                    0 -> confirmDialog = Triple(resources.getString(R.string.title_warning), resources.getString(R.string.sync_push_confirm)) { syncWebDav(WebDavSync.Operation.PUSH) }
                    1 -> confirmDialog = Triple(resources.getString(R.string.title_warning), resources.getString(R.string.sync_pull_confirm)) { syncWebDav(WebDavSync.Operation.PULL) }
                    else -> syncWebDav(WebDavSync.Operation.SYNC)
                }
            },
        )
    }

    confirmDialog?.let { (title, msg, action) ->
        ViaAlertDialog(
            onDismissRequest = { confirmDialog = null },
            title = title,
            message = msg,
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ -> action() },
        )
    }

    messageDialog?.let { (title, msg) ->
        ViaAlertDialog(
            onDismissRequest = { messageDialog = null },
            title = title,
            message = msg,
            positiveText = stringResource(android.R.string.ok),
        )
    }

    bookmarkConflictDialog?.let { (conflict, extraErrors) ->
        val updatedLabel = if (conflict.modifiedMillis > 0L) {
            val date = Date(conflict.modifiedMillis)
            "${DateFormat.getDateFormat(context).format(date)} ${DateFormat.getTimeFormat(context).format(date)}"
        } else {
            resources.getString(R.string.unknown)
        }
        val body = buildString {
            append(resources.getString(R.string.bookmark_conflict_message, updatedLabel))
            if (extraErrors.isNotEmpty()) {
                append("\n\n").append(extraErrors)
            }
        }
        ViaAlertDialog(
            onDismissRequest = { bookmarkConflictDialog = null },
            title = stringResource(R.string.bookmark_conflict),
            message = body,
            neutralText = stringResource(android.R.string.cancel),
            negativeText = stringResource(R.string.bookmark_conflict_cloud),
            onNegativeClick = { resolveConflict(WebDavSync.Operation.PULL, conflict) },
            positiveText = stringResource(R.string.bookmark_conflict_local),
            onPositiveClick = { _, _ -> resolveConflict(WebDavSync.Operation.PUSH, conflict) },
        )
    }

    if (busy) {
        ViaProgressDialog(text = stringResource(R.string.wait_a_moment), cancelable = false)
    }
}

@Composable
private fun CloudLoginDialog(
    initialUsername: String,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    var username by remember { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf("") }

    ViaFormDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.user),
        blurMode = 2,
        negativeText = stringResource(android.R.string.cancel),
        onNegativeClick = onDismiss,
        positiveText = stringResource(android.R.string.ok),
        onPositiveClick = {
            when {
                username.isEmpty() -> toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_username)))
                password.isEmpty() -> toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_password)))
                else -> onSubmit(username, password)
            }
        },
    ) {
        ViaTextField(
            value = username,
            onValueChange = { username = it },
            hint = stringResource(R.string.hint_username),
            singleLine = true,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        )
        ViaTextField(
            value = password,
            onValueChange = { password = it },
            hint = stringResource(R.string.hint_password),
            singleLine = true,
            isPassword = true,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun WebDavConfigDialog(
    saved: SyncConfiguration?,
    onDismiss: () -> Unit,
    onSave: (url: String, username: String, password: String, digestAuth: Boolean, trustSelfSigned: Boolean, path: String) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val defaultUrl = remember {
        saved?.baseUrl ?: if (Locale.getDefault().country.equals("CN", true)) "https://dav.jianguoyun.com/dav/" else ""
    }
    var url by remember { mutableStateOf(defaultUrl) }
    var username by remember { mutableStateOf(saved?.username.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var digestAuth by remember { mutableStateOf(saved?.digestAuth == true) }
    var trustSelfSigned by remember { mutableStateOf(saved?.trustSelfSigned == true) }
    var path by remember { mutableStateOf(saved?.path.orEmpty()) }
    var showAdvanced by remember { mutableStateOf(false) }

    val hasPassword = !saved?.password.isNullOrEmpty()

    fun normalizedPath(value: String): String {
        var res = value.trim().replace(Regex("[\\\\:*?\"<>|]"), "")
        while ("//" in res) res = res.replace("//", "/")
        if (res.isNotEmpty() && !res.startsWith('/')) res = "/$res"
        if (res.length > 1 && res.endsWith('/')) res = res.dropLast(1)
        return res
    }

    ViaDialogSurface(onDismissRequest = onDismiss, blurMode = 2, inputMode = true) {
        if (!showAdvanced) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                ViaDialogHeader(
                    title = stringResource(R.string.webdav_configuration),
                    maxLines = 1,
                    contentPadding = PaddingValues(start = 16.dp, end = 0.dp),
                    modifier = Modifier.height(48.dp),
                    trailing = {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(ViaDimensions.CornerRadius))
                                .clickable { showAdvanced = true }
                                .padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ViaText(
                                text = stringResource(R.string.settings_advanced),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                )
                ViaTextField(
                    value = url,
                    onValueChange = { url = it },
                    hint = stringResource(R.string.hint_url),
                    singleLine = true,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                )
                ViaTextField(
                    value = username,
                    onValueChange = { username = it },
                    hint = stringResource(R.string.hint_username),
                    singleLine = true,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                )
                ViaTextField(
                    value = password,
                    onValueChange = { password = it },
                    hint = stringResource(if (hasPassword) R.string.hint_password_unchanged else R.string.hint_password),
                    singleLine = true,
                    isPassword = true,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp),
                )
                ViaDialogButtonRow(
                    neutralText = if (hasPassword) stringResource(R.string.log_out_webdav) else null,
                    onNeutralClick = { onSave(url.trim(), username.trim(), "", digestAuth, trustSelfSigned, normalizedPath(path)) },
                    negativeText = stringResource(android.R.string.cancel),
                    onNegativeClick = onDismiss,
                    positiveText = stringResource(android.R.string.ok),
                    onPositiveClick = {
                        val s = url.trim()
                        val u = username.trim()
                        val p = password.trim()
                        val unchanged = saved?.baseUrl.orEmpty() == s && saved?.username.orEmpty() == u
                        when {
                            s.isEmpty() -> toast.show(resources.getString(R.string.is_required, resources.getString(R.string.info_url)))
                            u.isEmpty() -> toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_username)))
                            p.isEmpty() && !unchanged -> toast.show(resources.getString(R.string.is_required, resources.getString(R.string.hint_password)))
                            else -> {
                                val secret = p.ifEmpty { if (unchanged) saved?.password.orEmpty() else "" }
                                onSave(s, u, secret, digestAuth, trustSelfSigned, normalizedPath(path))
                            }
                        }
                    },
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp)) {
                ViaDialogHeader(
                    title = stringResource(R.string.settings_advanced),
                    maxLines = 1,
                    contentPadding = PaddingValues(end = 16.dp),
                    modifier = Modifier.height(48.dp),
                    leading = {
                        ViaToolbarIconAction(
                            iconRes = R.drawable.chevron_left,
                            contentDescription = stringResource(R.string.navigation_up),
                            onClick = { showAdvanced = false },
                            modifier = Modifier.height(48.dp),
                        )
                    },
                )
                ViaCheckBoxRow(
                    label = stringResource(R.string.webdav_digest_access_authentication),
                    checked = digestAuth,
                    onCheckedChange = { digestAuth = it },
                )
                ViaCheckBoxRow(
                    label = stringResource(R.string.webdav_trust_self_signed),
                    checked = trustSelfSigned,
                    onCheckedChange = { trustSelfSigned = it },
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    BasicText(
                        text = stringResource(R.string.hint_folder),
                        style = ViaTheme.typography.dialogBody.copy(color = ViaTheme.colors.primaryText),
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    ViaTextField(
                        value = path,
                        onValueChange = { path = it },
                        hint = "/Via",
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

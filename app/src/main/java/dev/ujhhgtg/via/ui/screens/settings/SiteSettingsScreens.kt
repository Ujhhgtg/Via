package dev.ujhhgtg.via.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.browser.DocumentPolicy
import dev.ujhhgtg.via.browser.UrlPunycode
import dev.ujhhgtg.via.browser.UserAgentPolicy
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.SettingsData
import dev.ujhhgtg.via.data.SettingsDataRepository
import dev.ujhhgtg.via.data.SiteConfiguration
import dev.ujhhgtg.via.data.SiteConfigurationRepository
import dev.ujhhgtg.via.data.settings.BuiltinUserAgent
import dev.ujhhgtg.via.data.settings.SiteChangeFlags
import dev.ujhhgtg.via.data.settings.SiteFlags
import dev.ujhhgtg.via.data.settings.SitePermissionMode
import dev.ujhhgtg.via.data.settings.SitePolicyId
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.settings.TextZoomRepository
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaAlertDialog
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.popupAnchor
import dev.ujhhgtg.via.ui.components.ViaInputDialog
import dev.ujhhgtg.via.ui.components.ViaInputFieldSpec
import dev.ujhhgtg.via.ui.components.ViaSettingsEmptyState
import dev.ujhhgtg.via.ui.components.ViaSettingsHeading
import dev.ujhhgtg.via.ui.components.ViaSettingsRow
import dev.ujhhgtg.via.ui.components.ViaSettingsScaffold
import dev.ujhhgtg.via.ui.components.ViaSettingsToggleRow
import dev.ujhhgtg.via.ui.components.ViaSlider
import dev.ujhhgtg.via.ui.components.ViaToolbarIconAction
import dev.ujhhgtg.via.ui.components.ViaToolbarTextAction
import dev.ujhhgtg.via.ui.navigation.LocalNavigator
import dev.ujhhgtg.via.ui.navigation.LocalViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.theme.ViaTheme
import java.util.Locale
import kotlin.math.roundToInt

private fun domainDisplayLabel(domain: String): String {
    val decoded = UrlPunycode.decodeHost(domain, checkSpoof = false)
    return if (decoded.isNotEmpty() && decoded != domain) "$domain ($decoded)" else domain
}

@Composable
fun GlobalSiteSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val settingsRepo = remember(database) { SettingsDataRepository(database) }

    val settings by preferences.flow.collectAsState()
    val customUas by remember(settingsRepo) { settingsRepo.observe(SettingsData.USER_AGENT) }
        .collectAsState(initial = remember(settingsRepo) { settingsRepo.list(SettingsData.USER_AGENT) })

    val flags = settings.webFlags
    val textSize = settings.textSize
    val uaLabel = remember(settings.userAgentChoice, customUas, resources) {
        when (val choice = settings.userAgentChoice) {
            is UserAgentId.Builtin -> resources.getString(UserAgentPolicy.labelRes(choice.preset))
            is UserAgentId.Custom -> customUas.firstOrNull { it.id == choice.dbId }?.title
            UserAgentId.InlineCustom -> resources.getString(R.string.agent_custom)
        }
    }

    fun allowed(v: Boolean) = resources.getString(if (v) R.string.allowed else R.string.blocked)
    fun on(v: Boolean) = resources.getString(if (v) R.string.on else R.string.off)
    fun perm(v: Boolean) = resources.getString(if (v) R.string.ask_first else R.string.blocked)
    fun mode(block: Long, ask: Long) = when {
        flags and ask != 0L -> resources.getString(R.string.ask_first)
        flags and block != 0L -> resources.getString(R.string.blocked)
        else -> resources.getString(R.string.allowed)
    }

    ViaSettingsScaffold(title = stringResource(R.string.site_conf), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item { ViaSettingsRow(stringResource(R.string.all_sites), onClick = { navigator.push(ViaRoute.SiteSettings(null)) }) }
            item { ViaSettingsHeading(stringResource(R.string.category_content)) }
            item { ViaSettingsRow(stringResource(R.string.size), "$textSize%", onClick = { navigator.push(ViaRoute.WebTextSizeSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.agent), uaLabel, onClick = { navigator.push(ViaRoute.SiteUserAgentSettings) }) }
            item { ViaSettingsRow(stringResource(R.string.action_pcview), on(flags and WebFlags.DESKTOP_MODE != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.DESKTOP)) }) }
            item {
                ViaSettingsRow(
                    stringResource(R.string.images),
                    if (flags and WebFlags.IMAGES_WIFI_ONLY != 0L) stringResource(R.string.images_allowed_via_wifi_description_short) else allowed(flags and WebFlags.IMAGES != 0L),
                    onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.IMAGES)) },
                )
            }
            item { ViaSettingsRow(stringResource(R.string.javascript), allowed(flags and WebFlags.JAVASCRIPT != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.JAVASCRIPT)) }) }
            item {
                ViaSettingsRow(
                    stringResource(R.string.cookies),
                    if (flags and WebFlags.COOKIES != 0L && flags and WebFlags.THIRD_PARTY_COOKIES == 0L) stringResource(R.string.cookies_allowed_except_third_party_description_short) else allowed(flags and WebFlags.COOKIES != 0L),
                    onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.COOKIES)) },
                )
            }
            item {
                ViaSettingsRow(
                    stringResource(R.string.popups),
                    stringResource(if (flags and WebFlags.BLOCK_POPUPS != 0L) R.string.ask_first else R.string.allowed),
                    onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.POPUPS)) },
                )
            }
            item { ViaSettingsHeading(stringResource(R.string.category_basics)) }
            item { ViaSettingsRow(stringResource(R.string.block_ads), on(flags and WebFlags.AD_BLOCKING != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.ADBLOCK)) }) }
            item { ViaSettingsHeading(stringResource(R.string.category_permissions)) }
            item { ViaSettingsRow(stringResource(R.string.clipboard), mode(WebFlags.CLIPBOARD_BLOCK, WebFlags.CLIPBOARD_ASK), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.CLIPBOARD)) }) }
            item { ViaSettingsRow(stringResource(R.string.open_app), mode(WebFlags.OPEN_APP_BLOCK, WebFlags.OPEN_APP_ASK), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.OPEN_APP)) }) }
            item { ViaSettingsRow(stringResource(R.string.location1), perm(flags and WebFlags.LOCATION_ASK != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.LOCATION)) }) }
            item { ViaSettingsRow(stringResource(R.string.camera), perm(flags and WebFlags.CAMERA_ASK != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.CAMERA)) }) }
            item { ViaSettingsRow(stringResource(R.string.microphone), perm(flags and WebFlags.MICROPHONE_ASK != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.MICROPHONE)) }) }
            item {
                ViaSettingsRow(
                    stringResource(R.string.page_redirection),
                    if (flags and WebFlags.ASK_PAGE_REDIRECTION == 0L) allowed(true) else stringResource(R.string.page_redirection_ask_first_description_short),
                    onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.REDIRECTION)) },
                )
            }
            item { ViaSettingsRow(stringResource(R.string.vibrate), allowed(flags and WebFlags.VIBRATE != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.VIBRATE)) }) }
            if (Engines.backend.capabilities.quickBackSegments) {
                item { ViaSettingsHeading(stringResource(R.string.settings_advanced)) }
                item { ViaSettingsRow(stringResource(R.string.quick_back), on(flags and WebFlags.QUICK_BACK != 0L), onClick = { navigator.push(ViaRoute.SitePolicySettings(SitePolicyId.QUICK_BACK)) }) }
            }
        }
    }
}

@Composable
fun SiteSettingsScreen(
    domain: String?,
    flags: Int = 0,
    onBack: () -> Unit,
) {
    if (domain == null) {
        AllSitesListScreen(onBack = onBack)
    } else {
        SingleSiteEditorScreen(domain = domain, flags = flags, onBack = onBack)
    }
}

@Composable
private fun AllSitesListScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val database = remember(context) { BrowserDatabase.shared(context) }
    val sitesRepo = remember(database) { SiteConfigurationRepository(database) }

    var domainDialogTarget by remember { mutableStateOf<Pair<Boolean, String?>?>(null) }
    var actionDomain by remember { mutableStateOf<String?>(null) }
    var actionAnchor by remember { mutableStateOf(IntOffset.Zero) }

    val allSites by remember(sitesRepo) { sitesRepo.observeAll() }
        .collectAsState(initial = remember(sitesRepo) { sitesRepo.all() })
    val saved = remember(allSites) {
        allSites.sortedWith { a, b -> TextZoomRepository.domainOrder.compare(a.domain, b.domain) }
    }

    ViaSettingsScaffold(
        title = stringResource(R.string.all_sites),
        onBack = onBack,
        toolbarActions = {
            ViaToolbarIconAction(
                iconRes = R.drawable.plus,
                contentDescription = stringResource(R.string.action_new),
                onClick = { domainDialogTarget = true to null },
            )
        },
    ) { bottomPadding ->
        if (saved.isEmpty()) {
            ViaSettingsEmptyState()
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
                items(saved, key = { it.domain }) { site ->
                    var rowAnchor by remember { mutableStateOf(IntOffset.Zero) }
                    ViaSettingsRow(
                        title = site.domain,
                        onClick = { navigator.push(ViaRoute.SiteSettings(site.domain)) },
                        onLongClick = {
                            actionAnchor = rowAnchor
                            actionDomain = site.domain
                        },
                        modifier = Modifier.onGloballyPositioned { rowAnchor = it.popupAnchor() },
                    )
                }
            }
        }
    }

    actionDomain?.let { d ->
        ViaAlertDialog(
            onDismissRequest = { actionDomain = null },
            anchoredAt = actionAnchor,
            items = listOf(
                ViaDialogItem(0, stringResource(R.string.action_edit)),
                ViaDialogItem(1, stringResource(R.string.action_delete)),
            ),
            onItemClick = { which ->
                if (which == 0) domainDialogTarget = true to d
                else {
                    val backup = sitesRepo.get(d, persistentOnly = true)
                    if (backup != null && sitesRepo.remove(d)) {
                        toast.show(
                            text = resources.getString(R.string.site_setting_deleted),
                            actionText = resources.getString(R.string.undo),
                            action = { sitesRepo.put(backup) },
                        )
                    }
                }
            },
        )
    }

    domainDialogTarget?.let { (_, previous) ->
        ViaInputDialog(
            onDismissRequest = { domainDialogTarget = null },
            title = stringResource(if (previous == null) R.string.action_new else R.string.action_edit),
            fields = listOf(ViaInputFieldSpec(previous.orEmpty(), "www.example.com", 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { values ->
                val raw = values.firstOrNull().orEmpty().trim()
                val host = UrlPunycode.encodeHost(if (raw.contains("://")) DocumentPolicy.authority(raw) else raw)
                if (host.isEmpty()) return@ViaInputDialog
                if (previous != null && host != previous) {
                    val renamed = sitesRepo.rename(previous, host)
                    if (!renamed) {
                        toast.show(resources.getString(R.string.site_conf_exists, host))
                        return@ViaInputDialog
                    }
                } else if (previous == null) {
                    navigator.push(ViaRoute.SiteSettings(host))
                }
            },
        )
    }
}

@Composable
private fun SingleSiteEditorScreen(
    domain: String,
    flags: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val bridge = LocalViaBrowserBridge.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val sitesRepo = remember(database) { SiteConfigurationRepository(database) }

    val initialPair = remember(domain) {
        val orig = sitesRepo.get(domain, true)
        var cur = sitesRepo.get(domain) ?: SiteConfiguration(domain, "{\"flags\":0}")
        if (cur.isEmpty && flags and SiteChangeFlags.AUTO_ENABLE != 0) cur = cur.withEnabled(true)
        orig to cur
    }
    var original by remember(domain) { mutableStateOf(initialPair.first) }
    var current by remember(domain) { mutableStateOf(initialPair.second) }
    var changedMask by remember { mutableIntStateOf(flags and SiteChangeFlags.SETTINGS_CHANGED) }

    fun persist() {
        val site = current
        val prev = original
        val changed = if (prev == null) !site.isEmpty else {
            prev.userAgentChoice != site.userAgentChoice ||
                prev.customUserAgent != site.customUserAgent ||
                prev.enabledFlags != site.enabledFlags ||
                prev.flags != site.flags ||
                prev.textZoomOverride != site.textZoomOverride
        }
        if (changed) {
            if (site.isEmpty) sitesRepo.remove(site.domain) else sitesRepo.put(site)
            original = site.takeUnless { it.isEmpty }
            changedMask = changedMask or SiteChangeFlags.SETTINGS_CHANGED
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            persist()
            if (changedMask != 0) bridge.onSiteSettingsChanged(domain, changedMask)
        }
    }

    val customAgents = remember(database) {
        SettingsDataRepository(database).list(SettingsData.USER_AGENT)
    }

    fun defaultLabel(v: String) = resources.getString(R.string.default_description, v)
    fun onOff(v: Boolean) = resources.getString(if (v) R.string.on else R.string.off)
    fun allowed(v: Boolean) = resources.getString(if (v) R.string.allowed else R.string.blocked)
    fun permLabel(m: SitePermissionMode) = if (m == SitePermissionMode.ASK) resources.getString(R.string.ask_first) else allowed(m == SitePermissionMode.ALLOW)
    fun agentLabel(choice: UserAgentId): String = when (choice) {
        is UserAgentId.Builtin -> resources.getString(UserAgentPolicy.labelRes(choice.preset))
        is UserAgentId.Custom -> customAgents.firstOrNull { it.id == choice.dbId }?.title ?: resources.getString(R.string.agent_custom)
        UserAgentId.InlineCustom -> resources.getString(R.string.agent_custom)
    }

    var showReset by remember { mutableStateOf(false) }
    var showAgentDialog by remember { mutableStateOf(false) }
    var showCustomAgentDialog by remember { mutableStateOf(false) }
    var showZoomDialog by remember { mutableStateOf(false) }
    var boolDialog by remember { mutableStateOf<BoolDialogSpec?>(null) }
    var permDialog by remember { mutableStateOf<PermDialogSpec?>(null) }

    val webFlags = preferences.webFlags
    val zoom = current.textZoomOverride.takeIf { it > 0 } ?: preferences.textSize
    val ua = current.userAgentChoice ?: preferences.userAgentChoice

    ViaSettingsScaffold(
        title = stringResource(R.string.site_conf),
        onBack = {
            persist()
            onBack()
        },
        toolbarActions = {
            ViaToolbarTextAction(text = stringResource(R.string.action_reset), onClick = { showReset = true })
        },
    ) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsToggleRow(
                    title = stringResource(R.string.enable_site_conf, current.domain),
                    checked = current.isEnabled,
                    onClick = { current = current.withEnabled(!current.isEnabled) },
                )
            }
            item { ViaSettingsHeading(stringResource(R.string.category_content)) }
            if (Engines.backend.capabilities.perPageTextZoom) {
                item {
                    ViaSettingsRow(
                        title = stringResource(R.string.size),
                        summary = if (current.textZoomOverride > 0) "$zoom%" else defaultLabel("$zoom%"),
                        disabled = !current.isEnabled,
                        onClick = {
                            if (flags and SiteChangeFlags.LIVE_TEXT_ZOOM != 0) {
                                persist()
                                changedMask = changedMask or SiteChangeFlags.LIVE_TEXT_ZOOM
                                bridge.requestLiveSiteTextZoom(domain)
                                onBack()
                            } else {
                                showZoomDialog = true
                            }
                        },
                    )
                }
            }
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.agent),
                    summary = if (current.userAgentChoice == null) defaultLabel(agentLabel(ua))
                    else if (ua == UserAgentId.InlineCustom) current.customUserAgent else agentLabel(ua),
                    disabled = !current.isEnabled,
                    onClick = { showAgentDialog = true },
                )
            }

            fun boolItem(key: Int, bit: Int, global: Boolean, permission: Boolean = false, inverted: Boolean = false, defSummary: String? = null, offLabel: String? = null) {
                item {
                    val raw = current.booleanOverride(bit)
                    val value = raw?.let { if (inverted) !it else it } ?: global
                    fun lbl(on: Boolean) = if (!on && offLabel != null) offLabel else if (permission) allowed(on) else onOff(on)
                    val summary = if (raw == null) defaultLabel(defSummary ?: lbl(value)) else lbl(value)
                    ViaSettingsRow(
                        title = stringResource(key),
                        summary = summary,
                        disabled = !current.isEnabled,
                        onClick = {
                            boolDialog = BoolDialogSpec(key, bit, global, permission, inverted, defSummary, offLabel)
                        },
                    )
                }
            }

            fun permItem(key: Int, decisionBit: Int, askBit: Int, global: SitePermissionMode) {
                item {
                    val m = current.permissionMode(decisionBit, askBit)
                    ViaSettingsRow(
                        title = stringResource(key),
                        summary = if (m == SitePermissionMode.DEFAULT) defaultLabel(permLabel(global)) else permLabel(m),
                        disabled = !current.isEnabled,
                        onClick = { permDialog = PermDialogSpec(key, decisionBit, askBit, global) },
                    )
                }
            }

            boolItem(R.string.action_pcview, SiteFlags.DESKTOP_MODE, webFlags and WebFlags.DESKTOP_MODE != 0L)
            boolItem(
                R.string.images, SiteFlags.IMAGES, webFlags and WebFlags.IMAGES != 0L, permission = true,
                defSummary = if (webFlags and WebFlags.IMAGES_WIFI_ONLY != 0L) resources.getString(R.string.images_allowed_via_wifi_description_short) else null,
            )
            boolItem(R.string.javascript, SiteFlags.JAVASCRIPT, webFlags and WebFlags.JAVASCRIPT != 0L, permission = true)

            item { ViaSettingsHeading(stringResource(R.string.category_basics)) }
            boolItem(R.string.block_ads, SiteFlags.AD_BLOCKING, webFlags and WebFlags.AD_BLOCKING != 0L)
            boolItem(R.string.action_incognito, SiteFlags.INCOGNITO, webFlags and WebFlags.INCOGNITO != 0L)

            item { ViaSettingsHeading(stringResource(R.string.category_permissions)) }
            permItem(R.string.microphone, SiteFlags.MICROPHONE_DECISION, SiteFlags.MICROPHONE_ASK, if (webFlags and WebFlags.MICROPHONE_ASK != 0L) SitePermissionMode.ASK else SitePermissionMode.BLOCK)
            permItem(R.string.camera, SiteFlags.CAMERA_DECISION, SiteFlags.CAMERA_ASK, if (webFlags and WebFlags.CAMERA_ASK != 0L) SitePermissionMode.ASK else SitePermissionMode.BLOCK)
            permItem(
                R.string.clipboard, SiteFlags.CLIPBOARD_DECISION, SiteFlags.CLIPBOARD_ASK,
                when {
                    webFlags and WebFlags.CLIPBOARD_ASK != 0L -> SitePermissionMode.ASK
                    webFlags and WebFlags.CLIPBOARD_BLOCK != 0L -> SitePermissionMode.BLOCK
                    else -> SitePermissionMode.ALLOW
                },
            )
            permItem(
                R.string.open_app, SiteFlags.OPEN_APP_DECISION, SiteFlags.OPEN_APP_ASK,
                when {
                    webFlags and WebFlags.OPEN_APP_ASK != 0L -> SitePermissionMode.ASK
                    webFlags and WebFlags.OPEN_APP_BLOCK != 0L -> SitePermissionMode.BLOCK
                    else -> SitePermissionMode.ALLOW
                },
            )
            boolItem(
                R.string.page_redirection, SiteFlags.ASK_PAGE_REDIRECTION, webFlags and WebFlags.ASK_PAGE_REDIRECTION == 0L, permission = true, inverted = true,
                offLabel = resources.getString(R.string.page_redirection_ask_first_description_short),
            )
            permItem(R.string.location1, SiteFlags.LOCATION_DECISION, SiteFlags.LOCATION_ASK, if (webFlags and WebFlags.LOCATION_ASK != 0L) SitePermissionMode.ASK else SitePermissionMode.BLOCK)

            if (Engines.backend.capabilities.quickBackSegments) {
                item { ViaSettingsHeading(stringResource(R.string.settings_advanced)) }
                boolItem(R.string.quick_back, SiteFlags.QUICK_BACK, webFlags and WebFlags.QUICK_BACK != 0L)
            }
        }
    }

    if (showReset) {
        ViaAlertDialog(
            onDismissRequest = { showReset = false },
            title = stringResource(R.string.title_reset_site_conf),
            message = stringResource(R.string.message_reset_site_conf, current.domain),
            positiveText = stringResource(R.string.action_reset),
            negativeText = stringResource(android.R.string.cancel),
            onPositiveClick = { _, _ ->
                Engines.backend.clearLocationPermissions()
                current = SiteConfiguration(current.domain, "{\"flags\":0}")
            },
        )
    }

    if (showAgentDialog) {
        val ids: List<UserAgentId?> = listOf(null) +
            BuiltinUserAgent.entries.map(UserAgentId::Builtin) +
            customAgents.map { UserAgentId.Custom(it.id) } +
            listOf(UserAgentId.InlineCustom)
        val names = listOf(defaultLabel(agentLabel(preferences.userAgentChoice))) +
            BuiltinUserAgent.entries.map { stringResource(UserAgentPolicy.labelRes(it)) } +
            customAgents.map { it.title.orEmpty() } +
            listOf(stringResource(R.string.agent_custom))
        ViaAlertDialog(
            onDismissRequest = { showAgentDialog = false },
            title = stringResource(R.string.agent),
            singleChoiceItems = names,
            selectedSingleChoice = ids.indexOf(current.userAgentChoice),
            onSingleChoiceSelect = { idx ->
                val chosen = ids[idx]
                if (chosen == UserAgentId.InlineCustom) showCustomAgentDialog = true
                else current = current.withUserAgent(chosen)
            },
        )
    }

    if (showCustomAgentDialog) {
        ViaInputDialog(
            onDismissRequest = { showCustomAgentDialog = false },
            title = stringResource(R.string.agent_custom),
            fields = listOf(ViaInputFieldSpec(current.customUserAgent.orEmpty(), stringResource(R.string.agent), 3)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals -> current = current.withUserAgent(UserAgentId.InlineCustom, vals.firstOrNull().orEmpty()) },
        )
    }

    if (showZoomDialog) {
        val sampleText = stringResource(
            if (LocalConfiguration.current.locales[0].country == "CN") R.string.night_filter_preview_china
            else R.string.night_filter_preview,
        )
        var pct by remember { mutableIntStateOf(zoom.coerceIn(50, 200)) }
        ViaAlertDialog(
            onDismissRequest = { showZoomDialog = false },
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            neutralText = if (current.textZoomOverride > 0) stringResource(R.string.action_reset) else null,
            onPositiveClick = { _, _ -> current = current.withTextZoom(pct) },
            onNeutralClick = { current = current.withTextZoom(0) },
            customContent = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.Center) {
                        BasicText(
                            text = sampleText,
                            style = ViaTheme.typography.rowTitle.copy(
                                fontSize = (14f * pct / 100f).sp,
                                color = ViaTheme.colors.primaryText,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                    BasicText("$pct%", style = ViaTheme.typography.rowSummary.copy(color = ViaTheme.colors.secondaryText))
                    ViaSlider(
                        value = pct.toFloat(),
                        onValueChange = { pct = (50 + ((it - 50) / 5f).roundToInt() * 5).coerceIn(50, 200) },
                        valueRange = 50f..200f,
                        steps = 29,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }

    boolDialog?.let { spec ->
        val raw = current.booleanOverride(spec.bit)
        val value = raw?.let { if (spec.inverted) !it else it } ?: spec.global
        fun lbl(on: Boolean) = if (!on && spec.offLabel != null) spec.offLabel else if (spec.permission) allowed(on) else onOff(on)
        val options = listOf(
            defaultLabel(spec.defSummary ?: lbl(spec.global)),
            if (spec.permission) stringResource(R.string.allow) else lbl(true),
            if (spec.permission && spec.offLabel == null) stringResource(R.string.block) else lbl(false),
        )
        ViaAlertDialog(
            onDismissRequest = { boolDialog = null },
            title = stringResource(spec.key),
            singleChoiceItems = options,
            selectedSingleChoice = if (raw == null) 0 else if (value) 1 else 2,
            onSingleChoiceSelect = { idx ->
                current = current.withBoolean(
                    spec.bit,
                    if (idx == 0) null else if (spec.inverted) idx != 1 else idx == 1,
                )
            },
            positiveText = stringResource(android.R.string.ok),
        )
    }

    permDialog?.let { spec ->
        val labels = listOf(
            defaultLabel(permLabel(spec.global)),
            stringResource(R.string.allow),
            stringResource(R.string.block),
            stringResource(R.string.ask_first),
        )
        ViaAlertDialog(
            onDismissRequest = { permDialog = null },
            title = stringResource(spec.key),
            singleChoiceItems = labels,
            selectedSingleChoice = current.permissionMode(spec.decisionBit, spec.askBit).index,
            onSingleChoiceSelect = { value ->
                if (spec.key == R.string.location1) Engines.backend.clearLocationPermissions()
                current = current.withPermission(spec.decisionBit, spec.askBit, SitePermissionMode.fromIndex(value))
            },
            positiveText = stringResource(android.R.string.ok),
        )
    }
}

private data class BoolDialogSpec(
    val key: Int,
    val bit: Int,
    val global: Boolean,
    val permission: Boolean,
    val inverted: Boolean,
    val defSummary: String?,
    val offLabel: String?,
)

private data class PermDialogSpec(
    val key: Int,
    val decisionBit: Int,
    val askBit: Int,
    val global: SitePermissionMode,
)

// --- Site Policy Settings ---

private enum class SitePolicy(
    val id: SitePolicyId,
    val title: Int,
    val globalBit: Long,
    val siteBit: Int = 0,
    val askBit: Int = 0,
    val inverted: Boolean = false,
    val permission: Boolean = false,
) {
    IMAGES(SitePolicyId.IMAGES, R.string.images, WebFlags.IMAGES, SiteFlags.IMAGES),
    CLIPBOARD(SitePolicyId.CLIPBOARD, R.string.clipboard, 0L, SiteFlags.CLIPBOARD_DECISION, SiteFlags.CLIPBOARD_ASK, permission = true),
    LOCATION(SitePolicyId.LOCATION, R.string.location1, WebFlags.LOCATION_ASK, SiteFlags.LOCATION_DECISION, SiteFlags.LOCATION_ASK, permission = true),
    CAMERA(SitePolicyId.CAMERA, R.string.camera, WebFlags.CAMERA_ASK, SiteFlags.CAMERA_DECISION, SiteFlags.CAMERA_ASK, permission = true),
    MICROPHONE(SitePolicyId.MICROPHONE, R.string.microphone, WebFlags.MICROPHONE_ASK, SiteFlags.MICROPHONE_DECISION, SiteFlags.MICROPHONE_ASK, permission = true),
    JAVASCRIPT(SitePolicyId.JAVASCRIPT, R.string.javascript, WebFlags.JAVASCRIPT, SiteFlags.JAVASCRIPT),
    COOKIES(SitePolicyId.COOKIES, R.string.cookies, WebFlags.COOKIES),
    POPUPS(SitePolicyId.POPUPS, R.string.popups, WebFlags.BLOCK_POPUPS, inverted = true),
    OPEN_APP(SitePolicyId.OPEN_APP, R.string.open_app, 0L, SiteFlags.OPEN_APP_DECISION, SiteFlags.OPEN_APP_ASK, permission = true),
    ADBLOCK(SitePolicyId.ADBLOCK, R.string.block_ads, WebFlags.AD_BLOCKING, SiteFlags.AD_BLOCKING),
    REDIRECTION(SitePolicyId.REDIRECTION, R.string.page_redirection, WebFlags.ASK_PAGE_REDIRECTION, SiteFlags.ASK_PAGE_REDIRECTION, inverted = true),
    VIBRATE(SitePolicyId.VIBRATE, R.string.vibrate, WebFlags.VIBRATE),
    QUICK_BACK(SitePolicyId.QUICK_BACK, R.string.quick_back, WebFlags.QUICK_BACK, SiteFlags.QUICK_BACK),
    DESKTOP(SitePolicyId.DESKTOP, R.string.action_pcview, WebFlags.DESKTOP_MODE, SiteFlags.DESKTOP_MODE),
}

@Composable
fun SitePolicySettingsScreen(
    policyId: SitePolicyId,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val toast = LocalViaToast.current
    val policy = remember(policyId) { SitePolicy.entries.first { it.id == policyId } }
    val preferences = remember(context) {
        BrowserPreferences(context).also(GeneratedDocumentState::initialize)
    }

    var flags by remember { mutableLongStateOf(preferences.webFlags) }
    var exceptionsMap by remember { mutableStateOf<Map<String, SiteConfiguration>>(emptyMap()) }
    var showImagesDialog by remember { mutableStateOf(false) }
    var showPermModeDialog by remember { mutableStateOf(false) }
    var showAddException by remember { mutableStateOf(false) }
    var editExceptionDomain by remember { mutableStateOf<String?>(null) }

    fun exceptionMode(site: SiteConfiguration): SitePermissionMode = if (policy.permission) {
        site.permissionMode(policy.siteBit, policy.askBit)
    } else {
        site.booleanOverride(policy.siteBit)?.let {
            if (it xor policy.inverted) SitePermissionMode.ALLOW else SitePermissionMode.BLOCK
        } ?: SitePermissionMode.DEFAULT
    }

    LaunchedEffect(policy) {
        if (policy == SitePolicy.LOCATION) Engines.backend.clearLocationPermissions()
        if (policy.siteBit != 0) {
            val loaded = linkedMapOf<String, SiteConfiguration>()
            val sites = SiteConfigurationRepository(BrowserDatabase.shared(context))
            sites.all().forEach { saved ->
                sites.get(saved.domain)?.takeIf { it.isEnabled && exceptionMode(it) != SitePermissionMode.DEFAULT }?.let {
                    loaded[it.domain] = it
                }
            }
            exceptionsMap = loaded
        }
    }

    fun enabled() = (flags and policy.globalBit != 0L) xor policy.inverted
    fun mode(): SitePermissionMode = when (policy) {
        SitePolicy.CLIPBOARD -> when {
            flags and WebFlags.CLIPBOARD_ASK != 0L -> SitePermissionMode.ASK
            flags and WebFlags.CLIPBOARD_BLOCK != 0L -> SitePermissionMode.BLOCK
            else -> SitePermissionMode.ALLOW
        }
        SitePolicy.OPEN_APP -> when {
            flags and WebFlags.OPEN_APP_ASK != 0L -> SitePermissionMode.ASK
            flags and WebFlags.OPEN_APP_BLOCK != 0L -> SitePermissionMode.BLOCK
            else -> SitePermissionMode.ALLOW
        }
        SitePolicy.LOCATION, SitePolicy.CAMERA, SitePolicy.MICROPHONE ->
            if (flags and policy.globalBit != 0L) SitePermissionMode.ASK else SitePermissionMode.BLOCK
        else -> if (enabled()) SitePermissionMode.ALLOW else SitePermissionMode.BLOCK
    }

    fun updateGlobalFlags(next: Long) {
        flags = next
        preferences.webFlags = next
        if (policy in listOf(SitePolicy.DESKTOP, SitePolicy.IMAGES, SitePolicy.JAVASCRIPT, SitePolicy.ADBLOCK, SitePolicy.COOKIES)) {
            GeneratedDocumentState.mark(GeneratedDocumentState.PAGE_SETTINGS)
        }
    }

    fun putException(domain: String, modeVal: SitePermissionMode) {
        val sites = SiteConfigurationRepository(BrowserDatabase.shared(context))
        val prev = sites.get(domain) ?: SiteConfiguration(domain, "{\"flags\":0}")
        val origClipboardReset = modeVal == SitePermissionMode.DEFAULT && policy in listOf(SitePolicy.CAMERA, SitePolicy.MICROPHONE, SitePolicy.OPEN_APP)
        val updated = if (origClipboardReset) prev.withPermission(SiteFlags.CLIPBOARD_DECISION, SiteFlags.CLIPBOARD_ASK, SitePermissionMode.DEFAULT)
        else if (policy.permission) prev.withPermission(policy.siteBit, policy.askBit, modeVal)
        else prev.withBoolean(policy.siteBit, if (modeVal == SitePermissionMode.DEFAULT) null else (modeVal == SitePermissionMode.ALLOW) xor policy.inverted)
        val result = if (modeVal == SitePermissionMode.DEFAULT) updated else updated.withEnabled(true)
        if (result.isEmpty) sites.remove(domain) else sites.put(result)
        val nextMap = exceptionsMap.toMutableMap()
        if (modeVal == SitePermissionMode.DEFAULT) nextMap.remove(domain) else nextMap[domain] = result
        exceptionsMap = nextMap
    }

    val summary: String? = when (policy) {
        SitePolicy.DESKTOP, SitePolicy.ADBLOCK, SitePolicy.QUICK_BACK -> null
        SitePolicy.IMAGES -> stringResource(if (flags and WebFlags.IMAGES_WIFI_ONLY != 0L) R.string.images_allowed_via_wifi_description else if (enabled()) R.string.images_allowed_description else R.string.blocked)
        SitePolicy.JAVASCRIPT -> stringResource(if (enabled()) R.string.javascript_allowed_description else R.string.blocked)
        SitePolicy.COOKIES -> stringResource(if (enabled()) R.string.cookies_allowed_description else R.string.blocked)
        SitePolicy.POPUPS -> stringResource(if (enabled()) R.string.allowed else R.string.popups_ask_first_description)
        SitePolicy.VIBRATE -> stringResource(if (enabled()) R.string.vibrate_allowed_description else R.string.disabled)
        SitePolicy.REDIRECTION -> stringResource(if (enabled()) R.string.page_redirection_allowed_description else R.string.page_redirection_ask_first_description)
        SitePolicy.CLIPBOARD -> stringResource(when (mode()) { SitePermissionMode.ALLOW -> R.string.clipboard_allowed_description; SitePermissionMode.BLOCK -> R.string.clipboard_blocked_description; else -> R.string.clipboard_ask_first_description })
        SitePolicy.OPEN_APP -> stringResource(when (mode()) { SitePermissionMode.ALLOW -> R.string.open_app_allowed_description; SitePermissionMode.BLOCK -> R.string.open_app_blocked_description; else -> R.string.open_app_ask_first_description })
        SitePolicy.LOCATION -> stringResource(if (mode() == SitePermissionMode.ASK) R.string.location_ask_first_description else R.string.blocked)
        SitePolicy.CAMERA -> stringResource(if (mode() == SitePermissionMode.ASK) R.string.camera_ask_first_description else R.string.disabled)
        SitePolicy.MICROPHONE -> stringResource(if (mode() == SitePermissionMode.ASK) R.string.microphone_ask_first_description else R.string.disabled)
    }

    val sortedExceptions = remember(exceptionsMap) {
        exceptionsMap.values.sortedWith { a, b -> TextZoomRepository.domainOrder.compare(a.domain, b.domain) }
    }
    val blockedList = sortedExceptions.filter { exceptionMode(it) == SitePermissionMode.BLOCK }
    val allowedList = sortedExceptions.filter { exceptionMode(it) == SitePermissionMode.ALLOW }
    val askList = sortedExceptions.filter { exceptionMode(it) == SitePermissionMode.ASK }

    ViaSettingsScaffold(title = stringResource(policy.title), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                if (policy == SitePolicy.IMAGES || policy == SitePolicy.CLIPBOARD || policy == SitePolicy.OPEN_APP) {
                    ViaSettingsRow(
                        title = stringResource(policy.title),
                        summary = summary,
                        onClick = {
                            if (policy == SitePolicy.IMAGES) showImagesDialog = true else showPermModeDialog = true
                        },
                    )
                } else {
                    ViaSettingsToggleRow(
                        title = stringResource(policy.title),
                        summary = summary,
                        checked = if (policy.permission) mode() == SitePermissionMode.ASK else enabled(),
                        onClick = {
                            val set = (!enabled()) xor policy.inverted
                            updateGlobalFlags(if (set) flags or policy.globalBit else flags and policy.globalBit.inv())
                        },
                    )
                }
            }
            if (policy == SitePolicy.COOKIES) {
                item {
                    ViaSettingsToggleRow(
                        title = stringResource(R.string.block_3rd_party_cookies),
                        checked = flags and WebFlags.THIRD_PARTY_COOKIES == 0L,
                        disabled = !enabled(),
                        onClick = { updateGlobalFlags(flags xor WebFlags.THIRD_PARTY_COOKIES) },
                    )
                }
            }
            if (policy.siteBit != 0) {
                item {
                    ViaAddExceptionRow(
                        title = stringResource(R.string.add_site_exception),
                        onClick = { showAddException = true },
                    )
                }
                if (blockedList.isNotEmpty()) {
                    item {
                        ViaSettingsHeading(
                            stringResource(
                                when (policy) {
                                    SitePolicy.DESKTOP, SitePolicy.ADBLOCK, SitePolicy.QUICK_BACK -> R.string.off
                                    SitePolicy.REDIRECTION -> R.string.ask_first
                                    else -> R.string.blocked
                                },
                            ),
                        )
                    }
                    items(blockedList, key = { "b_${it.domain}" }) { site ->
                        ViaSettingsRow(title = site.domain, onClick = { editExceptionDomain = site.domain })
                    }
                }
                if (allowedList.isNotEmpty() || askList.isNotEmpty()) {
                    val globalPermits = if (policy.permission) mode() != SitePermissionMode.BLOCK else enabled() || (policy == SitePolicy.IMAGES && flags and WebFlags.IMAGES_WIFI_ONLY != 0L)
                    item {
                        ViaSettingsHeading(
                            stringResource(
                                if (!globalPermits) R.string.exception else when (policy) {
                                    SitePolicy.DESKTOP, SitePolicy.ADBLOCK, SitePolicy.QUICK_BACK -> R.string.on
                                    else -> R.string.allowed
                                },
                            ),
                        )
                    }
                    items(askList, key = { "a_${it.domain}" }) { site ->
                        ViaSettingsRow(title = site.domain, summary = stringResource(R.string.ask_first), onClick = { editExceptionDomain = site.domain })
                    }
                    items(allowedList, key = { "ok_${it.domain}" }) { site ->
                        ViaSettingsRow(title = site.domain, onClick = { editExceptionDomain = site.domain })
                    }
                }
            }
        }
    }

    if (showImagesDialog) {
        ViaAlertDialog(
            onDismissRequest = { showImagesDialog = false },
            title = stringResource(policy.title),
            singleChoiceItems = listOf(stringResource(R.string.image_on), stringResource(R.string.image_off), stringResource(R.string.image_auto)),
            selectedSingleChoice = if (flags and WebFlags.IMAGES_WIFI_ONLY != 0L) 2 else if (enabled()) 0 else 1,
            onSingleChoiceSelect = { sel ->
                updateGlobalFlags(
                    (flags and WebFlags.IMAGES_MASK.inv()) or
                        (if (sel == 1) 0L else WebFlags.IMAGES) or
                        (if (sel == 2) WebFlags.IMAGES_WIFI_ONLY else 0L),
                )
            },
        )
    }

    if (showPermModeDialog) {
        ViaAlertDialog(
            onDismissRequest = { showPermModeDialog = false },
            title = stringResource(policy.title),
            singleChoiceItems = listOf(stringResource(R.string.allow), stringResource(R.string.block), stringResource(R.string.ask_first)),
            selectedSingleChoice = mode().index - 1,
            onSingleChoiceSelect = { sel ->
                val decision = if (policy == SitePolicy.CLIPBOARD) WebFlags.CLIPBOARD_BLOCK else WebFlags.OPEN_APP_BLOCK
                val ask = if (policy == SitePolicy.CLIPBOARD) WebFlags.CLIPBOARD_ASK else WebFlags.OPEN_APP_ASK
                updateGlobalFlags((flags and (decision or ask).inv()) or when (sel) { 1 -> decision; 2 -> ask; else -> 0L })
            },
        )
    }

    if (showAddException) {
        val blocked = if (policy.permission) mode() == SitePermissionMode.BLOCK else !enabled()
        val msgRes = when (policy) {
            SitePolicy.DESKTOP -> if (blocked) R.string.desktop_mode_add_site_exception_on else R.string.desktop_mode_add_site_exception_off
            SitePolicy.IMAGES -> if (blocked) R.string.images_add_site_exception_allow else R.string.images_add_site_exception_block
            SitePolicy.JAVASCRIPT -> if (blocked) R.string.javascript_add_site_exception_allow else R.string.javascript_add_site_exception_block
            SitePolicy.ADBLOCK -> if (blocked) R.string.adblock_add_site_exception_on else R.string.adblock_add_site_exception_off
            SitePolicy.QUICK_BACK -> if (blocked) R.string.quick_back_add_site_exception_on else R.string.quick_back_add_site_exception_off
            SitePolicy.REDIRECTION -> if (blocked) R.string.page_redirection_add_site_exception_allow else R.string.page_redirection_add_site_exception_ask_first
            SitePolicy.CLIPBOARD -> if (blocked) R.string.clipboard_add_site_exception_allow else R.string.clipboard_add_site_exception_block
            SitePolicy.OPEN_APP -> if (blocked) R.string.open_app_add_site_exception_allow else R.string.open_app_add_site_exception_block
            SitePolicy.LOCATION -> if (blocked) R.string.location_add_site_exception_allow else R.string.location_add_site_exception_block
            SitePolicy.CAMERA -> if (blocked) R.string.camera_add_site_exception_allow else R.string.camera_add_site_exception_block
            SitePolicy.MICROPHONE -> if (blocked) R.string.microphone_add_site_exception_allow else R.string.microphone_add_site_exception_block
            else -> null
        }
        if (msgRes != null) {
            ViaInputDialog(
                onDismissRequest = { showAddException = false },
                title = stringResource(R.string.add_site_exception),
                message = stringResource(msgRes),
                fields = listOf(ViaInputFieldSpec("", "www.example.com", 1)),
                checkLabel = if (blocked && policy.permission) stringResource(R.string.ask_first) else null,
                initialChecked = if (blocked && policy.permission) false else null,
                positiveText = stringResource(android.R.string.ok),
                negativeText = stringResource(android.R.string.cancel),
                onConfirm = {},
                onConfirmWithCheck = { vals, checked ->
                    val domain = UrlPunycode.encodeHost(vals.firstOrNull().orEmpty()).trim().lowercase(Locale.ROOT)
                    if (domain.isNotEmpty()) {
                        putException(
                            domain,
                            if (blocked) {
                                if (policy.permission && checked) SitePermissionMode.ASK else SitePermissionMode.ALLOW
                            } else SitePermissionMode.BLOCK,
                        )
                    }
                },
            )
        }
    }

    editExceptionDomain?.let { domain ->
        val site = exceptionsMap[domain]
        if (site != null) {
            val choices = when {
                policy.permission -> listOf(stringResource(R.string.allow), stringResource(R.string.block), stringResource(R.string.ask_first))
                policy == SitePolicy.DESKTOP || policy == SitePolicy.ADBLOCK || policy == SitePolicy.QUICK_BACK ->
                    listOf(stringResource(R.string.on), stringResource(R.string.off))
                policy == SitePolicy.REDIRECTION ->
                    listOf(stringResource(R.string.allow), stringResource(R.string.page_redirection_ask_first_description_short))
                else -> listOf(stringResource(R.string.allow), stringResource(R.string.block))
            }
            ViaAlertDialog(
                onDismissRequest = { editExceptionDomain = null },
                title = domainDisplayLabel(domain),
                singleChoiceItems = choices,
                selectedSingleChoice = exceptionMode(site).index - 1,
                onSingleChoiceSelect = { sel -> putException(domain, SitePermissionMode.fromIndex(sel + 1)) },
                positiveText = stringResource(android.R.string.ok),
                neutralText = stringResource(R.string.action_delete),
                onNeutralClick = {
                    val prevMode = exceptionMode(site)
                    putException(domain, SitePermissionMode.DEFAULT)
                    if (prevMode != SitePermissionMode.DEFAULT) {
                        toast.show(
                            text = resources.getString(R.string.site_setting_deleted),
                            actionText = resources.getString(R.string.undo),
                            action = { putException(domain, prevMode) },
                        )
                    }
                },
            )
        }
    }
}

// --- Site User Agent Settings ---

private data class SiteUserAgentOption(val id: UserAgentId, val title: String, val content: String?)

@Composable
fun SiteUserAgentSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val toast = LocalViaToast.current
    val preferences = remember(context) { BrowserPreferences(context) }
    val database = remember(context) { BrowserDatabase.shared(context) }
    val settingsRepo = remember(database) { SettingsDataRepository(database) }
    val sitesRepo = remember(database) { SiteConfigurationRepository(database) }

    var showAddDialog by remember { mutableStateOf(false) }
    var choosingDomain by remember { mutableStateOf<String?>(null) }
    var customDomain by remember { mutableStateOf<String?>(null) }

    val settings by preferences.flow.collectAsState()
    val customUas by remember(settingsRepo) { settingsRepo.observe(SettingsData.USER_AGENT) }
        .collectAsState(initial = remember(settingsRepo) { settingsRepo.list(SettingsData.USER_AGENT) })
    val allSites by remember(sitesRepo) { sitesRepo.observeAll() }
        .collectAsState(initial = remember(sitesRepo) { sitesRepo.all() })

    val agents = remember(customUas, resources) {
        BuiltinUserAgent.entries.map { preset ->
            SiteUserAgentOption(
                id = UserAgentId.Builtin(preset),
                title = resources.getString(UserAgentPolicy.labelRes(preset)),
                content = if (preset == BuiltinUserAgent.DEFAULT) null else UserAgentPolicy.presetValue(preset),
            )
        } + customUas.map {
            SiteUserAgentOption(UserAgentId.Custom(it.id), it.title.orEmpty(), it.content)
        }
    }
    val exceptionSites = remember(allSites) {
        linkedMapOf<String, SiteConfiguration>().apply {
            allSites.forEach { stored ->
                sitesRepo.get(stored.domain)?.takeIf { it.isEnabled && it.userAgentChoice != null }?.let {
                    put(it.domain, it)
                }
            }
        }
    }

    fun saveOverride(domain: String, choice: UserAgentId, content: String?) {
        val site = sitesRepo.get(domain) ?: SiteConfiguration(domain, null)
        sitesRepo.put(site.withEnabled(true).withUserAgent(choice, content))
    }

    val exceptions = remember(agents, exceptionSites) {
        exceptionSites.values.sortedBy { it.domain }.mapNotNull { site ->
            if (site.userAgentChoice == UserAgentId.InlineCustom) site.domain to site.customUserAgent
            else agents.firstOrNull { it.id == site.userAgentChoice }?.let { site.domain to it.title }
        }
    }

    ViaSettingsScaffold(title = stringResource(R.string.agent), onBack = onBack) { bottomPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = bottomPadding) {
            item {
                ViaSettingsRow(
                    title = stringResource(R.string.agent),
                    summary = agents.firstOrNull { it.id == settings.userAgentChoice }?.title,
                    onClick = { navigator.push(ViaRoute.UserAgentSettings) },
                )
            }
            item { ViaAddExceptionRow(stringResource(R.string.add_site_exception), onClick = { showAddDialog = true }) }
            if (exceptions.isNotEmpty()) {
                item { ViaSettingsHeading(stringResource(R.string.exception)) }
                items(exceptions, key = { it.first }) { (domain, summary) ->
                    ViaSettingsRow(title = domainDisplayLabel(domain), summary = summary, onClick = { choosingDomain = domain })
                }
            }
        }
    }

    if (showAddDialog) {
        ViaInputDialog(
            onDismissRequest = { showAddDialog = false },
            title = stringResource(R.string.add_site_exception),
            message = stringResource(R.string.agent_add_site_exception),
            fields = listOf(ViaInputFieldSpec("", "www.example.com", 1)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                val d = UrlPunycode.encodeHost(vals.firstOrNull().orEmpty())
                if (d.isNotEmpty()) choosingDomain = d
            },
        )
    }

    choosingDomain?.let { domain ->
        val key = domain.trim().lowercase(Locale.ROOT)
        val site = exceptionSites[key]
        val selected = site?.userAgentChoice ?: settings.userAgentChoice
        val choices = agents + SiteUserAgentOption(UserAgentId.InlineCustom, stringResource(R.string.agent_custom), null)
        ViaAlertDialog(
            onDismissRequest = { choosingDomain = null },
            title = domainDisplayLabel(domain),
            singleChoiceItems = choices.map { it.title },
            selectedSingleChoice = choices.indexOfFirst { it.id == selected },
            onSingleChoiceSelect = { idx ->
                val chosen = choices[idx]
                if (chosen.id == UserAgentId.InlineCustom) customDomain = key
                else saveOverride(key, chosen.id, chosen.content)
            },
            positiveText = stringResource(android.R.string.ok),
            neutralText = stringResource(R.string.action_delete),
            onNeutralClick = {
                if (site != null) {
                    val backup = sitesRepo.get(key, persistentOnly = true)
                    val updated = site.withUserAgent(null)
                    if (updated.isEmpty) sitesRepo.remove(key) else sitesRepo.put(updated)
                    if (backup != null) {
                        toast.show(
                            text = resources.getString(R.string.site_setting_deleted),
                            actionText = resources.getString(R.string.undo),
                            action = { sitesRepo.put(backup) },
                        )
                    }
                }
            },
        )
    }

    customDomain?.let { domain ->
        val initial = sitesRepo.get(domain)?.customUserAgent.orEmpty()
        ViaInputDialog(
            onDismissRequest = { customDomain = null },
            title = stringResource(R.string.agent_custom),
            fields = listOf(ViaInputFieldSpec(initial, stringResource(R.string.agent), 3)),
            positiveText = stringResource(android.R.string.ok),
            negativeText = stringResource(android.R.string.cancel),
            onConfirm = { vals ->
                val content = vals.firstOrNull().orEmpty()
                if (content.isNotEmpty()) saveOverride(domain, UserAgentId.InlineCustom, content)
            },
        )
    }
}

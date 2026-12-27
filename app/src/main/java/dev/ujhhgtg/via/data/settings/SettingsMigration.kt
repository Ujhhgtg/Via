package dev.ujhhgtg.via.data.settings

import android.content.SharedPreferences
import dev.ujhhgtg.via.data.SiteConfiguration
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single centralized boundary for all legacy settings/site-configuration format migrations
 * and portable backup/sync settings import & export.
 *
 * Public surface is intentionally restricted to one-shot migration and external I/O boundaries:
 * - [needsJsonMigration] / [migrateAppSettingsJson]: one-shot DataStore JSON upgrade (pre-v3 -> v3)
 * - [migrateLegacySharedPreferences]: one-shot import from legacy `settings.xml` SharedPreferences
 * - [migrateSiteConfigurationJson]: one-shot Room normalization & external backup `siteConf` import
 * - [exportPortableSettings] / [importPortableSettings]: portable snapshot for ZIP backup & cloud/WebDAV sync
 *
 * All legacy numeric tables and per-field converters are kept `private` or `internal` so legacy
 * compatibility logic cannot leak into runtime domain or UI code.
 */
object SettingsMigration {
    private const val LEGACY_APP_FLAG_VIDEO_GESTURES = 1 shl 7

    private val legacyActions: Map<Int, BrowserAction> = mapOf(
        0 to BrowserAction.NONE,
        1 to BrowserAction.RELOAD,
        2 to BrowserAction.SCROLL_TOP,
        3 to BrowserAction.SCROLL_BOTTOM,
        4 to BrowserAction.ADDRESS_INPUT,
        5 to BrowserAction.NEW_TAB,
        6 to BrowserAction.ADD_BOOKMARK,
        7 to BrowserAction.BOOKMARKS,
        8 to BrowserAction.HISTORY,
        9 to BrowserAction.CLOSE_TAB,
        10 to BrowserAction.PREVIOUS_TAB,
        11 to BrowserAction.NEXT_TAB,
        12 to BrowserAction.GO_BACK,
        13 to BrowserAction.GO_FORWARD,
        14 to BrowserAction.FIND,
        15 to BrowserAction.TRANSLATE,
        16 to BrowserAction.CLOSE_ALL_TABS,
        17 to BrowserAction.PAGE_UP,
        18 to BrowserAction.PAGE_DOWN,
        19 to BrowserAction.SAVE_PAGE,
        20 to BrowserAction.VIEW_SOURCE,
        21 to BrowserAction.FIND_NEXT,
        22 to BrowserAction.FIND_PREVIOUS,
        23 to BrowserAction.TABS,
        24 to BrowserAction.READ_ALOUD,
        25 to BrowserAction.READER_MODE,
        26 to BrowserAction.SETTINGS,
        27 to BrowserAction.DUPLICATE_TAB,
        28 to BrowserAction.DOWNLOADS,
        30 to BrowserAction.BOOKMARKS_DIALOG,
    )

    private val legacyMenus: Map<Int, BrowserMenuItem> = mapOf(
        1 to BrowserMenuItem.NIGHT_MODE,
        2 to BrowserMenuItem.BOOKMARKS,
        3 to BrowserMenuItem.HISTORY,
        4 to BrowserMenuItem.DOWNLOADS,
        5 to BrowserMenuItem.INCOGNITO,
        6 to BrowserMenuItem.SHARE,
        7 to BrowserMenuItem.ADD_BOOKMARK,
        8 to BrowserMenuItem.DESKTOP_MODE,
        9 to BrowserMenuItem.TOOLS,
        10 to BrowserMenuItem.SETTINGS,
        11 to BrowserMenuItem.FIND,
        12 to BrowserMenuItem.SAVE_PAGE,
        13 to BrowserMenuItem.SAVED_PAGES,
        14 to BrowserMenuItem.TRANSLATE,
        15 to BrowserMenuItem.VIEW_SOURCE,
        16 to BrowserMenuItem.FULLSCREEN,
        17 to BrowserMenuItem.IMAGES,
        18 to BrowserMenuItem.RESOURCE_SNIFFER,
        19 to BrowserMenuItem.USER_AGENT,
        20 to BrowserMenuItem.NETWORK_LOG,
        23 to BrowserMenuItem.MARK,
        24 to BrowserMenuItem.RELOAD,
        25 to BrowserMenuItem.SCAN_QR,
        26 to BrowserMenuItem.SITE_SETTINGS,
        27 to BrowserMenuItem.SCRIPTS,
        28 to BrowserMenuItem.BLOCK_ADS,
        29 to BrowserMenuItem.TEXT_SIZE,
        30 to BrowserMenuItem.ORIENTATION,
        31 to BrowserMenuItem.CLEAR_DATA,
        32 to BrowserMenuItem.PRINT,
        33 to BrowserMenuItem.READ_ALOUD,
        34 to BrowserMenuItem.ADD_TO_HOME,
        35 to BrowserMenuItem.CUSTOMIZE_MENU,
        36 to BrowserMenuItem.READER_MODE,
        37 to BrowserMenuItem.OPEN_WITH,
        38 to BrowserMenuItem.GAME_MODE,
        40 to BrowserMenuItem.ADD_FAVORITE,
        42 to BrowserMenuItem.EXTENSIONS,
        43 to BrowserMenuItem.FREE_COPY,
    )

    private val legacyContextMenus: Map<Int, ContextMenuItem> = mapOf(
        0 to ContextMenuItem.OPEN_IN_BACKGROUND,
        1 to ContextMenuItem.OPEN_IN_NEW,
        2 to ContextMenuItem.VIEW_IMAGE,
        3 to ContextMenuItem.COPY_LINK,
        6 to ContextMenuItem.SAVE_IMAGE,
        7 to ContextMenuItem.SEARCH_BY_IMAGE,
        8 to ContextMenuItem.PICTURE_MODE,
        22 to ContextMenuItem.PAGE_INFO,
        23 to ContextMenuItem.MARK,
        29 to ContextMenuItem.COPY_LINK_TEXT,
        31 to ContextMenuItem.SHARE_LINK,
        33 to ContextMenuItem.SHARE_IMAGE,
        34 to ContextMenuItem.SCAN_QR,
        38 to ContextMenuItem.DOWNLOAD_IMAGE,
        39 to ContextMenuItem.COPY_IMAGE,
    )

    private val legacyContextMenuAliases: Map<String, ContextMenuItem> = mapOf(
        "copy" to ContextMenuItem.COPY_LINK,
        "share" to ContextMenuItem.SHARE_LINK,
    )

    private val legacySearchProviders: Map<Int, BuiltinSearchProvider> = mapOf(
        -1 to BuiltinSearchProvider.GOOGLE,
        -2 to BuiltinSearchProvider.BAIDU,
        -3 to BuiltinSearchProvider.BING,
        -7 to BuiltinSearchProvider.YANDEX,
        -8 to BuiltinSearchProvider.YAHOO,
        -9 to BuiltinSearchProvider.STARTPAGE,
        -10 to BuiltinSearchProvider.DUCKDUCKGO,
    )

    private val legacyUserAgents: Map<Int, BuiltinUserAgent> = mapOf(
        0 to BuiltinUserAgent.DEFAULT,
        -1 to BuiltinUserAgent.ANDROID_PHONE,
        -2 to BuiltinUserAgent.ANDROID_TABLET,
        -3 to BuiltinUserAgent.WINDOWS_CHROME,
        -4 to BuiltinUserAgent.WINDOWS_IE11,
        -5 to BuiltinUserAgent.MACOS,
        -6 to BuiltinUserAgent.IPHONE,
        -7 to BuiltinUserAgent.IPAD,
        -8 to BuiltinUserAgent.SYMBIAN,
    )

    private val legacyNightModes: Map<Int, NightMode> = mapOf(
        0 to NightMode.MANUAL_LIGHT,
        1 to NightMode.MANUAL_DARK,
        2 to NightMode.SYSTEM_LIGHT,
        3 to NightMode.SYSTEM_DARK,
    )

    private val legacyToolbarModes: Map<Int, ToolbarLayoutMode> = mapOf(
        0 to ToolbarLayoutMode.TRADITIONAL,
        1 to ToolbarLayoutMode.SIMPLE_TOP,
        2 to ToolbarLayoutMode.SIMPLE_BOTTOM,
        3 to ToolbarLayoutMode.TWO_ROW_BOTTOM,
        4 to ToolbarLayoutMode.CUSTOM_TAB,
    )

    private val legacyFullScreenModes: Map<Int, FullScreenMode> = mapOf(
        0 to FullScreenMode.OFF,
        1 to FullScreenMode.HIDE_TOOLBAR,
        2 to FullScreenMode.HIDE_ALL,
    )

    private val legacyUrlBoxModes: Map<Int, UrlBoxMode> = mapOf(
        0 to UrlBoxMode.TITLE,
        1 to UrlBoxMode.URL,
        2 to UrlBoxMode.DOMAIN,
    )

    private val legacyScreenOrientations: Map<Int, ScreenOrientation> = mapOf(
        1 to ScreenOrientation.SYSTEM,
        2 to ScreenOrientation.AUTO,
        3 to ScreenOrientation.PORTRAIT,
        4 to ScreenOrientation.LANDSCAPE,
    )

    private val legacyVideoOrientations: Map<Int, VideoOrientation> = mapOf(
        0 to VideoOrientation.AUTO,
        1 to VideoOrientation.LANDSCAPE,
        2 to VideoOrientation.PORTRAIT,
        3 to VideoOrientation.FOLLOW_SYSTEM,
    )

    private val legacyBookmarkViewModes: Map<Int, BookmarkViewMode> = mapOf(
        0 to BookmarkViewMode.COMPACT,
        1 to BookmarkViewMode.DETAILED,
    )

    private val legacyBookmarkOrders: Map<Int, BookmarkOrder> = mapOf(
        0 to BookmarkOrder.OLDEST_FIRST,
        1 to BookmarkOrder.NEWEST_FIRST,
        2 to BookmarkOrder.ALPHABETICAL,
    )

    private val legacyRestoreTabsModes: Map<Int, RestoreTabsMode> = mapOf(
        0 to RestoreTabsMode.NEVER,
        1 to RestoreTabsMode.ALWAYS,
        2 to RestoreTabsMode.ASK,
    )

    private val legacyHomeLogoStyles: Map<Int, HomeLogoStyle> = mapOf(
        0 to HomeLogoStyle.DEFAULT,
        1 to HomeLogoStyle.PICTURE,
        2 to HomeLogoStyle.TEXT,
        3 to HomeLogoStyle.HTML,
        4 to HomeLogoStyle.NONE,
    )

    private val legacySyncProviders: Map<Int, SyncProvider> = mapOf(
        0 to SyncProvider.CLOUD,
        1 to SyncProvider.WEBDAV,
    )

    private val legacyCloudServers: Map<Int, CloudServerRegion> = mapOf(
        0 to CloudServerRegion.GLOBAL,
        1 to CloudServerRegion.CHINA,
    )

    private val shortcutKeys = listOf(
        "tabShortcut" to "tabShortcutId",
        "homeShortcut" to "homeShortcutId",
        "backShortcut" to "backShortcutId",
        "forwardShortcut" to "forwardShortcutId",
        "menuShortcut" to "menuShortcutId",
        "gestureToolbarLeft" to "gestureToolbarLeftId",
        "gestureToolbarRight" to "gestureToolbarRightId",
    )

    private val obsoleteKeys = setOf(
        "tabShortcutId", "homeShortcutId", "backShortcutId", "forwardShortcutId",
        "menuShortcutId", "gestureToolbarLeftId", "gestureToolbarRightId",
        "displayedMenuIds", "hiddenMenuIds", "hiddenContextMenuIds",
        "searchMode", "searchSuggestion", "videoGestureMask", "duaChoice",
        "webFlags2",
    )

    // --- Public boundary 1: One-shot AppSettings DataStore JSON migration ---

    fun needsJsonMigration(raw: JsonObject): Boolean {
        val version = (raw["schemaVersion"] as? JsonPrimitive)?.intOrNull ?: 0
        return version < AppSettings.CURRENT_SCHEMA_VERSION
    }

    /**
     * Upgrades any pre-v3 [AppSettings] JSON object in one pass into the clean v3 JSON schema
     * with stable English IDs, native JSON arrays/objects, and normalized numeric fields.
     */
    fun migrateAppSettingsJson(raw: JsonObject): JsonObject {
        val out = LinkedHashMap<String, JsonElement>(raw)

        // 1. Shortcuts & toolbar swipe gestures (Int or legacy *Id -> BrowserAction string)
        for ((key, tempKey) in shortcutKeys) {
            val preferred = raw[tempKey]?.let(::actionElementToAction)
            val current = raw[key]?.let(::actionElementToAction)
            val resolved = preferred ?: current
            if (resolved != null) out[key] = JsonPrimitive(resolved.id)
            else if (key in raw) out.remove(key)
        }

        // 2. Main menu displayed/hidden lists (CSV string or array -> JSON array)
        (raw["displayedMenuIds"]?.takeUnless { it is JsonNull } ?: raw["displayedMenus"])?.let { el ->
            migrateMenuArray(el)?.let { out["displayedMenus"] = it } ?: out.remove("displayedMenus")
        }
        (raw["hiddenMenuIds"]?.takeUnless { it is JsonNull } ?: raw["hiddenMenus"])?.let { el ->
            migrateMenuArray(el)?.let { out["hiddenMenus"] = it } ?: out.remove("hiddenMenus")
        }

        // 3. Context menu hidden set (CSV string or array -> JSON array)
        (raw["hiddenContextMenuIds"]?.takeUnless { it is JsonNull } ?: raw["hiddenContextMenus"])?.let { el ->
            migrateContextMenuArray(el)?.let { out["hiddenContextMenus"] = it } ?: out.remove("hiddenContextMenus")
        }

        // 4. Search suggestions (new array OR legacy bitmask Int -> JSON array)
        if ("searchSuggestions" !in raw) {
            val legacyMask = (raw["searchSuggestion"] as? JsonPrimitive)?.intOrNull
            if (legacyMask != null) {
                out["searchSuggestions"] = JsonArray(searchSuggestionsFromBitmask(legacyMask).map { JsonPrimitive(it.id) })
            }
        }

        // 5. Video gestures (new array OR legacy mask + appFlags -> JSON array)
        if ("videoGestures" !in raw) {
            val legacyMask = (raw["videoGestureMask"] as? JsonPrimitive)?.intOrNull
            val appFlags = (raw["appFlags"] as? JsonPrimitive)?.intOrNull ?: AppSettings().appFlags
            if (legacyMask != null || "appFlags" in raw) {
                val gestures = videoGesturesFromLegacy(legacyMask ?: -1, appFlags)
                out["videoGestures"] = JsonArray(gestures.map { JsonPrimitive(it.id) })
            }
        }

        // 6. Search provider, toolbar order/disabled, and shortcuts
        if ("searchProvider" !in raw) {
            raw["searchMode"]?.let(::searchProviderElementToId)?.let {
                out["searchProvider"] = JsonPrimitive(it.serialized)
            }
        } else {
            val resolved = raw["searchProvider"]?.let(::searchProviderElementToId)
            if (resolved != null) out["searchProvider"] = JsonPrimitive(resolved.serialized)
            else out.remove("searchProvider")
        }
        raw["searchToolBarDisabled"]?.let { el ->
            migrateSearchProviderArray(el)?.let { out["searchToolBarDisabled"] = it } ?: out.remove("searchToolBarDisabled")
        }
        raw["searchToolBarOrder"]?.let { el ->
            migrateSearchProviderArray(el)?.let { out["searchToolBarOrder"] = it } ?: out.remove("searchToolBarOrder")
        }
        raw["searchShortcuts"]?.let { el ->
            migrateSearchShortcutsElement(el)?.let { out["searchShortcuts"] = it } ?: out.remove("searchShortcuts")
        }

        // 7. User-Agent choices (normal & desktop)
        raw["userAgentChoice"]?.let { el ->
            userAgentElementToId(el)?.let { out["userAgentChoice"] = JsonPrimitive(it.serialized) }
                ?: out.remove("userAgentChoice")
        }
        if ("desktopUserAgentChoice" !in raw) {
            raw["duaChoice"]?.let(::userAgentElementToId)?.let {
                out["desktopUserAgentChoice"] = JsonPrimitive(it.serialized)
            }
        } else {
            raw["desktopUserAgentChoice"]?.let(::userAgentElementToId)?.let {
                out["desktopUserAgentChoice"] = JsonPrimitive(it.serialized)
            } ?: out.remove("desktopUserAgentChoice")
        }

        // 8. Schema v3 persisted preference enums, bitmask sets, and legacy numeric normalizations
        fun migrateEnumField(key: String, convert: (JsonElement) -> JsonPrimitive?) {
            val el = raw[key] ?: return
            convert(el)?.let { out[key] = it } ?: out.remove(key)
        }
        migrateEnumField("nightMode") { migrateEnumElement(it, ::nightModeFromLegacyInt, NightMode::fromId, NightMode::id) }
        raw["appUi"]?.let { el ->
            out["appUi"] = if (el is JsonNull) {
                JsonNull
            } else {
                val resolved = migrateNullableEnumElement(el, ::toolbarLayoutModeFromLegacyInt, ToolbarLayoutMode::fromId)
                resolved?.let { JsonPrimitive(it.id) } ?: JsonNull
            }
        }
        migrateEnumField("fullScreenMode") { migrateEnumElement(it, ::fullScreenModeFromLegacyInt, FullScreenMode::fromId, FullScreenMode::id) }
        migrateEnumField("urlBoxMode") { migrateEnumElement(it, ::urlBoxModeFromLegacyInt, UrlBoxMode::fromId, UrlBoxMode::id) }
        migrateEnumField("screenOrientation") { migrateEnumElement(it, ::screenOrientationFromLegacyInt, ScreenOrientation::fromId, ScreenOrientation::id) }
        migrateEnumField("videoOrientation") { migrateEnumElement(it, ::videoOrientationFromLegacyInt, VideoOrientation::fromId, VideoOrientation::id) }
        migrateEnumField("bookmarkViewMode") { migrateEnumElement(it, ::bookmarkViewModeFromLegacyInt, BookmarkViewMode::fromId, BookmarkViewMode::id) }
        migrateEnumField("bookmarkOrder") { migrateEnumElement(it, ::bookmarkOrderFromLegacyInt, BookmarkOrder::fromId, BookmarkOrder::id) }
        migrateEnumField("restoreClosedTabs") { migrateEnumElement(it, ::restoreTabsModeFromLegacyInt, RestoreTabsMode::fromId, RestoreTabsMode::id) }
        migrateEnumField("logoChoice") { migrateEnumElement(it, ::homeLogoStyleFromLegacyInt, HomeLogoStyle::fromId, HomeLogoStyle::id) }
        migrateEnumField("syncingChoice") { migrateEnumElement(it, ::syncProviderFromLegacyInt, SyncProvider::fromId, SyncProvider::id) }
        raw["cloudServer"]?.let { el ->
            out["cloudServer"] = if (el is JsonNull) {
                JsonNull
            } else {
                val resolved = migrateNullableEnumElement(el, ::cloudServerRegionFromLegacyInt, CloudServerRegion::fromId)
                resolved?.let { JsonPrimitive(it.id) } ?: JsonNull
            }
        }
        raw["clearData"]?.let { el ->
            migrateBitmaskSetElement(el, ::clearDataFromBitmask, ClearDataCategory::fromId, ClearDataCategory::id)
                ?.let { out["clearData"] = it } ?: out.remove("clearData")
        }
        raw["clearDataOnExit"]?.let { el ->
            migrateBitmaskSetElement(el, ::clearDataFromBitmask, ClearDataCategory::fromId, ClearDataCategory::id)
                ?.let { out["clearDataOnExit"] = it } ?: out.remove("clearDataOnExit")
        }
        raw["ignoredSslWarning"]?.let { el ->
            migrateBitmaskSetElement(el, ::sslWarningsFromBitmask, SslWarningType::fromId, SslWarningType::id)
                ?.let { out["ignoredSslWarning"] = it } ?: out.remove("ignoredSslWarning")
        }
        (raw["textSize"] as? JsonPrimitive)?.intOrNull?.let {
            out["textSize"] = JsonPrimitive(normalizeTextSize(it))
        }
        (raw["urlBarColor"] as? JsonPrimitive)?.intOrNull?.let {
            out["urlBarColor"] = JsonPrimitive(normalizeUrlBarColor(it))
        }
        val legacyWebFlags2 = (raw["webFlags2"] as? JsonPrimitive)?.intOrNull ?: 0
        if (legacyWebFlags2 != 0) {
            val low = ((raw["webFlags"] as? JsonPrimitive)?.longOrNull ?: AppSettings().webFlags).toInt()
            out["webFlags"] = JsonPrimitive(mergeLegacyWebFlags(low, legacyWebFlags2))
        }

        for (obsolete in obsoleteKeys) out.remove(obsolete)
        out["schemaVersion"] = JsonPrimitive(AppSettings.CURRENT_SCHEMA_VERSION)
        return JsonObject(out)
    }

    // --- Public boundary 2: One-shot legacy SharedPreferences importer ---

    fun migrateLegacySharedPreferences(sp: SharedPreferences, base: AppSettings): AppSettings {
        fun b(k: String, d: Boolean) = if (sp.contains(k)) sp.getBoolean(k, d) else d
        fun i(k: String, d: Int) = if (sp.contains(k)) sp.getInt(k, d) else d
        fun l(k: String, d: Long) = if (sp.contains(k)) sp.getLong(k, d) else d
        fun s(k: String, d: String?) = if (sp.contains(k)) sp.getString(k, d) else d
        fun b64(k: String, d: String?) = if (sp.contains(k)) {
            sp.getString(k, null)?.let(::decodeBase64)
        } else d

        val migratedAppFlags = i("appflag", base.appFlags)
        val mergedWebFlags = mergeLegacyWebFlags(
            low = i("webflag", lowWebFlags(base.webFlags)),
            high = i("webflag2", highWebFlags(base.webFlags)),
        )
        return base.copy(
            webFlags = mergedWebFlags,
            userAgentChoice = if (sp.contains("uachoice")) {
                userAgentFromLegacyInt(sp.getInt("uachoice", 0)) ?: base.userAgentChoice
            } else base.userAgentChoice,
            userAgent = (s("uastring", base.userAgent) ?: base.userAgent).replace(Regex("[\\t\\r\\n]"), " "),
            home = s("home", base.home) ?: base.home,
            searchUrl = s("searchurl", base.searchUrl) ?: base.searchUrl,
            language = s("language", base.language),
            textSize = normalizeTextSize(i("textsize", base.textSize)),
            readerTextSize = i("readertextsize", base.readerTextSize),
            nightMode = if (sp.contains("nightmode2")) nightModeFromLegacyInt(sp.getInt("nightmode2", 2)) else base.nightMode,
            nightFilter = i("nightfilter", base.nightFilter).coerceIn(0, 255),
            readerThemeColor = i("readerthemecolor", base.readerThemeColor),
            bookmarkViewMode = if (sp.contains("bookmarksviewmode")) bookmarkViewModeFromLegacyInt(sp.getInt("bookmarksviewmode", 0)) else base.bookmarkViewMode,
            bookmarkOrder = if (sp.contains("bookmarksorder")) bookmarkOrderFromLegacyInt(sp.getInt("bookmarksorder", 0)) else base.bookmarkOrder,
            clearDataOnExit = if (sp.contains("cleardataonexit2")) clearDataFromBitmask(sp.getInt("cleardataonexit2", 0)) else base.clearDataOnExit,
            clearData = if (sp.contains("cleardata2")) clearDataFromBitmask(sp.getInt("cleardata2", 7)) else base.clearData,
            fullScreenMode = if (sp.contains("fullscreenmode")) fullScreenModeFromLegacyInt(sp.getInt("fullscreenmode", 0)) else base.fullScreenMode,
            screenOrientation = if (sp.contains("screenOrientation")) screenOrientationFromLegacyInt(sp.getInt("screenOrientation", 1)) else base.screenOrientation,
            videoOrientation = if (sp.contains("videoorientation")) videoOrientationFromLegacyInt(sp.getInt("videoorientation", 0)) else base.videoOrientation,
            searchSuggestions = if (sp.contains("searchsuggestion")) {
                searchSuggestionsFromBitmask(sp.getInt("searchsuggestion", 31))
            } else base.searchSuggestions,
            restoreClosedTabs = if (sp.contains("restoreclosedtabs")) restoreTabsModeFromLegacyInt(sp.getInt("restoreclosedtabs", 0)) else base.restoreClosedTabs,
            tabShortcut = if (sp.contains("keytab")) actionFromLegacyInt(sp.getInt("keytab", 5)) else base.tabShortcut,
            homeShortcut = if (sp.contains("keyhome")) actionFromLegacyInt(sp.getInt("keyhome", 4)) else base.homeShortcut,
            backShortcut = if (sp.contains("keyback")) actionFromLegacyInt(sp.getInt("keyback", 2)) else base.backShortcut,
            forwardShortcut = if (sp.contains("keyforward")) actionFromLegacyInt(sp.getInt("keyforward", 3)) else base.forwardShortcut,
            menuShortcut = if (sp.contains("keymenu")) actionFromLegacyInt(sp.getInt("keymenu", 1)) else base.menuShortcut,
            gestureToolbarLeft = if (sp.contains("gesturetoolbarleft")) {
                actionFromLegacyInt(sp.getInt("gesturetoolbarleft", 10))
            } else base.gestureToolbarLeft,
            gestureToolbarRight = if (sp.contains("gesturetoolbarright")) {
                actionFromLegacyInt(sp.getInt("gesturetoolbarright", 11))
            } else base.gestureToolbarRight,
            urlBoxMode = if (sp.contains("urlbox")) urlBoxModeFromLegacyInt(sp.getInt("urlbox", 0)) else base.urlBoxMode,
            urlBarColor = normalizeUrlBarColor(i("urlbarcolor", base.urlBarColor)),
            fabSize = i("fab", base.fabSize),
            cloudServer = if (sp.contains("cloudserver")) cloudServerRegionFromLegacyInt(sp.getInt("cloudserver", 0)) else base.cloudServer,
            syncingChoice = if (sp.contains("syncingchoice")) syncProviderFromLegacyInt(sp.getInt("syncingchoice", 0)) else base.syncingChoice,
            changeLogCode = i("changelogcode", base.changeLogCode),
            appUi = if (sp.contains("appui2")) toolbarLayoutModeFromLegacyInt(sp.getInt("appui2", -1)) else base.appUi,
            appFlags = migratedAppFlags,
            adBlockedTimes = i("adblockedtimes", base.adBlockedTimes),
            backgroundInfo = i("bginfo", base.backgroundInfo),
            cloudTag = i("cloudtag", base.cloudTag),
            customInfo = i("custominfo", base.customInfo),
            dataChecker = i("datachecker2", base.dataChecker),
            desktopUserAgentChoice = if (sp.contains("duachoice")) {
                userAgentFromLegacyInt(sp.getInt("duachoice", 0)) ?: base.desktopUserAgentChoice
            } else base.desktopUserAgentChoice,
            favoritesInfo = i("favinfo", base.favoritesInfo),
            hardwareShortcut = i("hwshorcut", base.hardwareShortcut),
            ignoredSslWarning = if (sp.contains("ignoredsslwarning")) sslWarningsFromBitmask(sp.getInt("ignoredsslwarning", 0)) else base.ignoredSslWarning,
            labFlags = i("labflag", base.labFlags),
            logoChoice = if (sp.contains("logochioce")) homeLogoStyleFromLegacyInt(sp.getInt("logochioce", 0)) else base.logoChoice,
            logoInfo = i("logoinfo2", base.logoInfo),
            readAloudSpeedPercent = i("readaloudspeed", base.readAloudSpeedPercent),
            searchProvider = if (sp.contains("search2")) {
                searchProviderFromLegacyInt(sp.getInt("search2", -2)) ?: base.searchProvider
            } else base.searchProvider,
            searchInfo = i("searchinfo", base.searchInfo),
            version = i("version", base.version),
            login = b("login", base.login),
            forceDarkPages = b("nightcss", base.forceDarkPages),
            disableHomeBackgroundDimming = b("nightnobgdim", base.disableHomeBackgroundDimming),
            searchToolBarDisabled = if (sp.contains("searchtoolbardisabled")) {
                searchProviderSetFromAny(sp.getString("searchtoolbardisabled", null)) ?: base.searchToolBarDisabled
            } else base.searchToolBarDisabled,
            searchToolBarOrder = if (sp.contains("searchtoolbarorder")) {
                searchProviderListFromAny(sp.getString("searchtoolbarorder", "")) ?: base.searchToolBarOrder
            } else base.searchToolBarOrder,
            searchShortcuts = if (sp.contains("searchshortcuts")) {
                searchShortcutsFromAny(sp.getString("searchshortcuts", "")) ?: base.searchShortcuts
            } else base.searchShortcuts,
            displayedMenus = if (sp.contains("displayedmenus")) {
                menuListFromAny(sp.getString("displayedmenus", null))
            } else base.displayedMenus,
            hiddenMenus = if (sp.contains("hiddenmenus")) {
                menuListFromAny(sp.getString("hiddenmenus", null))
            } else base.hiddenMenus,
            hiddenContextMenus = if (sp.contains("hiddenctxmenus")) {
                contextMenuSetFromAny(sp.getString("hiddenctxmenus", null))
            } else base.hiddenContextMenus,
            skin = s("skin", base.skin) ?: base.skin,
            cssTheme = b64("csstheme", base.cssTheme),
            readerCustomCss = s("readercustomcss", base.readerCustomCss),
            uiFont = s("uifont", base.uiFont) ?: base.uiFont,
            downloadDirectory = s("downloaddir", base.downloadDirectory) ?: base.downloadDirectory,
            videoPlayer = s("videoplayer", base.videoPlayer),
            backgroundHome = b64("bghome", base.backgroundHome),
            downloadManager = s("dlmanager", base.downloadManager),
            duaString = s("duastring", base.duaString),
            homeTag = b64("taghome", base.homeTag),
            username = s("username", base.username) ?: base.username,
            passwordHash = s("userpsw", base.passwordHash) ?: base.passwordHash,
            scriptUpdateInterval = l("updater_scripts", base.scriptUpdateInterval),
            scriptsLastUpdated = l("updated_scripts", base.scriptsLastUpdated),
            extensionsEnabled = b("extensions_enabled", base.extensionsEnabled),
            extensionUpdateInterval = l("updater_extensions", base.extensionUpdateInterval),
            extensionsLastUpdated = l("updated_extensions", base.extensionsLastUpdated),
            filterSubscriptionUpdateInterval = l("updater_filter_subscriptions", base.filterSubscriptionUpdateInterval),
            filterSubscriptionLastUpdated = l("updated_filter_subscriptions", base.filterSubscriptionLastUpdated),
            savedDataKiB = l("savedata", base.savedDataKiB),
            lastCleanTime = l("lastcleantime", base.lastCleanTime),
            lastForegroundPaused = l("last_foreground_paused_ts", base.lastForegroundPaused),
            lastHandledExit = l("last_handled_update_exit_ts", base.lastHandledExit),
            restorePromptPending = b("restore_prompt_pending", base.restorePromptPending),
            videoGestures = if (sp.contains("appflag")) {
                videoGesturesFromLegacy(-1, migratedAppFlags)
            } else base.videoGestures,
        )
    }

    // --- Public boundary 3: Portable backup & sync settings export/import ---

    fun exportPortableSettings(settings: AppSettings): JSONObject = JSONObject().apply {
        put("nightcss", settings.forceDarkPages)
        put("nightnobgdim", settings.disableHomeBackgroundDimming)
        put("appflag", settings.appFlags)
        put("webflag", lowWebFlags(settings.webFlags))
        put("fullscreenmode", settings.fullScreenMode.id)
        put("search2", settings.searchProvider.serialized)
        put("textsize", settings.textSize)
        put("uachoice", settings.userAgentChoice.serialized)
        put("screenOrientation", settings.screenOrientation.id)
        put("keyback", settings.backShortcut.id)
        put("keyforward", settings.forwardShortcut.id)
        put("keyhome", settings.homeShortcut.id)
        put("keytab", settings.tabShortcut.id)
        put("keymenu", settings.menuShortcut.id)
        put("gesturetoolbarleft", settings.gestureToolbarLeft.id)
        put("gesturetoolbarright", settings.gestureToolbarRight.id)
        put("urlbox", settings.urlBoxMode.id)
        settings.appUi?.let { put("appui2", it.id) }
        put("logochioce", settings.logoChoice.id)
        put("urlbarcolor", settings.urlBarColor)
        put("fab", settings.fabSize)
        put("restoreclosedtabs", settings.restoreClosedTabs.id)
        put("cleardata2", JSONArray(settings.clearData.map { it.id }))
        put("cleardataonexit2", JSONArray(settings.clearDataOnExit.map { it.id }))
        put("version", settings.version)
        put("nightfilter", settings.nightFilter)
        put("bookmarksorder", settings.bookmarkOrder.id)
        put("favinfo", settings.favoritesInfo)
        put("logoinfo2", settings.logoInfo)
        put("searchinfo", settings.searchInfo)
        put("custominfo", settings.customInfo)
        put("searchsuggestion", JSONArray(settings.searchSuggestions.map { it.id }))
        put("videogestures", JSONArray(settings.videoGestures.map { it.id }))
        put("readertextsize", settings.readerTextSize)
        put("readerthemecolor", settings.readerThemeColor)
        put("videoorientation", settings.videoOrientation.id)
        put("bookmarksviewmode", settings.bookmarkViewMode.id)
        put("labflag", settings.labFlags)
        put("duachoice", settings.desktopUserAgentChoice.serialized)
        put("webflag2", highWebFlags(settings.webFlags))
        put("updater_filter_subscriptions", settings.filterSubscriptionUpdateInterval)
        put("updater_scripts", settings.scriptUpdateInterval)
        put("home", settings.home)
        put("searchurl", settings.searchUrl)
        put("uastring", settings.userAgent)
        settings.cssTheme?.let { put("csstheme", encodeBase64(it)) }
        settings.homeTag?.let { put("taghome", encodeBase64(it)) }
        settings.downloadManager?.let { put("dlmanager", it) }
        settings.language?.let { put("language", it) }
        settings.videoPlayer?.let { put("videoplayer", it) }
        settings.displayedMenus?.let { put("displayedmenus", JSONArray(it.map(BrowserMenuItem::id))) }
        settings.readerCustomCss?.let { put("readercustomcss", it) }
        put("searchtoolbardisabled", JSONArray(settings.searchToolBarDisabled.map(SearchProviderId::serialized)))
        settings.duaString?.let { put("duastring", it) }
        put("searchtoolbarorder", JSONArray(settings.searchToolBarOrder.map(SearchProviderId::serialized)))
        settings.hiddenMenus?.let { put("hiddenmenus", JSONArray(it.map(BrowserMenuItem::id))) }
        settings.hiddenContextMenus?.let { put("hiddenctxmenus", JSONArray(it.map(ContextMenuItem::id))) }
        put("searchshortcuts", JSONObject().apply {
            settings.searchShortcuts.forEach { (id, shortcut) -> put(id.serialized, shortcut) }
        })
    }

    fun importPortableSettings(json: JSONObject, base: AppSettings): AppSettings {
        fun b(key: String, fallback: Boolean) = if (!json.isNull(key)) json.optBoolean(key, fallback) else fallback
        fun i(key: String, fallback: Int) = if (!json.isNull(key)) json.optInt(key, fallback) else fallback
        fun l(key: String, fallback: Long) = if (!json.isNull(key)) json.optLong(key, fallback) else fallback
        fun str(key: String, fallback: String?) = if (!json.isNull(key)) json.optString(key) else fallback
        fun b64(key: String, fallback: String?) = if (!json.isNull(key)) decodeBase64(json.optString(key)) else fallback
        fun raw(key: String): Any? = if (json.has(key) && !json.isNull(key)) json.opt(key) else null

        val appFlags = i("appflag", base.appFlags)
        val videoGestures = videoGesturesFromAny(raw("videogestures"), appFlags)
            ?: if (json.has("appflag")) videoGesturesFromLegacy(-1, appFlags) else base.videoGestures

        return base.copy(
            forceDarkPages = b("nightcss", base.forceDarkPages),
            disableHomeBackgroundDimming = b("nightnobgdim", base.disableHomeBackgroundDimming),
            appFlags = appFlags,
            webFlags = mergeLegacyWebFlags(
                low = i("webflag", lowWebFlags(base.webFlags)),
                high = i("webflag2", highWebFlags(base.webFlags)),
            ),
            fullScreenMode = fullScreenModeFromAny(raw("fullscreenmode")) ?: base.fullScreenMode,
            searchProvider = searchProviderFromAny(raw("search2")) ?: base.searchProvider,
            textSize = normalizeTextSize(i("textsize", base.textSize)),
            userAgentChoice = userAgentFromAny(raw("uachoice")) ?: base.userAgentChoice,
            screenOrientation = screenOrientationFromAny(raw("screenOrientation")) ?: base.screenOrientation,
            backShortcut = actionFromAny(raw("keyback")) ?: base.backShortcut,
            forwardShortcut = actionFromAny(raw("keyforward")) ?: base.forwardShortcut,
            homeShortcut = actionFromAny(raw("keyhome")) ?: base.homeShortcut,
            tabShortcut = actionFromAny(raw("keytab")) ?: base.tabShortcut,
            menuShortcut = actionFromAny(raw("keymenu")) ?: base.menuShortcut,
            gestureToolbarLeft = actionFromAny(raw("gesturetoolbarleft")) ?: base.gestureToolbarLeft,
            gestureToolbarRight = actionFromAny(raw("gesturetoolbarright")) ?: base.gestureToolbarRight,
            urlBoxMode = urlBoxModeFromAny(raw("urlbox")) ?: base.urlBoxMode,
            appUi = if (json.has("appui2")) toolbarLayoutModeFromAny(raw("appui2")) else base.appUi,
            logoChoice = homeLogoStyleFromAny(raw("logochioce")) ?: base.logoChoice,
            urlBarColor = normalizeUrlBarColor(i("urlbarcolor", base.urlBarColor)),
            fabSize = i("fab", base.fabSize),
            restoreClosedTabs = restoreTabsModeFromAny(raw("restoreclosedtabs")) ?: base.restoreClosedTabs,
            clearData = clearDataFromAny(raw("cleardata2")) ?: base.clearData,
            clearDataOnExit = clearDataFromAny(raw("cleardataonexit2")) ?: base.clearDataOnExit,
            version = i("version", base.version),
            nightFilter = i("nightfilter", base.nightFilter).coerceIn(0, 255),
            bookmarkOrder = bookmarkOrderFromAny(raw("bookmarksorder")) ?: base.bookmarkOrder,
            favoritesInfo = i("favinfo", base.favoritesInfo),
            logoInfo = i("logoinfo2", base.logoInfo),
            searchInfo = i("searchinfo", base.searchInfo),
            customInfo = i("custominfo", base.customInfo),
            searchSuggestions = searchSuggestionsFromAny(raw("searchsuggestion")) ?: base.searchSuggestions,
            videoGestures = videoGestures,
            readerTextSize = i("readertextsize", base.readerTextSize),
            readerThemeColor = i("readerthemecolor", base.readerThemeColor),
            videoOrientation = videoOrientationFromAny(raw("videoorientation")) ?: base.videoOrientation,
            bookmarkViewMode = bookmarkViewModeFromAny(raw("bookmarksviewmode")) ?: base.bookmarkViewMode,
            labFlags = i("labflag", base.labFlags),
            desktopUserAgentChoice = userAgentFromAny(raw("duachoice")) ?: base.desktopUserAgentChoice,
            filterSubscriptionUpdateInterval = l("updater_filter_subscriptions", base.filterSubscriptionUpdateInterval),
            scriptUpdateInterval = l("updater_scripts", base.scriptUpdateInterval),
            home = str("home", base.home) ?: base.home,
            searchUrl = str("searchurl", base.searchUrl) ?: base.searchUrl,
            userAgent = (str("uastring", base.userAgent) ?: base.userAgent).replace(Regex("[\\t\\r\\n]"), " "),
            cssTheme = b64("csstheme", base.cssTheme),
            homeTag = b64("taghome", base.homeTag),
            downloadManager = str("dlmanager", base.downloadManager),
            language = str("language", base.language),
            videoPlayer = str("videoplayer", base.videoPlayer),
            displayedMenus = if (json.has("displayedmenus")) menuListFromAny(raw("displayedmenus")) else base.displayedMenus,
            readerCustomCss = str("readercustomcss", base.readerCustomCss),
            searchToolBarDisabled = searchProviderSetFromAny(raw("searchtoolbardisabled")) ?: base.searchToolBarDisabled,
            duaString = str("duastring", base.duaString),
            searchToolBarOrder = searchProviderListFromAny(raw("searchtoolbarorder")) ?: base.searchToolBarOrder,
            hiddenMenus = if (json.has("hiddenmenus")) menuListFromAny(raw("hiddenmenus")) else base.hiddenMenus,
            hiddenContextMenus = if (json.has("hiddenctxmenus")) contextMenuSetFromAny(raw("hiddenctxmenus")) else base.hiddenContextMenus,
            searchShortcuts = searchShortcutsFromAny(raw("searchshortcuts")) ?: base.searchShortcuts,
        )
    }

    // --- Public boundary 4: One-shot & import SiteConfiguration JSON normalization ---

    /**
     * Normalizes both current and legacy SiteConf JSON payloads (`flag`, `uac`/`ua`, numeric `uachoice`)
     * into the canonical runtime representation (`uachoice`, `uastring`, `enabled`, `textsize`, `flags`).
     */
    fun migrateSiteConfigurationJson(source: String?): JSONObject {
        val input = runCatching { JSONObject(source ?: "{}") }.getOrDefault(JSONObject())
        val current = input.has("flags")
        val namedUserAgent = input.has("uastring") || input.has("uachoice")
        if (!current && !namedUserAgent && !input.has("flag")) return JSONObject()
        val userAgentChoice: UserAgentId? = if (current || namedUserAgent) {
            if (input.has("uachoice") && !input.isNull("uachoice")) {
                userAgentFromAny(input.opt("uachoice"))
            } else null
        } else {
            when (input.optInt("uac")) {
                2 -> UserAgentId.Builtin(BuiltinUserAgent.WINDOWS_CHROME)
                3 -> UserAgentId.Builtin(BuiltinUserAgent.WINDOWS_IE11)
                4 -> UserAgentId.Builtin(BuiltinUserAgent.IPHONE)
                5 -> UserAgentId.Builtin(BuiltinUserAgent.SYMBIAN)
                6 -> UserAgentId.InlineCustom
                else -> UserAgentId.DEFAULT
            }
        }
        val userAgent = if (current || namedUserAgent) input.optString("uastring", "")
        else if (userAgentChoice is UserAgentId.Custom || userAgentChoice is UserAgentId.InlineCustom) input.optString("ua", "") else ""
        val bits = if (current) intArrayOf(input.optInt("enabled"), input.optInt("flags")) else legacySiteFlags(input.optInt("flag"))
        return JSONObject().apply {
            userAgentChoice?.let { put("uachoice", it.serialized) }
            SiteConfiguration.sanitizeUserAgent(userAgent).takeIf(String::isNotEmpty)?.let { put("uastring", it) }
            if (bits[0] != 0) put("enabled", bits[0])
            if (current && input.optInt("textsize") != 0) put("textsize", input.optInt("textsize"))
            put("flags", bits[1])
        }
    }

    /** Legacy six packed two-bit values followed by clipboard's three-state value. */
    private fun legacySiteFlags(value: Int): IntArray {
        if (value == 0 || value shr 2 == 0) return intArrayOf(0, 0)
        var enabled = 0
        var flags = 0
        for (index in 0..5) {
            val pair = value shr (index * 2) and 3
            if (pair == 0) continue
            val bit = 1 shl index
            if (pair and 2 != 0) enabled = enabled or bit
            // Legacy bit 2 stored image blocking; canonical SiteFlags.IMAGES stores image loading.
            if (if (index == 2) pair and 1 == 0 else pair and 1 != 0) flags = flags or bit
        }
        val clipboard = value shr 12
        if (clipboard and 3 != 0) {
            if (clipboard == 3) {
                enabled = enabled or SiteFlags.CLIPBOARD_ASK
                flags = flags or SiteFlags.CLIPBOARD_ASK
            } else {
                enabled = enabled or SiteFlags.CLIPBOARD_DECISION
                if (clipboard == 2) flags = flags or SiteFlags.CLIPBOARD_DECISION
            }
        }
        return intArrayOf(enabled, flags)
    }

    // --- Internal single-value & bitmask converters (package-private + unit tests) ---

    internal fun normalizeTextSize(value: Int): Int =
        if (value > 5) value else intArrayOf(130, 115, 100, 85, 70)[(if (value in 1..5) value else 3) - 1]

    internal fun normalizeUrlBarColor(value: Int): Int = if (value < 0) value else -1

    internal fun mergeLegacyWebFlags(low: Int, high: Int): Long =
        (low.toLong() and 0xFFFF_FFFFL) or ((high.toLong() and 0xFFFF_FFFFL) shl 32)

    private fun lowWebFlags(flags: Long): Int = (flags and 0xFFFF_FFFFL).toInt()
    private fun highWebFlags(flags: Long): Int = (flags ushr 32).toInt()

    internal fun actionFromLegacyInt(id: Int): BrowserAction = legacyActions[id] ?: BrowserAction.NONE

    private fun actionFromAny(raw: Any?): BrowserAction? = when (raw) {
        is Number -> actionFromLegacyInt(raw.toInt())
        is String -> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) null
            else trimmed.toIntOrNull()?.let(::actionFromLegacyInt)
                ?: BrowserAction.fromId(trimmed)
                ?: BrowserAction.NONE
        }
        else -> null
    }

    private fun menuItemFromToken(token: String): BrowserMenuItem? {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.toIntOrNull()?.let(legacyMenus::get) ?: BrowserMenuItem.fromId(trimmed)
    }

    internal fun menuListFromAny(raw: Any?): List<BrowserMenuItem>? = when (raw) {
        null, JSONObject.NULL -> null
        is JSONArray -> buildList {
            for (i in 0 until raw.length()) {
                val item = raw.opt(i)
                val parsed = when (item) {
                    is Number -> legacyMenus[item.toInt()]
                    is String -> menuItemFromToken(item)
                    else -> null
                }
                if (parsed != null) add(parsed)
            }
        }.distinct()
        is String -> if (raw.isBlank()) emptyList() else raw.split(',').mapNotNull(::menuItemFromToken).distinct()
        else -> null
    }

    private fun contextMenuItemFromToken(token: String): ContextMenuItem? {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.toIntOrNull()?.let(legacyContextMenus::get)
            ?: ContextMenuItem.fromId(trimmed)
            ?: legacyContextMenuAliases[trimmed]
    }

    private fun contextMenuSetFromAny(raw: Any?): Set<ContextMenuItem>? = when (raw) {
        null, JSONObject.NULL -> null
        is JSONArray -> linkedSetOf<ContextMenuItem>().apply {
            for (i in 0 until raw.length()) {
                val item = raw.opt(i)
                val parsed = when (item) {
                    is Number -> legacyContextMenus[item.toInt()]
                    is String -> contextMenuItemFromToken(item)
                    else -> null
                }
                if (parsed != null) add(parsed)
            }
        }
        is String -> if (raw.isBlank()) emptySet() else raw.split(',').mapNotNullTo(LinkedHashSet(), ::contextMenuItemFromToken)
        else -> null
    }

    private fun searchSuggestionsFromBitmask(mask: Int): Set<SearchSuggestionSource> = linkedSetOf<SearchSuggestionSource>().apply {
        if (mask and 1 != 0) add(SearchSuggestionSource.FAVORITES)
        if (mask and 2 != 0) add(SearchSuggestionSource.BOOKMARKS)
        if (mask and 4 != 0) add(SearchSuggestionSource.OPEN_TABS)
        if (mask and 8 != 0) add(SearchSuggestionSource.HISTORY)
        if (mask and 16 != 0) add(SearchSuggestionSource.REMOTE)
        if (mask and 32 != 0) add(SearchSuggestionSource.SEARCH_HISTORY)
    }

    private fun searchSuggestionsFromAny(raw: Any?): Set<SearchSuggestionSource>? = when (raw) {
        is Number -> searchSuggestionsFromBitmask(raw.toInt())
        is JSONArray -> linkedSetOf<SearchSuggestionSource>().apply {
            for (i in 0 until raw.length()) {
                raw.optString(i).takeIf(String::isNotEmpty)?.let(SearchSuggestionSource::fromId)?.let(::add)
            }
        }
        is String -> raw.trim().toIntOrNull()?.let(::searchSuggestionsFromBitmask)
        else -> null
    }

    private fun videoGesturesFromLegacy(mask: Int, appFlags: Int): Set<VideoGesture> {
        if (mask < 0) return if (appFlags and LEGACY_APP_FLAG_VIDEO_GESTURES != 0) VideoGesture.ALL else emptySet()
        return linkedSetOf<VideoGesture>().apply {
            if (mask and 1 != 0) add(VideoGesture.SEEK)
            if (mask and 2 != 0) add(VideoGesture.HOLD)
            if (mask and 4 != 0) add(VideoGesture.VOLUME)
            if (mask and 8 != 0) add(VideoGesture.BRIGHTNESS)
        }
    }

    private fun videoGesturesFromAny(raw: Any?, appFlags: Int): Set<VideoGesture>? = when (raw) {
        is Number -> videoGesturesFromLegacy(raw.toInt(), appFlags)
        is JSONArray -> linkedSetOf<VideoGesture>().apply {
            for (i in 0 until raw.length()) {
                raw.optString(i).takeIf(String::isNotEmpty)?.let(VideoGesture::fromId)?.let(::add)
            }
        }
        else -> null
    }

    private fun searchProviderFromLegacyInt(id: Int): SearchProviderId? = when {
        id > 0 -> SearchProviderId.Custom(id)
        id <= -999 -> SearchProviderId.InlineCustom
        else -> legacySearchProviders[id]?.let(SearchProviderId::Builtin)
    }

    private fun searchProviderFromToken(token: String): SearchProviderId? {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return null
        return trimmed.toIntOrNull()?.let(::searchProviderFromLegacyInt) ?: SearchProviderId.fromSerialized(trimmed)
    }

    private fun searchProviderFromAny(raw: Any?): SearchProviderId? = when (raw) {
        is Number -> searchProviderFromLegacyInt(raw.toInt())
        is String -> searchProviderFromToken(raw)
        else -> null
    }

    private fun searchProviderListFromAny(raw: Any?): List<SearchProviderId>? = when (raw) {
        null, JSONObject.NULL -> null
        is JSONArray -> buildList {
            for (i in 0 until raw.length()) {
                searchProviderFromAny(raw.opt(i))?.let(::add)
            }
        }.distinct()
        is String -> if (raw.isBlank()) emptyList() else raw.split(',').mapNotNull(::searchProviderFromToken).distinct()
        else -> null
    }

    private fun searchProviderSetFromAny(raw: Any?): Set<SearchProviderId>? =
        searchProviderListFromAny(raw)?.toCollection(LinkedHashSet())

    private fun searchShortcutsFromAny(raw: Any?): Map<SearchProviderId, String>? {
        val obj = when (raw) {
            is JSONObject -> raw
            is String -> if (raw.isBlank()) return emptyMap() else runCatching { JSONObject(raw) }.getOrNull() ?: return null
            else -> return null
        }
        val out = LinkedHashMap<SearchProviderId, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val id = searchProviderFromToken(key) ?: continue
            out[id] = obj.optString(key)
        }
        return out
    }

    /** Returns `null` for `-1000` (SiteConfiguration "inherit global" sentinel) or unrecognized values. */
    private fun userAgentFromLegacyInt(id: Int): UserAgentId? = when {
        id == -1000 -> null
        id > 0 -> UserAgentId.Custom(id)
        id <= -999 -> UserAgentId.InlineCustom
        else -> legacyUserAgents[id]?.let(UserAgentId::Builtin)
    }

    internal fun userAgentFromAny(raw: Any?): UserAgentId? = when (raw) {
        is Number -> userAgentFromLegacyInt(raw.toInt())
        is String -> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) null
            else trimmed.toIntOrNull()?.let(::userAgentFromLegacyInt) ?: UserAgentId.fromSerialized(trimmed)
        }
        else -> null
    }

    private inline fun <T> enumFromAny(
        raw: Any?,
        fromLegacyInt: (Int) -> T?,
        fromId: (String) -> T?,
    ): T? = when (raw) {
        is Number -> fromLegacyInt(raw.toInt())
        is String -> {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) null
            else trimmed.toIntOrNull()?.let(fromLegacyInt) ?: fromId(trimmed)
        }
        else -> null
    }

    private fun nightModeFromLegacyInt(id: Int): NightMode = legacyNightModes[id] ?: NightMode.SYSTEM_LIGHT

    private fun toolbarLayoutModeFromLegacyInt(id: Int): ToolbarLayoutMode? = legacyToolbarModes[id]
    internal fun toolbarLayoutModeFromAny(raw: Any?): ToolbarLayoutMode? =
        enumFromAny(raw, ::toolbarLayoutModeFromLegacyInt, ToolbarLayoutMode::fromId)

    private fun fullScreenModeFromLegacyInt(id: Int): FullScreenMode = legacyFullScreenModes[id] ?: FullScreenMode.OFF
    private fun fullScreenModeFromAny(raw: Any?): FullScreenMode? =
        enumFromAny(raw, ::fullScreenModeFromLegacyInt, FullScreenMode::fromId)

    private fun urlBoxModeFromLegacyInt(id: Int): UrlBoxMode = legacyUrlBoxModes[id] ?: UrlBoxMode.TITLE
    private fun urlBoxModeFromAny(raw: Any?): UrlBoxMode? =
        enumFromAny(raw, ::urlBoxModeFromLegacyInt, UrlBoxMode::fromId)

    private fun screenOrientationFromLegacyInt(id: Int): ScreenOrientation =
        legacyScreenOrientations[id] ?: ScreenOrientation.SYSTEM
    internal fun screenOrientationFromAny(raw: Any?): ScreenOrientation? =
        enumFromAny(raw, ::screenOrientationFromLegacyInt, ScreenOrientation::fromId)

    private fun videoOrientationFromLegacyInt(id: Int): VideoOrientation =
        legacyVideoOrientations[id] ?: VideoOrientation.AUTO
    private fun videoOrientationFromAny(raw: Any?): VideoOrientation? =
        enumFromAny(raw, ::videoOrientationFromLegacyInt, VideoOrientation::fromId)

    private fun bookmarkViewModeFromLegacyInt(id: Int): BookmarkViewMode =
        legacyBookmarkViewModes[id] ?: BookmarkViewMode.COMPACT
    private fun bookmarkViewModeFromAny(raw: Any?): BookmarkViewMode? =
        enumFromAny(raw, ::bookmarkViewModeFromLegacyInt, BookmarkViewMode::fromId)

    private fun bookmarkOrderFromLegacyInt(id: Int): BookmarkOrder =
        legacyBookmarkOrders[id] ?: BookmarkOrder.OLDEST_FIRST
    private fun bookmarkOrderFromAny(raw: Any?): BookmarkOrder? =
        enumFromAny(raw, ::bookmarkOrderFromLegacyInt, BookmarkOrder::fromId)

    private fun restoreTabsModeFromLegacyInt(id: Int): RestoreTabsMode =
        legacyRestoreTabsModes[id] ?: RestoreTabsMode.NEVER
    private fun restoreTabsModeFromAny(raw: Any?): RestoreTabsMode? =
        enumFromAny(raw, ::restoreTabsModeFromLegacyInt, RestoreTabsMode::fromId)

    private fun homeLogoStyleFromLegacyInt(id: Int): HomeLogoStyle =
        legacyHomeLogoStyles[id] ?: HomeLogoStyle.DEFAULT
    private fun homeLogoStyleFromAny(raw: Any?): HomeLogoStyle? =
        enumFromAny(raw, ::homeLogoStyleFromLegacyInt, HomeLogoStyle::fromId)

    private fun syncProviderFromLegacyInt(id: Int): SyncProvider = legacySyncProviders[id] ?: SyncProvider.CLOUD

    private fun cloudServerRegionFromLegacyInt(id: Int): CloudServerRegion =
        legacyCloudServers[id] ?: CloudServerRegion.GLOBAL

    internal fun clearDataFromBitmask(mask: Int): Set<ClearDataCategory> = linkedSetOf<ClearDataCategory>().apply {
        if (mask and 1 != 0) add(ClearDataCategory.CACHE)
        if (mask and 2 != 0) add(ClearDataCategory.FORM_DATA)
        if (mask and 4 != 0) add(ClearDataCategory.HISTORY)
        if (mask and 64 != 0) add(ClearDataCategory.CLOSED_TABS)
        if (mask and 8 != 0) add(ClearDataCategory.STORAGE)
        if (mask and 16 != 0) add(ClearDataCategory.COOKIES)
        if (mask and 32 != 0) add(ClearDataCategory.APP_CACHE)
    }

    private fun clearDataFromAny(raw: Any?): Set<ClearDataCategory>? = when (raw) {
        is Number -> clearDataFromBitmask(raw.toInt())
        is JSONArray -> linkedSetOf<ClearDataCategory>().apply {
            for (i in 0 until raw.length()) {
                raw.optString(i).takeIf(String::isNotEmpty)?.let(ClearDataCategory::fromId)?.let(::add)
            }
        }
        is String -> raw.trim().toIntOrNull()?.let(::clearDataFromBitmask)
        else -> null
    }

    internal fun sslWarningsFromBitmask(mask: Int): Set<SslWarningType> = linkedSetOf<SslWarningType>().apply {
        if (mask and (1 shl 0) != 0) add(SslWarningType.UNTRUSTED)
        if (mask and (1 shl 1) != 0) add(SslWarningType.DATE_INVALID)
        if (mask and (1 shl 2) != 0) add(SslWarningType.EXPIRED)
        if (mask and (1 shl 3) != 0) add(SslWarningType.DOMAIN_MISMATCH)
        if (mask and (1 shl 4) != 0) add(SslWarningType.NOT_YET_VALID)
        if (mask and (1 shl 5) != 0) add(SslWarningType.INVALID)
    }

    // --- JsonElement migration helpers ---

    private fun actionElementToAction(el: JsonElement): BrowserAction? {
        val prim = el as? JsonPrimitive ?: return null
        if (!prim.isString) return prim.intOrNull?.let(::actionFromLegacyInt)
        val s = prim.contentOrNull?.trim().orEmpty()
        if (s.isEmpty()) return null
        return s.toIntOrNull()?.let(::actionFromLegacyInt) ?: BrowserAction.fromId(s) ?: BrowserAction.NONE
    }

    private fun migrateMenuArray(el: JsonElement): JsonElement? = when (el) {
        is JsonNull -> JsonNull
        is JsonArray -> JsonArray(el.mapNotNull { item ->
            val p = item as? JsonPrimitive ?: return@mapNotNull null
            val menu = if (!p.isString) p.intOrNull?.let(legacyMenus::get) else p.contentOrNull?.let(::menuItemFromToken)
            menu?.let { JsonPrimitive(it.id) }
        }.distinct())
        is JsonPrimitive -> {
            val s = el.contentOrNull ?: return null
            if (s.isBlank()) JsonArray(emptyList())
            else JsonArray(s.split(',').mapNotNull(::menuItemFromToken).distinct().map { JsonPrimitive(it.id) })
        }
        else -> null
    }

    private fun migrateContextMenuArray(el: JsonElement): JsonElement? = when (el) {
        is JsonNull -> JsonNull
        is JsonArray -> JsonArray(el.mapNotNull { item ->
            val p = item as? JsonPrimitive ?: return@mapNotNull null
            val ctx = if (!p.isString) p.intOrNull?.let(legacyContextMenus::get) else p.contentOrNull?.let(::contextMenuItemFromToken)
            ctx?.let { JsonPrimitive(it.id) }
        }.distinct())
        is JsonPrimitive -> {
            val s = el.contentOrNull ?: return null
            if (s.isBlank()) JsonArray(emptyList())
            else JsonArray(s.split(',').mapNotNull(::contextMenuItemFromToken).distinct().map { JsonPrimitive(it.id) })
        }
        else -> null
    }

    private fun searchProviderElementToId(el: JsonElement): SearchProviderId? {
        val prim = el as? JsonPrimitive ?: return null
        return if (!prim.isString) prim.intOrNull?.let(::searchProviderFromLegacyInt)
        else prim.contentOrNull?.let(::searchProviderFromToken)
    }

    private fun migrateSearchProviderArray(el: JsonElement): JsonElement? = when (el) {
        is JsonNull -> JsonArray(emptyList())
        is JsonArray -> JsonArray(el.mapNotNull(::searchProviderElementToId).distinct().map { JsonPrimitive(it.serialized) })
        is JsonPrimitive -> {
            val s = el.contentOrNull.orEmpty()
            if (s.isBlank()) JsonArray(emptyList())
            else JsonArray(s.split(',').mapNotNull(::searchProviderFromToken).distinct().map { JsonPrimitive(it.serialized) })
        }
        else -> null
    }

    private fun migrateSearchShortcutsElement(el: JsonElement): JsonObject? {
        val sourceObj: JsonObject = when (el) {
            is JsonObject -> el
            is JsonPrimitive -> {
                val s = el.contentOrNull.orEmpty()
                if (s.isBlank()) return JsonObject(emptyMap())
                runCatching { Json.parseToJsonElement(s) as? JsonObject }.getOrNull() ?: return null
            }
            else -> return null
        }
        val mapped = LinkedHashMap<String, JsonElement>()
        for ((k, v) in sourceObj) {
            val id = searchProviderFromToken(k) ?: continue
            val value = (v as? JsonPrimitive)?.contentOrNull ?: continue
            mapped[id.serialized] = JsonPrimitive(value)
        }
        return JsonObject(mapped)
    }

    private fun userAgentElementToId(el: JsonElement): UserAgentId? {
        val prim = el as? JsonPrimitive ?: return null
        return if (!prim.isString) prim.intOrNull?.let(::userAgentFromLegacyInt)
        else prim.contentOrNull?.let { s ->
            s.trim().toIntOrNull()?.let(::userAgentFromLegacyInt) ?: UserAgentId.fromSerialized(s)
        }
    }

    private inline fun <T> migrateEnumElement(
        el: JsonElement,
        fromLegacyInt: (Int) -> T,
        fromId: (String) -> T?,
        idOf: (T) -> String,
    ): JsonPrimitive? {
        val prim = el as? JsonPrimitive ?: return null
        val value = if (!prim.isString) {
            prim.intOrNull?.let(fromLegacyInt)
        } else {
            prim.contentOrNull?.trim()?.let { s -> s.toIntOrNull()?.let(fromLegacyInt) ?: fromId(s) }
        } ?: return null
        return JsonPrimitive(idOf(value))
    }

    private inline fun <T : Any> migrateNullableEnumElement(
        el: JsonElement,
        fromLegacyInt: (Int) -> T?,
        fromId: (String) -> T?,
    ): T? {
        val prim = el as? JsonPrimitive ?: return null
        return if (!prim.isString) {
            prim.intOrNull?.let(fromLegacyInt)
        } else {
            prim.contentOrNull?.trim()?.let { s -> s.toIntOrNull()?.let(fromLegacyInt) ?: fromId(s) }
        }
    }

    private inline fun <T> migrateBitmaskSetElement(
        el: JsonElement,
        fromBitmask: (Int) -> Set<T>,
        fromId: (String) -> T?,
        idOf: (T) -> String,
    ): JsonArray? = when (el) {
        is JsonArray -> JsonArray(el.mapNotNull { item ->
            (item as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let(fromId)?.let { JsonPrimitive(idOf(it)) }
        }.distinct())
        is JsonPrimitive -> {
            val mask = if (!el.isString) el.intOrNull else el.contentOrNull?.trim()?.toIntOrNull()
            mask?.let { JsonArray(fromBitmask(it).map { v -> JsonPrimitive(idOf(v)) }) }
        }
        else -> null
    }

    private fun encodeBase64(value: String): String =
        Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeBase64(encoded: String): String =
        runCatching { String(Base64.getMimeDecoder().decode(encoded), Charsets.UTF_8).trim() }.getOrDefault("")
}

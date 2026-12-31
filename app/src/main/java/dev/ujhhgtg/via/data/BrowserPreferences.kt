package dev.ujhhgtg.via.data

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Typeface
import android.os.LocaleList
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.data.settings.AppFlags
import dev.ujhhgtg.via.data.settings.AppSettings
import dev.ujhhgtg.via.data.settings.AppSettingsStore
import dev.ujhhgtg.via.data.settings.BookmarkOrder
import dev.ujhhgtg.via.data.settings.BookmarkViewMode
import dev.ujhhgtg.via.data.settings.BrowserAction
import dev.ujhhgtg.via.data.settings.BrowserMenuItem
import dev.ujhhgtg.via.data.settings.ClearDataCategory
import dev.ujhhgtg.via.data.settings.CloudServerRegion
import dev.ujhhgtg.via.data.settings.ContextMenuItem
import dev.ujhhgtg.via.data.settings.FullScreenMode
import dev.ujhhgtg.via.data.settings.HomeLogoStyle
import dev.ujhhgtg.via.data.settings.LabFlags
import dev.ujhhgtg.via.data.settings.NightMode
import dev.ujhhgtg.via.data.settings.RestoreTabsMode
import dev.ujhhgtg.via.data.settings.ScreenOrientation
import dev.ujhhgtg.via.data.settings.SearchProviderId
import dev.ujhhgtg.via.data.settings.SearchSuggestionSource
import dev.ujhhgtg.via.data.settings.SettingsMigration
import dev.ujhhgtg.via.data.settings.SslWarningType
import dev.ujhhgtg.via.data.settings.SyncProvider
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.data.settings.UrlBoxMode
import dev.ujhhgtg.via.data.settings.UserAgentId
import dev.ujhhgtg.via.data.settings.VideoGesture
import dev.ujhhgtg.via.data.settings.VideoOrientation
import dev.ujhhgtg.via.data.settings.WebFlags
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * Typed preferences facade backed by [AppSettingsStore] (Jetpack DataStore + in-memory StateFlow).
 */
class BrowserPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val store = AppSettingsStore.get(appContext)

    val flow: StateFlow<AppSettings> get() = store.flow
    private inline val s: AppSettings get() = store.current
    private inline fun edit(crossinline transform: (AppSettings) -> AppSettings) = store.update { transform(it) }

    var webFlags: Long get() = s.webFlags; set(v) = edit { it.copy(webFlags = v) }
    var userAgentChoice: UserAgentId get() = s.userAgentChoice; set(v) = edit { it.copy(userAgentChoice = v) }
    var userAgent: String get() = s.userAgent; set(v) = edit { it.copy(userAgent = v.replace(Regex("[\\t\\r\\n]"), " ")) }
    var home: String get() = s.home; set(v) = edit { it.copy(home = v) }
    var searchUrl: String get() = s.searchUrl; set(v) = edit { it.copy(searchUrl = v) }
    var language: String? get() = s.language; set(v) = edit { it.copy(language = v) }
    var textSize: Int get() = s.textSize; set(v) = edit { it.copy(textSize = v) }
    var readerTextSize: Int get() = s.readerTextSize; set(v) = edit { it.copy(readerTextSize = v) }
    var nightMode: NightMode get() = s.nightMode; set(v) = edit { it.copy(nightMode = v) }
    val isNightMode: Boolean get() = nightMode.isDark

    fun setNightMode(enabled: Boolean, systemNight: Boolean) {
        nightMode = when {
            enabled == systemNight -> if (systemNight) NightMode.SYSTEM_DARK else NightMode.SYSTEM_LIGHT
            enabled -> NightMode.MANUAL_DARK
            else -> NightMode.MANUAL_LIGHT
        }
    }

    fun updateSystemNightMode(systemNight: Boolean): Boolean {
        val mode = nightMode
        if (!mode.followsSystem || mode.isDark == systemNight) return false
        nightMode = if (systemNight) NightMode.SYSTEM_DARK else NightMode.SYSTEM_LIGHT
        GeneratedDocumentState.initialize(this)
        GeneratedDocumentState.mark(GeneratedDocumentState.ALL_DOCUMENTS)
        return true
    }

    var nightFilter: Int get() = s.nightFilter.coerceIn(0, 255); set(v) = edit { it.copy(nightFilter = v.coerceIn(0, 255)) }
    var readerThemeColor: Int get() = s.readerThemeColor; set(v) = edit { it.copy(readerThemeColor = v) }
    var bookmarkViewMode: BookmarkViewMode get() = s.bookmarkViewMode; set(v) = edit { it.copy(bookmarkViewMode = v) }
    var bookmarkOrder: BookmarkOrder get() = s.bookmarkOrder; set(v) = edit { it.copy(bookmarkOrder = v) }
    var clearDataOnExit: Set<ClearDataCategory> get() = s.clearDataOnExit; set(v) = edit { it.copy(clearDataOnExit = v) }
    var clearData: Set<ClearDataCategory> get() = s.clearData; set(v) = edit { it.copy(clearData = v) }
    var fullScreenMode: FullScreenMode get() = s.fullScreenMode; set(v) = edit { it.copy(fullScreenMode = v) }
    var screenOrientation: ScreenOrientation get() = s.screenOrientation; set(v) = edit { it.copy(screenOrientation = v) }
    var videoOrientation: VideoOrientation get() = s.videoOrientation; set(v) = edit { it.copy(videoOrientation = v) }
    var searchSuggestions: Set<SearchSuggestionSource>
        get() = s.searchSuggestions
        set(v) = edit { it.copy(searchSuggestions = v) }
    var restoreClosedTabs: RestoreTabsMode get() = s.restoreClosedTabs; set(v) = edit { it.copy(restoreClosedTabs = v) }
    var tabShortcut: BrowserAction get() = s.tabShortcut; set(v) = edit { it.copy(tabShortcut = v) }
    var homeShortcut: BrowserAction get() = s.homeShortcut; set(v) = edit { it.copy(homeShortcut = v) }
    var backShortcut: BrowserAction get() = s.backShortcut; set(v) = edit { it.copy(backShortcut = v) }
    var forwardShortcut: BrowserAction get() = s.forwardShortcut; set(v) = edit { it.copy(forwardShortcut = v) }
    var menuShortcut: BrowserAction get() = s.menuShortcut; set(v) = edit { it.copy(menuShortcut = v) }
    var gestureToolbarLeft: BrowserAction get() = s.gestureToolbarLeft; set(v) = edit { it.copy(gestureToolbarLeft = v) }
    var gestureToolbarRight: BrowserAction get() = s.gestureToolbarRight; set(v) = edit { it.copy(gestureToolbarRight = v) }
    var urlBoxMode: UrlBoxMode get() = s.urlBoxMode; set(v) = edit { it.copy(urlBoxMode = v) }
    var urlBarColor: Int get() = s.urlBarColor; set(v) = edit { it.copy(urlBarColor = v) }
    var fabSize: Int get() = s.fabSize; set(v) = edit { it.copy(fabSize = v) }
    var cloudServer: CloudServerRegion
        get() = s.cloudServer ?: if (Locale.getDefault().country.equals("CN", true)) CloudServerRegion.CHINA else CloudServerRegion.GLOBAL
        set(v) = edit { it.copy(cloudServer = v) }
    var syncingChoice: SyncProvider get() = s.syncingChoice; set(v) = edit { it.copy(syncingChoice = v) }
    var changeLogCode: Int get() = s.changeLogCode; set(v) = edit { it.copy(changeLogCode = v) }
    var appUi: ToolbarLayoutMode? get() = s.appUi; set(v) = edit { it.copy(appUi = v) }
    var appFlags: Int get() = s.appFlags; set(v) = edit { it.copy(appFlags = v) }
    var adBlockedTimes: Int get() = s.adBlockedTimes; set(v) = edit { it.copy(adBlockedTimes = v) }
    var backgroundInfo: Int get() = s.backgroundInfo; set(v) = edit { it.copy(backgroundInfo = v) }
    var cloudTag: Int get() = s.cloudTag; set(v) = edit { it.copy(cloudTag = v) }
    var customInfo: Int get() = s.customInfo; set(v) = edit { it.copy(customInfo = v) }
    var dataChecker: Int get() = s.dataChecker; set(v) = edit { it.copy(dataChecker = v) }
    var duaChoice: UserAgentId get() = s.desktopUserAgentChoice; set(v) = edit { it.copy(desktopUserAgentChoice = v) }
    var favoritesInfo: Int get() = s.favoritesInfo; set(v) = edit { it.copy(favoritesInfo = v) }
    var hardwareShortcut: Int get() = s.hardwareShortcut; set(v) = edit { it.copy(hardwareShortcut = v) }
    var ignoredSslWarning: Set<SslWarningType> get() = s.ignoredSslWarning; set(v) = edit { it.copy(ignoredSslWarning = v) }
    var labFlags: Int get() = s.labFlags; set(v) = edit { it.copy(labFlags = v) }
    var logoChoice: HomeLogoStyle get() = s.logoChoice; set(v) = edit { it.copy(logoChoice = v) }
    var logoInfo: Int get() = s.logoInfo; set(v) = edit { it.copy(logoInfo = v) }
    var readAloudSpeedPercent: Int get() = s.readAloudSpeedPercent; set(v) = edit { it.copy(readAloudSpeedPercent = v) }
    var searchProvider: SearchProviderId get() = s.searchProvider; set(v) = edit { it.copy(searchProvider = v) }
    var searchInfo: Int get() = s.searchInfo; set(v) = edit { it.copy(searchInfo = v) }
    var version: Int get() = s.version; set(v) = edit { it.copy(version = v) }
    var login: Boolean get() = s.login; set(v) = edit { it.copy(login = v) }
    var forceDarkPages: Boolean get() = s.forceDarkPages; set(v) = edit { it.copy(forceDarkPages = v) }
    var disableHomeBackgroundDimming: Boolean
        get() = s.disableHomeBackgroundDimming
        set(v) = edit { it.copy(disableHomeBackgroundDimming = v) }
    var dynamicColor: Boolean
        get() = s.dynamicColor
        set(v) = edit { it.copy(dynamicColor = v) }
    var searchToolBarDisabled: Set<SearchProviderId>
        get() = s.searchToolBarDisabled
        set(v) = edit { it.copy(searchToolBarDisabled = v) }
    var searchToolBarOrder: List<SearchProviderId>
        get() = s.searchToolBarOrder
        set(v) = edit { it.copy(searchToolBarOrder = v) }
    var searchShortcuts: Map<SearchProviderId, String>
        get() = s.searchShortcuts
        set(v) = edit { it.copy(searchShortcuts = v) }
    var displayedMenus: List<BrowserMenuItem>? get() = s.displayedMenus; set(v) = edit { it.copy(displayedMenus = v) }
    var hiddenMenus: List<BrowserMenuItem>? get() = s.hiddenMenus; set(v) = edit { it.copy(hiddenMenus = v) }
    var hiddenContextMenus: Set<ContextMenuItem>? get() = s.hiddenContextMenus; set(v) = edit { it.copy(hiddenContextMenus = v) }
    var skin: String get() = s.skin; set(v) = edit { it.copy(skin = v) }
    var cssTheme: String? get() = s.cssTheme; set(v) = edit { it.copy(cssTheme = v?.trim()) }
    var readerCustomCss: String? get() = s.readerCustomCss; set(v) = edit { it.copy(readerCustomCss = v) }
    var uiFont: String get() = s.uiFont; set(v) = edit { it.copy(uiFont = v) }
    var downloadDirectory: String get() = s.downloadDirectory; set(v) = edit { it.copy(downloadDirectory = v) }
    var videoPlayer: String? get() = s.videoPlayer; set(v) = edit { it.copy(videoPlayer = v) }
    var backgroundHome: String? get() = s.backgroundHome; set(v) = edit { it.copy(backgroundHome = v?.trim()) }
    var downloadManager: String? get() = s.downloadManager; set(v) = edit { it.copy(downloadManager = v) }
    var duaString: String? get() = s.duaString; set(v) = edit { it.copy(duaString = v) }
    var homeTag: String? get() = s.homeTag; set(v) = edit { it.copy(homeTag = v?.trim()) }
    var languageUserName: String get() = s.username; set(v) = edit { it.copy(username = v) }
    var passwordHash: String get() = s.passwordHash; set(v) = edit { it.copy(passwordHash = v) }
    val hasStoredPassword: Boolean get() = s.passwordHash.isNotEmpty()

    var scriptUpdateInterval: Long get() = s.scriptUpdateInterval; set(v) = edit { it.copy(scriptUpdateInterval = v) }
    var scriptsLastUpdated: Long get() = s.scriptsLastUpdated; set(v) = edit { it.copy(scriptsLastUpdated = v) }
    var extensionsEnabled: Boolean get() = s.extensionsEnabled; set(v) = edit { it.copy(extensionsEnabled = v) }
    var extensionUpdateInterval: Long get() = s.extensionUpdateInterval; set(v) = edit { it.copy(extensionUpdateInterval = v) }
    var extensionsLastUpdated: Long get() = s.extensionsLastUpdated; set(v) = edit { it.copy(extensionsLastUpdated = v) }
    var filterSubscriptionUpdateInterval: Long
        get() = s.filterSubscriptionUpdateInterval
        set(v) = edit { it.copy(filterSubscriptionUpdateInterval = v) }
    var filterSubscriptionLastUpdated: Long
        get() = s.filterSubscriptionLastUpdated
        set(v) = edit { it.copy(filterSubscriptionLastUpdated = v) }
    var filterSubscriptionsInitialized: Boolean
        get() = s.filterSubscriptionsInitialized
        set(v) = edit { it.copy(filterSubscriptionsInitialized = v) }
    var savedDataKiB: Long get() = s.savedDataKiB; set(v) = edit { it.copy(savedDataKiB = v) }
    var lastCleanTime: Long get() = s.lastCleanTime; set(v) = edit { it.copy(lastCleanTime = v) }
    var lastForegroundPaused: Long get() = s.lastForegroundPaused; set(v) = edit { it.copy(lastForegroundPaused = v) }
    var lastHandledExit: Long get() = s.lastHandledExit; set(v) = edit { it.copy(lastHandledExit = v) }
    var restorePromptPending: Boolean get() = s.restorePromptPending; set(v) = edit { it.copy(restorePromptPending = v) }
    var suppressDecodedUrlCopyHint: Boolean
        get() = s.suppressDecodedUrlCopyHint
        set(v) = edit { it.copy(suppressDecodedUrlCopyHint = v) }
    var videoGestures: Set<VideoGesture>
        get() = s.videoGestures
        set(v) = edit { it.copy(videoGestures = v) }

    fun javascriptEnabled() = webFlags and WebFlags.JAVASCRIPT != 0L
    fun imagesEnabled() = webFlags and WebFlags.IMAGES != 0L
    var doNotTrack: Boolean get() = webFlags and WebFlags.DO_NOT_TRACK != 0L; set(value) { webFlags = flag(webFlags, WebFlags.DO_NOT_TRACK, value) }
    var disableWebRtc: Boolean get() = webFlags and WebFlags.DISABLE_WEBRTC != 0L; set(value) { webFlags = flag(webFlags, WebFlags.DISABLE_WEBRTC, value) }
    var doNotSellOrShare: Boolean get() = webFlags and WebFlags.DO_NOT_SELL_OR_SHARE != 0L; set(value) { webFlags = flag(webFlags, WebFlags.DO_NOT_SELL_OR_SHARE, value) }
    var saveData: Boolean get() = webFlags and WebFlags.SAVE_DATA != 0L; set(value) { webFlags = flag(webFlags, WebFlags.SAVE_DATA, value) }
    var webPageDebug: Boolean get() = webFlags and WebFlags.WEB_PAGE_DEBUG != 0L; set(value) { webFlags = flag(webFlags, WebFlags.WEB_PAGE_DEBUG, value) }
    var safeBrowsing: Boolean get() = webFlags and WebFlags.DISABLE_SAFE_BROWSING == 0L; set(value) { webFlags = flag(webFlags, WebFlags.DISABLE_SAFE_BROWSING, !value) }
    var adBlocking: Boolean get() = webFlags and WebFlags.AD_BLOCKING != 0L; set(value) { webFlags = flag(webFlags, WebFlags.AD_BLOCKING, value) }
    var userAgentReduction: Boolean get() = webFlags and WebFlags.USER_AGENT_REDUCTION != 0L; set(value) { webFlags = flag(webFlags, WebFlags.USER_AGENT_REDUCTION, value) }
    var showUndoCloseTab: Boolean get() = appFlags and AppFlags.SHOW_UNDO_CLOSE_TAB != 0; set(value) { appFlags = flag(appFlags, AppFlags.SHOW_UNDO_CLOSE_TAB, value) }
    var showSnifferButton: Boolean get() = appFlags and AppFlags.SHOW_SNIFFER_BUTTON != 0; set(value) { appFlags = flag(appFlags, AppFlags.SHOW_SNIFFER_BUTTON, value) }
    var disablePredictiveBack: Boolean get() = appFlags and AppFlags.DISABLE_PREDICTIVE_BACK != 0; set(value) { appFlags = flag(appFlags, AppFlags.DISABLE_PREDICTIVE_BACK, value) }
    var disableCustomTabs: Boolean get() = appFlags and AppFlags.DISABLE_CUSTOM_TABS != 0; set(value) { appFlags = flag(appFlags, AppFlags.DISABLE_CUSTOM_TABS, value) }
    var scriptsEnabled: Boolean get() = webFlags and WebFlags.DISABLE_SCRIPTS == 0L; set(value) { webFlags = flag(webFlags, WebFlags.DISABLE_SCRIPTS, !value) }
    var allowUnsignedExtensions: Boolean get() = labFlags and LabFlags.ALLOW_UNSIGNED_EXTENSIONS != 0; set(value) { labFlags = flag(labFlags, LabFlags.ALLOW_UNSIGNED_EXTENSIONS, value) }
    var readerConfirmation: Boolean get() = appFlags and AppFlags.READER_CONFIRMATION != 0; set(value) { appFlags = flag(appFlags, AppFlags.READER_CONFIRMATION, value) }
    var experimentalAvailable: Boolean get() = labFlags and LabFlags.EXPERIMENTAL_AVAILABLE != 0; set(value) { labFlags = flag(labFlags, LabFlags.EXPERIMENTAL_AVAILABLE, value) }
    var blurEffect: Boolean get() = labFlags and LabFlags.BLUR_EFFECT != 0; set(value) { labFlags = flag(labFlags, LabFlags.BLUR_EFFECT, value) }
    var showSettingsBackground: Boolean get() = labFlags and LabFlags.SHOW_SETTINGS_BACKGROUND != 0; set(value) { labFlags = flag(labFlags, LabFlags.SHOW_SETTINGS_BACKGROUND, value) }

    /** System=USER, Auto=FULL_SENSOR, Portrait, Landscape. */
    fun resolvedScreenOrientation(): Int = when (screenOrientation) {
        ScreenOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        ScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        ScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        ScreenOrientation.SYSTEM -> ActivityInfo.SCREEN_ORIENTATION_USER
    }
    val fontDirectory: File get() = appContext.getExternalFilesDir("font") ?: File(appContext.filesDir, "font")
    fun selectedTypeface(): Typeface = if (uiFont.isEmpty()) Typeface.DEFAULT else
        runCatching { Typeface.createFromFile(File(fontDirectory, File(uiFont).name)) }.getOrDefault(Typeface.DEFAULT)

    fun localizedContext(context: Context): Context {
        val tag = language?.takeIf(String::isNotEmpty) ?: return context
        val configuration = Configuration(context.resources.configuration)
        configuration.uiMode = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()
        val existing = configuration.locales.toLanguageTags().split(',').filter { it != tag }
        configuration.setLocales(LocaleList.forLanguageTags((listOf(tag) + existing).joinToString(",")))
        return context.createConfigurationContext(configuration)
    }

    /** Portable settings snapshot for backup archives & WebDAV/cloud sync. */
    fun exportSettings(): JSONObject = SettingsMigration.exportPortableSettings(s)

    fun importSettings(json: JSONObject) = edit { cur -> SettingsMigration.importPortableSettings(json, cur) }

    /** Resolve the selected search provider and append a URL-encoded query exactly once. */
    fun effectiveSearchUrl(query: String? = null): String {
        val desktop = webFlags and WebFlags.DESKTOP_MODE != 0L
        val template = dev.ujhhgtg.via.search.BuiltinSearchProviders.resolveTemplate(searchProvider, desktop, searchUrl)
        if (query == null) return template
        if (query.isEmpty() || template.isEmpty()) return query
        val encoded = URLEncoder.encode(query.trim(), "UTF-8").replace("+", "%20")
        val index = listOf("%@", "%s", "%S").map(template::indexOf).firstOrNull { it >= 0 } ?: -1
        if (index == 0 && template.length == 2) return query
        return if (index >= 0) template.substring(0, index) + encoded + template.substring(index + 2) else template + encoded
    }

    private fun flag(value: Int, mask: Int, enabled: Boolean) = if (enabled) value or mask else value and mask.inv()
    private fun flag(value: Long, mask: Long, enabled: Boolean) = if (enabled) value or mask else value and mask.inv()
}

package dev.ujhhgtg.via.data.settings

import dev.ujhhgtg.via.home.HomeDesign
import kotlinx.serialization.Serializable

/**
 * Typed, versioned application settings persisted as JSON via Jetpack DataStore.
 */
@Serializable
data class AppSettings(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val webFlags: Long = 96495261L,
    val userAgentChoice: UserAgentId = UserAgentId.DEFAULT,
    val userAgent: String = "",
    val home: String = "about:home",
    val searchUrl: String = "https://www.google.com/search?q=",
    val language: String? = null,
    val textSize: Int = 100,
    val readerTextSize: Int = 17,
    val nightMode: NightMode = NightMode.SYSTEM_LIGHT,
    val nightFilter: Int = 77,
    val readerThemeColor: Int = 0,
    val bookmarkViewMode: BookmarkViewMode = BookmarkViewMode.COMPACT,
    val bookmarkOrder: BookmarkOrder = BookmarkOrder.OLDEST_FIRST,
    @Serializable(with = ClearDataCategorySetSerializer::class)
    val clearDataOnExit: Set<ClearDataCategory> = emptySet(),
    @Serializable(with = ClearDataCategorySetSerializer::class)
    val clearData: Set<ClearDataCategory> = ClearDataCategory.DEFAULT,
    val fullScreenMode: FullScreenMode = FullScreenMode.OFF,
    val screenOrientation: ScreenOrientation = ScreenOrientation.SYSTEM,
    val videoOrientation: VideoOrientation = VideoOrientation.AUTO,
    @Serializable(with = SearchSuggestionSourceSetSerializer::class)
    val searchSuggestions: Set<SearchSuggestionSource> = SearchSuggestionSource.DEFAULT,
    val restoreClosedTabs: RestoreTabsMode = RestoreTabsMode.NEVER,
    val tabShortcut: BrowserAction = BrowserAction.NEW_TAB,
    val homeShortcut: BrowserAction = BrowserAction.ADDRESS_INPUT,
    val backShortcut: BrowserAction = BrowserAction.SCROLL_TOP,
    val forwardShortcut: BrowserAction = BrowserAction.SCROLL_BOTTOM,
    val menuShortcut: BrowserAction = BrowserAction.RELOAD,
    val gestureToolbarLeft: BrowserAction = BrowserAction.PREVIOUS_TAB,
    val gestureToolbarRight: BrowserAction = BrowserAction.NEXT_TAB,
    val urlBoxMode: UrlBoxMode = UrlBoxMode.TITLE,
    val urlBarColor: Int = -1,
    val fabSize: Int = 80,
    @Serializable(with = NullableCloudServerRegionSerializer::class)
    val cloudServer: CloudServerRegion? = null,
    val syncingChoice: SyncProvider = SyncProvider.CLOUD,
    val changeLogCode: Int = 0,
    @Serializable(with = NullableToolbarLayoutModeSerializer::class)
    val appUi: ToolbarLayoutMode? = null,
    val appFlags: Int = 1250,
    val adBlockedTimes: Int = 0,
    val backgroundInfo: Int = 0,
    val cloudTag: Int = -1,
    val customInfo: Int = 0,
    val dataChecker: Int = 0,
    val desktopUserAgentChoice: UserAgentId = UserAgentId.DEFAULT,
    val favoritesInfo: Int = HomeDesign.DEFAULT_FAVORITE_BITS,
    val hardwareShortcut: Int = 0,
    @Serializable(with = SslWarningTypeSetSerializer::class)
    val ignoredSslWarning: Set<SslWarningType> = emptySet(),
    val labFlags: Int = 0,
    val logoChoice: HomeLogoStyle = HomeLogoStyle.DEFAULT,
    val logoInfo: Int = HomeDesign.DEFAULT_LOGO_BITS,
    val readAloudSpeedPercent: Int = 100,
    val searchProvider: SearchProviderId = SearchProviderId.DEFAULT,
    val searchInfo: Int = HomeDesign.DEFAULT_SEARCH_BITS,
    val version: Int = 0,
    val login: Boolean = false,
    val forceDarkPages: Boolean = true,
    val disableHomeBackgroundDimming: Boolean = false,
    val dynamicColor: Boolean = false,
    @Serializable(with = SearchProviderIdSetSerializer::class)
    val searchToolBarDisabled: Set<SearchProviderId> = emptySet(),
    @Serializable(with = SearchProviderIdListSerializer::class)
    val searchToolBarOrder: List<SearchProviderId> = emptyList(),
    @Serializable(with = SearchShortcutsMapSerializer::class)
    val searchShortcuts: Map<SearchProviderId, String> = emptyMap(),
    @Serializable(with = NullableBrowserMenuListSerializer::class)
    val displayedMenus: List<BrowserMenuItem>? = null,
    @Serializable(with = NullableBrowserMenuListSerializer::class)
    val hiddenMenus: List<BrowserMenuItem>? = null,
    @Serializable(with = NullableContextMenuSetSerializer::class)
    val hiddenContextMenus: Set<ContextMenuItem>? = null,
    val skin: String = "",
    val cssTheme: String? = null,
    val readerCustomCss: String? = null,
    val uiFont: String = "",
    val downloadDirectory: String = "Download",
    val videoPlayer: String? = null,
    val backgroundHome: String? = null,
    val downloadManager: String? = null,
    val duaString: String? = null,
    val homeTag: String? = null,
    val username: String = "",
    val passwordHash: String = "",
    val scriptUpdateInterval: Long = 0L,
    val scriptsLastUpdated: Long = 0L,
    val extensionsEnabled: Boolean = true,
    val extensionUpdateInterval: Long = 86_400_000L,
    val extensionsLastUpdated: Long = 0L,
    val filterSubscriptionUpdateInterval: Long = 0L,
    val filterSubscriptionLastUpdated: Long = 0L,
    val filterSubscriptionsInitialized: Boolean = false,
    val savedDataKiB: Long = 0L,
    val lastCleanTime: Long = 0L,
    val lastForegroundPaused: Long = 0L,
    val lastHandledExit: Long = 0L,
    val restorePromptPending: Boolean = false,
    val suppressDecodedUrlCopyHint: Boolean = false,
    @Serializable(with = VideoGestureSetSerializer::class)
    val videoGestures: Set<VideoGesture> = VideoGesture.ALL,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
    }
}

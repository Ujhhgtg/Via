package dev.ujhhgtg.via.ui.navigation

import dev.ujhhgtg.via.data.settings.BrowserAction
import dev.ujhhgtg.via.data.settings.SearchProviderId
import dev.ujhhgtg.via.data.settings.ShortcutSlot
import dev.ujhhgtg.via.data.settings.SitePolicyId
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

/** Typed targets identifying who receives saved output from [ViaRoute.TextEditor]. */
@Serializable
enum class TextEditorTarget {
    BROWSER_READER_CSS,
    READER_SETTINGS_CSS,
    HOME_LOGO_HTML,
    HOME_CUSTOM_CSS,
}

/**
 * Complete typed navigation graph for Via's single-Activity miuix-nav [NavDisplay].
 */
@Serializable
sealed interface ViaRoute : NavKey {
    // Entry / root routes
    @Serializable data class WebViewMissing(val code: Int) : ViaRoute
    @Serializable data object Browser : ViaRoute

    // Search / URL input routes (fade transition)
    @Serializable
    data class UrlInput(
        val title: String = "",
        val url: String = "",
        val keyword: String = "",
        val searchEngine: SearchProviderId? = null,
        val barAtTop: Boolean = true,
        val colored: Boolean = false,
        val backgroundColor: Int = 0,
        val rounded: Boolean = false,
        val incognito: Boolean = false,
        val tabId: Long = -1L,
    ) : ViaRoute

    // Records & Downloads
    @Serializable data class Records(val initialTab: Int = 0, val folder: String = "", val query: String = "") : ViaRoute
    @Serializable data object ClosedTabs : ViaRoute
    @Serializable
    data class BookmarkEditor(
        val bookmarkId: String = "",
        val defaultFolder: String = "",
        val title: String = "",
        val url: String = "",
        val favoriteEnabled: Boolean = false,
    ) : ViaRoute
    @Serializable
    data class BookmarkFolderEditor(
        val folderId: String? = null,
        val parentFolderId: String = "",
        val creationEnabled: Boolean = false,
        val resultToken: String? = null,
    ) : ViaRoute
    @Serializable data object Downloads : ViaRoute

    // Home customization
    @Serializable data object HomeCustomization : ViaRoute
    @Serializable data object FavoriteSort : ViaRoute

    // Tools
    @Serializable data class PdfViewer(val uriString: String, val title: String = "") : ViaRoute
    @Serializable data object QrScanner : ViaRoute

    // Settings root & sub-screens
    @Serializable data object Settings : ViaRoute
    @Serializable data object GeneralSettings : ViaRoute
    @Serializable data object PrivacySettings : ViaRoute
    @Serializable data object AdvancedSettings : ViaRoute
    @Serializable data object AboutSettings : ViaRoute
    @Serializable data object DebuggingInfo : ViaRoute
    @Serializable data object OpenSourceLicenses : ViaRoute
    @Serializable data object ToolbarSettings : ViaRoute
    @Serializable data object SearchToolbarSettings : ViaRoute
    @Serializable data object NightModeSettings : ViaRoute
    @Serializable data object UserAgentSettings : ViaRoute
    @Serializable data class UserAgentEditor(val editId: Int = 0) : ViaRoute
    @Serializable data object ReaderSettings : ViaRoute
    @Serializable data object WebTextSizeSettings : ViaRoute
    @Serializable data object BlockAdsSettings : ViaRoute
    @Serializable data object SslWarningsSettings : ViaRoute
    @Serializable data object CustomFilters : ViaRoute
    @Serializable data object FilterSubscriptions : ViaRoute
    @Serializable data class SubscriptionFilters(val filePath: String? = null, val title: String? = null) : ViaRoute
    @Serializable data object GesturesSettings : ViaRoute
    @Serializable data class GestureAction(val selectedAction: BrowserAction, val slot: ShortcutSlot) : ViaRoute
    @Serializable data object KeyboardShortcuts : ViaRoute
    @Serializable data object MenuCustomization : ViaRoute
    @Serializable data object ContextMenuSettings : ViaRoute
    @Serializable data object SearchSettings : ViaRoute
    @Serializable data object SearchProviders : ViaRoute
    @Serializable data class SearchProviderEditor(val editId: SearchProviderId? = null) : ViaRoute
    @Serializable data object FontSettings : ViaRoute
    @Serializable data object SkinSettings : ViaRoute
    @Serializable data object TabSettings : ViaRoute
    @Serializable data class ScriptSettings(val highlightId: Int = 0) : ViaRoute
    @Serializable data class ScriptDetails(val scriptId: Int = -1, val scriptKey: String? = null, val viewDependencies: Boolean = false) : ViaRoute
    @Serializable data class ScriptEditor(
        val scriptId: Int = -1,
        val initialUrl: String? = null,
    ) : ViaRoute
    @Serializable data class ScriptResourceViewer(val filePath: String) : ViaRoute
    @Serializable data object ExtensionSettings : ViaRoute
    @Serializable data class ExtensionDetails(val extensionId: String) : ViaRoute
    @Serializable data class TextEditor(
        val title: String,
        val initialText: String,
        val target: TextEditorTarget,
        val hint: String = "",
        val monospace: Boolean = false,
    ) : ViaRoute

    // Sites
    @Serializable data object GlobalSiteSettings : ViaRoute
    @Serializable data class SiteSettings(val domain: String? = null, val flags: Int = 0) : ViaRoute
    @Serializable data class SitePolicySettings(val policy: SitePolicyId) : ViaRoute
    @Serializable data object SiteUserAgentSettings : ViaRoute

    // Sync
    @Serializable data object SyncSettings : ViaRoute
}

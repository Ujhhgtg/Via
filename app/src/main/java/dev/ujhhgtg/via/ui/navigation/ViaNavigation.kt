package dev.ujhhgtg.via.ui.navigation

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.ujhhgtg.via.ui.screens.browser.BrowserOverlayState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.ujhhgtg.via.ui.components.LocalViaToast
import dev.ujhhgtg.via.ui.components.ViaDialogHost
import dev.ujhhgtg.via.ui.components.ViaDialogHostState
import dev.ujhhgtg.via.ui.components.ViaToastHost
import dev.ujhhgtg.via.ui.components.ViaToastState
import dev.ujhhgtg.via.ui.screens.WebViewMissingScreen
import dev.ujhhgtg.via.ui.screens.downloads.DownloadsScreen
import dev.ujhhgtg.via.ui.screens.home.FavoriteSortScreen
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.ui.screens.home.HomeCustomizationScreen
import dev.ujhhgtg.via.ui.screens.records.BookmarkEditorScreen
import dev.ujhhgtg.via.ui.screens.records.BookmarkFolderEditorScreen
import dev.ujhhgtg.via.ui.screens.records.ClosedTabsScreen
import dev.ujhhgtg.via.ui.screens.records.RecordsScreen
import dev.ujhhgtg.via.ui.screens.search.UrlInputScreen
import dev.ujhhgtg.via.ui.screens.settings.AboutSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.AdvancedSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.BlockAdsSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.ContextMenuSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.CustomFiltersScreen
import dev.ujhhgtg.via.ui.screens.settings.DebuggingInfoScreen
import dev.ujhhgtg.via.ui.screens.settings.ExtensionDetailsScreen
import dev.ujhhgtg.via.ui.screens.settings.ExtensionSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.FilterSubscriptionsScreen
import dev.ujhhgtg.via.ui.screens.settings.FontSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.GeneralSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.GestureActionScreen
import dev.ujhhgtg.via.ui.screens.settings.GesturesSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.GlobalSiteSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.KeyboardShortcutsScreen
import dev.ujhhgtg.via.ui.screens.settings.MenuCustomizationScreen
import dev.ujhhgtg.via.ui.screens.settings.NightModeSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.OpenSourceLicensesScreen
import dev.ujhhgtg.via.ui.screens.settings.PrivacySettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.ReaderSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.ScriptDetailsScreen
import dev.ujhhgtg.via.ui.screens.settings.ScriptEditorScreen
import dev.ujhhgtg.via.ui.screens.settings.ScriptResourceViewerScreen
import dev.ujhhgtg.via.ui.screens.settings.ScriptSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SearchProviderEditorScreen
import dev.ujhhgtg.via.ui.screens.settings.SearchProvidersScreen
import dev.ujhhgtg.via.ui.screens.settings.SearchSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SearchToolbarSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SitePolicySettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SiteSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SiteUserAgentSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SkinSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SslWarningsSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.SubscriptionFiltersScreen
import dev.ujhhgtg.via.ui.screens.settings.SyncSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.TabSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.TextEditorScreen
import dev.ujhhgtg.via.ui.screens.settings.ToolbarSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.UserAgentEditorScreen
import dev.ujhhgtg.via.ui.screens.settings.UserAgentSettingsScreen
import dev.ujhhgtg.via.ui.screens.settings.WebTextSizeSettingsScreen
import dev.ujhhgtg.via.ui.screens.tools.PdfViewerScreen
import dev.ujhhgtg.via.ui.screens.tools.QrScannerScreen
import dev.ujhhgtg.via.ui.screens.browser.BrowserController
import dev.ujhhgtg.via.ui.screens.browser.BrowserScreen
import dev.ujhhgtg.via.ui.theme.LocalViaThemeState
import dev.ujhhgtg.via.ui.theme.ViaTheme
import dev.ujhhgtg.via.ui.theme.ViaThemeState
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavEntryBuilder
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection

@Composable
internal fun ViaNavigation(
    navigator: Navigator,
    controller: BrowserController?,
    dialogs: ViaDialogHostState,
    toasts: ViaToastState,
    theme: ViaThemeState,
) {
    val results = remember { NavResultStore() }
    // Both URL editors are transparent overlays. Keep the page rendering while
    // the keyboard resizes the viewport underneath the address bar.
    val browserVisible = when (navigator.current()) {
        ViaRoute.Browser, is ViaRoute.UrlInput -> true
        else -> false
    }
    LaunchedEffect(controller, browserVisible) {
        controller?.onRouteVisibilityChanged(browserVisible)
    }
    CompositionLocalProvider(
        LocalNavigator provides navigator,
        LocalViaBrowserBridge provides (controller ?: NoOpViaBrowserBridge),
        LocalNavResultStore provides results,
        LocalViaToast provides toasts,
        LocalViaThemeState provides theme,
    ) {
        ViaTheme(theme.isDark, theme.fontFamily, theme.dynamicColor, theme.themeVersion) {
            Box(Modifier.fillMaxSize()) {
                val swipe = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
                    NavSwipeDirection.RightToLeft
                } else NavSwipeDirection.LeftToRight
                if (navigator.backStack.firstOrNull() != ViaRoute.Browser || controller != null) {
                    NavDisplay(
                        backStack = navigator.backStack,
                        onBack = navigator::pop,
                        transition = ViaSlideNavTransition,
                        effects = rememberViaNavEffects(),
                    ) {
                        viaEntries(controller, results, swipe, navigator::pop)
                    }
                }
                ViaDialogHost(dialogs)
                val findBarHeightPx = with(LocalDensity.current) { 48.dp.roundToPx() }
                ViaToastHost(
                    state = toasts,
                    expectingIme = {
                        val current = navigator.current()
                        current is ViaRoute.UrlInput || (
                            current == ViaRoute.Browser && controller != null &&
                                controller.activeOverlay is BrowserOverlayState.FindInPage &&
                                (controller.geometry.mode == ToolbarLayoutMode.SIMPLE_BOTTOM || controller.geometry.mode == ToolbarLayoutMode.TWO_ROW_BOTTOM)
                            )
                    },
                    bottomChromePx = { navBottom ->
                        val ctrl = controller
                        val current = navigator.current()
                        if ((current == ViaRoute.Browser || current is ViaRoute.UrlInput) &&
                            ctrl != null && ctrl.fullscreenVideoView == null && !ctrl.inPipMode
                        ) {
                            val strip = if (ctrl.showSearchStrip) {
                                ctrl.searchStripHeightPx + maxOf(0, maxOf(ctrl.bottomInsetPadding.bottom, navBottom) - ctrl.visibleBottomHeightPx)
                            } else 0
                            ctrl.steadyBottomToolbarHeightPx(navBottom) + strip
                        } else {
                            0
                        }
                    },
                    extraImeBarPx = {
                        val ctrl = controller
                        if (navigator.current() == ViaRoute.Browser && ctrl != null &&
                            ctrl.activeOverlay is BrowserOverlayState.FindInPage &&
                            (ctrl.geometry.mode == ToolbarLayoutMode.SIMPLE_BOTTOM || ctrl.geometry.mode == ToolbarLayoutMode.TWO_ROW_BOTTOM)
                        ) {
                            findBarHeightPx
                        } else {
                            0
                        }
                    },
                )
            }
        }
    }
}

internal val predictiveBackSupported = Build.VERSION.SDK_INT >= 35 &&
    listOf(Build.BRAND, Build.MANUFACTURER).none { it.equals("HONOR", true) || it.equals("HUAWEI", true) }

// miuix-nav registers system back separately from its touch swipe. Install the
// discrete fallback before each screen so a screen's own edit/back handler wins.
private inline fun <reified T : ViaRoute> NavEntryBuilder.page(
    swipeDismiss: NavSwipeDirection? = null,
    crossinline content: @Composable (T) -> Unit,
) {
    entry<T>(swipeDismiss = swipeDismiss) { route ->
        val navigator = LocalNavigator.current
        val predictive = predictiveBackSupported && LocalViaThemeState.current?.disablePredictiveBack != true
        BackHandler(enabled = !predictive && navigator.current() == route) { navigator.pop() }
        content(route)
    }
}

private fun NavEntryBuilder.viaEntries(
    controller: BrowserController?,
    results: NavResultStore,
    swipe: NavSwipeDirection,
    back: () -> Unit,
) {
    entry<ViaRoute.WebViewMissing> { route ->
        WebViewMissingScreen(route.code)
    }
    entry<ViaRoute.Browser> {
        controller?.let { BrowserScreen(it) }
    }
    entry<ViaRoute.UrlInput>(transition = ViaFadeNavTransition) { route ->
        UrlInputScreen(
            route = route,
            onSubmit = { controller?.handleUrlInput(it) },
            onBack = back,
        )
    }
    page<ViaRoute.Records>(swipeDismiss = swipe) { route ->
        RecordsScreen(route.initialTab, route.folder, route.query, back)
    }
    page<ViaRoute.ClosedTabs>(swipeDismiss = swipe) {
        ClosedTabsScreen(back)
    }
    page<ViaRoute.BookmarkEditor>(swipeDismiss = swipe) { route ->
        BookmarkEditorScreen(route.bookmarkId, route.defaultFolder, route.title, route.url, route.favoriteEnabled, back)
    }
    page<ViaRoute.BookmarkFolderEditor>(swipeDismiss = swipe) { route ->
        BookmarkFolderEditorScreen(
            folderId = route.folderId,
            parentFolderId = route.parentFolderId,
            creationEnabled = route.creationEnabled,
            onSaved = route.resultToken?.let { token ->
                { createdId -> results.send(NavResultKey.BookmarkFolderCreated(token), createdId) }
            },
            onBack = back,
        )
    }
    page<ViaRoute.Downloads>(swipeDismiss = swipe) {
        DownloadsScreen(back)
    }
    page<ViaRoute.HomeCustomization>(swipeDismiss = swipe) {
        HomeCustomizationScreen(back)
    }
    page<ViaRoute.FavoriteSort>(swipeDismiss = swipe) {
        FavoriteSortScreen(back)
    }
    page<ViaRoute.PdfViewer>(swipeDismiss = swipe) { route ->
        PdfViewerScreen(route.uriString, route.title, back)
    }
    page<ViaRoute.QrScanner>(swipeDismiss = swipe) {
        QrScannerScreen(
            onScanned = { controller?.handleQrScanResult(it) },
            onBack = back,
        )
    }
    page<ViaRoute.Settings>(swipeDismiss = swipe) {
        SettingsScreen(back)
    }
    page<ViaRoute.GeneralSettings>(swipeDismiss = swipe) {
        GeneralSettingsScreen(back)
    }
    page<ViaRoute.PrivacySettings>(swipeDismiss = swipe) {
        PrivacySettingsScreen(back)
    }
    page<ViaRoute.AdvancedSettings>(swipeDismiss = swipe) {
        AdvancedSettingsScreen(back)
    }
    page<ViaRoute.AboutSettings>(swipeDismiss = swipe) {
        AboutSettingsScreen(back)
    }
    page<ViaRoute.DebuggingInfo>(swipeDismiss = swipe) {
        DebuggingInfoScreen(back)
    }
    page<ViaRoute.OpenSourceLicenses>(swipeDismiss = swipe) {
        OpenSourceLicensesScreen(back)
    }
    page<ViaRoute.ToolbarSettings>(swipeDismiss = swipe) {
        ToolbarSettingsScreen(back)
    }
    page<ViaRoute.SearchToolbarSettings>(swipeDismiss = swipe) {
        SearchToolbarSettingsScreen(back)
    }
    page<ViaRoute.NightModeSettings>(swipeDismiss = swipe) {
        NightModeSettingsScreen(back)
    }
    page<ViaRoute.UserAgentSettings>(swipeDismiss = swipe) {
        UserAgentSettingsScreen(back)
    }
    page<ViaRoute.UserAgentEditor> { route ->
        UserAgentEditorScreen(route.editId, back)
    }
    page<ViaRoute.ReaderSettings>(swipeDismiss = swipe) {
        ReaderSettingsScreen(back)
    }
    page<ViaRoute.WebTextSizeSettings>(swipeDismiss = swipe) {
        WebTextSizeSettingsScreen(back)
    }
    page<ViaRoute.BlockAdsSettings>(swipeDismiss = swipe) {
        BlockAdsSettingsScreen(back)
    }
    page<ViaRoute.SslWarningsSettings>(swipeDismiss = swipe) {
        SslWarningsSettingsScreen(back)
    }
    page<ViaRoute.CustomFilters> {
        CustomFiltersScreen(back)
    }
    page<ViaRoute.FilterSubscriptions>(swipeDismiss = swipe) {
        FilterSubscriptionsScreen(back)
    }
    page<ViaRoute.SubscriptionFilters>(swipeDismiss = swipe) { route ->
        SubscriptionFiltersScreen(route.filePath, route.title, back)
    }
    page<ViaRoute.GesturesSettings>(swipeDismiss = swipe) {
        GesturesSettingsScreen(back)
    }
    page<ViaRoute.GestureAction>(swipeDismiss = swipe) { route ->
        GestureActionScreen(route.selectedAction, route.slot, back)
    }
    page<ViaRoute.KeyboardShortcuts>(swipeDismiss = swipe) {
        KeyboardShortcutsScreen(back)
    }
    page<ViaRoute.MenuCustomization>(swipeDismiss = swipe) {
        MenuCustomizationScreen(back)
    }
    page<ViaRoute.ContextMenuSettings>(swipeDismiss = swipe) {
        ContextMenuSettingsScreen(back)
    }
    page<ViaRoute.SearchSettings>(swipeDismiss = swipe) {
        SearchSettingsScreen(back)
    }
    page<ViaRoute.SearchProviders>(swipeDismiss = swipe) {
        SearchProvidersScreen(back)
    }
    page<ViaRoute.SearchProviderEditor> { route ->
        SearchProviderEditorScreen(route.editId, back)
    }
    page<ViaRoute.FontSettings>(swipeDismiss = swipe) {
        FontSettingsScreen(back)
    }
    page<ViaRoute.SkinSettings>(swipeDismiss = swipe) {
        SkinSettingsScreen(back)
    }
    page<ViaRoute.TabSettings>(swipeDismiss = swipe) {
        TabSettingsScreen(back)
    }
    page<ViaRoute.ScriptSettings>(swipeDismiss = swipe) { route ->
        ScriptSettingsScreen(route.highlightId, back)
    }
    page<ViaRoute.ScriptDetails>(swipeDismiss = swipe) { route ->
        ScriptDetailsScreen(route.scriptId, route.scriptKey, route.viewDependencies, back)
    }
    page<ViaRoute.ScriptEditor> { route ->
        ScriptEditorScreen(route.scriptId, route.initialUrl, back)
    }
    page<ViaRoute.ScriptResourceViewer>(swipeDismiss = swipe) { route ->
        ScriptResourceViewerScreen(route.filePath, back)
    }
    page<ViaRoute.ExtensionSettings>(swipeDismiss = swipe) {
        ExtensionSettingsScreen(back)
    }
    page<ViaRoute.ExtensionDetails>(swipeDismiss = swipe) { route ->
        ExtensionDetailsScreen(route.extensionId, back)
    }
    page<ViaRoute.TextEditor> { route ->
        TextEditorScreen(
            title = route.title,
            initialText = route.initialText,
            hint = route.hint,
            monospace = route.monospace,
            onSave = { text ->
                if (route.target == TextEditorTarget.BROWSER_READER_CSS) {
                    controller?.handleReaderCssResult(text)
                } else {
                    results.send(NavResultKey.TextEdited(route.target), text)
                }
            },
            onBack = back,
        )
    }
    page<ViaRoute.GlobalSiteSettings>(swipeDismiss = swipe) {
        GlobalSiteSettingsScreen(back)
    }
    page<ViaRoute.SiteSettings>(swipeDismiss = swipe) { route ->
        SiteSettingsScreen(route.domain, route.flags, back)
    }
    page<ViaRoute.SitePolicySettings>(swipeDismiss = swipe) { route ->
        SitePolicySettingsScreen(route.policy, back)
    }
    page<ViaRoute.SiteUserAgentSettings>(swipeDismiss = swipe) {
        SiteUserAgentSettingsScreen(back)
    }
    page<ViaRoute.SyncSettings>(swipeDismiss = swipe) {
        SyncSettingsScreen(back)
    }
}

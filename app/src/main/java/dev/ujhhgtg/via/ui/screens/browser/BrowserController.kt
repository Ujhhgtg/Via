package dev.ujhhgtg.via.ui.screens.browser

import androidx.compose.ui.unit.IntOffset

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.MailTo
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.text.TextUtils
import android.util.Base64
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import android.widget.FrameLayout
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.Insets
import androidx.core.net.toUri
import androidx.core.view.DisplayCutoutCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.Shell
import dev.ujhhgtg.via.browser.AddressTitleFormatter
import dev.ujhhgtg.via.browser.BrowserDataCleaner
import dev.ujhhgtg.via.browser.BrowserInstanceState
import dev.ujhhgtg.via.browser.BrowserIntentRouter
import dev.ujhhgtg.via.browser.BrowserPrivacyPolicy
import dev.ujhhgtg.via.browser.BrowserTab
import dev.ujhhgtg.via.browser.DesktopUrlAdapter
import dev.ujhhgtg.via.browser.DocumentPolicy
import dev.ujhhgtg.via.browser.HistoryDocument
import dev.ujhhgtg.via.browser.InternalDocuments
import dev.ujhhgtg.via.browser.PageColorCache
import dev.ujhhgtg.via.browser.PageColorSampler
import dev.ujhhgtg.via.browser.PageTranslation
import dev.ujhhgtg.via.browser.ResourceDocument
import dev.ujhhgtg.via.browser.ResourceDocumentAction
import dev.ujhhgtg.via.browser.ResourceDocumentActions
import dev.ujhhgtg.via.browser.ResourceImageActions
import dev.ujhhgtg.via.browser.SessionState
import dev.ujhhgtg.via.browser.SslErrorDialogs
import dev.ujhhgtg.via.browser.TabController
import dev.ujhhgtg.via.browser.UpdateRelaunchRecovery
import dev.ujhhgtg.via.browser.UrlClipboard
import dev.ujhhgtg.via.browser.UrlParser
import dev.ujhhgtg.via.browser.UrlResolver
import dev.ujhhgtg.via.browser.filter.FilterStore
import dev.ujhhgtg.via.browser.filter.FilterSubscriptionUpdater
import dev.ujhhgtg.via.browser.script.LegacyAddon
import dev.ujhhgtg.via.browser.script.ScriptInstaller
import dev.ujhhgtg.via.browser.script.ScriptManager
import dev.ujhhgtg.via.browser.script.ScriptStore
import dev.ujhhgtg.via.common.GeneratedDocumentState
import dev.ujhhgtg.via.common.LocalNetworkAccess
import dev.ujhhgtg.via.common.ViaIntents
import dev.ujhhgtg.via.common.applicationIoScope
import dev.ujhhgtg.via.common.basicAuthorization
import dev.ujhhgtg.via.common.httpClient
import dev.ujhhgtg.via.common.launchIo
import dev.ujhhgtg.via.data.BookmarkItem
import dev.ujhhgtg.via.data.BookmarkRepository
import dev.ujhhgtg.via.data.BrowserDatabase
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.Favorite
import dev.ujhhgtg.via.data.FavoritesRepository
import dev.ujhhgtg.via.data.HistoryRepository
import dev.ujhhgtg.via.data.SessionRepository
import dev.ujhhgtg.via.data.SessionTab
import dev.ujhhgtg.via.data.SettingsData
import dev.ujhhgtg.via.data.SettingsDataRepository
import dev.ujhhgtg.via.data.SiteConfiguration
import dev.ujhhgtg.via.data.SiteConfigurationRepository
import dev.ujhhgtg.via.data.settings.ClearDataCategory
import dev.ujhhgtg.via.data.settings.FullScreenMode
import dev.ujhhgtg.via.data.settings.RestoreTabsMode
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.data.settings.VideoOrientation
import dev.ujhhgtg.via.downloads.BlobDownloadTransfer
import dev.ujhhgtg.via.downloads.DownloadCoordinator
import dev.ujhhgtg.via.downloads.DownloadDestinationController
import dev.ujhhgtg.via.downloads.DownloadFeedback
import dev.ujhhgtg.via.downloads.DownloadFiles
import dev.ujhhgtg.via.downloads.DownloadRequest
import dev.ujhhgtg.via.downloads.DownloadService
import dev.ujhhgtg.via.downloads.DownloadStreamRegistry
import dev.ujhhgtg.via.engine.ContextMenuHandler
import dev.ujhhgtg.via.engine.ContextTarget
import dev.ujhhgtg.via.engine.EnginePage
import dev.ujhhgtg.via.engine.Engines
import dev.ujhhgtg.via.engine.ExtensionDownload
import dev.ujhhgtg.via.engine.FileChooserRequest
import dev.ujhhgtg.via.engine.FormResubmissionRequest
import dev.ujhhgtg.via.engine.FullscreenRequest
import dev.ujhhgtg.via.engine.HttpAuthRequest
import dev.ujhhgtg.via.engine.LoadError
import dev.ujhhgtg.via.engine.LocationRequest
import dev.ujhhgtg.via.engine.MediaPermissionRequest
import dev.ujhhgtg.via.engine.PopupRequest
import dev.ujhhgtg.via.engine.SelectionAction
import dev.ujhhgtg.via.engine.SslErrorRequest
import dev.ujhhgtg.via.extensions.ExtensionFiles
import dev.ujhhgtg.via.extensions.ExtensionHost
import dev.ujhhgtg.via.extensions.ExtensionUpdater
import dev.ujhhgtg.via.home.HomeIcons
import dev.ujhhgtg.via.home.TouchIconStore
import dev.ujhhgtg.via.platform.CustomTabToolbar
import dev.ujhhgtg.via.reader.PageSecurityDialogs
import dev.ujhhgtg.via.reader.ReadAloudController
import dev.ujhhgtg.via.reader.ReadAloudTask
import dev.ujhhgtg.via.reader.ReaderMode
import dev.ujhhgtg.via.reader.ReaderShowOutcome
import dev.ujhhgtg.via.reader.ReaderState
import dev.ujhhgtg.via.search.SearchProvider
import dev.ujhhgtg.via.search.SearchProviders
import dev.ujhhgtg.via.search.SearchTab
import dev.ujhhgtg.via.search.SuggestionRepository
import dev.ujhhgtg.via.search.UrlInputText
import dev.ujhhgtg.via.settings.ExternalDownloadManagers
import dev.ujhhgtg.via.settings.TextZoomDialogs
import dev.ujhhgtg.via.skins.SkinResources
import dev.ujhhgtg.via.sync.WebDavSyncRuntime
import dev.ujhhgtg.via.tools.AdMarker
import dev.ujhhgtg.via.tools.AddToHomeScreen
import dev.ujhhgtg.via.tools.BrowserPrinting
import dev.ujhhgtg.via.tools.GameModeController
import dev.ujhhgtg.via.tools.PictureMode
import dev.ujhhgtg.via.tools.QrBitmaps
import dev.ujhhgtg.via.tools.QrCodeDialog
import dev.ujhhgtg.via.tools.QrResults
import dev.ujhhgtg.via.tools.SavedPageTools
import dev.ujhhgtg.via.tools.ScreenOrientationMenu
import dev.ujhhgtg.via.ui.BrowserBackgrounds
import dev.ujhhgtg.via.ui.BrowserInsetsPolicy
import dev.ujhhgtg.via.ui.BrowserLayoutPolicy
import dev.ujhhgtg.via.data.settings.AppFlags
import dev.ujhhgtg.via.data.settings.BrowserAction
import dev.ujhhgtg.via.data.settings.BrowserMenuItem
import dev.ujhhgtg.via.data.settings.ContextMenuItem
import dev.ujhhgtg.via.data.settings.SearchProviderId
import dev.ujhhgtg.via.data.settings.SearchSuggestionSource
import dev.ujhhgtg.via.data.settings.ShortcutSlot
import dev.ujhhgtg.via.data.settings.SiteChangeFlags
import dev.ujhhgtg.via.data.settings.SiteFlags
import dev.ujhhgtg.via.data.settings.SitePermissionMode
import dev.ujhhgtg.via.data.settings.VideoGesture
import dev.ujhhgtg.via.data.settings.WebFlags
import dev.ujhhgtg.via.ui.BrowserMenuChoices
import dev.ujhhgtg.via.ui.HomeDocument
import dev.ujhhgtg.via.ui.SearchStrip
import dev.ujhhgtg.via.ui.ToolbarColorController
import dev.ujhhgtg.via.ui.ViaToast
import dev.ujhhgtg.via.ui.WebsitePermissions
import dev.ujhhgtg.via.ui.WindowBackgroundDrawable
import dev.ujhhgtg.via.ui.behavior.BehaviorPreferences
import dev.ujhhgtg.via.ui.behavior.BrowserActions
import dev.ujhhgtg.via.ui.behavior.PageGestureController
import dev.ujhhgtg.via.ui.components.ViaDialogItem
import dev.ujhhgtg.via.ui.components.setWindowFullscreen
import dev.ujhhgtg.via.ui.screens.search.UrlInputResult
import dev.ujhhgtg.via.ui.navigation.Navigator
import dev.ujhhgtg.via.ui.navigation.TextEditorTarget
import dev.ujhhgtg.via.ui.navigation.ViaBrowserBridge
import dev.ujhhgtg.via.ui.navigation.ViaRoute
import dev.ujhhgtg.via.ui.screens.reader.PageToolsAction
import dev.ujhhgtg.via.ui.screens.reader.PageToolsFlags
import dev.ujhhgtg.via.ui.screens.reader.ReaderPageTools
import androidx.compose.ui.graphics.toArgb
import dev.ujhhgtg.via.ui.dialog.ViaDialog
import dev.ujhhgtg.via.ui.theme.viaColors
import dev.ujhhgtg.via.video.FullscreenVideoActions
import dev.ujhhgtg.via.video.FullscreenVideoController
import dev.ujhhgtg.via.video.VideoPictureInPicture
import dev.ujhhgtg.via.video.VideoScripts
import dev.ujhhgtg.via.video.VideoWindowPolicy
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.net.URLDecoder
import java.util.Locale
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val SELECTION_SEARCH = 1
private const val SELECTION_FIND = 2
private enum class InternalPageType {
    EXTERNAL,
    EMPTY,
    HOMEPAGE,
    BOOKMARKS,
    HISTORY,
    ABOUT,
    CATALOG,
    LOG,
    SAVED_PAGES,
    RESOURCES,
    FOLDER,
    BLANK,
    IMAGES;

    val isInternalDocument: Boolean get() = this != EXTERNAL && this != EMPTY
}

private enum class InternalElementAction {
    EDIT_BOOKMARK,
    ADD_BOOKMARK_TO_HOME,
    DELETE_BOOKMARK,
    EDIT_BOOKMARK_FOLDER,
    DELETE_BOOKMARK_FOLDER,
    EDIT_FAVORITE,
    DELETE_FAVORITE,
    SORT_FAVORITES,
    DELETE_HISTORY_ITEM,
    CLEAR_HISTORY,
    DELETE_SAVED_PAGE,
    MORE_OPTIONS,
    CUSTOMIZE_MENU,
}

private sealed interface ElementMenuAction {
    data class Customizable(val item: ContextMenuItem) : ElementMenuAction
    data class Resource(val action: ResourceDocumentAction) : ElementMenuAction
    data class Internal(val action: InternalElementAction) : ElementMenuAction
}

private object BridgeCommand {
    const val SHOW_BOOKMARKS = 257
    const val SHOW_ADDRESS_INPUT = 514
    const val PRINT = 516
    const val AD_MARKER = 517
}

private object BridgeMessageAction {
    const val DOCUMENT_PHASE = 101
    const val DOWNLOAD_NAME = 104
    const val NAVIGATE = 105
}

private const val TABS_STATE = "browser_tabs"
private const val TABS_STATE_FILE = "browser_tabs_file"
private const val TABS_STATE_VERSION = "browser_tabs_version"

/**
 * Pure Compose browser overlay state (at most one modal/anchored browser sheet open at a time).
 */
sealed interface BrowserOverlayState {
    data object None : BrowserOverlayState
    data class Menu(val url: String, val runtimeState: BrowserMenuRuntimeState) : BrowserOverlayState
    data object TabSheet : BrowserOverlayState
    data object FreeCopy : BrowserOverlayState
    data class FindInPage(
        val initialText: String?,
        val activeMatch: Int = -1,
        val totalMatches: Int = 0,
        val nonce: Int = 0,
    ) : BrowserOverlayState
    data class ReaderTools(
        val pageUrl: String,
        val pageTitle: String,
        val flags: Int,
        val readerState: ReaderState,
        val homepage: Boolean,
    ) : BrowserOverlayState
    data class TextTranslation(val initialText: String?, val nonce: Int = 0) : BrowserOverlayState
}

data class BookmarkEditRequest(
    val bookmarkId: String?,
    val initialUrl: String,
    val initialTitle: String,
    val reloadInternalOnSave: Boolean,
)

data class FavoriteEditorRequest(
    val url: String,
    val title: String,
)

data class PageScriptsRequest(
    val url: String,
    val menusJson: String,
)

/**
 * Activity-scoped browser coordinator for the Compose navigation graph.
 * Owns [TabController], the single persistent WebView/GeckoView [FrameLayout] host, [BrowserInsetsPolicy],
 * [ToolbarColorController], overlays, dialogs, intents, gestures, permissions, and session persistence.
 */
@Stable
class BrowserController(
    val activity: Shell,
    val customMode: Boolean,
) : ViaBrowserBridge {

    private val mainHandler = Handler(Looper.getMainLooper())
    val preferences = BrowserPreferences(activity)
    private val behavior = BehaviorPreferences(preferences)
    private val database = BrowserDatabase.shared(activity)
    private val bookmarks = BookmarkRepository(database)
    private val history = HistoryRepository(database)
    private val favorites = FavoritesRepository(database)
    private val sessions = SessionRepository(database)
    private val siteConfigurations = SiteConfigurationRepository(database)
    private val privacyPolicy = BrowserPrivacyPolicy(preferences, siteConfigurations::get)
    private val downloader = DownloadCoordinator.get(activity)
    private val worker = Executors.newSingleThreadExecutor()
    /** Dedicated serial executor for session tab state files & SQLite `tabs` table writes. */
    private val sessionWorker = Executors.newSingleThreadExecutor()

    private var navigator: Navigator? = null
    private var onNightThemeToggled: ((Boolean) -> Unit)? = null
    private var onThemeRefresh: (() -> Unit)? = null
    private var isBrowserRouteTop: () -> Boolean = { true }

    private var initialized = false
    private var destroyed = false
    private var activityResumed = false
    private var awaitingRestorePrompt = false
    private var restoreToastVisible = false
    private var pendingRestoreTabs: List<SessionTab> = emptyList()
    private var handlingColdStartIncoming = false
    private var appliedLanguage = preferences.language

    // --- Engine & inset containers (single persistent AndroidView host) ---
    private val viewportContainer = WebViewportContainer(activity)
    val webInsetsContainer: FrameLayout get() = viewportContainer
    val webHostContainer = FrameLayout(activity)
    private val engineInsets = BrowserInsetsPolicy.EngineInsets.forEngine(
        Engines.backend.id,
        Engines.backend.engineMajorVersion,
    )

    // --- Reactive Compose UI state ---
    var tabsSnapshot by mutableStateOf<List<TabSnapshot>>(emptyList())
        private set
    var selectedTabId by mutableStateOf<Long?>(null)
        private set
    var tabCount by mutableIntStateOf(0)
        private set
    var tabBounceTrigger by mutableIntStateOf(0)
        private set
    var swipeTabPosition by mutableIntStateOf(-1)
        private set

    var addressTitle by mutableStateOf("")
        private set
    var currentUrl by mutableStateOf("")
        private set
    var siteInfoIconRes by mutableIntStateOf(R.drawable.search)
        private set
    var siteInfoSkinKey by mutableStateOf("ic_search")
        private set
    var isPageLoading by mutableStateOf(false)
        private set
    var isCurrentHome by mutableStateOf(true)
        private set
    var pageProgress by mutableIntStateOf(120)
        private set
    var showSniffer by mutableStateOf(false)
        private set
    var isPrivate by mutableStateOf(false)
        private set

    // Layout & auto-hide state (lockstep with BrowserInsetsPolicy)
    var geometry by mutableStateOf(
        BrowserLayoutPolicy.Geometry(ToolbarLayoutMode.TRADITIONAL, false, dp(48), dp(48)),
    )
        private set
    var usesOverlayViewport by mutableStateOf(false)
        private set
    var toolbarsShown by mutableStateOf(true)
        private set
    var toolbarProgress by mutableFloatStateOf(1f)
        private set
    var keyboardVisible by mutableStateOf(false)
        private set
    var appFullscreen by mutableStateOf(false)
        private set
    var inPipMode by mutableStateOf(false)
        private set

    // Computed inset plan state
    var topInsetPadding by mutableStateOf(BrowserInsetsPolicy.EdgeInsets.ZERO)
        private set
    var bottomInsetPadding by mutableStateOf(BrowserInsetsPolicy.EdgeInsets.ZERO)
        private set
    var contentInsetPadding by mutableStateOf(BrowserInsetsPolicy.EdgeInsets.ZERO)
        private set
    var minContentTop by mutableIntStateOf(0)
        private set
    var minContentBottom by mutableIntStateOf(0)
        private set

    // Adaptive toolbar colors & background
    var toolbarBgColor by mutableIntStateOf(0)
        private set
    var iconColor by mutableIntStateOf(Color.DKGRAY)
        private set
    var textColor by mutableIntStateOf(Color.BLACK)
        private set
    var webFilterColor by mutableIntStateOf(0)
        private set
    var lightSystemBars by mutableStateOf(true)
        private set
    var nativeBackgroundDrawable by mutableStateOf<WindowBackgroundDrawable?>(null)
        private set
    var backgroundVersion by mutableIntStateOf(0)
        private set
    var nightTransitionAlpha by mutableFloatStateOf(1f)
        private set

    // Search engine quick-switch strip
    var searchStripProviders by mutableStateOf<List<SearchProvider>>(emptyList())
        private set
    var searchStripMatchedIndex by mutableIntStateOf(-1)
        private set
    val showSearchStrip: Boolean
        get() = !appFullscreen && !inPipMode && searchStripProviders.size > 1 && searchStripMatchedIndex >= 0

    // Edge gesture preview arrow
    var edgeGestureDirection by mutableIntStateOf(0)
        private set
    var edgeGestureTranslationX by mutableFloatStateOf(0f)
        private set
    var edgeGestureAlpha by mutableFloatStateOf(0f)
        private set

    // Floating controls & overlays
    var readAloudVisible by mutableStateOf(false)
        private set
    var readAloudPlaying by mutableStateOf(false)
        private set
    var showReadAloudDialog by mutableStateOf(false)
        private set

    var activeOverlay by mutableStateOf<BrowserOverlayState>(BrowserOverlayState.None)
        private set
    var adMarkerVisible by mutableStateOf(false)
        private set
    var adMarkerSelection by mutableStateOf("")
        private set

    // Browser-hosted dialogs
    var showCompactBookmarks by mutableStateOf(false)
        private set
    var bookmarkEditRequest by mutableStateOf<BookmarkEditRequest?>(null)
        private set
    var favoriteEditorRequest by mutableStateOf<FavoriteEditorRequest?>(null)
        private set
    var pageScriptsRequest by mutableStateOf<PageScriptsRequest?>(null)
        private set
    var httpAuthRequest by mutableStateOf<HttpAuthRequest?>(null)
        private set

    // Fullscreen web / video state
    var fullscreenVideoView by mutableStateOf<View?>(null)
        private set
    var fullscreenIsVideo by mutableStateOf(false)
        private set
    var fullscreenVideoIsLandscape by mutableStateOf(true)
        private set
    var fullscreenVideoTitle by mutableStateOf<String?>(null)
        private set
    var fullscreenVideoActions by mutableStateOf<FullscreenVideoActions?>(null)
        private set
    var fullscreenVideoGestures by mutableStateOf<Set<VideoGesture>>(emptySet())
        private set
    var fullscreenVideoSystemOrientation by mutableIntStateOf(0)
        private set

    // Internal controllers
    private lateinit var tabs: TabController
    private lateinit var toolbarColors: ToolbarColorController
    private lateinit var pageColors: PageColorSampler
    lateinit var adMarker: AdMarker
        private set
    private lateinit var gameMode: GameModeController
    private var extensionHost: ExtensionHost? = null
    private var downloadFeedback: DownloadFeedback? = null
    private lateinit var downloadDestinations: DownloadDestinationController
    private var readAloudController: ReadAloudController? = null
    private var readAloudTaskId: String? = null
    private val readAloudListener: (ReadAloudTask?) -> Unit = { task -> updateReadAloudState(task) }

    private var networkMonitor: ConnectivityManager? = null
    private var networkAllowsImages = false
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = onBrowserNetworkChanged()
        override fun onLost(network: Network) = onBrowserNetworkChanged()
    }

    private val resourceDocumentActions by lazy { ResourceDocumentActions(activity, preferences) }
    private val resourceImageActions by lazy {
        ResourceImageActions(activity, worker) { uri -> decodeImageQrCode(uri.toString()) }
    }
    private val pendingDownloadNames = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Long>>()

    private fun rememberDownloadName(url: String, name: String) {
        val now = SystemClock.elapsedRealtime()
        pendingDownloadNames.entries.removeIf { it.value.second < now }
        pendingDownloadNames[url] = name to (now + 60_000L)
    }

    private fun findDownloadName(url: String): String? {
        val entry = pendingDownloadNames[url] ?: return null
        if (entry.second < SystemClock.elapsedRealtime()) {
            pendingDownloadNames.remove(url, entry)
            return null
        }
        return entry.first
    }

    private val blobDownloadTransfer by lazy {
        BlobDownloadTransfer(
            context = activity.applicationContext,
            onComplete = { req, streamId, size, mime ->
                if (!destroyed) {
                    val filename = findDownloadName(req.url)
                    val disposition = filename?.let { "attachment; filename*=UTF-8''${Uri.encode(it)}" } ?: req.contentDisposition
                    requestDownload(
                        referrer = req.referrer,
                        url = req.url,
                        userAgent = req.userAgent,
                        disposition = disposition,
                        mime = mime,
                        size = size,
                        streamId = streamId,
                        fileName = filename ?: req.fileName,
                    )
                } else {
                    DownloadStreamRegistry.close(streamId)
                }
            },
            onFailure = { _, message ->
                if (!destroyed) toast(message)
            },
        )
    }
    private val pageTopSafeArea = WeakHashMap<EnginePage, Boolean>()
    private val topSafeAreaDetectorTemplate: String by lazy {
        activity.assets.open("browser/injection/safe-area-detect.js").bufferedReader().use { it.readText() }
    }
    private val screenOrientationTemplate: String by lazy {
        activity.assets.open("browser/injection/screen-orientation.js").bufferedReader().use { it.readText() }
    }
    private val freeCopyTemplate by lazy {
        activity.assets.open("tools/free-select.js").bufferedReader().use { it.readText() }
    }

    private var customCallback: FullscreenRequest? = null
    private var videoShownAt = 0L
    private var rapidVideoHideCount = 0
    private var originalOrientation = 0
    private val videoReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val web = currentPage() ?: return
            when (intent.action) {
                ViaIntents.ACTION_MEDIA_PLAY -> web.evaluate(VideoScripts.togglePlayback()) { raw ->
                    VideoPictureInPicture.updateActions(activity, raw.trim('"').toIntOrNull() ?: 0, true)
                }
                ViaIntents.ACTION_MEDIA_REWIND -> web.evaluate(VideoScripts.seekBy(-15), null)
                ViaIntents.ACTION_MEDIA_FASTFORWARD -> web.evaluate(VideoScripts.seekBy(15), null)
            }
        }
    }

    private var fileCallback: FileChooserRequest? = null
    private var pendingCaptureFile: File? = null
    private var pendingCaptureUri: Uri? = null
    private var locationTab: BrowserTab? = null
    private var locationDialog: ViaDialog? = null
    private var pendingLocation: LocationRequest? = null
    private var pendingPermission: MediaPermissionRequest? = null
    private var mediaDialog: ViaDialog? = null
    private var permissionResult: (() -> Unit)? = null
    private var fileChooserLauncher: ActivityResultLauncher<Intent>? = null
    private var runtimePermissionsLauncher: ActivityResultLauncher<Array<String>>? = null

    private val httpAuthorization = mutableMapOf<String, String>()
    private var restoring = false
    private var instanceStateFile: String? = null
    private var pendingSessionPersist: Future<*>? = null
    private val debouncedSessionPersist = Runnable {
        if (canPersistOpenSessions()) persistRestorableSessions(captureSelected = false)
    }
    private var homeDocumentDirty = false
    private var nightApplied: Boolean? = null
    private var currentBackgroundColor = 0
    private var resourceSourceTabId: Long? = null
    private var toolbarSwipePreview = 0
    private var pageGesture: PageGestureController? = null
    private var pageGestureOrientation = Configuration.ORIENTATION_UNDEFINED
    private var externalIntentReturnToCaller = false
    private val pendingIncomingRoutes = ArrayList<BrowserIntentRouter.Route>()
    private var lastExitBack = 0L
    private var toolbarAnimator: ValueAnimator? = null
    private val toolbarEasing = PathInterpolator(0.2f, 0.2f, 0.8f, 0.8f)
    private var lastRawWindowInsets: WindowInsetsCompat? = null
    private var lastForwardedStatusBar = BrowserInsetsPolicy.EdgeInsets.ZERO
    private var lastForwardedNavBar = BrowserInsetsPolicy.EdgeInsets.ZERO
    private var lastForwardedCutout = BrowserInsetsPolicy.EdgeInsets.ZERO
    private var lastForwardedImeBottom = -1
    private var lastDispatchedTopOverlap = -1
    private var lastDispatchedBottomOverlap = -1
    private var overlayNonce = 1

    private data class BackgroundDesign(
        val image: String?,
        val info: Int,
        val color: Int,
        val dimmingDisabled: Boolean,
    )
    private data class ThemePaletteKey(
        val dynamicColor: Boolean,
        val defaultBackgroundColor: Int,
    )
    private var backgroundDesign: BackgroundDesign? = null
    private var appliedThemeKey: ThemePaletteKey? = null

    // Computed layout metrics matching BrowserLayout
    val effectiveTopHeightPx: Int get() = if (geometry.topHeight > 0) geometry.topHeight + topInsetPadding.top else 0
    val effectiveBottomHeightPx: Int get() = if (geometry.bottomHeight > 0) geometry.bottomHeight + bottomInsetPadding.bottom else 0
    val visibleTopHeightPx: Int get() = if (geometry.topHeight > 0 && !inPipMode) (effectiveTopHeightPx * toolbarProgress).roundToInt() else 0
    // The find field floats above the page. Its IME covers the toolbar without resizing the page underneath.
    val showBottomToolbar: Boolean get() = geometry.bottomHeight > 0 && !inPipMode &&
        (!keyboardVisible || activeOverlay is BrowserOverlayState.FindInPage)
    val visibleBottomHeightPx: Int get() = if (showBottomToolbar) (effectiveBottomHeightPx * toolbarProgress).roundToInt() else 0
    /** Bottom toolbar footprint ignoring temporary IME dismissal so overlays/toasts hand off smoothly to IME. */
    fun steadyBottomToolbarHeightPx(fallbackBottomInsetPx: Int = 0): Int =
        if (geometry.bottomHeight > 0 && !inPipMode && fullscreenVideoView == null) {
            val bottomInset = maxOf(bottomInsetPadding.bottom, fallbackBottomInsetPx)
            ((geometry.bottomHeight + bottomInset) * toolbarProgress).roundToInt()
        } else {
            0
        }
    val hasVisibleTopToolbar: Boolean get() = visibleTopHeightPx > 0
    val hasVisibleBottomToolbar: Boolean get() = visibleBottomHeightPx > 0

    val contentTopMarginPx: Int get() = maxOf(minContentTop, visibleTopHeightPx)
    val searchStripHeightPx: Int get() = dp(40)
    val searchStripBottomPadPx: Int get() = maxOf(0, bottomInsetPadding.bottom - visibleBottomHeightPx)
    val contentBottomMarginPx: Int
        get() = if (showSearchStrip) {
            visibleBottomHeightPx + searchStripHeightPx + searchStripBottomPadPx
        } else {
            maxOf(minContentBottom, visibleBottomHeightPx)
        }
    val safeAreaInsets: BrowserInsetsPolicy.EdgeInsets
        get() = BrowserInsetsPolicy.EdgeInsets(
            left = topInsetPadding.left,
            top = maxOf(0, topInsetPadding.top - visibleTopHeightPx),
            right = topInsetPadding.right,
            bottom = maxOf(0, bottomInsetPadding.bottom - visibleBottomHeightPx),
        )

    val shouldYieldPredictiveBack: Boolean
        get() {
            if (!initialized || !isBrowserRouteTop()) return false
            val predictive = activity.resources.getBoolean(R.bool.enable_predictive_back) &&
                !preferences.disablePredictiveBack &&
                listOf(Build.BRAND, Build.MANUFACTURER).none { it.equals("HONOR", true) || it.equals("HUAWEI", true) }
            val home = isCurrentHome
            return predictive &&
                activeOverlay == BrowserOverlayState.None &&
                !adMarkerVisible &&
                fullscreenVideoView == null &&
                !appFullscreen &&
                !customMode &&
                tabCount <= 1 &&
                home
        }

    val needsImePadding get() = !engineInsets.nativeIme
    val roundOverlayCorners get() = toolbarColors.usesDefaultBackground && nativeBackgroundDrawable?.hasImage == true
    val floatingButtonVisible: Boolean
        get() = !appFullscreen && fullscreenVideoView == null && !toolbarsShown && preferences.fullScreenMode == FullScreenMode.HIDE_ALL && !inPipMode

    fun bindNavigation(
        navigator: Navigator,
        isBrowserTop: () -> Boolean,
        onNightToggled: (Boolean) -> Unit,
        onThemeRefresh: () -> Unit,
    ) {
        this.navigator = navigator
        this.isBrowserRouteTop = isBrowserTop
        this.onNightThemeToggled = onNightToggled
        this.onThemeRefresh = onThemeRefresh
    }

    fun initialize(savedState: Bundle?) {
        if (initialized) return
        initialized = true

        GeneratedDocumentState.initialize(preferences)
        SkinResources.load(activity, preferences.skin)
        appliedLanguage = preferences.language

        fileChooserLauncher = activity.activityResultRegistry.register(
            "via_browser_file_chooser",
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            val callback = fileCallback
            val captureFile = pendingCaptureFile
            val captureUri = pendingCaptureUri
            fileCallback = null
            pendingCaptureFile = null
            pendingCaptureUri = null
            val hasReturnedData = result.data?.data != null || result.data?.clipData != null
            if (result.resultCode == android.app.Activity.RESULT_OK && !hasReturnedData && captureUri != null &&
                captureFile != null && captureFile.isFile && captureFile.length() > 0L
            ) {
                callback?.complete(arrayOf(captureUri))
            } else {
                if (captureFile != null && captureFile.exists()) captureFile.delete()
                callback?.complete(result.resultCode, result.data)
            }
        }
        runtimePermissionsLauncher = activity.activityResultRegistry.register(
            "via_browser_permissions",
            ActivityResultContracts.RequestMultiplePermissions(),
        ) {
            val callback = permissionResult
            permissionResult = null
            callback?.invoke()
        }

        downloadDestinations = DownloadDestinationController(
            activity = activity,
            isBrowserVisible = { !destroyed && isBrowserRouteTop() },
            onStarted = { downloadFeedback?.started() },
        ).also { it.interceptPageDownload = ::interceptPageDownload }

        downloadFeedback = DownloadFeedback(
            activity = activity,
            owner = activity,
            visible = { !destroyed && isBrowserRouteTop() },
            showDownloads = ::showDownloads,
        )

        adMarker = AdMarker(activity) { if (::tabs.isInitialized) reloadTabPreferences() }.apply {
            presentPanel = { adMarkerVisible = true }
            dismissPanel = { adMarkerVisible = false }
            onSelectionChanged = { adMarkerSelection = it }
        }

        gameMode = GameModeController(activity) { enabled ->
            appFullscreen = enabled
            updateSearchStrip()
            if (enabled) {
                setWindowFullscreen(activity, true)
                configureBrowserLayout()
                hideToolbars()
            } else {
                showToolbars()
                setWindowFullscreen(activity, preferences.appFlags and AppFlags.FULLSCREEN != 0)
                mainHandler.postDelayed({ if (!destroyed) configureBrowserLayout() }, 200L)
            }
        }

        activity.requestedOrientation = preferences.resolvedScreenOrientation()
        Engines.backend.setOrientationHandler(::lockWebScreenOrientation, ::unlockWebScreenOrientation)

        // Wire WebView/GeckoView container + BrowserInsetsPolicy
        webInsetsContainer.addView(webHostContainer, FrameLayout.LayoutParams(-1, -1))
        ViewCompat.setOnApplyWindowInsetsListener(webInsetsContainer) { _, insets ->
            lastRawWindowInsets = insets
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            setKeyboardVisible(imeVisible, requestInsets = false)
            resolveAndApplyWebInsets(insets)
        }

        configureBrowserLayout()
        updateNativeBrowserBackground(night())

        toolbarColors = ToolbarColorController(
            context = activity,
            preferences = preferences,
            isNight = ::night,
            hasBackgroundImage = { nativeBackgroundDrawable?.hasImage == true },
            isAttached = { !destroyed && isBrowserRouteTop() },
            onControlsChanged = ::applyToolbarControls,
            onBackgroundFrame = ::applyToolbarBackground,
        )
        pageColors = PageColorSampler(::night) { color -> toolbarColors.setPageColor(color, true) }
        toolbarColors.setPageColor(0, false)

        val settingsData = SettingsDataRepository(database)
        Engines.backend.extensions?.configure(preferences.extensionsEnabled, preferences.allowUnsignedExtensions)
        tabs = TabController(activity, preferences, BrowserHost(), siteConfigurations::get) { id ->
            settingsData.find(id)?.takeIf { it.type == SettingsData.USER_AGENT }?.content
        }
        extensionHost = Engines.backend.extensions?.let { manager ->
            ExtensionHost(activity, manager, ExtensionTabs()).also { it.attach() }
        }

        tabs.addListener(object : TabController.Listener {
            override fun onTabInserted(index: Int, tab: BrowserTab) {
                dismissBrowserOverlay()
                if (tabs.size > 1) tabBounceTrigger++
                syncTabsSnapshot()
                scheduleSessionPersist(800L)
            }
            override fun onTabSelected(from: Int, to: Int) {
                if (activeOverlay != BrowserOverlayState.TabSheet) dismissBrowserOverlay()
                syncTabsSnapshot()
                scheduleSessionPersist(800L)
            }
            override fun onTabChanged(index: Int) = syncTabsSnapshot()
            override fun onTabRemoved(index: Int) {
                syncTabsSnapshot()
                scheduleSessionPersist(500L)
            }
            override fun onTabsMoved(from: Int, to: Int, selected: Int) {
                syncTabsSnapshot()
                scheduleSessionPersist(800L)
            }
        })

        // Register video PiP receiver & network monitor
        val videoActions = IntentFilter().apply {
            addAction(ViaIntents.ACTION_MEDIA_PLAY)
            addAction(ViaIntents.ACTION_MEDIA_REWIND)
            addAction(ViaIntents.ACTION_MEDIA_FASTFORWARD)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            activity.registerReceiver(videoReceiver, videoActions, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION", "UnspecifiedRegisterReceiverFlag")
            activity.registerReceiver(videoReceiver, videoActions)
        }
        networkMonitor = activity.applicationContext.getSystemService(ConnectivityManager::class.java)?.also {
            it.registerDefaultNetworkCallback(networkCallback)
        }

        // Restore tabs & process startup intent
        restoring = true
        val savedTabs = restoredTabsState(savedState)
        if (savedTabs != null) tabs.restoreState(savedTabs)
        val restoreAfterUpdate = !customMode && UpdateRelaunchRecovery.consumeShouldRestore(
            activity,
            preferences,
            isIncognito = privacyPolicy.enabled,
        )
        val incoming = BrowserIntentRouter { preferences.effectiveSearchUrl() }.resolve(
            activity.intent,
            activity.referrer,
            activity.packageName,
        )
        var askToRestore = emptyList<SessionTab>()
        if (tabs.size == 0 && !customMode) {
            val stored = sessions.listOpen()
            val hasRestorablePage = stored.any { isRestorableSessionUrl(it.url) }
            if ((restoreAfterUpdate || preferences.restoreClosedTabs == RestoreTabsMode.ALWAYS) && hasRestorablePage) {
                tabs.restoreSession(stored)
                setRestorePromptPending(false)
            } else if (preferences.restoreClosedTabs == RestoreTabsMode.ASK && hasRestorablePage) {
                askToRestore = stored
                pendingRestoreTabs = stored
                setRestorePromptPending(true)
            } else {
                setRestorePromptPending(false)
                if (stored.isNotEmpty()) sessionWorker.execute { clearOpenSessionMarkers() }
            }
        } else if (!customMode) {
            setRestorePromptPending(false)
        }
        if (tabs.size == 0 && incoming?.kind != BrowserIntentRouter.Kind.PAGE) {
            tabs.ensureInitialTab()
        }
        restoring = false
        attachSelected()
        incoming?.let {
            handlingColdStartIncoming = true
            try { routeIncoming(it, coldStart = true) } finally { handlingColdStartIncoming = false }
        }
        pendingIncomingRoutes.toList().also { pendingIncomingRoutes.clear() }.forEach { routeIncoming(it, coldStart = false) }

        if (askToRestore.isNotEmpty()) {
            val saved = askToRestore
            mainHandler.post {
                if (!destroyed && awaitingRestorePrompt) showRestoreTabsPrompt(saved)
            }
        }

        applyAppearance()

        // Startup cleanup & background filter/script/extension updates
        BrowserDataCleaner(activity, database).clearOnBrowserCreated()
        val appContext = activity.applicationContext
        worker.execute {
            applicationIoScope.launch {
                val filterStore = FilterStore(appContext)
                val filtersUpdated = FilterSubscriptionUpdater.updateDue(filterStore, preferences)
                val manager = ScriptManager(ScriptStore(appContext))
                try { manager.updateDue(preferences) } finally { manager.close() }
                if (filtersUpdated > 0) runOnUiSafe { reloadTabPreferences() }
            }
            ExtensionFiles.cleanup(appContext)
        }
        Engines.backend.extensions?.let { manager ->
            applicationIoScope.launch(Dispatchers.Main) {
                runCatching { ExtensionUpdater.updateDue(manager, preferences) }
            }
        }
    }

    // --- Lifecycle & Activity callbacks ---

    fun onRouteVisibilityChanged(visible: Boolean) {
        if (!initialized) return
        if (!visible) {
            GeneratedDocumentState.flush(preferences)
            toolbarColors.cancelAnimation()
            tabs.flushFilterStatistics()
            tabs.pause()
            if (canPersistOpenSessions()) persistRestorableSessions(captureSelected = true)
            if (activeOverlay is BrowserOverlayState.Menu) activeOverlay = BrowserOverlayState.None
        } else {
            tabs.resume()
            refreshCustomizedHome()
            refreshGeneratedDocuments()
            reloadTabPreferences()
            if (fullscreenVideoView == null) activity.requestedOrientation = preferences.resolvedScreenOrientation()
            configureBrowserLayout()
            applyAppearance()
            updateReadAloudState(readAloudController?.task)
        }
    }

    fun onResume() {
        if (!initialized) return
        activityResumed = true
        extensionHost?.attach()
        downloadFeedback?.start()
        if (preferences.language != appliedLanguage) {
            activity.recreate()
            return
        }
        if (navigator?.current() is ViaRoute.UrlInput) {
            tabs.resume()
        } else if (isBrowserRouteTop()) {
            tabs.resume()
            refreshCustomizedHome()
            refreshGeneratedDocuments()
            reloadTabPreferences()
            if (!customMode) WebDavSyncRuntime.onBrowserResumed(activity)
            if (fullscreenVideoView == null) activity.requestedOrientation = preferences.resolvedScreenOrientation()
            Engines.backend.setOrientationHandler(::lockWebScreenOrientation, ::unlockWebScreenOrientation)
            configureBrowserLayout()
            applyAppearance()
            setWindowFullscreen(activity, appFullscreen || preferences.appFlags and AppFlags.FULLSCREEN != 0)
            updateReadAloudState(readAloudController?.task)
            if (!customMode && awaitingRestorePrompt && !restoreToastVisible && pendingRestoreTabs.isNotEmpty()) {
                showRestoreTabsPrompt(pendingRestoreTabs)
            }
        }
    }

    fun onPause() {
        if (!initialized) return
        activityResumed = false
        GeneratedDocumentState.flush(preferences)
        tabs.flushFilterStatistics()
        downloadFeedback?.stop()
        tabs.pause()
        if (!customMode) {
            mainHandler.removeCallbacks(debouncedSessionPersist)
            val hasActiveRestorable = tabs.all.any { isRestorableSessionUrl(it.url) }
            if (awaitingRestorePrompt && !activity.isFinishing && !hasActiveRestorable) {
                // Keep the unconfirmed open session rows and pending-prompt flag intact so an
                // update overlay neither erases them nor promotes them to automatic restoration.
                UpdateRelaunchRecovery.recordForegroundPaused(preferences, finishing = false)
            } else {
                if (activity.isFinishing || hasActiveRestorable) clearPendingRestorePrompt()
                UpdateRelaunchRecovery.recordForegroundPaused(preferences, activity.isFinishing)
                persistRestorableSessions(captureSelected = true)
            }
        }
        externalIntentReturnToCaller = false
    }

    fun onStop() {
        runCatching { pendingSessionPersist?.get(2000L, TimeUnit.MILLISECONDS) }
        pendingSessionPersist = null
    }

    fun onDestroy() {
        if (destroyed) return
        destroyed = true
        mainHandler.removeCallbacks(debouncedSessionPersist)
        if (!initialized) {
            database.close()
            worker.shutdown()
            sessionWorker.shutdown()
            return
        }
        cancelToolbarAnimation()
        Engines.backend.setOrientationHandler(null, null)
        pageGesture = null
        readAloudController?.removeListener(readAloudListener)
        if (readAloudTaskId != null) readAloudController?.stop()
        extensionHost?.detach()
        extensionHost = null
        runCatching { activity.unregisterReceiver(videoReceiver) }
        networkMonitor?.unregisterNetworkCallback(networkCallback)
        networkMonitor = null
        toolbarColors.cancelAnimation()
        adMarker.close()
        fileCallback?.cancel(); fileCallback = null
        pendingLocation?.respond(false, false)
        clearLocationPrompt()
        pendingPermission?.deny()
        pendingPermission = null
        mediaDialog?.dismiss()
        permissionResult = null
        fileChooserLauncher?.unregister()
        runtimePermissionsLauncher?.unregister()
        blobDownloadTransfer.dispose()
        downloadDestinations.dispose()
        tabs.destroy()
        if (activity.isFinishing) instanceStateFile?.let { BrowserInstanceState.delete(activity, it) }
        // Drain both executors before closing the SQLite helper so queued session writes never race close().
        worker.shutdown()
        sessionWorker.execute {
            runCatching { worker.awaitTermination(2L, TimeUnit.SECONDS) }
            database.close()
        }
        sessionWorker.shutdown()
    }

    fun onSaveInstanceState(outState: Bundle) {
        if (!initialized) return
        val name = instanceStateFile ?: BrowserInstanceState.newName().also { instanceStateFile = it }
        val saved = BrowserInstanceState.write(activity, name, tabs.saveState())
        if (saved) {
            outState.putString(TABS_STATE_FILE, name)
            outState.putInt(TABS_STATE_VERSION, BrowserInstanceState.VERSION)
        }
        val metadata = tabs.saveState(includeEngineState = false)
        when {
            BrowserInstanceState.fitsInline(metadata) -> outState.putBundle(TABS_STATE, metadata)
            saved -> Log.w("ViaSessions", "Tab metadata exceeds the instance state budget; restoring from the cache file")
            else -> Log.w("ViaSessions", "Cannot save the browser tab state; tabs will not be restored")
        }
    }

    fun onConfigurationChanged(configuration: Configuration) {
        if (!initialized) return
        if (configuration.orientation != pageGestureOrientation) {
            pageGestureOrientation = configuration.orientation
            pageGesture?.reset()
        }
        configureBrowserLayout()
        applyAppearance()
    }

    fun onWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus && (fullscreenVideoView != null || (customMode && preferences.appFlags and AppFlags.FULLSCREEN != 0))) {
            setWindowFullscreen(activity, true)
        }
    }

    fun onPictureInPictureModeChanged(inPip: Boolean) {
        inPipMode = inPip
        if (!inPip) {
            currentPage()?.pause()
        }
        applyWebHostMargins()
        requestWebInsets()
    }

    fun onNightThemeChanged(night: Boolean) {
        if (!initialized) return
        GeneratedDocumentState.mark(GeneratedDocumentState.ALL_DOCUMENTS)
        activity.applyNightTheme(night)
        onNightThemeToggled?.invoke(night)
        if (activeOverlay != BrowserOverlayState.None) activeOverlay = BrowserOverlayState.None
        nightApplied = night
        toolbarColors.onThemeChanged(currentPage()?.url?.let { pageTypeOf(it).isInternalDocument } == true)
        updateNativeBrowserBackground(night)
        refreshCustomizedHome()
        refreshGeneratedDocuments()
        tabs.applyNightTheme(night)
        GeneratedDocumentState.clear(GeneratedDocumentState.PAGE_SETTINGS)
        if (!preferences.forceDarkPages) {
            webHostContainer.dispatchConfigurationChanged(webHostContainer.resources.configuration)
        }
        applyAppearance()
        // Subtle 300ms fade-in matching original night toggle animation
        ValueAnimator.ofFloat(0.2f, 1f).apply {
            duration = 300L
            addUpdateListener { nightTransitionAlpha = it.animatedValue as Float }
            start()
        }
    }

    fun onNewIntent(intent: Intent) {
        activeOverlay = BrowserOverlayState.None
        val router = BrowserIntentRouter { preferences.effectiveSearchUrl() }
        if (router.belongsToBrowser(intent)) {
            navigator?.popToRoot()
        }
        router.resolve(intent, activity.referrer, activity.packageName)?.let { route ->
            if (initialized) routeIncoming(route, coldStart = false) else pendingIncomingRoutes += route
        }
    }

    fun onKeyDown(event: KeyEvent): Boolean {
        if (!initialized || !isBrowserRouteTop()) return false
        val allowed = fullscreenVideoView == null && !appFullscreen && activeOverlay == BrowserOverlayState.None
        when (val command = BrowserActions.keyCommand(event, behavior.volumeScroll, allowed) ?: return false) {
            is BrowserActions.KeyCommand.Action -> performBrowserAction(command.action)
            is BrowserActions.KeyCommand.SelectTab -> {
                tabs.selectAt(if (command.index < 0) tabs.size - 1 else command.index)?.also { attachSelected() }
            }
            BrowserActions.KeyCommand.Menu -> showMenu()
            BrowserActions.KeyCommand.Home -> navigate(preferences.home)
            BrowserActions.KeyCommand.Dismiss -> {
                if (fullscreenVideoView != null) hideVideo() else return false
            }
        }
        return true
    }

    // --- Callbacks from pushed Compose routes ---

    fun handleUrlInput(result: UrlInputResult) {
        val targetTab = result.tabId.takeIf { it >= 0L }?.let { id -> tabs.all.firstOrNull { it.id == id } }
        when (result) {
            is UrlInputResult.SearchWithEngine -> {
                if (result.query.isEmpty()) return
                val providers = SearchProviders(activity, preferences, database)
                recordSearchQuery(result.query)
                navigate(UrlResolver.search(providers.template(result.engine), result.query), targetTab)
            }
            is UrlInputResult.Navigate -> {
                val input = result.input
                if (input.isEmpty()) return
                if (input.startsWith("VIA-SWITCH-TAB:")) {
                    input.substring(15).toLongOrNull()?.let {
                        tabs.select(it)
                        attachSelected()
                    }
                } else {
                    navigate(input, targetTab)
                }
            }
        }
    }

    fun handleQrScanResult(value: String) {
        if (value.isNotEmpty()) {
            navigate(QrResults.scanTarget(value, preferences.effectiveSearchUrl(), text(R.string.qr_code_scan_result)))
        }
    }

    fun handleReaderCssResult(css: String) {
        preferences.readerCustomCss = css
        currentPage()?.let { page ->
            ReaderMode(activity).applyStyle(page, preferences.readerThemeColor, preferences.readerTextSize, css)
            updateReaderColor(page, true)
        }
    }

    // --- ViaBrowserBridge implementation ---

    override fun reloadPreferences() {
        if (!initialized) return
        reloadTabPreferences()
        showSniffer = preferences.showSnifferButton && tabs.hasMediaResources(current())
        currentPage()?.reload()
    }

    override fun openUrl(url: String, mode: Int) {
        if (!initialized || url.isBlank()) return
        if (mode == 2) {
            tabs.createTab(url, select = false)
            updateChrome()
            toast(text(R.string.opened_in_background_message))
            return
        }
        navigator?.popToRoot()
        if (mode == 1) newTab(url) else navigate(url)
    }

    override fun openClosedTab(id: String, mode: Int) {
        if (!initialized) return
        sessionWorker.execute {
            val row = sessions.find(id) ?: return@execute
            val state = SessionState.read(row.filePath)
            runOnUiSafe {
                val restored = tabs.restoreSessionTab(row, select = mode != 2, original = state)
                sessionWorker.execute {
                    sessions.save(
                        row.copy(
                            flags = privacyPolicy.openSessionFlags(row.url, mode != 2),
                            lastVisitedAt = System.currentTimeMillis(),
                        ),
                    )
                }
                if (mode == 2) {
                    updateChrome()
                    toast(text(R.string.opened_in_background_message))
                } else {
                    navigator?.popToRoot()
                    tabs.select(restored.id)
                    attachSelected()
                }
            }
        }
    }

    override fun copyUrl(url: String, decoded: Boolean) {
        if (url.isNotBlank()) UrlClipboard.copy(activity, url, decoded = decoded)
    }

    override fun onHomeCustomizationChanged() {
        homeDocumentDirty = true
    }

    override fun onFavoritesChanged() {
        reloadInternalDocument()
    }

    override fun onFiltersChanged() {
        if (initialized) reloadTabPreferences()
    }

    override fun onSiteSettingsChanged(domain: String?, changedMask: Int) {
        if (!initialized) return
        if (changedMask and SiteChangeFlags.LIVE_TEXT_ZOOM != 0) {
            TextZoomDialogs.showBrowser(
                activity,
                { currentPage() },
                siteOnly = true,
                onChanged = { reloadTabPreferences() },
                onCancelled = { openCurrentSiteSettings(changedMask or SiteChangeFlags.AUTO_ENABLE) },
            )
        } else if (changedMask and SiteChangeFlags.SETTINGS_CHANGED != 0) {
            current()?.let(tabs::reloadSitePreferences)
        }
    }

    override fun requestLiveSiteTextZoom(domain: String) {
        if (!initialized) return
        TextZoomDialogs.showBrowser(
            activity,
            { currentPage() },
            siteOnly = true,
            onChanged = { reloadTabPreferences() },
            onCancelled = { openCurrentSiteSettings(SiteChangeFlags.AUTO_ENABLE) },
        )
    }

    override fun openTabsForSearch(): List<SearchTab> =
        if (initialized) tabs.all.map { SearchTab(it.id, it.url, it.title) } else emptyList()

    // --- UI Actions exposed to BrowserScreen ---

    fun onAddressClick() = showAddressInput()

    fun addressActions(): List<AddressMenuAction> {
        val url = visibleUrl(current())
        val items = mutableListOf<AddressMenuAction>()
        if (url.isNotEmpty() && !isLocal(url)) {
            items += AddressMenuAction(
                label = text(android.R.string.copy),
                onClick = { UrlClipboard.copy(activity, url, decoded = false) },
                onLongClick = UrlClipboard.decodedCopyAction(activity, url),
            )
        }
        items += AddressMenuAction(
            label = text(android.R.string.paste),
            onClick = {
                dismissBrowserOverlay()
                showAddressInput(prefill = clipboardText())
            },
        )
        items += AddressMenuAction(
            label = text(R.string.paste_and_go),
            onClick = { pasteAndGo() },
        )
        return items
    }

    fun onSiteInfoClick() = toggleSiteInfo()
    fun onSiteInfoLongClick() = showSearchEngineSelector()

    fun onSnifferClick() {
        current()?.let { tab ->
            ResourceDocumentActions(activity, preferences).playSelection(tabs.resources(tab), tab.title) {
                showSniffer = false
            }
        }
    }

    fun onSnifferLongClick() {
        dismissBrowserOverlay()
        showNetworkLog(true)
    }

    fun onReloadClick() {
        val active = current() ?: return
        if (isHome(active.url)) performMenuAction(BrowserMenuItem.SCAN_QR) else stopOrReload(active)
    }

    fun onNavItemClick(index: Int) {
        when (index) {
            0 -> browserBack()
            1 -> browserForward()
            2 -> navigate(preferences.home)
            3 -> showTabs()
            4 -> showMenu()
        }
    }

    fun onNavItemLongClick(index: Int) {
        ShortcutSlot.fromNavIndex(index)?.let { performBrowserAction(behavior.longPressAction(it)) }
    }

    fun onToolbarSwipe(fraction: Float, released: Boolean) {
        behavior.toolbarSwipeAction(fraction, released)?.let(::performBrowserAction)
        if (released) {
            toolbarSwipePreview = 0
            swipeTabPosition = -1
            return
        }
        val action = if (abs(fraction).toDouble() > 0.8) {
            behavior.longPressAction(if (fraction > 0f) ShortcutSlot.TOOLBAR_SWIPE_LEFT else ShortcutSlot.TOOLBAR_SWIPE_RIGHT)
        } else BrowserAction.NONE
        val direction = when (action) {
            BrowserAction.PREVIOUS_TAB -> -1
            BrowserAction.NEXT_TAB -> 1
            else -> 0
        }
        if (toolbarSwipePreview == direction) return
        toolbarSwipePreview = direction
        val count = tabs.size
        if (direction == 0) {
            swipeTabPosition = -1
        } else {
            val position = tabs.indexOf(current()) + 1 + direction
            swipeTabPosition = if (position <= 0) count else if (position > count) 1 else position
        }
    }

    fun onTabStripSelect(index: Int) {
        dismissBrowserOverlay()
        tabs.selectAt(index)
        attachSelected()
    }

    fun onTabStripClose(index: Int) {
        tabs.all.getOrNull(index)?.let(::closeTab)
    }

    fun onTabStripNewTab() {
        newTab()
        tabBounceTrigger++
    }

    fun onTabStripMove(from: Int, to: Int): Boolean = tabs.move(from, to)

    fun onTabStripLongPress(index: Int, anchor: IntOffset) {
        val tab = tabs.all.getOrNull(index) ?: return
        val networkPage = tab.url.startsWith("http://", true) || tab.url.startsWith("https://", true)
        val actions = mutableListOf<Pair<TabMenuAction, String>>()
        if (tabs.size > 1) {
            actions += TabMenuAction.CLOSE_ALL to text(R.string.action_close_all_tabs)
            actions += TabMenuAction.CLOSE_OTHER to text(R.string.action_close_other_tabs)
        }
        if (networkPage) {
            val rtl = activity.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
            if (index > 0) actions += (if (rtl) TabMenuAction.CLOSE_RIGHT else TabMenuAction.CLOSE_LEFT) to text(R.string.action_close_tabs_to_the_left)
            if (index < tabs.size - 1) actions += (if (rtl) TabMenuAction.CLOSE_LEFT else TabMenuAction.CLOSE_RIGHT) to text(R.string.action_close_tabs_to_the_right)
            actions += TabMenuAction.DUPLICATE to text(R.string.duplicate_tab)
            actions += TabMenuAction.COPY_URL to text(R.string.action_copy)
        }
        if (actions.isEmpty()) return
        ViaDialog(activity).items(
            actions.map { (action, label) ->
                ViaDialog.Item(
                    id = action.ordinal,
                    text = label,
                    onLongClick = if (action == TabMenuAction.COPY_URL) UrlClipboard.decodedCopyAction(activity, tab.url) else null,
                )
            },
            onClick = { which ->
                when (actions[which].first) {
                    TabMenuAction.CLOSE_ALL -> closeAllTabs()
                    TabMenuAction.CLOSE_OTHER -> tabs.all.filter { it.id != tab.id }.toList().forEach(::closeTab)
                    TabMenuAction.CLOSE_RIGHT -> closeTabsToRight(index)
                    TabMenuAction.CLOSE_LEFT -> closeTabsToLeft(index)
                    TabMenuAction.COPY_URL -> UrlClipboard.copy(activity, tab.url, decoded = false)
                    TabMenuAction.DUPLICATE -> newTab(tab.url)
                }
                attachSelected()
            },
        ).showAt(anchor.x, anchor.y)
    }

    fun onSearchStripEngineSelected(provider: SearchProvider) {
        val url = visibleUrl(current())
        val query = searchStripProviders.getOrNull(searchStripMatchedIndex)
            ?.let { SearchStrip.extractQuery(url, it.template) } ?: return
        val target = SearchStrip.buildSearchUrl(provider, query)
        if (target.isEmpty()) return
        if (!UrlParser(target).isValid) {
            ViaDialog(activity).title(R.string.invalid_url).message(target)
                .positive(android.R.string.copy) { _, _ -> copy(target); toast(text(R.string.toast_copy_text_successful)) }
                .negative(android.R.string.cancel).show()
            return
        }
        recordSearchQuery(query)
        navigate(target)
    }

    fun onSearchStripEditSelected() { navigator?.push(ViaRoute.SearchSettings) }

    fun onCustomTabAction(action: String) {
        val url = current()?.url
        when (action) {
            CustomTabToolbar.SHARE -> if (!url.isNullOrEmpty()) shareUrl(url)
            CustomTabToolbar.BOOKMARK -> editBookmark()
            CustomTabToolbar.FIND -> showFind()
            CustomTabToolbar.TRANSLATE -> showTranslation()
            CustomTabToolbar.SCRIPTS -> if (!url.isNullOrEmpty()) showPageScripts()
            CustomTabToolbar.COPY -> if (!url.isNullOrEmpty()) {
                UrlClipboard.copy(activity, url, decoded = false)
            }
            CustomTabToolbar.COPY_DECODED -> if (!url.isNullOrEmpty()) {
                UrlClipboard.copy(activity, url, decoded = true)
            }
            CustomTabToolbar.OPEN_IN_BROWSER -> if (!url.isNullOrEmpty()) {
                activity.startActivity(
                    Intent(Intent.ACTION_VIEW, url.toUri()).setClass(activity, Shell::class.java)
                        .putExtra(ViaIntents.EXTRA_INTENT, ViaIntents.MARKER_BROWSER),
                )
                activity.finish()
            }
        }
    }

    fun customTabHasScripts(): Boolean {
        val url = current()?.url
        return preferences.scriptsEnabled && url != null && url.length > 6 && UrlResolver.isHttpUrl(url) &&
            !CustomTabToolbar.scriptsBlocked(url) &&
            ScriptStore(activity).use { store -> store.list().any { it.id >= 0 && it.appliesTo(url) } }
    }

    fun onReadAloudFloatingAction(action: ReadAloudAction) {
        when (action) {
            ReadAloudAction.PLAY -> readAloudController?.play()
            ReadAloudAction.PAUSE -> readAloudController?.pause()
            ReadAloudAction.STOP -> {
                readAloudController?.stop()
                readAloudTaskId = null
                updateReadAloudState(null)
            }
            ReadAloudAction.OPEN_PANEL -> showReadAloudDialog = true
        }
    }

    fun dismissReadAloudDialog() {
        showReadAloudDialog = false
    }

    fun onFloatingButtonTap() = showToolbars()
    fun onFloatingButtonSwipe(direction: FloatingButtonDirection) {
        when (direction) {
            FloatingButtonDirection.LEFT -> browserBack()
            FloatingButtonDirection.RIGHT -> browserForward()
            FloatingButtonDirection.UP -> showTabs()
            FloatingButtonDirection.DOWN -> performBrowserAction(BrowserAction.RELOAD)
        }
    }

    // --- Overlay callbacks ---

    fun onMenuAction(item: BrowserMenuItem, longPress: Boolean, active: Boolean) {
        activeOverlay = BrowserOverlayState.None
        if (longPress) performMenuLongPress(item, active)
        else performMenuAction(item, active)
    }

    fun onTabSheetSelect(position: Int) {
        if (position !in 0 until tabs.size) return
        tabs.selectAt(position)
        attachSelected()
        dismissBrowserOverlay()
    }

    fun onTabSheetDismiss(position: Int) {
        tabs.all.getOrNull(position)?.let(::closeTab)
    }

    fun onTabSheetNewTab() {
        newTab()
        if (tabs.size > 1) tabBounceTrigger++
    }

    fun onTabSheetNewTabLongClick() {
        dismissBrowserOverlay()
        navigator?.push(ViaRoute.ClosedTabs)
    }

    fun onTabSheetDuplicate(position: Int) {
        dismissBrowserOverlay()
        val source = tabs.all.getOrNull(position) ?: return
        newTab(source.url)
        tabs.move(tabs.size - 1, (position + 1).coerceAtMost(tabs.size - 1))
    }

    fun onTabSheetMenuAction(position: Int, action: TabMenuAction) {
        if (action == TabMenuAction.CLOSE_ALL) {
            dismissBrowserOverlay()
        }
        when (action) {
            TabMenuAction.CLOSE_ALL -> closeAllTabs()
            TabMenuAction.CLOSE_OTHER -> tabs.all.getOrNull(position)?.let { source ->
                tabs.all.filter { it.id != source.id }.toList().forEach(::closeTab)
            }
            TabMenuAction.CLOSE_RIGHT -> closeTabsToRight(position)
            TabMenuAction.CLOSE_LEFT -> closeTabsToLeft(position)
            TabMenuAction.COPY_URL, TabMenuAction.DUPLICATE -> Unit
        }
        attachSelected()
    }

    fun onFindQueryChange(query: String) {
        val web = currentPage() ?: return
        if (query.isEmpty()) {
            web.find("", null)
            val currentOverlay = activeOverlay as? BrowserOverlayState.FindInPage
            if (currentOverlay != null) {
                activeOverlay = currentOverlay.copy(activeMatch = -1, totalMatches = 0)
            }
        } else {
            web.find(query) { active, total, done ->
                if (!done) return@find
                val currentOverlay = activeOverlay as? BrowserOverlayState.FindInPage
                if (currentOverlay != null) {
                    activeOverlay = currentOverlay.copy(activeMatch = active, totalMatches = total)
                }
            }
        }
    }

    fun onFindNext(forward: Boolean) {
        currentPage()?.findNext(forward)
    }

    fun onCloseFind() {
        currentPage()?.find("", null)
        dismissBrowserOverlay()
    }

    fun onReaderPageToolsAction(action: PageToolsAction, showReader: Boolean) {
        if (action != PageToolsAction.STYLE_CHANGED) {
            dismissBrowserOverlay()
        }
        val currentWeb = currentPage()
        val url = currentWeb?.url.orEmpty()
        when (action) {
            PageToolsAction.VIEW_CERTIFICATE -> currentWeb?.let { PageSecurityDialogs.certificate(activity, it) }
            PageToolsAction.VIEW_COOKIES -> PageSecurityDialogs.cookies(activity, url)
            PageToolsAction.SITE_SETTINGS -> openCurrentSiteSettings(SiteChangeFlags.LIVE_TEXT_ZOOM)
            PageToolsAction.VIEW_SCRIPTS -> showPageScripts()
            PageToolsAction.SITE_HISTORY -> showHistory(ReaderPageTools.historyQuery(url))
            PageToolsAction.QR_CODE -> QrCodeDialog.show(activity, url)
            PageToolsAction.TOGGLE_READER -> changeReaderMode(showReader)
            PageToolsAction.STYLE_CHANGED -> currentWeb?.let { page ->
                ReaderMode(activity).applyStyle(page, preferences.readerThemeColor, preferences.readerTextSize, preferences.readerCustomCss.orEmpty())
                updateReaderColor(page, true)
            }
            PageToolsAction.EDIT_CSS -> {
                navigator?.push(
                    ViaRoute.TextEditor(
                        title = text(R.string.custom_reader_css),
                        initialText = preferences.readerCustomCss.orEmpty(),
                        target = TextEditorTarget.BROWSER_READER_CSS,
                        hint = text(R.string.custom_reader_css),
                        monospace = true,
                    ),
                )
            }
        }
    }

    fun dismissCompactBookmarks() {
        showCompactBookmarks = false
    }

    fun onCompactBookmarkSelected(url: String) {
        showCompactBookmarks = false
        navigate(url)
    }

    fun onCompactBookmarkManage(folder: String) {
        showCompactBookmarks = false
        showBookmarks(folder = folder)
    }

    fun dismissBookmarkEdit() {
        bookmarkEditRequest = null
    }

    fun onBookmarkSaved() {
        val req = bookmarkEditRequest
        bookmarkEditRequest = null
        GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
        if (req?.reloadInternalOnSave == true) {
            reloadInternalDocument()
        } else {
            refreshCustomizedHome()
            refreshGeneratedDocuments()
        }
    }

    fun dismissFavoriteEditor() {
        favoriteEditorRequest = null
    }

    fun onFavoriteSaved() {
        favoriteEditorRequest = null
        refreshAfterFavoriteSaved()
    }

    fun dismissPageScripts() {
        pageScriptsRequest = null
    }

    fun onExecutePageScript(scriptId: String, command: String) {
        current()?.let { tabs.executeScriptMenu(it, scriptId, command) }
    }

    fun dismissHttpAuth() {
        httpAuthRequest?.cancel()
        httpAuthRequest = null
    }

    fun submitHttpAuth(username: String, password: String) {
        val request = httpAuthRequest ?: return
        httpAuthRequest = null
        if (username.isEmpty() || password.isEmpty()) {
            request.cancel()
        } else {
            request.proceed(username, password)
            httpAuthorization[request.host.lowercase(Locale.ROOT)] = basicAuthorization(username, password)
        }
    }

    fun onEnterPip() {
        VideoPictureInPicture.enter(activity)
    }

    fun dismissBrowserOverlay(): Boolean {
        if (activeOverlay == BrowserOverlayState.None) return false
        activeOverlay = BrowserOverlayState.None
        return true
    }

    /** c8.s6.w9: overlays, video, game mode, ad marker, page history, tab closing and exit double-press. */
    fun goBack() {
        if (dismissBrowserOverlay()) return
        if (fullscreenVideoView != null) { hideVideo(); return }
        if (::gameMode.isInitialized && gameMode.onBackPressed()) return
        if (::adMarker.isInitialized && adMarker.onBackPressed()) return
        if (!::tabs.isInitialized) { activity.finish(); return }
        val tab = current()
        if (customMode) {
            when {
                tabs.goBack() -> Unit
                tabs.size > 1 -> tab?.let(::closeTab)
                else -> activity.finish()
            }
            return
        }
        if (tab != null && !isHome(tab.page.url ?: tab.url)) {
            if (tabs.canGoBack(tab)) {
                if (tab.page.progress < 100) tab.page.stopLoading()
                tabs.goBack(tab)
            } else closeTab(tab)
            return
        }
        if (tabs.size <= 1) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastExitBack > 1500L) {
                ViaToast.show(activity, text(R.string.message_exit))
                lastExitBack = now
                return
            }
            exitBrowser()
            return
        }
        tab?.let(::closeTab)
    }

    // --- Layout & Toolbar auto-hide (exact BrowserLayoutPolicy & BrowserInsetsPolicy) ---

    private fun configureBrowserLayout() {
        val metrics = activity.resources.displayMetrics
        val large = activity.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK >= Configuration.SCREENLAYOUT_SIZE_LARGE
        val diagonal = hypot(metrics.widthPixels / metrics.xdpi.toDouble(), metrics.heightPixels / metrics.ydpi.toDouble())
        if (!customMode && preferences.appUi == null) {
            preferences.appUi = if (large && diagonal >= 7) ToolbarLayoutMode.SIMPLE_TOP else ToolbarLayoutMode.TRADITIONAL
        }
        val desired = BrowserLayoutPolicy.resolve(
            preferences.appUi,
            behavior.tabBarEnabled,
            activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            large && diagonal >= 7,
            customMode,
            dp(48),
            dp(48),
            dp(36),
        )
        val overlay = BrowserLayoutPolicy.overlayViewport(
            customMode,
            appFullscreen,
            preferences.appFlags and AppFlags.FULLSCREEN != 0,
            preferences.fullScreenMode,
        )
        geometry = desired
        usesOverlayViewport = overlay
        if (!overlay) toolbarsShown = true
        cancelToolbarAnimation()
        toolbarProgress = if (toolbarsShown) 1f else 0f
        applyWebHostMargins()
        requestWebInsets()
    }

    fun hideToolbars(animated: Boolean = true) {
        if (!toolbarsShown || !usesOverlayViewport || keyboardVisible) return
        toolbarsShown = false
        animateToolbars(0f, animated)
        currentPage()?.let { HomeDocument.updateGestureAvailability(it, false) }
    }

    fun showToolbars(animated: Boolean = true) {
        if (toolbarsShown || !usesOverlayViewport || keyboardVisible) return
        toolbarsShown = true
        animateToolbars(1f, animated)
        currentPage()?.let { HomeDocument.updateGestureAvailability(it, true) }
    }

    private fun animateToolbars(target: Float, animated: Boolean) {
        cancelToolbarAnimation()
        if (!animated || toolbarProgress == target) {
            toolbarProgress = target
            applyWebHostMargins()
            requestWebInsets()
            return
        }
        val start = toolbarProgress
        val duration = (abs(target - start) * 180f).toLong().coerceAtLeast(1L)
        toolbarAnimator = ValueAnimator.ofFloat(start, target).apply {
            this.duration = duration
            interpolator = toolbarEasing
            addUpdateListener {
                toolbarProgress = it.animatedValue as Float
                applyWebHostMargins(inPlace = true)
                if (!usesCompositorToolbarClipping()) {
                    val topOverlap = maxOf(0, topInsetPadding.top - visibleTopHeightPx)
                    val bottomOverlap = maxOf(0, bottomInsetPadding.bottom - visibleBottomHeightPx)
                    if (topOverlap != lastDispatchedTopOverlap || bottomOverlap != lastDispatchedBottomOverlap) {
                        lastDispatchedTopOverlap = topOverlap
                        lastDispatchedBottomOverlap = bottomOverlap
                        dispatchWebViewInsetsIfChanged()
                    }
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (toolbarAnimator === animation) toolbarAnimator = null
                    if (!cancelled) {
                        toolbarProgress = target
                        applyWebHostMargins()
                        dispatchCachedWebInsets()
                    }
                }
            })
            start()
        }
    }

    private fun cancelToolbarAnimation() {
        toolbarAnimator?.cancel()
        toolbarAnimator = null
    }

    private fun setKeyboardVisible(visible: Boolean, requestInsets: Boolean = true) {
        if (visible == keyboardVisible) return
        keyboardVisible = visible
        applyWebHostMargins()
        if (requestInsets) requestWebInsets()
    }

    private fun usesCompositorToolbarClipping(): Boolean =
        usesOverlayViewport && currentPage()?.supportsCompositorToolbarClipping == true

    private fun applyInsetsPlan(plan: BrowserInsetsPolicy.Plan) {
        if (topInsetPadding != plan.topToolbarPadding) topInsetPadding = plan.topToolbarPadding
        if (bottomInsetPadding != plan.bottomToolbarPadding) bottomInsetPadding = plan.bottomToolbarPadding
        if (contentInsetPadding != plan.contentPadding) contentInsetPadding = plan.contentPadding
        if (minContentTop != plan.minContentTop) minContentTop = plan.minContentTop
        if (minContentBottom != plan.minContentBottom) minContentBottom = plan.minContentBottom
        applyWebHostMargins()
        lastDispatchedTopOverlap = maxOf(0, topInsetPadding.top - visibleTopHeightPx)
        lastDispatchedBottomOverlap = maxOf(0, bottomInsetPadding.bottom - visibleBottomHeightPx)
    }

    internal fun applyWebHostMargins(inPlace: Boolean = false) {
        val left = contentInsetPadding.left
        val right = contentInsetPadding.right
        val page = currentPage()
        if (usesOverlayViewport && page != null && page.supportsCompositorToolbarClipping) {
            val top = minContentTop
            val bottom = if (showSearchStrip) searchStripHeightPx + bottomInsetPadding.bottom else minContentBottom
            viewportContainer.setContentMargins(left, top, right, bottom, inPlace = inPlace)
            val maxTopDelta = if (geometry.topHeight > 0 && !inPipMode) maxOf(0, effectiveTopHeightPx - minContentTop) else 0
            val maxBottomDelta = if (showBottomToolbar && !showSearchStrip) maxOf(0, effectiveBottomHeightPx - minContentBottom) else 0
            val topVisibleDelta = maxOf(0, visibleTopHeightPx - minContentTop)
            val bottomVisibleDelta = if (!showSearchStrip) maxOf(0, visibleBottomHeightPx - minContentBottom) else 0
            val ty = topVisibleDelta.toFloat()
            if (webHostContainer.translationY != ty) webHostContainer.translationY = ty
            val dynamicMax = maxTopDelta + maxBottomDelta
            val clipping = -((maxTopDelta - topVisibleDelta) + (maxBottomDelta - bottomVisibleDelta))
            page.setDynamicToolbarMaxHeight(dynamicMax)
            page.setVerticalClipping(clipping)
            return
        }
        if (page != null && page.supportsCompositorToolbarClipping) {
            page.setDynamicToolbarMaxHeight(0)
            page.setVerticalClipping(0)
        }
        if (webHostContainer.translationY != 0f) webHostContainer.translationY = 0f
        viewportContainer.setContentMargins(left, contentTopMarginPx, right, contentBottomMarginPx, inPlace = inPlace)
    }

    private fun computeInsetsPlan(insets: WindowInsetsCompat): BrowserInsetsPolicy.Plan {
        val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
        val statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars()).toEdgeInsets()
        val navBar = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).toEdgeInsets()
        val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout()).toEdgeInsets()
        val tappable = insets.getInsets(WindowInsetsCompat.Type.tappableElement()).toEdgeInsets()
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime()).toEdgeInsets()
        val fullscreen = appFullscreen || preferences.appFlags and AppFlags.FULLSCREEN != 0
        return BrowserInsetsPolicy.resolve(
            BrowserInsetsPolicy.Input(
                statusBar = statusBar,
                navBar = navBar,
                cutout = cutout,
                tappable = tappable,
                ime = ime,
                imeVisible = imeVisible,
                hasTopToolbar = hasVisibleTopToolbar,
                hasBottomToolbar = hasVisibleBottomToolbar,
                fullscreen = fullscreen,
                pageSupportsTopSafeArea = currentPageSupportsTopSafeArea(),
                engine = engineInsets,
                topOcclusion = visibleTopHeightPx,
                bottomOcclusion = visibleBottomHeightPx,
            ),
        )
    }

    private fun resolveAndApplyWebInsets(insets: WindowInsetsCompat): WindowInsetsCompat {
        val plan = computeInsetsPlan(insets)
        applyInsetsPlan(plan)
        rememberForwardedWebInsets(plan)
        return buildWebViewWindowInsets(insets, plan)
    }

    private fun dispatchWebViewInsetsIfChanged() {
        val raw = lastRawWindowInsets ?: return
        val plan = computeInsetsPlan(raw)
        if (plan.webViewStatusBar == lastForwardedStatusBar &&
            plan.webViewNavBar == lastForwardedNavBar &&
            plan.webViewCutout == lastForwardedCutout &&
            plan.webViewImeBottom == lastForwardedImeBottom
        ) return
        rememberForwardedWebInsets(plan)
        ViewCompat.dispatchApplyWindowInsets(webHostContainer, buildWebViewWindowInsets(raw, plan))
    }

    private fun rememberForwardedWebInsets(plan: BrowserInsetsPolicy.Plan) {
        lastForwardedStatusBar = plan.webViewStatusBar
        lastForwardedNavBar = plan.webViewNavBar
        lastForwardedCutout = plan.webViewCutout
        lastForwardedImeBottom = plan.webViewImeBottom
    }

    private fun dispatchCachedWebInsets() {
        val raw = lastRawWindowInsets
        if (raw != null) {
            val forwarded = resolveAndApplyWebInsets(raw)
            ViewCompat.dispatchApplyWindowInsets(webHostContainer, forwarded)
        } else {
            requestWebInsets()
        }
    }

    private fun requestWebInsets() {
        ViewCompat.requestApplyInsets(webInsetsContainer)
    }

    private fun currentPageSupportsTopSafeArea(): Boolean =
        currentPage()?.let { pageTopSafeArea[it] == true } == true

    private fun setPageTopSafeArea(page: EnginePage, supported: Boolean) {
        val previous = pageTopSafeArea[page] == true
        pageTopSafeArea[page] = supported
        if (previous != supported && current()?.page === page) {
            dispatchCachedWebInsets()
        }
    }

    private fun detectPageTopSafeArea(page: EnginePage, url: String?) {
        if (!engineInsets.systemBarsInNonFullscreen || page.isDestroyed || !page.javaScriptEnabled) return
        if (url.isNullOrEmpty() || ResourceDocument.isInternalPage(activity, url)) {
            setPageTopSafeArea(page, false)
            return
        }
        val script = topSafeAreaDetectorTemplate
            .replace("__SECRET__", JSONObject.quote(tabs.bridgeSecret))
            .replace("__VIEW__", page.id.toString())
        page.evaluate(script)
    }

    private fun installScreenOrientationPolyfill(page: EnginePage, url: String?) {
        if (Engines.backend.id != "webview" || page.isDestroyed || !page.javaScriptEnabled) return
        if (url.isNullOrEmpty() || ResourceDocument.isInternalPage(activity, url)) return
        val supported = !customMode && VideoWindowPolicy.orientationSupported(activity)
        val script = screenOrientationTemplate
            .replace("__SECRET__", JSONObject.quote(tabs.bridgeSecret))
            .replace("__VIEW__", page.id.toString())
            .replace("__SUPPORTED__", supported.toString())
        page.evaluate(script)
    }

    private fun lockWebScreenOrientation(orientation: Int): Boolean {
        if (customMode || fullscreenVideoView == null || !VideoWindowPolicy.orientationSupported(activity)) return false
        VideoWindowPolicy.requestOrientation(activity, orientation)
        return true
    }

    private fun unlockWebScreenOrientation() {
        if (customMode) return
        val target = if (fullscreenVideoView != null) originalOrientation else preferences.resolvedScreenOrientation()
        VideoWindowPolicy.requestOrientation(activity, target)
    }

    private fun handleWebScreenOrientationLock(lock: String?) {
        if (lock.isNullOrEmpty()) {
            unlockWebScreenOrientation()
            return
        }
        val requested = when (lock) {
            "portrait" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            "portrait-primary" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            "portrait-secondary" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            "landscape" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            "landscape-primary" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            "landscape-secondary" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            "any" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            "natural" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            else -> return
        }
        lockWebScreenOrientation(requested)
    }

    private fun Insets.toEdgeInsets() = BrowserInsetsPolicy.EdgeInsets(left, top, right, bottom)
    private fun BrowserInsetsPolicy.EdgeInsets.toAndroidInsets() = Insets.of(left, top, right, bottom)

    private fun buildWebViewWindowInsets(insets: WindowInsetsCompat, plan: BrowserInsetsPolicy.Plan): WindowInsetsCompat {
        val builder = WindowInsetsCompat.Builder(insets)
            .setInsets(WindowInsetsCompat.Type.statusBars(), plan.webViewStatusBar.toAndroidInsets())
            .setInsets(WindowInsetsCompat.Type.navigationBars(), plan.webViewNavBar.toAndroidInsets())
            .setInsets(WindowInsetsCompat.Type.displayCutout(), plan.webViewCutout.toAndroidInsets())
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, plan.webViewImeBottom))
            .setVisible(WindowInsetsCompat.Type.ime(), plan.webViewImeBottom > 0)
        if (plan.webViewCutout.isEmpty) {
            builder.setDisplayCutout(null)
        } else {
            val original = insets.displayCutout
            val c = plan.webViewCutout
            if (original != null && (
                original.safeInsetLeft != c.left ||
                original.safeInsetTop != c.top ||
                original.safeInsetRight != c.right ||
                original.safeInsetBottom != c.bottom
            )) {
                builder.setDisplayCutout(
                    DisplayCutoutCompat(
                        Insets.of(c.left, c.top, c.right, c.bottom),
                        null, null, null, null,
                        Insets.NONE,
                    ),
                )
            }
        }
        return builder.build()
    }

    // --- Tab attachment & chrome sync ---

    private fun syncTabsSnapshot() {
        if (!::tabs.isInitialized) return
        tabsSnapshot = tabs.all.map { TabSnapshot(it.id, it.title, it.url, it.favicon) }
        selectedTabId = current()?.id
        tabCount = tabs.size
    }

    private fun attachSelected() {
        val tab = current()
        val web = tab?.page?.view
        if (web != null && web.parent !== webHostContainer) {
            (web.parent as? ViewGroup)?.removeView(web)
            webHostContainer.addView(web, 0, FrameLayout.LayoutParams(-1, -1))
            requestWebInsets()
        } else {
            dispatchCachedWebInsets()
        }
        for (i in webHostContainer.childCount - 1 downTo 0) {
            if (webHostContainer.getChildAt(i) !== web) webHostContainer.removeViewAt(i)
        }
        tab?.let {
            installContextMenu(it)
            installPageGestures(it)
        }
        syncTabsSnapshot()
        updateChrome()
        tab?.let { active ->
            val raw = active.page.progress
            val adjusted = if (pageTypeOf(active.page.url).isInternalDocument || isHome(active.url) || raw == 0) 120 else raw + 20
            pageProgress = adjusted
            pageColors.onCurrentPageChanged(active.page, active.internalDocumentUrl ?: active.requestedUrl)
        }
        showSniffer = preferences.showSnifferButton && tabs.hasMediaResources(current())
    }

    private fun updateChrome() {
        val tab = current()
        if (tab == null) {
            addressTitle = ""
            currentUrl = ""
            tabCount = 0
            return
        }
        currentUrl = tab.url
        addressTitle = AddressTitleFormatter.format(
            activity,
            tab.title,
            tab.url,
            preferences.urlBoxMode,
            geometry.tabBar,
            tab.page.url,
        )
        tabCount = tabs.size
        isCurrentHome = isHome(tab.url)
        isPageLoading = isPageLoading(tab)
        isPrivate = privacyPolicy.isIncognito(tab.url)
        val secureIcon = when {
            URLUtil.isHttpsUrl(tab.url) && isPrivate -> R.drawable.address_incognito
            URLUtil.isHttpsUrl(tab.url) -> R.drawable.address_lock
            else -> R.drawable.search
        }
        siteInfoIconRes = secureIcon
        siteInfoSkinKey = when (secureIcon) {
            R.drawable.address_incognito -> "ic_incognito_mode"
            R.drawable.address_lock -> "ic_lock"
            else -> "ic_search"
        }
        syncTabsSnapshot()
        updateSearchStrip()
    }

    private fun updateSearchStrip() {
        val url = visibleUrl(current())
        val enabled = !appFullscreen && preferences.appFlags and AppFlags.DISABLE_SEARCH_TOOLBAR == 0
        val providers = if (enabled && url.isNotEmpty()) {
            val disabled = preferences.searchToolBarDisabled
            val order = preferences.searchToolBarOrder
            SearchProviders(activity, preferences, database).list()
                .filter { it.id !in disabled }
                .sortedWith(compareBy { order.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE })
        } else emptyList()
        if (providers.size <= 1 || url.isEmpty()) {
            searchStripProviders = emptyList()
            searchStripMatchedIndex = -1
            applyWebHostMargins()
            return
        }
        searchStripProviders = providers
        searchStripMatchedIndex = providers.indexOfFirst { SearchStrip.extractQuery(url, it.template)?.isNotEmpty() == true }
        applyWebHostMargins()
    }

    // --- Colors & appearance ---

    private fun applyToolbarControls(colors: ToolbarColorController.Controls) {
        iconColor = colors.iconColor
        textColor = colors.textColor
        webFilterColor = colors.webFilterColor
        lightSystemBars = colors.lightSystemBars
    }

    private fun applyToolbarBackground(frame: ToolbarColorController.BackgroundFrame) {
        toolbarBgColor = frame.color
        if (!frame.onlyToolbar) {
            currentBackgroundColor = frame.color
            nativeBackgroundDrawable?.setCoverColor(frame.color)
            backgroundVersion++
        }
    }

    private fun updateNativeBrowserBackground(dark: Boolean) {
        nativeBackgroundDrawable = BrowserBackgrounds.update(activity, dark, currentBackgroundColor)
        backgroundVersion++
    }

    private fun applyAppearance() {
        val dark = night()
        val design = BackgroundDesign(
            preferences.backgroundHome,
            preferences.backgroundInfo,
            preferences.urlBarColor,
            preferences.disableHomeBackgroundDimming,
        )
        val themeKey = ThemePaletteKey(
            preferences.dynamicColor,
            activity.viaColors(dark).background.toArgb(),
        )
        val themePaletteChanged = appliedThemeKey != null && appliedThemeKey != themeKey
        if (themePaletteChanged) {
            PageColorCache.clear()
            GeneratedDocumentState.mark(GeneratedDocumentState.HOME_STYLE or GeneratedDocumentState.ABOUT)
            refreshCustomizedHome()
            refreshGeneratedDocuments()
        }
        updateNativeBrowserBackground(dark)
        val internal = currentPage()?.url?.let { pageTypeOf(it).isInternalDocument } == true
        when {
            (nightApplied != null && nightApplied != dark) || themePaletteChanged -> toolbarColors.onThemeChanged(internal)
            backgroundDesign != null && backgroundDesign != design -> toolbarColors.onHomeBackgroundChanged(internal)
        }
        current()?.let { active ->
            pageColors.onCurrentPageChanged(active.page, active.internalDocumentUrl ?: active.requestedUrl)
        }
        toolbarColors.rebindControls()
        backgroundDesign = design
        appliedThemeKey = themeKey
        nightApplied = dark
        current()?.let { active ->
            val raw = active.page.progress
            val adjusted = if (pageTypeOf(active.page.url).isInternalDocument || isHome(active.url) || raw == 0) 120 else raw + 20
            pageProgress = adjusted
        }
        onThemeRefresh?.invoke()
        updateChrome()
    }

    // --- Navigation, gestures & browser actions ---

    private fun installPageGestures(tab: BrowserTab) {
        val page = tab.page
        val gesture = PageGestureController(
            density = activity.resources.displayMetrics.density,
            canStart = { !gameMode.enabled && behavior.backForwardGesture && page.edgeGestureReady && !(customMode && appFullscreen && !toolbarsShown) },
            signal = {
                val edge = !page.canScrollHorizontally(1) && !page.canScrollHorizontally(-1)
                12 or (if (edge && (tabs.canGoBack(tab) || !isHome(tab.url))) 1 else 0) or
                    (if (edge && (tabs.canGoForward(tab) || tabs.canRecoverClosedTab)) 2 else 0)
            },
            onGesture = { direction ->
                when (direction) {
                    1 -> if (customMode) goBack() else browserBack()
                    2 -> browserForward(tab)
                    4 -> hideToolbars()
                    8 -> if (!appFullscreen && preferences.fullScreenMode != FullScreenMode.HIDE_ALL) showToolbars()
                }
            },
            onPreviewState = { direction, tx, alpha ->
                edgeGestureDirection = direction
                edgeGestureTranslationX = tx
                edgeGestureAlpha = alpha
            },
        )
        pageGesture = gesture
        pageGestureOrientation = activity.resources.configuration.orientation
        page.view.setOnTouchListener { target, event -> gesture.onTouch(target, event) }
    }

    private fun performBrowserAction(action: BrowserAction) {
        val view = currentPage()
        when (action) {
            BrowserAction.NONE -> Unit
            BrowserAction.RELOAD -> current()?.let(::stopOrReload)
            BrowserAction.SCROLL_TOP -> view?.pageUp(true)
            BrowserAction.SCROLL_BOTTOM -> view?.pageDown(true)
            BrowserAction.ADDRESS_INPUT -> { showToolbars(); showAddressInput() }
            BrowserAction.NEW_TAB -> newTab()
            BrowserAction.ADD_BOOKMARK -> editBookmark()
            BrowserAction.BOOKMARKS, BrowserAction.BOOKMARKS_DIALOG -> showBookmarks()
            BrowserAction.HISTORY -> showHistory()
            BrowserAction.CLOSE_TAB -> current()?.let(::closeTab)
            BrowserAction.PREVIOUS_TAB, BrowserAction.NEXT_TAB -> if (tabs.size > 0) {
                dismissBrowserOverlay()
                val index = tabs.all.indexOf(current())
                tabs.selectAt((index + if (action == BrowserAction.PREVIOUS_TAB) tabs.size - 1 else 1) % tabs.size)
                attachSelected()
            }
            BrowserAction.GO_BACK -> browserBack()
            BrowserAction.GO_FORWARD -> browserForward()
            BrowserAction.FIND -> showFind()
            BrowserAction.TRANSLATE -> showTranslation()
            BrowserAction.CLOSE_ALL_TABS -> confirmCloseAllTabs()
            BrowserAction.PAGE_UP -> view?.pageUp(false)
            BrowserAction.PAGE_DOWN -> view?.pageDown(false)
            BrowserAction.SAVE_PAGE -> savePage()
            BrowserAction.VIEW_SOURCE -> performMenuAction(BrowserMenuItem.VIEW_SOURCE)
            BrowserAction.FIND_NEXT, BrowserAction.FIND_PREVIOUS -> view?.findNext(action == BrowserAction.FIND_NEXT)
            BrowserAction.TABS -> showTabs()
            BrowserAction.READ_ALOUD -> readAloud()
            BrowserAction.READER_MODE -> currentPage()?.let { web -> ReaderMode(activity).detectPrepared(web) { state -> changeReaderMode(!state.isActive) } }
            BrowserAction.SETTINGS -> navigator?.push(ViaRoute.Settings)
            BrowserAction.DUPLICATE_TAB -> current()?.let { newTab(it.url) }
            BrowserAction.DOWNLOADS -> showDownloads()
        }
    }

    private fun showMenu() {
        if (dismissBrowserOverlay()) return
        val activeTab = current()
        val url = activeTab?.page?.url ?: activeTab?.url.orEmpty()
        val state = BrowserMenuRuntimeState(
            incognito = privacyPolicy.enabled,
            fullscreen = preferences.appFlags and AppFlags.FULLSCREEN != 0,
            gameMode = gameMode.menuEnabled,
            readerState = ReaderState.UNAVAILABLE,
        )
        activeOverlay = BrowserOverlayState.Menu(url = url, runtimeState = state)
        currentPage()?.let { web ->
            ReaderMode(activity).detectPrepared(web) { readerState ->
                val open = activeOverlay as? BrowserOverlayState.Menu
                if (open != null) {
                    activeOverlay = open.copy(runtimeState = open.runtimeState.copy(readerState = readerState))
                }
            }
        }
    }

    private fun performMenuLongPress(item: BrowserMenuItem, active: Boolean) {
        when (item) {
            BrowserMenuItem.EXTENSIONS -> if (extensionHost != null) navigator?.push(ViaRoute.ExtensionSettings)
            else ViaToast.show(activity, R.string.extensions_unavailable)
            BrowserMenuItem.NIGHT_MODE -> navigator?.push(ViaRoute.NightModeSettings)
            BrowserMenuItem.BOOKMARKS -> showCompactBookmarks = true
            BrowserMenuItem.HISTORY -> {
                worker.execute {
                    val target = HistoryDocument.write(activity, preferences, history)
                    runOnUiSafe {
                        if (UrlInputText.isInternalDocument(currentPage()?.url.orEmpty(), activity.filesDir.path)) {
                            navigate(target)
                        } else newTab(target)
                    }
                }
            }
            BrowserMenuItem.DOWNLOADS -> BrowserMenuChoices.downloadManager(activity)
            BrowserMenuItem.SHARE -> BrowserMenuChoices.external(activity, current()?.let { it.page.url ?: it.url })
            BrowserMenuItem.ADD_BOOKMARK -> current()?.let { AddToHomeScreen.show(activity, it.page.url ?: it.url, it.title) }
            BrowserMenuItem.DESKTOP_MODE -> BrowserMenuChoices.userAgent(activity, current()?.let { it.page.url ?: it.url }) { reload ->
                reloadTabPreferences()
                if (reload) current()?.let(::stopOrReload)
            }
            BrowserMenuItem.TOOLS -> showNetworkLog(true)
            BrowserMenuItem.SETTINGS -> navigator?.push(ViaRoute.MenuCustomization)
            BrowserMenuItem.TRANSLATE -> showTranslation(true)
            BrowserMenuItem.FULLSCREEN -> navigator?.push(ViaRoute.ToolbarSettings)
            BrowserMenuItem.USER_AGENT -> navigator?.push(ViaRoute.UserAgentSettings)
            BrowserMenuItem.NETWORK_LOG, BrowserMenuItem.MARK -> navigator?.push(ViaRoute.CustomFilters)
            BrowserMenuItem.SITE_SETTINGS -> navigator?.push(ViaRoute.GlobalSiteSettings)
            BrowserMenuItem.SCRIPTS -> navigator?.push(ViaRoute.ScriptSettings())
            BrowserMenuItem.BLOCK_ADS -> navigator?.push(ViaRoute.BlockAdsSettings)
            BrowserMenuItem.TEXT_SIZE -> navigator?.push(ViaRoute.WebTextSizeSettings)
            BrowserMenuItem.READ_ALOUD -> showReadAloudDialog = true
            BrowserMenuItem.READER_MODE -> if (!active) navigator?.push(ViaRoute.ReaderSettings) else toggleSiteInfo()
            else -> Unit
        }
    }

    private fun performMenuAction(item: BrowserMenuItem, active: Boolean = false) {
        when (item) {
            BrowserMenuItem.EXTENSIONS -> extensionHost?.showActions(current()?.page)
                ?: ViaToast.show(activity, R.string.extensions_unavailable)
            BrowserMenuItem.FREE_COPY -> {
                if (currentPage()?.javaScriptEnabled == true) {
                    adMarker.close()
                    activeOverlay = BrowserOverlayState.FreeCopy
                } else toast(text(R.string.cannot_work_javascript_is_blocked))
            }
            BrowserMenuItem.NIGHT_MODE -> {
                val systemNight = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                preferences.setNightMode(!night(), systemNight)
                GeneratedDocumentState.initialize(preferences)
                GeneratedDocumentState.mark(GeneratedDocumentState.ALL_DOCUMENTS)
                if (preferences.isNightMode == systemNight) toast(text(R.string.follow_system_dark_mode_on))
                onNightThemeChanged(preferences.isNightMode)
            }
            BrowserMenuItem.BOOKMARKS -> showRecordsPage(0)
            BrowserMenuItem.HISTORY -> showRecordsPage(1)
            BrowserMenuItem.DOWNLOADS -> showDownloads()
            BrowserMenuItem.INCOGNITO -> toggleIncognitoMode()
            BrowserMenuItem.SHARE -> sharePage()
            BrowserMenuItem.ADD_BOOKMARK -> editBookmark()
            BrowserMenuItem.DESKTOP_MODE -> {
                preferences.webFlags = preferences.webFlags xor WebFlags.DESKTOP_MODE
                val desktop = preferences.webFlags and WebFlags.DESKTOP_MODE != 0L
                toast(activity.getString(if (desktop) R.string.is_on else R.string.is_off, text(R.string.action_pcview)))
                reloadTabPreferences()
                current()?.let { tab ->
                    val url = tab.page.url ?: tab.url
                    if (!ResourceDocument.isInternalPage(activity, url)) {
                        val metrics = activity.resources.displayMetrics
                        val screen = activity.resources.configuration.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK
                        val tablet = (screen == Configuration.SCREENLAYOUT_SIZE_LARGE || screen == Configuration.SCREENLAYOUT_SIZE_XLARGE) &&
                            hypot(metrics.widthPixels / metrics.xdpi, metrics.heightPixels / metrics.ydpi) >= 7f
                        val target = DesktopUrlAdapter.adapt(url, desktop || tablet)
                        if (!target.isNullOrEmpty()) {
                            PageColorCache.remove(target)
                            navigate(target)
                        } else reloadTab(tab)
                    }
                }
            }
            BrowserMenuItem.TOOLS -> Unit
            BrowserMenuItem.SETTINGS -> navigator?.push(ViaRoute.Settings)
            BrowserMenuItem.FIND -> showFind()
            BrowserMenuItem.SAVE_PAGE -> savePage()
            BrowserMenuItem.SAVED_PAGES -> showRecordsPage(2)
            BrowserMenuItem.TRANSLATE -> showTranslation()
            BrowserMenuItem.VIEW_SOURCE -> current()?.let { it.page.url ?: it.url }?.takeIf { it.isNotEmpty() }?.let { newTab("view-source:$it") }
            BrowserMenuItem.FULLSCREEN -> mainHandler.postDelayed({
                if (destroyed) return@postDelayed
                val enabled = preferences.appFlags and AppFlags.FULLSCREEN == 0
                preferences.appFlags = preferences.appFlags xor AppFlags.FULLSCREEN
                setWindowFullscreen(activity, appFullscreen || enabled)
                configureBrowserLayout()
                toast(activity.getString(if (enabled) R.string.is_on else R.string.is_off, text(R.string.action_fullscreen)))
            }, 100L)
            BrowserMenuItem.IMAGES -> BrowserMenuChoices.images(activity) { reloadTabPreferences() }
            BrowserMenuItem.RESOURCE_SNIFFER -> showNetworkLog(true)
            BrowserMenuItem.USER_AGENT -> BrowserMenuChoices.userAgent(activity, current()?.let { it.page.url ?: it.url }) { reload ->
                reloadTabPreferences()
                if (reload) current()?.let(::stopOrReload)
            }
            BrowserMenuItem.NETWORK_LOG -> showNetworkLog(false)
            BrowserMenuItem.MARK -> currentPage()?.let { adMarker.start(it) }
            BrowserMenuItem.ADD_TO_HOME -> current()?.let { AddToHomeScreen.show(activity, it.page.url ?: it.url, it.title) }
            BrowserMenuItem.RELOAD -> current()?.let(::stopOrReload)
            BrowserMenuItem.SCAN_QR -> navigator?.push(ViaRoute.QrScanner)
            BrowserMenuItem.SITE_SETTINGS -> openCurrentSiteSettings()
            BrowserMenuItem.SCRIPTS -> {
                val url = current()?.let { it.page.url ?: it.url }.orEmpty()
                val matched = URLUtil.isNetworkUrl(url) &&
                    ScriptStore(activity).use { store -> store.list().any { it.id >= 0 && it.appliesTo(url) } }
                if (!preferences.scriptsEnabled) {
                    preferences.scriptsEnabled = true
                    if (matched) current()?.let(::stopOrReload)
                    toast(text(R.string.scripts_enabled))
                } else if (matched) showPageScripts()
                else navigator?.push(ViaRoute.ScriptSettings())
            }
            BrowserMenuItem.BLOCK_ADS -> {
                preferences.adBlocking = !preferences.adBlocking
                reloadTabPreferences()
                toast(activity.getString(if (preferences.adBlocking) R.string.is_on else R.string.is_off, text(R.string.block_ads)))
            }
            BrowserMenuItem.TEXT_SIZE -> TextZoomDialogs.showBrowser(activity, { currentPage() }, onChanged = { reloadTabPreferences() })
            BrowserMenuItem.ORIENTATION -> ScreenOrientationMenu.show(activity)
            BrowserMenuItem.CLEAR_DATA -> showClearDataDialog()
            BrowserMenuItem.PRINT -> BrowserPrinting.print(activity, currentPage())
            BrowserMenuItem.READ_ALOUD -> readAloud()
            BrowserMenuItem.CUSTOMIZE_MENU -> navigator?.push(ViaRoute.MenuCustomization)
            BrowserMenuItem.READER_MODE -> changeReaderMode(!active)
            BrowserMenuItem.OPEN_WITH -> BrowserMenuChoices.external(activity, current()?.let { it.page.url ?: it.url })
            BrowserMenuItem.GAME_MODE -> gameMode.toggle()
            BrowserMenuItem.ADD_FAVORITE -> current()?.let {
                val url = it.page.url ?: it.url
                val internal = ResourceDocument.isInternalPage(activity, url)
                openFavoriteEditor(if (internal) "https://" else url, if (internal) null else it.page.title)
            }
        }
    }

    private fun showClearDataDialog() {
        val categories = ClearDataCategory.entries
        val dataLabels = categories.map { category ->
            text(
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
        }.toTypedArray()
        val selected = categories.indices.filter { categories[it] in preferences.clearData }.toIntArray()
        ViaDialog(activity).title(R.string.clear_data).multipleChoice(dataLabels, selected)
            .negative(android.R.string.cancel)
            .positive(android.R.string.ok) { _, result ->
                val chosenIndices = result.selected ?: IntArray(0)
                val chosen = buildSet {
                    for (i in chosenIndices) categories.getOrNull(i)?.let(::add)
                }
                preferences.clearData = chosen
                if (BrowserDataCleaner(activity, database).clearManual(chosen)) {
                    toast(text(R.string.data_cleared))
                }
            }.show()
    }

    private fun toggleIncognitoMode() {
        if (!privacyPolicy.enabled) {
            privacyPolicy.enabled = true
            GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
            tabBounceTrigger++
            ViaToast.makeText(activity, R.string.incognito_on, ViaToast.LENGTH_SHORT).show()
            reloadTabPreferences()
            updateChrome()
            return
        }
        val selected = current()
        val outsideHome = selected != null && !isConfiguredHome(selected)
        val complex = tabs.size > 1 || tabs.canGoBack() || outsideHome || tabs.canGoForward() || tabs.canRecoverClosedTab
        fun disable(keepTabs: Boolean) {
            if (!keepTabs) {
                val previous = tabs.all
                tabs.createTab(preferences.home, select = true, clearClosedTabRecovery = false)
                restoring = true
                try { previous.asReversed().forEach { closeTab(it, attach = false) } } finally { restoring = false }
                sessionWorker.execute { clearOpenSessionMarkers() }
            }
            privacyPolicy.enabled = false
            GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
            ViaToast.makeText(activity, R.string.incognito_off, ViaToast.LENGTH_SHORT).show()
            reloadTabPreferences()
            if (keepTabs) updateChrome() else attachSelected()
        }
        if (complex) {
            ViaDialog(activity).title(R.string.title_close_all_tabs)
                .message(R.string.message_close_all_tabs_before_disabling_incognito_mode)
                .positive(R.string.action_close) { _, _ -> disable(false) }
                .negative(R.string.action_keep) { disable(true) }
                .show()
        } else disable(true)
    }

    fun exitBrowser() {
        if (preferences.appFlags and AppFlags.INCOGNITO_EXIT_CONFIRMED == 0 && privacyPolicy.enabled &&
            (tabs.size > 1 || current()?.let { !isConfiguredHome(it) } == true)
        ) {
            ViaDialog(activity).title(R.string.exit).message(R.string.exit_message_if_incognito_mode_is_on)
                .check(R.string.dont_remind_me_again, false)
                .positive(R.string.exit) { _, result ->
                    if (result.checked) preferences.appFlags = preferences.appFlags or AppFlags.INCOGNITO_EXIT_CONFIRMED
                    clearPendingRestorePrompt()
                    activity.finish()
                }.negative(android.R.string.cancel).show()
        } else {
            clearPendingRestorePrompt()
            activity.finish()
        }
    }

    // --- Overlays & screens ---

    private fun showAddressInput(prefill: String? = null) {
        if (!isBrowserRouteTop()) return
        val activeTab = current()
        val editableUrl = activeTab?.url?.takeUnless { it.isBlank() || isLocal(it) }
        val top = geometry.mode != ToolbarLayoutMode.SIMPLE_BOTTOM && geometry.mode != ToolbarLayoutMode.TWO_ROW_BOTTOM
        val toolbarColor = toolbarColors.currentColor
        val colored = toolbarColor != 0 && !night()
        val searchMatch = if (prefill.isNullOrEmpty()) {
            val url = editableUrl.orEmpty()
            val order = preferences.searchToolBarOrder
            val providers = SearchProviders(activity, preferences, database).list()
                .sortedWith(compareBy { order.indexOf(it.id).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE })
            if (providers.size > 1 && UrlResolver.isHttpUrl(url)) {
                providers.firstNotNullOfOrNull { provider ->
                    UrlInputText.extractSearch(url, provider.template)
                        ?.takeIf(String::isNotEmpty)?.let { provider to it }
                }
            } else null
        } else null
        navigator?.push(
            ViaRoute.UrlInput(
                title = prefill.orEmpty(),
                url = if (prefill.isNullOrEmpty()) editableUrl.orEmpty() else "",
                keyword = searchMatch?.second.orEmpty(),
                searchEngine = searchMatch?.first?.id,
                barAtTop = top,
                colored = colored,
                backgroundColor = toolbarColor,
                rounded = top && !colored && nativeBackgroundDrawable?.hasImage == true,
                incognito = isPrivate,
                tabId = activeTab?.id ?: -1L,
            ),
        )
    }

    private fun showTabs() {
        if (!initialized || !isBrowserRouteTop()) return
        if (dismissBrowserOverlay()) return
        activeOverlay = BrowserOverlayState.TabSheet
    }

    private fun showFind(initialText: String? = null) {
        val current = activeOverlay as? BrowserOverlayState.FindInPage
        activeOverlay = BrowserOverlayState.FindInPage(
            initialText = initialText,
            activeMatch = current?.activeMatch ?: -1,
            totalMatches = current?.totalMatches ?: 0,
            nonce = overlayNonce++,
        )
    }

    private fun showTranslation(extended: Boolean = false, fallback: Boolean = false) {
        val translator = PageTranslation(
            activity,
            { currentPage() },
            { currentPage()?.url },
            tabs.bridgeSecret,
            openPage = { url ->
                val next = tabs.indexOf(current()) + 1
                tabs.createTab(url, select = true)
                tabs.move(tabs.size - 1, next.coerceAtMost(tabs.size - 1))
                attachSelected()
            },
            openTextTranslation = ::showTextTranslation,
        )
        if (extended || fallback) translator.show(extended) else translator.translate()
    }

    private fun showTextTranslation(text: String?) {
        activeOverlay = BrowserOverlayState.TextTranslation(initialText = text, nonce = overlayNonce++)
    }

    private fun toggleSiteInfo() {
        if (activeOverlay is BrowserOverlayState.ReaderTools) {
            dismissBrowserOverlay()
            return
        }
        val tab = current() ?: return
        val web = tab.page
        val sourceUrl = web.url?.takeIf(String::isNotBlank) ?: tab.internalDocumentUrl ?: tab.url
        val network = ReaderPageTools.isNetworkPage(sourceUrl)
        val url = if (network) sourceUrl else AddressTitleFormatter.unwrapErrorUrl(sourceUrl).orEmpty()
        val title = AddressTitleFormatter.formatPageTitle(web.title?.takeIf(String::isNotEmpty) ?: tab.title, url)
        val pageFlags = (if (network && web.certificate != null) PageToolsFlags.HAS_SSL else 0) or
            (if (network && UrlResolver.siteKey(url)?.let { siteConfigurations.get(it)?.isEnabled } == true) PageToolsFlags.SITE_CONFIG_ENABLED else 0)
        val isHomepage = toolbarColors.usesDefaultBackground && nativeBackgroundDrawable?.hasImage == true
        activeOverlay = BrowserOverlayState.ReaderTools(
            pageUrl = url,
            pageTitle = title,
            flags = pageFlags,
            readerState = ReaderState.UNAVAILABLE,
            homepage = isHomepage,
        )
        if (web.view.isShown) {
            ReaderMode(activity).detectPrepared(web) { state ->
                val open = activeOverlay as? BrowserOverlayState.ReaderTools
                if (open != null) activeOverlay = open.copy(readerState = state)
            }
        }
    }

    private fun showPageScripts() {
        val tab = current() ?: return
        tabs.scriptMenuState(tab) { result ->
            val decoded = runCatching { JSONTokener(result).nextValue() }.getOrNull()
            val menus = runCatching { JSONObject(decoded as? String ?: "{}") }.getOrDefault(JSONObject())
            val url = (tab.page.url ?: tab.url).takeUnless { ResourceDocument.isInternalPage(activity, it) }.orEmpty()
            pageScriptsRequest = PageScriptsRequest(url = url, menusJson = menus.toString())
        }
    }

    private fun editBookmark(existing: BookmarkItem? = current()?.let { bookmarks.findByUrl(it.url) }) {
        val tab = current() ?: return
        val url = tab.page.url?.takeIf(String::isNotBlank) ?: tab.url
        val internal = url.isEmpty() || isLocal(url) || ResourceDocument.isInternalPage(activity, url)
        bookmarkEditRequest = BookmarkEditRequest(
            bookmarkId = existing?.id?.takeUnless { internal },
            initialUrl = if (internal) "https://" else url,
            initialTitle = if (internal) "" else tab.title,
            reloadInternalOnSave = false,
        )
    }

    private fun editBookmarkRow(link: String) {
        val internal = ResourceDocument.isInternalPage(activity, link)
        val existing = if (internal) null else bookmarks.findByUrl(link)
        bookmarkEditRequest = BookmarkEditRequest(
            bookmarkId = existing?.id,
            initialUrl = if (internal) "https://" else link,
            initialTitle = existing?.title.orEmpty(),
            reloadInternalOnSave = true,
        )
    }

    private fun openFavoriteEditor(url: String, title: String? = null) {
        if (url.isEmpty()) return
        favoriteEditorRequest = FavoriteEditorRequest(url = url, title = title.orEmpty())
    }

    private fun showBookmarks(folder: String = "", query: String = "") {
        navigator?.push(ViaRoute.Records(initialTab = 0, folder = folder, query = query))
    }

    private fun showHistory(query: String = "") {
        navigator?.push(ViaRoute.Records(initialTab = 1, query = query))
    }

    private fun showRecordsPage(initialTab: Int) {
        navigator?.push(ViaRoute.Records(initialTab = initialTab))
    }

    private fun showDownloads() {
        if (ExternalDownloadManagers.openDownloads(activity, preferences.downloadManager)) return
        navigator?.push(ViaRoute.Downloads)
    }

    private fun openCurrentSiteSettings(flags: Int = SiteChangeFlags.LIVE_TEXT_ZOOM) {
        val url = current()?.let { it.page.url?.takeIf(String::isNotBlank) ?: it.url }.orEmpty()
        val domain = DocumentPolicy.authority(url)
        if (url.isEmpty() || isLocal(url)) navigator?.push(ViaRoute.GlobalSiteSettings)
        else if (domain.isNotEmpty()) navigator?.push(ViaRoute.SiteSettings(domain = domain, flags = flags))
    }

    private fun showSearchEngineSelector() {
        val providers = SearchProviders(activity, preferences, database)
        val options = providers.list()
        if (options.isEmpty()) return
        val currentId = preferences.searchProvider
        ViaDialog(activity).title(R.string.search)
            .singleChoice(options.map { it.name }.toTypedArray(), options.indexOfFirst { it.id == currentId }) { index ->
                val selected = options.getOrNull(index) ?: return@singleChoice
                if (selected.id != currentId) {
                    providers.selectDefault(selected.id)
                }
            }.show()
    }

    // --- Read aloud ---

    private fun readAloud() {
        val tab = current() ?: return
        val web = tab.page
        if (!web.view.isShown) return
        if (!web.javaScriptEnabled) { toast(text(R.string.cannot_work_javascript_is_blocked)); return }
        val controller = readAloudController ?: ReadAloudController.get(activity).also {
            readAloudController = it
            it.addListener(readAloudListener)
        }
        if (controller.initializationFailed) { toast(text(R.string.tts_failed_to_initialize)); return }
        toast(text(R.string.wait_a_moment))
        ReaderMode(activity).extractSentences(tab.page) { sentences ->
            if (sentences.isEmpty()) toast(text(R.string.cannot_read_this_page_aloud))
            else controller.start(web.url.orEmpty(), web.title.orEmpty(), sentences)?.let { task ->
                readAloudTaskId = task.id
                updateReadAloudState(task)
                ViaToast.show(activity, R.string.start_reading_aloud, actionText = R.string.view_downloads) {
                    showReadAloudDialog = true
                }
            }
        }
    }

    private fun updateReadAloudState(task: ReadAloudTask?) {
        val active = task != null && !task.isFinished && task.id == readAloudTaskId
        readAloudVisible = active
        readAloudPlaying = active && task.isPlaying
    }

    // --- Reader mode ---

    private fun updateReaderColor(web: EnginePage, active: Boolean) {
        if (active) {
            pageColors.setPageAccentColor(web, preferences.readerThemeColor.takeUnless { it == 0 } ?: -1)
        } else {
            PageColorCache.remove(web.url)
            pageColors.setAccentColor(web, -1)
            toolbarColors.setPageColor(-1, false)
        }
    }

    private fun changeReaderMode(show: Boolean) {
        val web = currentPage() ?: return
        val reader = ReaderMode(activity)
        if (!show) {
            if (!web.javaScriptEnabled) { toast(text(R.string.cannot_work_javascript_is_blocked)); return }
            reader.exit(web) { updateReaderColor(web, false); toast(text(R.string.reader_is_hidden)) }
        } else reader.showFromMenu(web) { result ->
            when (result) {
                ReaderShowOutcome.SHOWN -> {
                    reader.applyStyle(web, preferences.readerThemeColor, preferences.readerTextSize, preferences.readerCustomCss.orEmpty())
                    updateReaderColor(web, true)
                    toast(text(R.string.reader_is_shown))
                }
                ReaderShowOutcome.NOT_READY -> toast(text(R.string.the_page_has_not_fully_loaded))
                ReaderShowOutcome.JS_BLOCKED -> toast(text(R.string.cannot_work_javascript_is_blocked))
                ReaderShowOutcome.UNSUPPORTED_URL -> toast(text(R.string.cannot_work))
            }
        }
    }

    // --- Tab operations & navigation ---

    fun navigate(value: String, targetTab: BrowserTab? = null) {
        if (!::tabs.isInitialized) return
        val input = UrlResolver.trimInput(value)
        if (input.isEmpty()) {
            updateChrome()
            return
        }
        if (!dispatchInternalCommand(input)) {
            val parsed = UrlParser(input)
            val resolved = UrlResolver.resolveInput(input, preferences.effectiveSearchUrl())
            if (resolved != null) {
                if (!parsed.isValid) {
                    recordSearchQuery(input)
                } else if (UrlResolver.isExternalScheme(resolved) && requestExternalApp(resolved, fromUserInput = true)) {
                    updateChrome()
                    return
                }
                val created = targetTab == null && current() == null
                val destination = targetTab?.takeIf { tabs.contains(it.id) } ?: current() ?: tabs.ensureInitialTab()
                tabs.navigate(destination, resolved)
                if (created) attachSelected()
            }
        }
        updateChrome()
    }

    private fun newTab(url: String? = null) {
        tabs.createTab(
            url ?: preferences.home,
            select = true,
            clearClosedTabRecovery = url != null,
            insertIndex = if (url == null) tabs.size else tabs.indexOf(current()) + 1,
        )
        attachSelected()
    }

    private fun confirmCloseAllTabs() {
        ViaDialog(activity).title(R.string.title_close_all_tabs).message(R.string.message_close_all_tabs)
            .positive(R.string.action_close) { _, _ -> closeAllTabs() }
            .negative(R.string.action_keep).show()
    }

    private fun closeAllTabs() {
        mainHandler.removeCallbacks(debouncedSessionPersist)
        val previous = tabs.all
        tabs.createTab(preferences.home, select = true, clearClosedTabRecovery = false)
        val snapshot = tabs.captureSessionSnapshot(captureSelected = true)
        val closedIds = previous.map { it.sessionId }
        pendingSessionPersist = sessionWorker.submit {
            sessions.replaceOpen(snapshot.writeFiles())
            closedIds.forEach(sessions::markClosed)
        }
        restoring = true
        try { previous.forEach { tabs.close(it.id) } } finally { restoring = false }
        attachSelected()
    }

    private fun closeTabsToLeft(index: Int) {
        tabs.all.take(index).toList().forEach(::closeTab)
        attachSelected()
    }

    private fun closeTabsToRight(index: Int) {
        tabs.all.drop(index + 1).toList().forEach(::closeTab)
        attachSelected()
    }

    private fun closeTab(tab: BrowserTab) = closeTab(tab, attach = true)

    private fun closeTab(tab: BrowserTab, attach: Boolean) {
        val returnToCaller = consumeExternalIntentClose(tab)
        val wasSelected = current()?.id == tab.id
        val snapshot = tabs.captureClosedSession(tab)
        val generation = if (snapshot != null) tabs.beginClosedTabWrite() else null
        val closedId = tab.sessionId
        val label = tab.title.takeIf(String::isNotEmpty) ?: run {
            val domain = AddressTitleFormatter.domain(tab.url)
            val short = when {
                domain.startsWith("m.") && domain.indexOf('.', 2) >= 0 -> domain.substring(2)
                domain.startsWith("www.") && domain.indexOf('.', 4) >= 0 -> domain.substring(4)
                else -> domain
            }
            if (tab.url.isNotEmpty()) short else text(R.string.untitled)
        }
        sessionWorker.execute {
            if (snapshot == null) deleteSession(closedId)
            else {
                val row = snapshot.writeFiles().single()
                val duplicates = sessions.listClosed().filter { it.url == row.url && it.id != row.id }
                if (sessions.save(row) && sessions.markClosed(closedId)) {
                    duplicates.forEach { it.filePath?.let { path -> File(path).delete() } }
                    runOnUiSafe {
                        tabs.completeClosedTabWrite(generation!!, closedId)
                        if (preferences.showUndoCloseTab) {
                            ViaToast.show(
                                activity,
                                activity.getString(R.string.closed_tab, label.take(128)),
                                ViaToast.LENGTH_LONG,
                                text(R.string.undo),
                                singleLine = true,
                            ) { restoreClosedTab(closedId, wasSelected) }
                        }
                    }
                }
            }
        }
        val replacingLastTab = tabs.size == 1 && !returnToCaller
        tabs.close(tab.id, allowLast = returnToCaller || replacingLastTab)
        if (returnToCaller) {
            if (tabs.size > 0) activity.moveTaskToBack(true) else activity.finish()
            return
        }
        if (replacingLastTab) {
            tabs.createTab(preferences.home, select = true, clearClosedTabRecovery = false)
        }
        if (attach) attachSelected()
    }

    private fun browserBack() {
        val tab = current() ?: return
        if (!tabs.goBack(tab) && !isHome(tab.url)) closeTab(tab)
    }

    private fun browserForward(tab: BrowserTab? = current()) {
        if (tabs.goForward(tab)) return
        tabs.consumeClosedTabRecovery()?.let { restoreClosedTab(it, true) }
    }

    private fun restoreClosedTab(id: String, select: Boolean) {
        sessionWorker.execute {
            val row = sessions.find(id) ?: return@execute
            val state = SessionState.read(row.filePath)
            runOnUiSafe {
                tabs.restoreSessionTab(row, select, state)
                val reopened = row.copy(
                    flags = (row.flags and 7.inv()) or privacyPolicy.openSessionFlags(row.url, false),
                    lastVisitedAt = System.currentTimeMillis(),
                )
                sessionWorker.execute { sessions.save(reopened) }
                attachSelected()
            }
        }
    }

    private fun stopOrReload(tab: BrowserTab) {
        if (isPageLoading(tab)) {
            tab.page.stopLoading()
            if (current()?.id == tab.id) {
                pageProgress = 120
                isPageLoading = false
            }
        } else {
            reloadTab(tab)
        }
    }

    private fun reloadTab(tab: BrowserTab) {
        PageColorCache.remove(tab.page.url ?: tab.url)
        tabs.reload(tab)
    }

    private fun reloadTabPreferences() {
        tabs.reloadPreferences()
        GeneratedDocumentState.clear(GeneratedDocumentState.PAGE_SETTINGS)
    }

    // --- Context menu on page elements ---

    private fun installContextMenu(tab: BrowserTab) {
        tab.page.setContextMenuHandler(object : ContextMenuHandler {
            override val enabled get() = !gameMode.enabled
            override fun onContextMenu(target: ContextTarget) {
                val link = UrlResolver.unwrapErrorJump(target.linkUrl) ?: target.linkUrl ?: ""
                showElementMenu(target.rawX, target.rawY, link, target.srcUrl, target.title, secondPass = false)
            }
        })
    }

    private fun showElementMenu(rawX: Int, rawY: Int, link: String, src: String?, title: String?, secondPass: Boolean) {
        val tab = current() ?: return
        val pageUrl = tab.page.url ?: tab.url
        val pageType = pageTypeOf(pageUrl)
        if ((pageType == InternalPageType.EMPTY || pageType == InternalPageType.IMAGES) && !src.isNullOrEmpty()) {
            requestDownload(tab, src, tab.page.userAgent, "attachment", if (URLUtil.isNetworkUrl(src)) "image/*" else null, -1)
            return
        }
        if (link.isEmpty() && src.isNullOrEmpty() || pageType == InternalPageType.HOMEPAGE && link == pageUrl) return
        if (pageType == InternalPageType.EXTERNAL && fullscreenVideoView == null) dispatchElementContextMenu(tab, rawX, rawY)
        val items = mutableListOf<Pair<ElementMenuAction, String>>()
        if (!customMode && URLUtil.isNetworkUrl(link)) {
            items += ElementMenuAction.Customizable(ContextMenuItem.OPEN_IN_BACKGROUND) to text(R.string.action_open_in_background)
            items += ElementMenuAction.Customizable(ContextMenuItem.OPEN_IN_NEW) to text(R.string.action_open_in_new)
        }
        var base = 2
        when (pageType) {
            InternalPageType.HOMEPAGE -> if (src == null) {
                items += ElementMenuAction.Internal(InternalElementAction.SORT_FAVORITES) to text(R.string.sort)
                items += ElementMenuAction.Internal(InternalElementAction.EDIT_FAVORITE) to text(R.string.action_edit)
                items += ElementMenuAction.Internal(InternalElementAction.DELETE_FAVORITE) to text(R.string.action_delete)
                base = 3
            } else base = elementImageRows(items, src, title, pageUrl)
            InternalPageType.HISTORY -> {
                items += ElementMenuAction.Internal(InternalElementAction.DELETE_HISTORY_ITEM) to text(R.string.action_delete)
                items += ElementMenuAction.Internal(InternalElementAction.CLEAR_HISTORY) to text(R.string.action_delete_all)
            }
            InternalPageType.BOOKMARKS, InternalPageType.FOLDER -> if (link.isNotEmpty() && !link.endsWith('=')) {
                val folderRow = link.startsWith("v://bookmarks", true)
                items += ElementMenuAction.Internal(if (folderRow) InternalElementAction.EDIT_BOOKMARK_FOLDER else InternalElementAction.EDIT_BOOKMARK) to text(R.string.action_edit)
                if (!folderRow) items += ElementMenuAction.Internal(InternalElementAction.ADD_BOOKMARK_TO_HOME) to text(R.string.action_add_to_homepage)
                items += ElementMenuAction.Internal(if (folderRow) InternalElementAction.DELETE_BOOKMARK_FOLDER else InternalElementAction.DELETE_BOOKMARK) to text(R.string.action_delete)
                base = items.size - (if (!customMode && URLUtil.isNetworkUrl(link)) 2 else 0)
            } else base = 0
            InternalPageType.SAVED_PAGES -> {
                items += ElementMenuAction.Internal(InternalElementAction.DELETE_SAVED_PAGE) to text(R.string.action_delete)
                base = 1
            }
            InternalPageType.LOG, InternalPageType.RESOURCES -> {
                val resourceRows = resourceDocumentActions.rows(link, pageType == InternalPageType.RESOURCES, adBlockingFor(link), tabs.isResourceBlocked(link))
                items += resourceRows.map { (action, label) -> ElementMenuAction.Resource(action) to label }
                base = resourceRows.size
            }
            else -> base = elementImageRows(items, src, title, pageUrl)
        }
        if (link.isNotEmpty() && !link.startsWith("folder://", true) && !link.startsWith("v://", true) && !link.startsWith("file://", true)) {
            items += ElementMenuAction.Customizable(ContextMenuItem.COPY_LINK) to text(R.string.action_copy)
            items += ElementMenuAction.Customizable(ContextMenuItem.SHARE_LINK) to text(R.string.action_share)
        }
        val shown = filterHiddenElementRows(items, base, secondPass)
        if (shown.isEmpty()) return
        showElementMenuList(rawX, rawY, link, src, title, pageUrl, shown)
    }

    private fun elementImageRows(items: MutableList<Pair<ElementMenuAction, String>>, src: String?, title: String?, pageUrl: String): Int {
        val srcUsable = !src.isNullOrEmpty() && (URLUtil.isNetworkUrl(src) || src.startsWith("data:", true) || src.startsWith("file://", true))
        if (!src.isNullOrEmpty()) {
            items += ElementMenuAction.Customizable(ContextMenuItem.VIEW_IMAGE) to text(R.string.view_image)
            items += ElementMenuAction.Customizable(ContextMenuItem.DOWNLOAD_IMAGE) to text(R.string.download_image)
            items += ElementMenuAction.Customizable(ContextMenuItem.SAVE_IMAGE) to text(R.string.save_image)
            if (srcUsable) items += ElementMenuAction.Customizable(ContextMenuItem.COPY_IMAGE) to text(R.string.copy_image)
            if (srcUsable) items += ElementMenuAction.Customizable(ContextMenuItem.SHARE_IMAGE) to text(R.string.share_image)
            if (URLUtil.isNetworkUrl(src)) items += ElementMenuAction.Customizable(ContextMenuItem.SEARCH_BY_IMAGE) to text(R.string.search_by_image)
            if (URLUtil.isNetworkUrl(pageUrl) && adBlockingFor(pageUrl)) items += ElementMenuAction.Customizable(ContextMenuItem.PICTURE_MODE) to text(R.string.picture_mode)
        }
        items += ElementMenuAction.Customizable(ContextMenuItem.PAGE_INFO) to text(R.string.page_info)
        if (URLUtil.isNetworkUrl(pageUrl) && adBlockingFor(pageUrl) && !adMarkedFor(pageUrl)) {
            items += ElementMenuAction.Customizable(ContextMenuItem.MARK) to text(R.string.action_mark)
        }
        if (!title.isNullOrBlank()) items += ElementMenuAction.Customizable(ContextMenuItem.COPY_LINK_TEXT) to text(R.string.copy_link_text)
        if (srcUsable) items += ElementMenuAction.Customizable(ContextMenuItem.SCAN_QR) to text(R.string.scan_qr_code)
        return 0
    }

    private fun filterHiddenElementRows(
        items: MutableList<Pair<ElementMenuAction, String>>,
        base: Int,
        secondPass: Boolean,
    ): List<Pair<ElementMenuAction, String>> {
        val hiddenIds = behavior.hiddenContextMenus()
        if (hiddenIds.isEmpty()) {
            if (items.size > base) items += ElementMenuAction.Internal(InternalElementAction.CUSTOMIZE_MENU) to text(R.string.customize_menu)
            return items
        }
        val hidden = mutableListOf<Pair<ElementMenuAction, String>>()
        for (index in items.indices.reversed()) {
            val action = items[index].first
            if (action is ElementMenuAction.Customizable && action.item in hiddenIds) {
                hidden.add(0, items.removeAt(index))
            }
            if (hidden.size == hiddenIds.size) break
        }
        if (secondPass) {
            if (hidden.isNotEmpty()) hidden += ElementMenuAction.Internal(InternalElementAction.CUSTOMIZE_MENU) to text(R.string.customize_menu)
            return hidden.toList()
        }
        if (hidden.isNotEmpty()) items += ElementMenuAction.Internal(InternalElementAction.MORE_OPTIONS) to text(R.string.more_options)
        else if (items.size > base) items += ElementMenuAction.Internal(InternalElementAction.CUSTOMIZE_MENU) to text(R.string.customize_menu)
        return items
    }

    fun onFreeCopyTap(rawX: Float, rawY: Float) {
        val page = currentPage() ?: return
        val view = page.view
        if (view.width <= 0 || view.height <= 0) return
        val origin = IntArray(2)
        view.getLocationOnScreen(origin)
        val script = freeCopyTemplate
            .replace("__X__", ((rawX - origin[0]) / view.width).toString())
            .replace("__Y__", ((rawY - origin[1]) / view.height).toString())
        page.evaluate(script) { result ->
            if (activeOverlay != BrowserOverlayState.FreeCopy || page !== currentPage()) return@evaluate
            val content = runCatching { JSONTokener(result).nextValue() as? String }.getOrNull()
            if (content.isNullOrBlank()) {
                toast(text(R.string.select_text_retry))
                return@evaluate
            }
            dismissBrowserOverlay()
            showFreeCopyDialog(activity, content, ::copyText)
        }
    }

    private fun dispatchElementContextMenu(tab: BrowserTab, rawX: Int, rawY: Int) {
        val webView = tab.page
        val surface = webView.view
        if (surface.width <= 0 || surface.height <= 0) return
        val position = IntArray(2); surface.getLocationOnScreen(position)
        val rx = (rawX - position[0]).toFloat() / surface.width
        val ry = (rawY - position[1]).toFloat() / surface.height
        webView.evaluate(
            "(function(){var a=__RX__,c=__RY__;a=Math.max(0,Math.min(1,a));c=Math.max(0,Math.min(1,c));if(window.visualViewport){var b=window.visualViewport;a=b.offsetLeft+a*b.width;b=b.offsetTop+c*b.height}else a*=window.innerWidth,b=c*window.innerHeight;c=document.elementFromPoint(a,b)||document;a=new MouseEvent(\"contextmenu\",{bubbles:!0,cancelable:!1,view:window,button:2,buttons:0,clientX:a,clientY:b});c.dispatchEvent(a)})();"
                .replace("__RX__", String.format(Locale.ROOT, "%.2f", rx))
                .replace("__RY__", String.format(Locale.ROOT, "%.2f", ry)),
            null,
        )
    }

    private fun showElementMenuList(
        rawX: Int,
        rawY: Int,
        link: String,
        src: String?,
        title: String?,
        pageUrl: String,
        items: List<Pair<ElementMenuAction, String>>,
    ) {
        val copyLink = if (pageTypeOf(pageUrl) == InternalPageType.LOG) link.substringAfter("://") else link
        val linkText = title.orEmpty().trim()
        val menuItems = items.mapIndexed { idx, (action, label) ->
            when (action) {
                ElementMenuAction.Customizable(ContextMenuItem.COPY_LINK) -> ViaDialog.Item(
                    id = idx,
                    text = label,
                    trailingAction = ViaDialogItem.IconAction(
                        iconRes = R.drawable.dots_horizontal,
                        contentDescription = "$label, ${text(R.string.select_text)}",
                        onClick = { showFreeCopyDialog(activity, copyLink, ::copyText) },
                        onLongClick = UrlClipboard.longPressAction(copyLink) {
                            showFreeCopyDialog(activity, UrlClipboard.resolveForCopy(copyLink, decoded = true), ::copyText)
                        },
                    ),
                    onLongClick = UrlClipboard.decodedCopyAction(activity, copyLink),
                )
                ElementMenuAction.Customizable(ContextMenuItem.COPY_LINK_TEXT) -> ViaDialog.Item(
                    id = idx,
                    text = label,
                    trailingAction = ViaDialogItem.IconAction(
                        iconRes = R.drawable.dots_horizontal,
                        contentDescription = "$label, ${text(R.string.select_text)}",
                        onClick = { showFreeCopyDialog(activity, linkText, ::copyText) },
                    ),
                )
                else -> ViaDialog.Item(idx, label)
            }
        }
        ViaDialog(activity).items(
            menuItems,
            onClick = { which ->
                when (val action = items[which].first) {
                    is ElementMenuAction.Customizable -> when (action.item) {
                        ContextMenuItem.OPEN_IN_BACKGROUND -> {
                            tabs.createTab(link, select = false, insertIndex = tabs.indexOf(current()) + 1); updateChrome()
                        }
                        ContextMenuItem.OPEN_IN_NEW -> {
                            tabs.createTab(link, select = true, insertIndex = tabs.indexOf(current()) + 1); attachSelected(); updateChrome()
                        }
                        ContextMenuItem.VIEW_IMAGE -> {
                            val address = src ?: return@items
                            val domain = UrlResolver.siteKey(address).orEmpty()
                            val configuration = (siteConfigurations.get(domain) ?: SiteConfiguration(domain, null))
                                .withEnabled(true).withBoolean(SiteFlags.IMAGES, true)
                            siteConfigurations.setTemporary(configuration)
                            tabs.createTab(address, select = true, insertIndex = tabs.indexOf(current()) + 1)
                            siteConfigurations.clearTemporary(domain)
                            attachSelected(); updateChrome()
                        }
                        ContextMenuItem.COPY_LINK -> UrlClipboard.copy(activity, copyLink, decoded = false)
                        ContextMenuItem.SHARE_LINK -> shareUrl(link)
                        ContextMenuItem.DOWNLOAD_IMAGE -> current()?.let { tab ->
                            requestDownload(tab, src!!, tab.page.userAgent, "attachment", if (URLUtil.isNetworkUrl(src)) "image/*" else null, -1)
                        }
                        ContextMenuItem.SAVE_IMAGE -> currentPage()?.let { resourceImageActions.perform(it, src!!, ResourceImageActions.SAVE, tabs.bridgeSecret) }
                        ContextMenuItem.COPY_IMAGE -> currentPage()?.let { resourceImageActions.perform(it, src!!, ResourceImageActions.COPY, tabs.bridgeSecret) }
                        ContextMenuItem.SHARE_IMAGE -> currentPage()?.let { resourceImageActions.perform(it, src!!, ResourceImageActions.SHARE, tabs.bridgeSecret) }
                        ContextMenuItem.SEARCH_BY_IMAGE -> showImageSearchEngines(src!!, rawX, rawY)
                        ContextMenuItem.PICTURE_MODE -> currentPage()?.let { PictureMode.open(it, activity) }
                        ContextMenuItem.PAGE_INFO -> {
                            val info = buildString {
                                if (!title.isNullOrEmpty()) { append(text(R.string.page_info_title)); append("\n"); append(title) }
                                if (pageUrl.isNotEmpty()) { if (isNotEmpty()) append("\n\n"); append(text(R.string.page_info_url)); append("\n"); append(pageUrl) }
                                if (link.isNotEmpty()) { if (isNotEmpty()) append("\n\n"); append(text(R.string.page_info_link)); append("\n"); append(link) }
                            }
                            ViaDialog(activity).title(R.string.page_info).message(info).positive(android.R.string.ok).show()
                        }
                        ContextMenuItem.MARK -> currentPage()?.let { adMarker.start(it) }
                        ContextMenuItem.COPY_LINK_TEXT -> copyText(linkText)
                        ContextMenuItem.SCAN_QR -> currentPage()?.let { resourceImageActions.perform(it, src!!, ResourceImageActions.SCAN, tabs.bridgeSecret) }
                    }
                    is ElementMenuAction.Resource -> resourceDocumentActions.perform(
                        action.action, link, current()?.title,
                        download = { url ->
                            val userAgent = currentPage()?.userAgent
                            activity.lifecycleScope.launch {
                                val request = DownloadRequest(
                                    url, userAgent = userAgent,
                                    contentDisposition = "attachment", cookies = Engines.backend.cookies.get(url),
                                )
                                downloadDestinations.show(request, -1)
                            }
                        },
                        clearLog = { tabs.all.firstOrNull { it.id == resourceSourceTabId }?.let { tabs.clearResources(it) } },
                        reloadFilters = { reloadTabPreferences() },
                    )
                    is ElementMenuAction.Internal -> when (action.action) {
                        InternalElementAction.EDIT_BOOKMARK -> editBookmarkRow(link)
                        InternalElementAction.ADD_BOOKMARK_TO_HOME -> bookmarks.findByUrl(link)?.let { item ->
                            if (favorites.save(Favorite(url = item.url, title = item.title)) > 0) {
                                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                                toast(text(R.string.added_favorite_hint))
                            }
                        }
                        InternalElementAction.DELETE_BOOKMARK -> {
                            val backup = bookmarks.deleteByUrlWithBackup(link)
                            if (!backup.isEmpty) {
                                GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                                reloadInternalDocument()
                                ViaToast.show(activity, R.string.bookmark_deleted, actionText = R.string.undo) {
                                    if (bookmarks.restore(backup) > 0) {
                                        GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                                        reloadInternalDocument()
                                    }
                                }
                            }
                        }
                        InternalElementAction.EDIT_BOOKMARK_FOLDER,
                        InternalElementAction.DELETE_BOOKMARK_FOLDER -> bookmarkFolderId(link)?.let { folderId ->
                            if (action.action == InternalElementAction.EDIT_BOOKMARK_FOLDER) {
                                navigator?.push(ViaRoute.BookmarkFolderEditor(folderId = folderId, creationEnabled = true))
                            } else {
                                ViaDialog(activity).title(R.string.action_delete)
                                    .message(activity.getString(R.string.delete_item_message, folderId))
                                    .positive(R.string.action_delete) { _, _ ->
                                        val backup = bookmarks.deleteWithBackup(folderIds = listOf(folderId))
                                        if (!backup.isEmpty) {
                                            GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                                            reloadInternalDocument()
                                            ViaToast.show(activity, R.string.bookmark_folder_deleted, actionText = R.string.undo) {
                                                if (bookmarks.restore(backup) > 0) {
                                                    GeneratedDocumentState.mark(GeneratedDocumentState.BOOKMARKS)
                                                    reloadInternalDocument()
                                                }
                                            }
                                        }
                                    }.negative(android.R.string.cancel).show()
                            }
                        }
                        InternalElementAction.DELETE_SAVED_PAGE -> {
                            val path = link.substring(7, link.lastIndexOf('/') + 1) + Uri.decode(link.substring(link.lastIndexOf('/') + 1))
                            val deletion = SavedPageTools.stageDelete(listOf(File(path)))
                            if (!deletion.isEmpty) {
                                reloadInternalDocument()
                                ViaToast.show(
                                    activity,
                                    R.string.saved_page_deleted,
                                    actionText = R.string.undo,
                                    onCancel = { SavedPageTools.commitDelete(deletion) },
                                ) {
                                    if (SavedPageTools.restore(deletion) > 0) reloadInternalDocument()
                                }
                            } else {
                                toast(text(R.string.deleted_failed) + path)
                            }
                        }
                        InternalElementAction.EDIT_FAVORITE -> openFavoriteEditor(link)
                        InternalElementAction.DELETE_FAVORITE -> deleteHomeFavorite(link)
                        InternalElementAction.DELETE_HISTORY_ITEM -> if (link.isNotEmpty()) {
                            val backup = history.deleteByUrlWithBackup(link)
                            if (backup.isNotEmpty()) {
                                GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
                                reloadInternalDocument()
                                ViaToast.show(activity, R.string.history_deleted, actionText = R.string.undo) {
                                    if (history.restore(backup) > 0) {
                                        GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
                                        reloadInternalDocument()
                                    }
                                }
                            }
                        }
                        InternalElementAction.CLEAR_HISTORY -> ViaDialog(activity).title(R.string.action_delete_all).message(R.string.dialog_sure)
                            .positive(android.R.string.ok) { _, _ ->
                                val backup = history.clearWithBackup()
                                if (backup.isNotEmpty()) {
                                    GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
                                    reloadInternalDocument()
                                    val msg = if (backup.size == 1) text(R.string.history_deleted)
                                    else activity.resources.getQuantityString(R.plurals.history_items_deleted, backup.size, backup.size)
                                    ViaToast.show(activity, msg, actionText = text(R.string.undo)) {
                                        if (history.restore(backup) > 0) {
                                            GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
                                            reloadInternalDocument()
                                        }
                                    }
                                }
                            }.negative(android.R.string.cancel).show()
                        InternalElementAction.SORT_FAVORITES -> navigator?.push(ViaRoute.FavoriteSort)
                        InternalElementAction.MORE_OPTIONS -> showElementMenu(rawX, rawY, link, src, title, secondPass = true)
                        InternalElementAction.CUSTOMIZE_MENU -> navigator?.push(ViaRoute.ContextMenuSettings)
                    }
                }
            },
        ).onDismiss { currentPage()?.view?.requestFocus() }
            .showAt(rawX, rawY)
    }

    private fun showImageSearchEngines(src: String, rawX: Int, rawY: Int) {
        val engines = listOf(
            text(R.string.google_url) to "https://www.google.com/searchbyimage?safe=off&sbisrc=tg&image_url=",
            text(R.string.google_lens_url) to "https://lens.google.com/uploadbyurl?url=",
            text(R.string.bing_url) to "https://www.bing.com/images/search?view=detailv2&iss=sbi&form=SBIVSP&sbisrc=UrlPaste&q=imgurl:",
            text(R.string.tineye_url) to "https://tineye.com/search/?url=",
            text(R.string.yandex_url) to "https://yandex.com/images/touch/search?family=yes&rpt=imageview&url=",
            text(R.string.baidu_url) to "https://graph.baidu.com/details?isfromtusoupc=1&tn=pc&carousel=0&promotion_name=pc_image_shituindex&extUiData%5bisLogoShow%5d=1&image=",
            text(R.string.haosou_url) to "https://st.so.com/r?img_url=",
            text(R.string.saucenao_url) to "https://saucenao.com/search.php?db=999&url=",
            text(R.string.iqdb_url) to "https://iqdb.org/?url=",
            text(R.string.iqdb_3d_url) to "https://3d.iqdb.org/?url=",
            text(R.string.whatanime_url) to "https://trace.moe/?url=",
            text(R.string.ascii2d_url) to "https://ascii2d.net/search/url/",
        )
        ViaDialog(activity).title(R.string.search_by_image).items(engines.map { it.first }.toTypedArray(), onClick = { which ->
            val target = engines[which].second + Uri.encode(src)
            tabs.createTab(target, select = true)
            attachSelected()
            updateChrome()
        }).showAt(rawX, rawY)
    }

    // --- Fullscreen web / video ---

    private fun showVideo(callback: FullscreenRequest) {
        val view = callback.view
        if (fullscreenVideoView != null && customCallback != null) {
            runCatching { callback.exited() }
            return
        }
        videoShownAt = SystemClock.elapsedRealtime()
        if (rapidVideoHideCount > 1) preferences.videoOrientation = VideoOrientation.AUTO
        originalOrientation = activity.requestedOrientation
        customCallback = callback
        view.keepScreenOn = true
        fullscreenVideoView = view
        fullscreenIsVideo = false
        fullscreenVideoIsLandscape = true
        fullscreenVideoTitle = current()?.title
        fullscreenVideoGestures = emptySet()
        fullscreenVideoSystemOrientation = originalOrientation
        fullscreenVideoActions = null
        setWindowFullscreen(activity, true)
        mainHandler.postDelayed({
            val web = currentPage()
            if (fullscreenVideoView === view && web != null) {
                FullscreenVideoController.load(web) { meta ->
                    if (fullscreenVideoView === view && meta.isVideo) {
                        fullscreenIsVideo = true
                        fullscreenVideoActions = meta.actions
                        fullscreenVideoGestures = if (!customMode) behavior.videoGestures else emptySet()
                        fullscreenVideoIsLandscape = meta.width > meta.height
                        if (VideoPictureInPicture.supported(activity)) {
                            VideoPictureInPicture.updateVideoSize(activity, meta.width, meta.height)
                            VideoPictureInPicture.updateActions(activity, 2, false)
                        }
                        if (!customMode) {
                            val targetOrientation = when (preferences.videoOrientation) {
                                VideoOrientation.LANDSCAPE -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                VideoOrientation.PORTRAIT -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                VideoOrientation.FOLLOW_SYSTEM -> originalOrientation
                                VideoOrientation.AUTO -> if (meta.width > meta.height) {
                                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                }
                            }
                            VideoWindowPolicy.requestOrientation(activity, targetOrientation)
                        }
                    }
                }
            }
        }, 150L)
    }

    private fun hideVideo() {
        val view = fullscreenVideoView
        val callback = customCallback
        if (view == null || callback == null) {
            runCatching { callback?.exited() }
            customCallback = null
            return
        }
        val now = SystemClock.elapsedRealtime()
        rapidVideoHideCount = if (now - videoShownAt < 800L) rapidVideoHideCount + 1 else 0
        view.keepScreenOn = false
        (view.parent as? ViewGroup)?.removeView(view)
        fullscreenVideoView = null
        fullscreenIsVideo = false
        fullscreenVideoTitle = null
        fullscreenVideoActions = null
        fullscreenVideoGestures = emptySet()
        customCallback = null
        runCatching { callback.exited() }
        activity.requestedOrientation = originalOrientation
        setWindowFullscreen(activity, appFullscreen || preferences.appFlags and AppFlags.FULLSCREEN != 0)
        requestWebInsets()
        toolbarColors.rebindControls()
    }

    // --- Intents, commands & internal documents ---

    private fun routeIncoming(route: BrowserIntentRouter.Route, coldStart: Boolean) {
        when (route.kind) {
            BrowserIntentRouter.Kind.COMMAND, BrowserIntentRouter.Kind.EXTERNAL -> mainHandler.post {
                if (!destroyed && !dispatchInternalCommand(route.target)) {
                    if (!requestExternalApp(route.target, fromUserInput = true)) {
                        toast(text(R.string.toast_operation_failed))
                    }
                }
            }
            BrowserIntentRouter.Kind.MULTIPLE_URLS -> mainHandler.post {
                if (!destroyed) showIncomingCandidates(route)
            }
            BrowserIntentRouter.Kind.PAGE -> {
                externalIntentReturnToCaller = route.returnToCaller
                val needsFile = route.target.startsWith("content:", true) ||
                    route.target.startsWith("folder://", true) ||
                    route.target.startsWith("history://", true)
                fun open(target: String) {
                    if (destroyed || !::tabs.isInitialized) return
                    val duplicate = if (!coldStart && UrlResolver.isHttpUrl(target)) tabs.all.firstOrNull { it.url == target } else null
                    if (duplicate != null) tabs.select(duplicate.id)
                    else tabs.createTab(target, select = true, insertIndex = if (coldStart) tabs.size else tabs.indexOf(current()) + 1)
                    attachSelected()
                    updateChrome()
                }
                if (needsFile) {
                    worker.execute {
                        val target = incomingDocument(activity, route.target)
                        runOnUiSafe { open(target) }
                    }
                } else open(route.target)
            }
        }
    }

    private fun incomingDocument(context: Context, target: String): String = when {
        target.startsWith("content:", true) -> runCatching {
            val uri = target.toUri()
            val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }?.takeIf(String::isNotEmpty) ?: (UUID.randomUUID().toString() + ".html")
            val directory = (context.getExternalFilesDir("opened") ?: File(context.filesDir, "opened")).apply { mkdirs() }
            val file = File(directory, displayName)
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input -> file.outputStream().use { input.copyTo(it) } }
            Uri.fromFile(file).toString()
        }.getOrDefault(target)
        target.startsWith("folder://", true) -> {
            val folder = target.substring(9)
            InternalDocuments.write(
                context, preferences, database,
                if (folder.isEmpty()) InternalDocuments.Kind.BOOKMARKS else InternalDocuments.Kind.FOLDER,
                folder,
            )
        }
        target.startsWith("history://", true) -> InternalDocuments.write(context, preferences, database, InternalDocuments.Kind.HISTORY)
        else -> target
    }

    private fun showIncomingCandidates(route: BrowserIntentRouter.Route) {
        val candidates = route.candidates
        if (candidates.isEmpty()) return
        ViaDialog(activity).title(R.string.dialog_message).message(route.originalText)
            .items(candidates.toTypedArray(), onClick = {
                tabs.createTab(candidates[it], select = true, insertIndex = tabs.indexOf(current()) + 1)
                attachSelected()
            })
            .positive(R.string.open_all) { _, _ ->
                val base = tabs.indexOf(current()) + 1
                candidates.forEachIndexed { index, target ->
                    tabs.createTab(target, select = index == candidates.lastIndex, insertIndex = base + index)
                }
                attachSelected()
            }.negative(android.R.string.cancel).show()
    }

    private fun dispatchInternalCommand(raw: String): Boolean {
        val trimmed = UrlResolver.trimInput(raw)
        if (trimmed.isEmpty()) return false
        val url = if (trimmed.startsWith("via://", true)) "v://" + trimmed.substring(6) else trimmed
        fun matches(prefix: String): Boolean = url.startsWith(prefix, true) &&
            (url.length == prefix.length || url[prefix.length] == '/' || url[prefix.length] == '?')
        fun query(marker: String): String? = url.indexOf(marker).takeIf { it >= 0 }?.let { start ->
            url.substring(start + marker.length).substringBefore('&')
        }
        fun decoded(value: String?) = value?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
        val page = pageTypeOf(currentPage()?.url)
        when {
            url.startsWith("folder://", true) -> {
                val folder = url.substring(9)
                if (page == InternalPageType.BOOKMARKS || page == InternalPageType.FOLDER) {
                    openInternalDocument(if (folder.isEmpty()) InternalDocuments.Kind.BOOKMARKS else InternalDocuments.Kind.FOLDER, folder)
                } else showBookmarks(decoded(folder).orEmpty())
            }
            url.startsWith("history://", true) -> openInternalDocument(InternalDocuments.Kind.HISTORY)
            url.startsWith("v://", true) -> when {
                url.startsWith("v://error/jump?url=", true) -> decoded(query("url="))?.takeIf { it.isNotEmpty() && !it.startsWith("javascript:", true) }?.let(::navigate)
                url.startsWith("v://blocker/jump?url=", true) -> decoded(query("url="))?.takeIf(UrlResolver::isHttpUrl)?.let { target -> tabs.allowBlockedPage(target); navigate(target) }
                matches(UrlResolver.SCANNER) -> performMenuAction(BrowserMenuItem.SCAN_QR)
                matches("v://skins") -> navigator?.push(ViaRoute.SkinSettings)
                matches(UrlResolver.SEARCH) -> decoded(query("q="))?.takeIf(String::isNotEmpty)?.let {
                    recordSearchQuery(it)
                    navigate(UrlResolver.search(preferences.effectiveSearchUrl(), it))
                } ?: showAddressInput()
                matches(UrlResolver.HISTORY) -> if (page == InternalPageType.CATALOG) openInternalDocument(InternalDocuments.Kind.HISTORY) else showHistory()
                matches(UrlResolver.DOWNLOADER) -> showDownloads()
                matches(UrlResolver.READ_ALOUD) -> showReadAloudDialog = true
                matches(UrlResolver.BOOKMARKS) -> {
                    val folder = query("folder=")
                    if (page in setOf(InternalPageType.BOOKMARKS, InternalPageType.FOLDER, InternalPageType.CATALOG)) {
                        openInternalDocument(if (folder.isNullOrEmpty()) InternalDocuments.Kind.BOOKMARKS else InternalDocuments.Kind.FOLDER, folder)
                    } else showBookmarks(folder.orEmpty())
                }
                url.startsWith("v://translator/translate?text=", true) -> showTextTranslation(decoded(query("text=")))
                url.startsWith("v://tabs", true) -> query("/restore?ids=")?.split(',')?.takeIf { it.isNotEmpty() }?.let { restoreIncomingSessions(it, query("selected=")) }
                matches("v://home") -> current()?.let { tab -> if (!isHome(tab.page.url ?: tab.url)) tabs.navigate(tab, preferences.home) }
                matches("v://about") -> openInternalDocument(InternalDocuments.Kind.ABOUT)
                matches("v://offline") -> openInternalDocument(InternalDocuments.Kind.SAVED_PAGES)
                matches(UrlResolver.INSETS_TEST) -> openInsetsTestPage()
                matches("v://log") -> {
                    val source = tabs.all.firstOrNull { it.id == resourceSourceTabId }
                    val file = ResourceDocument(activity, preferences).write(source?.let(tabs::resources).orEmpty(), false, night())
                    val selected = current()
                    if (selected != null && page.isInternalDocument) tabs.navigate(selected, file)
                    else tabs.createTab(file, select = true, insertIndex = tabs.indexOf(selected) + 1)
                    attachSelected()
                }
                else -> openInternalDocument(InternalDocuments.Kind.CATALOG)
            }
            url.startsWith("thunder://", true) || url.startsWith("qqdl://", true) || url.startsWith("flashget://", true) -> {
                UrlResolver.unwrapDownloadScheme(url)?.let { target ->
                    current()?.let { requestDownload(it, target, it.page.userAgent, "attachment", null, -1) }
                }
            }
            url.startsWith("baidubox://", true) || url.startsWith("baiduboxapp://", true) || url.startsWith("baiduboxlite://", true) -> Unit
            url.startsWith("file://", true) && url.substringBefore('?').endsWith(".pdf", true) -> {
                navigator?.push(ViaRoute.PdfViewer(uriString = url))
            }
            else -> return false
        }
        return true
    }

    private fun openInternalDocument(kind: InternalDocuments.Kind, folderId: String? = null) {
        worker.execute {
            val file = InternalDocuments.write(activity, preferences, database, kind, folderId)
            runOnUiSafe {
                val selected = current()
                if (selected != null && ResourceDocument.isInternalPage(activity, selected.page.url ?: selected.url)) {
                    tabs.navigate(selected, file)
                } else tabs.createTab(file, select = true)
                attachSelected()
            }
        }
    }

    private fun openInsetsTestPage(targetTab: BrowserTab? = null) {
        worker.execute {
            val file = File(activity.filesDir, "css-insets-test.html")
            runCatching {
                activity.assets.open("tools/css-insets-test.html").use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val fileUrl = "file://${file.path}"
            runOnUiSafe {
                val selected = targetTab ?: current()
                val reuseCurrent = targetTab != null || (selected != null && (
                    ResourceDocument.isInternalPage(activity, selected.page.url ?: selected.url) ||
                        selected.page.url == fileUrl ||
                        selected.requestedUrl.equals(UrlResolver.INSETS_TEST, true)
                    ))
                val tab = if (reuseCurrent && selected != null) {
                    selected
                } else {
                    tabs.createTab(
                        UrlResolver.INSETS_TEST,
                        select = true,
                        loadInitialUrl = false,
                        insertIndex = tabs.indexOf(selected) + 1,
                    )
                }
                tabs.loadInternalPage(tab, fileUrl, UrlResolver.INSETS_TEST)
                attachSelected()
                updateChrome()
            }
        }
    }

    private fun showInternal(tab: BrowserTab, url: String) {
        when (url) {
            "about:home", "v://home" -> {
                val file = HomeDocument(activity, preferences).write(favorites.list(), night(), toolbarsShown)
                GeneratedDocumentState.clear(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                tab.page.view.background = null
                tab.page.view.setBackgroundColor(Color.TRANSPARENT)
                tab.title = text(R.string.home)
                tabs.loadInternalPage(tab, file, "about:home")
            }
            "about:blank" -> {
                val file = InternalDocuments.write(activity, preferences, database, InternalDocuments.Kind.BLANK)
                tabs.loadInternalPage(tab, file, "about:blank")
            }
            "about:bookmarks" -> {
                val file = InternalDocuments.write(activity, preferences, database, InternalDocuments.Kind.BOOKMARKS)
                tabs.loadInternalPage(tab, file, "about:bookmarks")
            }
            UrlResolver.INSETS_TEST -> openInsetsTestPage(tab)
            else -> dispatchInternalCommand(url)
        }
    }

    private fun showNetworkLog(mediaOnly: Boolean) {
        val currentTab = current() ?: return
        val currentUrl = currentTab.page.url ?: currentTab.url
        if (!ResourceDocument.isInternalPage(activity, currentUrl)) resourceSourceTabId = currentTab.id
        val source = tabs.all.firstOrNull { it.id == resourceSourceTabId }
        val resources = source?.let { tabs.resources(it) }.orEmpty()
        val available = if (mediaOnly) tabs.hasMediaResources(source) else resources.isNotEmpty()
        if (!available) {
            toast(if (mediaOnly) text(R.string.no_resource) + text(R.string.resource_sniffer_hint) else text(R.string.no_network_log))
            return
        }
        val file = ResourceDocument(activity, preferences).write(resources, mediaOnly, night())
        if (ResourceDocument.isInternalPage(activity, currentUrl)) tabs.navigate(currentTab, file)
        else tabs.createTab(file, select = true, insertIndex = tabs.indexOf(currentTab) + 1)
        attachSelected()
    }

    private fun refreshGeneratedDocuments() {
        val pending = tabs.all.mapNotNull { tab ->
            val type = pageTypeOf(tab.page.url)
            val bit = when (type) {
                InternalPageType.BOOKMARKS, InternalPageType.FOLDER -> GeneratedDocumentState.BOOKMARKS
                InternalPageType.HISTORY -> GeneratedDocumentState.HISTORY
                InternalPageType.ABOUT -> GeneratedDocumentState.ABOUT
                InternalPageType.CATALOG -> GeneratedDocumentState.CATALOG
                else -> return@mapNotNull null
            }
            if (GeneratedDocumentState.has(bit)) tab to type else null
        }
        pending.forEach { (tab, type) ->
            val kind = when (type) {
                InternalPageType.BOOKMARKS -> InternalDocuments.Kind.BOOKMARKS
                InternalPageType.FOLDER -> InternalDocuments.Kind.FOLDER
                InternalPageType.HISTORY -> InternalDocuments.Kind.HISTORY
                InternalPageType.ABOUT -> InternalDocuments.Kind.ABOUT
                else -> InternalDocuments.Kind.CATALOG
            }
            val folder = if (type == InternalPageType.FOLDER) tab.page.url!!.toUri().getQueryParameter("folder")
                ?: tab.requestedUrl.takeIf { it.startsWith("folder://") }?.toUri()?.host else null
            InternalDocuments.write(activity, preferences, database, kind, folder)
            tab.page.reload()
        }
    }

    private fun refreshCustomizedHome() {
        val mask = GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE
        if (!homeDocumentDirty && !GeneratedDocumentState.hasAny(mask)) return
        val homeTabs = tabs.all.filter { it.url == "about:home" || pageTypeOf(it.page.url) == InternalPageType.HOMEPAGE }
        if (homeTabs.isEmpty()) return
        HomeDocument(activity, preferences).write(favorites.list(), night(), toolbarsShown)
        GeneratedDocumentState.clear(mask)
        homeDocumentDirty = false
        homeTabs.forEach { tab ->
            tab.page.view.background = null
            tab.page.view.setBackgroundColor(Color.TRANSPARENT)
            tab.page.reload()
        }
    }

    private fun reloadInternalDocument() {
        current()?.let { tab ->
            val type = pageTypeOf(tab.page.url)
            if (type == InternalPageType.HOMEPAGE || tab.url == "about:home") {
                HomeDocument(activity, preferences).write(favorites.list(), night(), toolbarsShown)
                GeneratedDocumentState.clear(GeneratedDocumentState.HOME_CONTENT or GeneratedDocumentState.HOME_STYLE)
                tab.page.reload()
            } else {
                val kind = when (type) {
                    InternalPageType.BOOKMARKS -> InternalDocuments.Kind.BOOKMARKS
                    InternalPageType.HISTORY -> InternalDocuments.Kind.HISTORY
                    InternalPageType.ABOUT -> InternalDocuments.Kind.ABOUT
                    InternalPageType.CATALOG -> InternalDocuments.Kind.CATALOG
                    InternalPageType.SAVED_PAGES -> InternalDocuments.Kind.SAVED_PAGES
                    InternalPageType.FOLDER -> InternalDocuments.Kind.FOLDER
                    InternalPageType.BLANK -> InternalDocuments.Kind.BLANK
                    else -> null
                }
                if (kind != null) {
                    val folder = if (kind == InternalDocuments.Kind.FOLDER) tab.page.url!!.toUri().getQueryParameter("folder") else null
                    InternalDocuments.write(activity, preferences, database, kind, folder)
                }
                if (type.isInternalDocument) tab.page.reload()
            }
        }
    }

    private fun refreshAfterFavoriteSaved() {
        if (pageTypeOf(currentPage()?.url).isInternalDocument) reloadInternalDocument()
        else ViaToast.makeText(activity, text(R.string.added_to_homepage), ViaToast.LENGTH_SHORT).show()
    }

    private fun deleteHomeFavorite(url: String) {
        val repository = FavoritesRepository(database)
        val backup = repository.deleteByUrlWithBackup(url)
        if (backup.isEmpty()) return
        GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
        reloadInternalDocument()
        ViaToast.show(activity, R.string.home_favorite_deleted, actionText = R.string.undo) {
            if (repository.restore(backup) > 0) {
                GeneratedDocumentState.mark(GeneratedDocumentState.HOME_CONTENT)
                reloadInternalDocument()
            }
        }
    }

    private fun savePage() {
        val tab = current() ?: return
        SavedPageTools.show(activity, tab.page, tab.page.title.orEmpty(), onViewSavedPages = { showRecordsPage(2) })
    }

    private fun sharePage() {
        val tab = current()
        val url = tab?.page?.url?.takeIf(String::isNotBlank) ?: tab?.url
        val title = tab?.page?.title?.takeIf(String::isNotEmpty) ?: tab?.title?.takeIf(String::isNotEmpty)
        val content = if (url.isNullOrEmpty() || isLocal(url)) "http://viayoo.com/"
        else title?.let { "$it\n$url" } ?: url
        activity.startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, content),
                text(R.string.action_share),
            ),
        )
    }

    private fun shareUrl(url: String) {
        activity.startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url),
                text(R.string.action_share),
            ),
        )
    }

    private fun decodeImageQrCode(src: String) {
        activity.launchIo({
            runCatching {
                val bitmap: Bitmap? = when {
                    src.startsWith("file://") -> BitmapFactory.decodeFile(src.removePrefix("file://"))
                    src.startsWith("data:") -> {
                        val payload = Base64.decode(src.substringAfter("base64,"), Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(payload, 0, payload.size)
                    }
                    src.startsWith("content://") -> activity.contentResolver.openInputStream(src.toUri())?.use { BitmapFactory.decodeStream(it) }
                    else -> {
                        val response = httpClient.get(src)
                        if (!response.status.isSuccess()) null
                        else response.bodyAsBytes().let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                    }
                }
                bitmap?.let { image -> QrBitmaps.decode(image).also { image.recycle() } }
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        }, { result ->
            QrResults.showImageResult(activity, result) { value ->
                newTab(UrlResolver.resolveInput(value, preferences.effectiveSearchUrl()) ?: value)
            }
        })
    }

    // --- Downloads, permissions, external apps & scripts ---

    private fun interceptPageDownload(request: DownloadRequest, manager: ExternalDownloadManagers.Manager?): Boolean {
        val url = request.url
        val blob = manager?.packageName != "system" && url.startsWith("blob:")
        val wormhole = url.startsWith("https://wormhole.app/download-stream/")
        if (!blob && !wormhole) return false
        val web = currentPage()
        if (web == null) { toast(text(R.string.cannot_download)); return true }
        toast(text(R.string.processing_blob_data))
        val secret = tabs.bridgeSecret
        if (blob) {
            blobDownloadTransfer.start(web, secret, request)
            return true
        }
        val name = DownloadFiles.name(url, request.contentDisposition, request.mimeType)
        if (name.isNotEmpty()) rememberDownloadName(url, name)
        web.evaluate(
            "javascript:(function(){(function(a){return fetch(a).then(function(c){return c.blob()}).then(function(c){return new Promise(function(d,e){var b=new FileReader;b.onloadend=function(){return d(b.result)};b.onerror=e;b.readAsDataURL(c)})})})(\"__URL__\").then(function(a){window.via.download(\"__SECRET__\",\"__URL__\",a)}).catch(function(a){})})();"
                .replace("__URL__", url).replace("__SECRET__", secret),
            null,
        )
        return true
    }

    private fun requestDownload(tab: BrowserTab, url: String, userAgent: String?, disposition: String?, mime: String?, size: Long, body: java.io.InputStream? = null) =
        requestDownload(
            tab.url, url, userAgent, disposition, mime, size,
            body?.let { DownloadStreamRegistry.register(activity.applicationContext, it) },
        )

    private fun requestDownload(
        referrer: String?,
        url: String,
        userAgent: String?,
        disposition: String?,
        mime: String?,
        size: Long,
        streamId: String?,
        fileName: String? = null,
    ) {
        val headers = UrlResolver.host(url)?.let { httpAuthorization[it] }?.let { mapOf("Authorization" to it) } ?: emptyMap()
        activity.lifecycleScope.launch {
            val request = DownloadRequest(
                url, userAgent = userAgent, contentDisposition = disposition, referrer = referrer,
                cookies = Engines.backend.cookies.get(url), mimeType = mime, headers = headers,
                contentLength = size.coerceAtLeast(0), streamId = streamId, fileName = fileName,
            )
            downloadDestinations.show(request, size)
        }.invokeOnCompletion { error ->
            if (error != null) streamId?.let(DownloadStreamRegistry::close)
        }
    }

    private fun chooseFile(params: FileChooserRequest): Boolean {
        fileCallback?.cancel()
        pendingCaptureFile?.let { if (it.exists()) it.delete() }
        pendingCaptureFile = null
        pendingCaptureUri = null
        fileCallback = params

        worker.execute {
            val cutoff = System.currentTimeMillis() - 86_400_000L
            File(activity.cacheDir, "uploads").listFiles()?.forEach { old ->
                if (old.lastModified() < cutoff) old.delete()
            }
        }

        val types = params.acceptTypes.flatMap { it.split(',') }.mapNotNull { value ->
            value.trim().takeIf(String::isNotEmpty)?.let {
                if (it.startsWith('.')) MimeTypeMap.getSingleton().getMimeTypeFromExtension(it.drop(1).lowercase()) else it
            }
        }.distinct()
        val intent = params.createIntent().apply {
            type = types.singleOrNull() ?: "*/*"
            if (types.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
        }
        val title = params.title?.takeIf { it.isNotEmpty() } ?: text(R.string.title_file_chooser)
        val allowsImage = types.isEmpty() || types.any { it.equals("*/*", true) || it.startsWith("image/", true) }
        val probeCamera = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
        val cameraAvailable = allowsImage && probeCamera.resolveActivity(activity.packageManager) != null

        fun createCameraIntent(): Intent? = runCatching {
            val dir = File(activity.cacheDir, "uploads").apply { mkdirs() }
            val photo = File.createTempFile("IMG_", ".jpg", dir)
            val uri = dev.ujhhgtg.via.BrowserFileProvider.uri(activity, photo)
            pendingCaptureFile = photo
            pendingCaptureUri = uri
            Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri)
                clipData = ClipData.newUri(activity.contentResolver, "photo", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
        }.getOrNull()

        fun launchPicker(withCameraOption: Boolean, preferDirectCamera: Boolean) {
            if (fileCallback !== params || destroyed) return
            val cameraIntent = if (withCameraOption) createCameraIntent() else null
            val target = if (preferDirectCamera && cameraIntent != null) {
                cameraIntent
            } else {
                Intent.createChooser(intent, title).apply {
                    if (cameraIntent != null) putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(cameraIntent))
                }
            }
            try {
                fileChooserLauncher?.launch(target)
            } catch (_: android.content.ActivityNotFoundException) {
                if (preferDirectCamera && cameraIntent != null) {
                    launchPicker(withCameraOption = false, preferDirectCamera = false)
                } else {
                    pendingCaptureFile?.delete()
                    pendingCaptureFile = null
                    pendingCaptureUri = null
                    fileCallback?.cancel()
                    fileCallback = null
                }
            }
        }

        if (cameraAvailable && params.captureEnabled) {
            if (hasPermission(Manifest.permission.CAMERA)) {
                launchPicker(withCameraOption = true, preferDirectCamera = true)
            } else {
                requestRuntimePermissions(arrayOf(Manifest.permission.CAMERA)) {
                    val granted = hasPermission(Manifest.permission.CAMERA)
                    launchPicker(withCameraOption = granted, preferDirectCamera = granted)
                }
            }
            return true
        }
        launchPicker(withCameraOption = cameraAvailable && hasPermission(Manifest.permission.CAMERA), preferDirectCamera = false)
        return true
    }

    private fun hasPermission(permission: String) = activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    private fun requestRuntimePermissions(permissions: Array<String>, result: () -> Unit) {
        val missing = permissions.filterNot(::hasPermission)
        if (missing.isEmpty() || permissionResult != null || runtimePermissionsLauncher == null) {
            result()
        } else {
            permissionResult = result
            runtimePermissionsLauncher?.launch(missing.toTypedArray())
        }
    }

    private fun clearLocationPrompt() {
        locationTab = null
        pendingLocation = null
        locationDialog?.dismiss()
        locationDialog = null
    }

    private fun requestLocation(tab: BrowserTab, callback: LocationRequest) {
        val origin = callback.origin
        val policy = WebsitePermissions(preferences, siteConfigurations)
        val domain = policy.domain(origin)
        if (domain.isEmpty() || pendingLocation != null || tab !== current()) {
            callback.respond(false, false)
            return
        }
        locationTab = tab
        pendingLocation = callback
        fun finish(allow: Boolean, remember: Boolean = false) {
            if (pendingLocation !== callback) return
            clearLocationPrompt()
            callback.respond(allow, remember)
        }
        fun grant(remember: Boolean, saveChoice: Boolean = false) {
            val fine = Manifest.permission.ACCESS_FINE_LOCATION
            val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
            fun complete() {
                if (pendingLocation !== callback) return
                val allowed = hasPermission(fine) || hasPermission(coarse)
                if (allowed) {
                    if (saveChoice) policy.remember(origin, WebsitePermissions.Kind.LOCATION, true)
                    toast(activity.getString(R.string.site_is_using_your_location, domain))
                }
                finish(allowed, allowed && remember)
            }
            if (hasPermission(coarse) || hasPermission(fine)) complete()
            else requestRuntimePermissions(arrayOf(fine, coarse), ::complete)
        }
        when (policy.mode(origin, WebsitePermissions.Kind.LOCATION)) {
            SitePermissionMode.ALLOW -> grant(true)
            SitePermissionMode.BLOCK -> finish(false)
            else -> {
                locationDialog = ViaDialog(activity).title(R.string.location)
                    .message(activity.getString(R.string.site_request_location_permission, domain))
                    .check(R.string.remember_my_choice, false)
                    .positive(R.string.allow) { _, result -> grant(result.checked, result.checked) }
                    .negativeResult(R.string.action_dont_allow) { _, result ->
                        if (result.checked) policy.remember(origin, WebsitePermissions.Kind.LOCATION, false)
                        finish(false, result.checked)
                    }.onCancel { finish(false) }
                locationDialog?.show()
            }
        }
    }

    private fun requestMediaPermission(request: MediaPermissionRequest) {
        if (pendingPermission != null) {
            request.deny()
            return
        }
        pendingPermission = request
        val policy = WebsitePermissions(preferences, siteConfigurations)
        val origin = request.origin
        val audio = MediaPermissionRequest.Resource.AUDIO_CAPTURE
        val video = MediaPermissionRequest.Resource.VIDEO_CAPTURE
        val kinds = mapOf(audio to WebsitePermissions.Kind.MICROPHONE, video to WebsitePermissions.Kind.CAMERA)
        val alreadyAllowed = request.resources.filter {
            it == MediaPermissionRequest.Resource.PROTECTED_MEDIA || kinds[it]?.let { kind -> policy.mode(origin, kind) == SitePermissionMode.ALLOW } == true
        }.toHashSet()
        val asking = request.resources.filter { kinds[it]?.let { kind -> policy.mode(origin, kind) == SitePermissionMode.ASK } == true }.toHashSet()
        fun grant(selected: Collection<MediaPermissionRequest.Resource>, remember: Boolean = false) {
            val androidPermissions = selected.mapNotNull(WebsitePermissions::androidPermission)
            requestRuntimePermissions(androidPermissions.toTypedArray()) {
                if (pendingPermission !== request) return@requestRuntimePermissions
                val allowed = WebsitePermissions.grantedResources(selected, ::hasPermission)
                pendingPermission = null
                mediaDialog = null
                if (remember) {
                    asking.filter { it in allowed }.forEach { policy.remember(origin, kinds.getValue(it), true) }
                }
                if (allowed.isEmpty()) request.deny() else request.grant(allowed)
            }
        }
        if (asking.isEmpty()) { grant(alreadyAllowed); return }
        val labels = asking.map {
            if (it == video) activity.getString(R.string.permission_summary, text(R.string.permission_camera), text(R.string.permission_camera_description))
            else activity.getString(R.string.permission_summary, text(R.string.permission_microphone), text(R.string.permission_microphone_description))
        }
        mediaDialog = ViaDialog(activity)
            .title(activity.getString(R.string.message_permission_request, policy.domain(origin).ifEmpty { text(R.string.unknown_website) }))
            .message(labels.joinToString("\n") { activity.getString(R.string.list_item_dash, it) })
            .check(R.string.remember_my_choice, false)
            .positive(R.string.allow) { _, result ->
                grant(alreadyAllowed + asking, remember = result.checked)
            }.negativeResult(R.string.action_dont_allow) { _, result ->
                if (result.checked) asking.forEach { policy.remember(origin, kinds.getValue(it), false) }
                grant(alreadyAllowed)
            }.onCancel { grant(alreadyAllowed) }
        mediaDialog?.show()
    }

    private fun installScript(url: String) {
        val tab = current()
        ScriptInstaller(activity) { scriptId ->
            navigator?.push(ViaRoute.ScriptDetails(scriptKey = scriptId, viewDependencies = true))
        }.fromBrowserUrl(url, onDownload = tab?.let { { requestDownload(it, url, it.page.userAgent, null, null, 0) } }) {
            reloadTabPreferences()
        }
    }

    private fun installLegacyAddon(payload: String) {
        val context = activity.applicationContext
        activity.launchIo({
            val script = LegacyAddon.decode(payload)?.toScript()
            script?.let { value -> ScriptStore(context).use { value to it.findByIdentity(value.scriptId, value.downloadUrl) } }
        }, { candidate ->
            val (script, existing) = candidate ?: return@launchIo
            val version = script.version ?: existing?.version ?: "0.1"
            val title = if (existing == null) R.string.title_install_script
            else if (version == existing.version) R.string.title_reinstall_script else R.string.title_update_script
            val message = if (existing == null) activity.getString(R.string.message_install_script, script.name, version)
            else if (version == existing.version) activity.getString(R.string.message_reinstall_script, script.name, version)
            else activity.getString(R.string.message_update_script, script.name, existing.version ?: "0.1", version)
            ViaDialog(activity).title(title).message(message)
                .positive(android.R.string.ok) { _, _ ->
                    activity.launchIo({
                        val manager = ScriptManager(ScriptStore(context))
                        try {
                            val saved = manager.update(
                                script.copy(
                                    id = existing?.id ?: 0,
                                    enabled = existing?.enabled ?: script.enabled,
                                    userOverrides = existing?.userOverrides,
                                ),
                            )
                            manager.ensureDependencies(saved)
                        } finally { manager.close() }
                    }, { dependenciesReady ->
                        toast(
                            activity.getString(
                                if (dependenciesReady) R.string.toast_install_script_successfully
                                else R.string.toast_install_script_failed_dependency_error,
                                script.name,
                            ),
                        )
                        reloadTabPreferences()
                    }, { error ->
                        Log.e("ViaScripts", "Addon install failed", error)
                        toast(activity.getString(R.string.toast_install_script_failed_unknown, script.name))
                    })
                }.negative(android.R.string.cancel).show()
        }, { error -> Log.e("ViaScripts", "Addon parse failed", error) })
    }

    private fun requestExternalApp(url: String, fromUserInput: Boolean = false): Boolean {
        val cleanUrl = UrlResolver.trimInput(url)
        if (cleanUrl.isEmpty()) return false
        val intent = runCatching {
            when {
                MailTo.isMailTo(cleanUrl) -> MailTo.parse(cleanUrl).let { mail ->
                    Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", mail.to.orEmpty(), null)).apply {
                        mail.to?.takeIf { it.isNotEmpty() }?.let { putExtra(Intent.EXTRA_EMAIL, it.split(Regex("\\s*,\\s*")).toTypedArray()) }
                        mail.cc?.takeIf { it.isNotEmpty() }?.let { putExtra(Intent.EXTRA_CC, it.split(Regex("\\s*,\\s*")).toTypedArray()) }
                        mail.subject?.takeIf { it.isNotEmpty() }?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                        mail.body?.takeIf { it.isNotEmpty() }?.let { putExtra(Intent.EXTRA_TEXT, it) }
                    }
                }
                cleanUrl.startsWith("tel:", true) || cleanUrl.startsWith("sms:", true) -> Intent(Intent.ACTION_VIEW, cleanUrl.toUri())
                else -> {
                    val normalized = if (cleanUrl.startsWith("tg:", true) && !cleanUrl.startsWith("tg://", true)) "tg://" + cleanUrl.substring(3) else cleanUrl
                    Intent.parseUri(normalized, Intent.URI_INTENT_SCHEME).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        addCategory(Intent.CATEGORY_BROWSABLE)
                    }
                }
            }
        }.getOrNull() ?: return false
        val rawPolicy = WebsitePermissions(preferences, siteConfigurations).openAppMode(currentPage()?.url ?: current()?.url.orEmpty())
        val policy = if (fromUserInput && rawPolicy == SitePermissionMode.BLOCK) SitePermissionMode.ASK else rawPolicy
        if (policy == SitePermissionMode.BLOCK || !isBrowserRouteTop()) return !fromUserInput
        val info = intent.resolveActivityInfo(activity.packageManager, PackageManager.GET_META_DATA) ?: return false
        val label = if (info.packageName == "android") "" else activity.packageManager.getApplicationLabel(info.applicationInfo).toString()
        fun launch() { runCatching { activity.startActivity(intent) }.onFailure { toast(text(R.string.toast_operation_failed)) } }
        if (policy == SitePermissionMode.ALLOW) { launch(); return true }
        val prompt = if (label.isEmpty()) text(R.string.msg_intent) else activity.getString(R.string.allow_website_to_open_app_message, label)
        ViaToast.show(activity, prompt, actionText = text(android.R.string.ok), onActionLongClick = {
            ViaDialog(activity).title(R.string.open_app).message(cleanUrl)
                .positive(R.string.open) { _, _ -> launch() }
                .negative(android.R.string.cancel)
                .neutral(android.R.string.copy) { copy(cleanUrl) }.show()
            true
        }) { launch() }
        return true
    }

    private fun installSelectionActions(web: EnginePage) {
        web.setSelectionActions(
            listOf(
                SelectionAction(0, text(R.string.search_in_via), hide = true),
                SelectionAction(SELECTION_SEARCH, text(R.string.search_hint)),
                SelectionAction(SELECTION_FIND, text(R.string.find)),
            ),
        ) { id, selectedText ->
            if (selectedText.isNotEmpty() && !destroyed) when (id) {
                SELECTION_SEARCH -> searchSelectionInNewTab(selectedText)
                SELECTION_FIND -> { web.finishSelection(); showFind(selectedText) }
            }
        }
    }

    private fun searchSelectionInNewTab(selectedText: String) {
        val query = UrlResolver.trimInput(selectedText).takeIf(String::isNotEmpty) ?: return
        if (dispatchInternalCommand(query)) return
        val target = if (UrlParser(query).isValid) {
            val url = UrlResolver.normalizeInput(query, preferences.effectiveSearchUrl()) ?: return
            if (UrlResolver.isExternalScheme(url) && requestExternalApp(url, fromUserInput = true)) return
            url
        } else {
            recordSearchQuery(query)
            UrlResolver.search(preferences.effectiveSearchUrl(), query)
        }
        newTab(target)
    }

    private fun onBrowserNetworkChanged() {
        activity.runOnUiThread {
            if (destroyed) return@runOnUiThread
            val manager = networkMonitor ?: return@runOnUiThread
            val capabilities = manager.activeNetwork?.let(manager::getNetworkCapabilities)
            if (capabilities != null && downloader.hasPending()) {
                try {
                    DownloadService.start(activity, DownloadService.ACTION_PAUSE_ALL)
                } catch (error: IllegalStateException) {
                    Log.w("ViaDownloads", "Cannot start pending downloads", error)
                }
            }
            val allowImages = capabilities == null || capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            if (networkAllowsImages != allowImages) {
                networkAllowsImages = allowImages
                if (::tabs.isInitialized) reloadTabPreferences()
            }
        }
    }

    // --- TabController.Host & ExtensionHost.Tabs ---

    private inner class BrowserHost : TabController.Host {
        private val localNetworkErrorChecks = WeakHashMap<EnginePage, String>()

        private fun requestLocalNavigation(
            tab: BrowserTab,
            url: String,
            deferUntilResumed: Boolean = false,
            proceed: () -> Unit,
        ): Boolean {
            if (LocalNetworkAccess.hasPermission(activity) || !LocalNetworkAccess.isKnownLocalUrl(activity, url) ||
                destroyed || !isBrowserRouteTop() || current()?.id != tab.id
            ) return false
            if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                if (!deferUntilResumed) return false
                val web = tab.page
                activity.lifecycle.addObserver(object : LifecycleEventObserver {
                    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                        if (event == Lifecycle.Event.ON_DESTROY) source.lifecycle.removeObserver(this)
                        if (event != Lifecycle.Event.ON_RESUME) return
                        source.lifecycle.removeObserver(this)
                        mainHandler.post {
                            if (destroyed) return@post
                            if (!isBrowserRouteTop() || current()?.page !== web ||
                                !requestLocalNavigation(tab, url, proceed = proceed)
                            ) proceed()
                        }
                    }
                })
                return true
            }
            LocalNetworkAccess.request(activity) {
                if (!destroyed && tabs.contains(tab.id)) {
                    proceed()
                    if (current()?.id == tab.id) updateChrome()
                }
            }
            return true
        }

        override fun onBeforeNavigate(tab: BrowserTab, url: String, proceed: () -> Unit): Boolean {
            if (isBrowserRouteTop() && current()?.id == tab.id) activity.allowLocalNetworkPermissionRetry()
            return requestLocalNavigation(tab, url, deferUntilResumed = !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED), proceed = proceed)
        }

        override fun onBeforeRestore(tab: BrowserTab, url: String, proceed: () -> Unit): Boolean =
            requestLocalNavigation(tab, url, deferUntilResumed = !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED), proceed = proceed)

        override fun onError(tab: BrowserTab, error: LoadError) {
            if (!error.method.equals("GET", true) || !error.mayBeNetworkUnreachable ||
                LocalNetworkAccess.hasPermission(activity) || activity.localNetworkPermissionDeclined ||
                !isBrowserRouteTop() || current()?.id != tab.id
            ) return
            val web = tab.page
            val failedUrl = error.url
            if (localNetworkErrorChecks[web] == failedUrl) return
            localNetworkErrorChecks[web] = failedUrl
            LocalNetworkAccess.resolveLocalUrl(activity, failedUrl) { local ->
                if (local && !destroyed && isBrowserRouteTop() && current()?.page === web && web.url == failedUrl) {
                    LocalNetworkAccess.request(activity) { granted ->
                        if (granted && !destroyed && isBrowserRouteTop() && current()?.page === web && web.url == failedUrl) web.reload()
                    }
                }
            }
        }

        override fun onResourceAvailabilityChanged(tab: BrowserTab, hasMedia: Boolean) {
            if (current()?.id == tab.id) showSniffer = preferences.showSnifferButton && hasMedia
        }

        override fun onCurrentPageChanged(tab: BrowserTab) {
            if (current()?.id == tab.id) attachSelected()
            scheduleSessionPersist(800L)
        }

        override fun onReaderCheckRequested() {
            val view = currentPage() ?: return
            ReaderMode(activity).detectPrepared(view) { state ->
                val openMenu = activeOverlay as? BrowserOverlayState.Menu
                if (openMenu != null) {
                    activeOverlay = openMenu.copy(runtimeState = openMenu.runtimeState.copy(readerState = state))
                }
                if (state == ReaderState.AUTO_ENTER) {
                    ReaderMode(activity).enter(view, preferences.readerThemeColor, preferences.readerTextSize, preferences.readerCustomCss.orEmpty()) { active ->
                        if (active) updateReaderColor(view, true)
                    }
                }
            }
        }

        override fun onPageCreated(tab: BrowserTab) {
            adMarker.attach(tab.page, tabs.bridgeSecret)
            installSelectionActions(tab.page)
        }

        override fun onPageStarted(tab: BrowserTab, url: String) {
            localNetworkErrorChecks.remove(tab.page)
            setPageTopSafeArea(tab.page, false)
            if (awaitingRestorePrompt && !restoring && !handlingColdStartIncoming && isRestorableSessionUrl(url)) {
                clearPendingRestorePrompt()
                sessionWorker.execute { clearOpenSessionMarkers() }
            }
            pageColors.onPageStarted(tab.page, tab.internalDocumentUrl ?: url)
            adMarker.onPageStarted(tab.page)
            if (current()?.id == tab.id) updateChrome()
            if (isRestorableSessionUrl(url)) scheduleSessionPersist(1500L)
        }

        override fun onPageFinished(tab: BrowserTab, url: String, title: String?) {
            pageColors.onPageFinished(tab.page, tab.page.url ?: url)
            val resolvedUrl = tab.page.url ?: url
            detectPageTopSafeArea(tab.page, resolvedUrl)
            installScreenOrientationPolyfill(tab.page, resolvedUrl)
            if (privacyPolicy.mayRecord(url) && !isLocal(url) && history.record(url, title)) {
                GeneratedDocumentState.mark(GeneratedDocumentState.HISTORY)
            }
            if (current()?.id == tab.id) updateChrome()
            scheduleSessionPersist(800L)
        }

        override fun onLocationChanged(tab: BrowserTab, url: String) {
            tabs.notifyTabChanged(tab)
            if (current()?.id == tab.id) updateChrome()
            scheduleSessionPersist(1000L)
        }

        override fun onVisited(tab: BrowserTab, url: String): Boolean = privacyPolicy.mayRecord(url) && !isLocal(url)
        override fun getVisited(tab: BrowserTab, urls: Array<String>): BooleanArray = history.visited(urls)

        override fun onTitleChanged(tab: BrowserTab, title: String) {
            tabs.notifyTabChanged(tab)
            if (current()?.id == tab.id) updateChrome()
            scheduleSessionPersist(1500L)
        }

        override fun onIconChanged(tab: BrowserTab, icon: Bitmap?) {
            tabs.notifyTabChanged(tab)
            if (icon == null) return
            val url = tab.page.url
            applicationIoScope.launch {
                try { HomeIcons.save(activity, url, icon) }
                catch (error: Exception) { Log.w("Via", "Cannot store page favicon", error) }
            }
        }

        override fun onTouchIconChanged(tab: BrowserTab, iconUrl: String) {
            val pageUrl = tab.page.url ?: return
            if (iconUrl.contains("favicon.ico") || pageUrl.startsWith("file://", true)) return
            applicationIoScope.launch {
                try { TouchIconStore.download(activity, iconUrl, pageUrl) }
                catch (error: CancellationException) { throw error }
                catch (error: Exception) { Log.w("Via", "Cannot store page touch icon", error) }
            }
        }

        override fun onProgressChanged(tab: BrowserTab, progress: Int) {
            pageColors.onProgressChanged(tab.page, progress)
            if (current()?.id == tab.id) {
                val adjusted = (if (pageTypeOf(tab.page.url).isInternalDocument || isHome(tab.url)) 100 else progress) + 20
                pageProgress = adjusted
                isPageLoading = adjusted < 100 && progress > 0
            }
        }

        override fun onDownload(tab: BrowserTab, url: String, userAgent: String?, disposition: String?, mimeType: String?, size: Long, body: java.io.InputStream?) {
            val extensions = extensionHost
            if (extensions != null && (body != null || UrlResolver.isHttpUrl(url)) &&
                ExtensionFiles.isPackage(url, mimeType, disposition, extensions.manager.storeInfo)) {
                if (body != null) {
                    val extSuffix = ExtensionFiles.primaryExtension(extensions.manager.storeInfo)
                    val streamId = DownloadStreamRegistry.register(activity.applicationContext, body, extSuffix)
                    extensions.installLink(ExtensionHost.LinkInstall(url, userAgent, disposition, mimeType, size, streamId))
                } else {
                    extensions.installUrl(url, userAgent, disposition, mimeType)
                }
                return
            }
            requestDownload(tab, url, userAgent, disposition, mimeType, size, body)
        }

        override fun onBridgeCommand(tab: BrowserTab, command: Int): Int {
            val result = if (command == 515 && toolbarsShown) 1 else 0
            runOnUiSafe {
                when (command) {
                    BridgeCommand.SHOW_BOOKMARKS -> showBookmarks()
                    BridgeCommand.SHOW_ADDRESS_INPUT -> showAddressInput()
                    BridgeCommand.PRINT -> BrowserPrinting.print(activity, currentPage())
                    BridgeCommand.AD_MARKER -> currentPage()?.let { adMarker.start(it) }
                }
            }
            return result
        }

        override fun onBridgeDownload(tab: BrowserTab, url: String, name: String?, mime: String?) {
            runOnUiSafe {
                if (resourceImageActions.acceptDownload(url, mime)) return@runOnUiSafe
                val actual = mime ?: return@runOnUiSafe
                val filename = findDownloadName(url)
                val disposition = filename?.let { "attachment; filename*=UTF-8''${Uri.encode(it)}" }
                requestDownload(tab, actual, tab.page.userAgent, disposition, null, -1)
            }
        }

        override fun onBridgeMessage(tab: BrowserTab, token: String, json: String) {
            val message = runCatching { JSONObject(json) }.getOrNull() ?: return
            if (blobDownloadTransfer.handleMessage(message)) return
            if (adMarker.handleMessage(tab.page, message)) return
            when (message.optInt("action")) {
                BridgeMessageAction.DOCUMENT_PHASE -> {
                    val runAt = message.optInt("runAt")
                    val from = message.optInt("from")
                    if (runAt != 0 && from != 0) runOnUiSafe {
                        tabs.injectDocumentPhase(from, runAt)
                        val target = tabs.all.firstOrNull { it.page.id == from }
                        if (target != null) {
                            if (runAt == 1) installScreenOrientationPolyfill(target.page, target.page.url)
                            if (runAt == 2 || runAt == 4) detectPageTopSafeArea(target.page, target.page.url)
                        }
                    }
                }
                BridgeMessageAction.DOWNLOAD_NAME -> {
                    val url = message.optString("url")
                    val name = message.optString("name")
                    if (url.isNotEmpty() && name.isNotEmpty()) {
                        rememberDownloadName(url, name)
                    }
                }
                BridgeMessageAction.NAVIGATE -> message.optString("text").takeIf { it.isNotEmpty() }?.let { value -> runOnUiSafe { navigate(value) } }
                107 -> message.optString("url").takeIf { it.isNotEmpty() }?.let { url ->
                    runOnUiSafe { requestDownload(tab, url, tab.page.userAgent, null, null, -1) }
                    runOnUiSafe { showTranslation(fallback = true) }
                }
                108 -> runOnUiSafe { showTranslation(fallback = true) }
                109 -> {
                    val from = message.optInt("from")
                    val supported = message.optBoolean("supported")
                    if (from != 0) runOnUiSafe {
                        if (tab.page.id == from) setPageTopSafeArea(tab.page, supported)
                    }
                }
                110 -> {
                    val from = message.optInt("from")
                    val lock = if (message.isNull("lock")) null else message.optString("lock").takeIf { it.isNotEmpty() }
                    if (from != 0) runOnUiSafe {
                        if (tab.page.id == from && current()?.page === tab.page) {
                            handleWebScreenOrientationLock(lock)
                        }
                    }
                }
            }
        }

        override fun onBridgeRecord(tab: BrowserTab, url: String, mime: String?) {
            val rule = AdMarker.rule(url, mime.orEmpty()) ?: return
            FilterStore(activity.applicationContext).appendCustom(rule)
            runOnUiSafe { reloadTabPreferences() }
        }

        override fun onBridgeToast(tab: BrowserTab, text: String) = runOnUiSafe { toast(text) }
        override fun onBridgeAddon(tab: BrowserTab, id: String) = runOnUiSafe { installLegacyAddon(id) }

        override fun installedAddonIds(tab: BrowserTab): String {
            return ScriptStore(activity.applicationContext).use { store ->
                store.list().mapNotNull { script ->
                    script.homepageUrl?.takeIf { it.startsWith("https://app.viayoo.com/addons/") }
                        ?.substring(30)?.takeIf(TextUtils::isDigitsOnly)
                }.joinToString(",", "[", "]")
            }
        }

        override fun onInternalUrl(tab: BrowserTab, url: String) = showInternal(tab, url)
        override fun onExternalUrl(tab: BrowserTab, url: String) {
            if (url.startsWith("via://search")) navigate(url) else requestExternalApp(url)
        }

        override fun onNavigationRequest(tab: BrowserTab, url: String): Boolean {
            if (adMarker.isActive) return true
            fun localPermission() = requestLocalNavigation(tab, url) { tabs.navigate(tab, url, localNetworkChecked = true) }
            val source = tab.page.url ?: return localPermission()
            if (!URLUtil.isNetworkUrl(source) || !URLUtil.isNetworkUrl(url)) return localPermission()
            if (WebsitePermissions(preferences, siteConfigurations).redirectionAllowed(source)) return localPermission()
            val from = DocumentPolicy.navigationDomain(source)
            val destination = DocumentPolicy.navigationDomain(url)
            if (from.isNotEmpty() && destination.equals(from, ignoreCase = true)) return localPermission()
            if (!isBrowserRouteTop()) return true
            val prompt = if (destination.isEmpty()) text(R.string.allow_page_redirection_msg)
            else activity.getString(R.string.allow_page_redirection_to_msg, destination)
            ViaToast.show(activity, prompt, actionText = text(R.string.allow_popup)) {
                if (current()?.id == tab.id) { tabs.navigate(tab, url); updateChrome() }
            }
            return true
        }

        override fun onCreateWindow(tab: BrowserTab, request: PopupRequest) {
            if (adMarker.isActive) { request.deny(); return }
            val url = current()?.url.orEmpty()
            val configuration = UrlResolver.siteKey(url)?.let(siteConfigurations::get)?.takeIf { it.isEnabled }
            val redirectionAllowed = configuration?.allowRedirection(preferences.webFlags)
                ?: (preferences.webFlags and WebFlags.ASK_PAGE_REDIRECTION == 0L)
            val prompt = when {
                preferences.webFlags and WebFlags.BLOCK_POPUPS != 0L && !request.userGesture -> R.string.block_popup_message
                URLUtil.isNetworkUrl(url) && !redirectionAllowed -> R.string.allow_page_redirection_msg
                else -> null
            }
            if (prompt == null) { tabs.createPopupWindow(request); return }
            if (!isBrowserRouteTop()) { request.deny(); return }
            ViaToast.show(activity, prompt, actionText = R.string.allow_popup, onCancel = { request.deny() }) {
                tabs.createPopupWindow(request)
            }
        }

        override fun onPopupCreated(opener: BrowserTab, popup: BrowserTab) { attachSelected() }
        override fun onWindowClosed(tab: BrowserTab) { if (!restoring) attachSelected() }

        override fun onFormResubmission(tab: BrowserTab, request: FormResubmissionRequest) {
            if (!tab.page.view.isShown) { request.cancel(); return }
            ViaDialog(activity).title(R.string.title_form_resubmission).message(R.string.message_form_resubmission)
                .cancelable(true).canceledOnTouchOutside(false)
                .onCancel { request.cancel() }
                .positive(android.R.string.ok) { _, _ -> request.resend() }
                .negative(android.R.string.cancel) { request.cancel() }.show()
        }

        override fun onHttpAuth(tab: BrowserTab, request: HttpAuthRequest) {
            httpAuthRequest = request
        }

        override fun onSslError(tab: BrowserTab, request: SslErrorRequest) =
            SslErrorDialogs.show(activity, tab.page.url, preferences, request)

        override fun onFileChooser(tab: BrowserTab, request: FileChooserRequest): Boolean = chooseFile(request)
        override fun onGeolocationPrompt(tab: BrowserTab, request: LocationRequest) = requestLocation(tab, request)
        override fun onGeolocationHidePrompt(tab: BrowserTab) {
            if (locationTab === tab) clearLocationPrompt()
        }
        override fun onAndroidPermissions(permissions: Array<String>, complete: (Boolean) -> Unit) {
            requestRuntimePermissions(permissions) { complete(permissions.all(::hasPermission)) }
        }
        override fun onPermissionRequest(tab: BrowserTab, request: MediaPermissionRequest) = requestMediaPermission(request)
        override fun onPermissionRequestCanceled(tab: BrowserTab, request: MediaPermissionRequest) {
            if (pendingPermission == request) {
                pendingPermission = null
                mediaDialog?.dismiss()
                mediaDialog = null
            }
        }
        override fun onShowFullscreen(tab: BrowserTab, request: FullscreenRequest) = showVideo(request)
        override fun onHideFullscreen(tab: BrowserTab) = hideVideo()
        override fun onUserScript(tab: BrowserTab, url: String) = installScript(url)
    }

    private inner class ExtensionTabs : ExtensionHost.Tabs {
        private fun tabOf(page: EnginePage) = tabs.all.firstOrNull { it.page === page }
        override fun openTab(active: Boolean): EnginePage {
            val tab = tabs.createTab("", select = active, loadInitialUrl = false, insertIndex = tabs.indexOf(current()) + 1)
            if (active) attachSelected() else updateChrome()
            return tab.page
        }
        override fun openUrl(url: String) {
            navigator?.popToRoot()
            newTab(url)
        }
        override fun select(page: EnginePage) {
            tabOf(page)?.let { tabs.select(it.id); attachSelected() }
        }
        override fun close(page: EnginePage) { tabOf(page)?.let(::closeTab) }
        override fun download(link: ExtensionHost.LinkInstall) =
            requestDownload(current()?.url, link.url, link.userAgent, link.disposition, link.mime, link.size, link.streamId)
        override fun download(download: ExtensionDownload) {
            val streamId = DownloadStreamRegistry.register(activity.applicationContext, download.body) { saved, bytes ->
                download.finish(
                    when (saved) {
                        true -> ExtensionDownload.Outcome.COMPLETE
                        false -> ExtensionDownload.Outcome.FAILED
                        null -> ExtensionDownload.Outcome.CANCELED
                    },
                    bytes,
                )
            }
            requestDownload(null, download.url, null, download.disposition, download.mimeType, download.size, streamId, download.fileName)
        }
        override fun openSettings() { navigator?.push(ViaRoute.ExtensionSettings) }
    }

    // --- Helpers ---

    private fun setRestorePromptPending(pending: Boolean) {
        awaitingRestorePrompt = pending
        UpdateRelaunchRecovery.setRestorePromptPending(preferences, pending)
    }

    private fun clearPendingRestorePrompt() {
        pendingRestoreTabs = emptyList()
        restoreToastVisible = false
        setRestorePromptPending(false)
    }

    private fun showRestoreTabsPrompt(saved: List<SessionTab>) {
        if (destroyed || saved.isEmpty() || restoreToastVisible) return
        restoreToastVisible = true
        ViaToast.show(
            context = activity,
            text = text(R.string.restore_tabs_hint),
            duration = ViaToast.LENGTH_LONG,
            actionText = text(android.R.string.ok),
            onCancel = {
                restoreToastVisible = false
                if (!destroyed && activityResumed && awaitingRestorePrompt) {
                    clearPendingRestorePrompt()
                    if (tabs.all.none { isRestorableSessionUrl(it.url) }) {
                        sessionWorker.execute { clearOpenSessionMarkers() }
                    }
                }
            },
        ) {
            clearPendingRestorePrompt()
            restoreIncomingSessions(saved.map { it.id }, saved.firstOrNull { it.flags and 4 != 0 }?.id)
        }
    }

    private fun restoreIncomingSessions(ids: List<String>, selected: String?) {
        sessionWorker.execute {
            val entries = ids.mapNotNull { id -> sessions.find(id)?.let { it to SessionState.read(it.filePath) } }
            runOnUiSafe {
                if (entries.isEmpty()) return@runOnUiSafe
                val shouldSelect = tabs.size == 0 || current() == null || entries.any { it.first.id == selected }
                val selectedIndex = entries.indexOfFirst { it.first.id == selected }.takeIf { it >= 0 } ?: entries.lastIndex
                val restored = entries.map { (row, state) -> tabs.restoreSessionTab(row, select = false, original = state) }
                if (shouldSelect) tabs.select(restored[selectedIndex].id)
                val selectedId = if (shouldSelect) entries.getOrNull(selectedIndex)?.first?.id else null
                entries.forEach { (row, _) ->
                    val flags = privacyPolicy.openSessionFlags(row.url, row.id == selectedId)
                    sessionWorker.execute { sessions.save(row.copy(flags = flags, lastVisitedAt = System.currentTimeMillis())) }
                }
                attachSelected()
            }
        }
    }

    private fun canPersistOpenSessions(): Boolean {
        if (!initialized || destroyed || customMode || restoring) return false
        val hasActiveRestorable = tabs.all.any { isRestorableSessionUrl(it.url) }
        if (awaitingRestorePrompt && !hasActiveRestorable) return false
        return true
    }

    private fun scheduleSessionPersist(delayMs: Long = 800L) {
        if (!canPersistOpenSessions()) return
        mainHandler.removeCallbacks(debouncedSessionPersist)
        mainHandler.postDelayed(debouncedSessionPersist, delayMs)
    }

    private fun persistRestorableSessions(captureSelected: Boolean = true) {
        mainHandler.removeCallbacks(debouncedSessionPersist)
        val snapshot = tabs.captureSessionSnapshot(captureSelected = captureSelected)
        pendingSessionPersist = sessionWorker.submit { sessions.replaceOpen(snapshot.writeFiles()) }
    }

    private fun clearOpenSessionMarkers() {
        sessions.listOpen(true).forEach { row ->
            if (row.isIncognito) deleteSession(row.id)
            else sessions.save(row.copy(flags = row.flags and 6.inv()))
        }
    }

    private fun deleteSession(id: String) {
        val row = sessions.find(id)
        if (sessions.delete(id)) row?.filePath?.let { File(it).delete() }
    }

    private fun consumeExternalIntentClose(tab: BrowserTab): Boolean {
        val selected = current()
        val shouldReturn = externalIntentReturnToCaller && selected != null && selected.id == tab.id && tabs.size <= 1 &&
            !ResourceDocument.isInternalPage(activity, selected.page.url ?: selected.url)
        externalIntentReturnToCaller = false
        return shouldReturn
    }

    private fun restoredTabsState(state: Bundle?): Bundle? {
        val name = state?.getString(TABS_STATE_FILE)
        if (name != null && state.getInt(TABS_STATE_VERSION, 0) == BrowserInstanceState.VERSION) {
            BrowserInstanceState.read(activity, name)?.let { return it }
        }
        return state?.getBundle(TABS_STATE)
    }

    private fun recordSearchQuery(query: String) {
        if (!privacyPolicy.enabled && SearchSuggestionSource.SEARCH_HISTORY in preferences.searchSuggestions) {
            SuggestionRepository(database).recordQuery(query)
        }
    }

    private fun pasteAndGo() {
        val text = clipboardText()
        if (text.isEmpty()) return
        val candidates = UrlResolver.extractUrls(text)
        when {
            candidates.size > 1 -> ViaDialog(activity)
                .title(R.string.message)
                .message(text)
                .items(candidates.toTypedArray(), onClick = { which -> navigate(candidates[which]) })
                .positive(R.string.open_all) { _, _ ->
                    candidates.forEachIndexed { index, candidate ->
                        tabs.createTab(candidate, select = index == candidates.lastIndex)
                    }
                    attachSelected()
                }
                .negative(android.R.string.cancel)
                .show()
            candidates.isNotEmpty() -> navigate(candidates[0])
            else -> navigate(text)
        }
    }

    private fun clipboardText(): String = try {
        val manager = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
    } catch (_: Exception) {
        ""
    }

    private fun copyText(value: String) {
        copy(value)
        ViaToast.show(activity, R.string.toast_copy_text_successful)
    }

    private fun copy(value: String) {
        (activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(ClipData.newPlainText(text(R.string.hint_url), value))
    }

    private fun bookmarkFolderId(link: String): String? {
        if (!link.startsWith("v://bookmarks", true)) return null
        val start = link.indexOf("?folder=").takeIf { it >= 0 }?.plus(8) ?: return null
        val end = link.indexOf('&', start).takeIf { it >= 0 } ?: link.length
        return link.substring(start, end).takeIf(String::isNotEmpty)
    }

    private fun adBlockingFor(url: String): Boolean =
        UrlResolver.siteKey(url)?.let(siteConfigurations::get)?.takeIf { it.isEnabled }?.adBlocking(preferences.webFlags)
            ?: (preferences.webFlags and WebFlags.AD_BLOCKING != 0L)

    private fun adMarkedFor(url: String): Boolean {
        val siteHost = UrlResolver.host(url).orEmpty()
        return siteHost.isNotEmpty() && FilterStore(activity).readCustom().contains(siteHost)
    }

    private fun isRestorableSessionUrl(url: String?): Boolean = SessionState.acceptsUrl(activity, url)
    private fun isConfiguredHome(tab: BrowserTab): Boolean = isHome(tab.page.url ?: tab.url)
    private fun isHome(url: String): Boolean = when (pageTypeOf(url)) {
        InternalPageType.HOMEPAGE -> preferences.home == "about:home" || preferences.home == "about:links"
        InternalPageType.BOOKMARKS -> preferences.home == "about:bookmarks"
        InternalPageType.BLANK -> preferences.home == "about:blank"
        else -> url.equals(preferences.home, true) || url.equals(preferences.home + "/", true) ||
            url == "about:home" && preferences.home == "about:links"
    }

    private fun pageTypeOf(url: String?): InternalPageType {
        if (url.isNullOrEmpty()) return InternalPageType.EMPTY
        val prefix = "file://${activity.filesDir.path}/"
        if (!url.startsWith(prefix)) return InternalPageType.EXTERNAL
        val name = url.substring(prefix.length).substringBefore('?').substringBefore('#')
        return when (name) {
            "homepage.html", "homepage2.html" -> InternalPageType.HOMEPAGE
            "bookmarks.html" -> InternalPageType.BOOKMARKS
            "folder.html" -> InternalPageType.FOLDER
            "history.html" -> InternalPageType.HISTORY
            "catalog.html" -> InternalPageType.CATALOG
            "log.html" -> InternalPageType.LOG
            "res.html" -> InternalPageType.RESOURCES
            "save.html" -> InternalPageType.SAVED_PAGES
            "about.html" -> InternalPageType.ABOUT
            "blank.html" -> InternalPageType.BLANK
            "images.html" -> InternalPageType.IMAGES
            else -> InternalPageType.EXTERNAL
        }
    }

    private fun isLocal(url: String) = UrlResolver.isLocalPage(url, activity.filesDir.path)

    private fun visibleUrl(tab: BrowserTab?) = tab?.url?.takeUnless { isLocal(it) }.orEmpty()

    private fun isPageLoading(tab: BrowserTab): Boolean {
        if (isHome(tab.url) || pageTypeOf(tab.page.url).isInternalDocument) return false
        return tab.page.progress in 1 until 80
    }

    fun night(): Boolean {
        val scheme = activity.intent.getIntExtra("CUSTOM_TAB_COLOR_SCHEME", 0)
        return if (customMode && scheme != 0) scheme == 2 else preferences.isNightMode
    }

    private fun current(): BrowserTab? = if (::tabs.isInitialized) tabs.selected else null
    private fun currentPage(): EnginePage? = current()?.page
    private fun dp(value: Int) = (value * activity.resources.displayMetrics.density + 0.5f).toInt()
    private fun text(key: Int) = activity.getString(key)
    private fun toast(value: String) = ViaToast.makeText(activity, value, ViaToast.LENGTH_SHORT).show()
    private fun runOnUiSafe(block: () -> Unit) {
        activity.runOnUiThread { if (!destroyed) block() }
    }

    /**
     * Hosts [webHostContainer] with exact inset bounds. During toolbar hide/show animations,
     * [setContentMargins] with `inPlace = true` measures and lays out [webHostContainer] directly
     * without calling `requestLayout()`, preventing per-frame layout traversal up through Compose's
     * AndroidView host and ViewRootImpl.
     */
    private class WebViewportContainer(context: Context) : FrameLayout(context) {
        private var insetLeft = 0
        private var insetTop = 0
        private var insetRight = 0
        private var insetBottom = 0

        fun setContentMargins(left: Int, top: Int, right: Int, bottom: Int, inPlace: Boolean) {
            if (insetLeft == left && insetTop == top && insetRight == right && insetBottom == bottom) return
            insetLeft = left
            insetTop = top
            insetRight = right
            insetBottom = bottom
            if (inPlace && isLaidOut && width > 0 && height > 0) {
                layoutChildrenInPlace(width, height)
                invalidate()
            } else {
                requestLayout()
            }
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val w = getDefaultSize(suggestedMinimumWidth, widthMeasureSpec)
            val h = getDefaultSize(suggestedMinimumHeight, heightMeasureSpec)
            setMeasuredDimension(w, h)
            measureChildrenForBounds(w, h)
        }

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            layoutChildrenInPlace(right - left, bottom - top)
        }

        private fun measureChildrenForBounds(parentW: Int, parentH: Int) {
            val cw = (parentW - insetLeft - insetRight).coerceAtLeast(0)
            val ch = (parentH - insetTop - insetBottom).coerceAtLeast(0)
            val wSpec = MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY)
            val hSpec = MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY)
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child.visibility != GONE) child.measure(wSpec, hSpec)
            }
        }

        private fun layoutChildrenInPlace(parentW: Int, parentH: Int) {
            measureChildrenForBounds(parentW, parentH)
            val r = (parentW - insetRight).coerceAtLeast(insetLeft)
            val b = (parentH - insetBottom).coerceAtLeast(insetTop)
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child.visibility != GONE) child.layout(insetLeft, insetTop, r, b)
            }
        }
    }
}

package dev.ujhhgtg.via.data.settings

import kotlinx.serialization.Serializable

/** 64-bit flags packed into [AppSettings.webFlags] (low 32 bits = legacy webflag, high 32 bits = legacy webflag2). */
object WebFlags {
    const val AD_BLOCKING = 1L shl 0
    const val LOCATION_ASK = 1L shl 1
    const val JAVASCRIPT = 1L shl 3
    const val IMAGES = 1L shl 4
    const val IMAGES_WIFI_ONLY = 1L shl 5
    const val IMAGES_MASK = IMAGES or IMAGES_WIFI_ONLY
    const val INCOGNITO = 1L shl 6
    const val DO_NOT_TRACK = 1L shl 7
    const val SAVE_DATA = 1L shl 8
    const val QUICK_BACK = 1L shl 9
    const val DESKTOP_MODE = 1L shl 11
    const val WEB_PAGE_DEBUG = 1L shl 12
    const val COOKIES = 1L shl 13
    const val THIRD_PARTY_COOKIES = 1L shl 14
    const val BLOCK_POPUPS = 1L shl 15
    const val DO_NOT_SELL_OR_SHARE = 1L shl 16
    const val CLIPBOARD_BLOCK = 1L shl 17
    const val CLIPBOARD_ASK = 1L shl 18
    const val FORCE_ZOOM = 1L shl 19
    const val DISABLE_SAFE_BROWSING = 1L shl 21
    const val MULTIPLE_WINDOWS = 1L shl 22
    const val CAMERA_ASK = 1L shl 23
    const val MICROPHONE_ASK = 1L shl 24
    const val OPEN_APP_BLOCK = 1L shl 25
    const val OPEN_APP_ASK = 1L shl 26
    const val ASK_PAGE_REDIRECTION = 1L shl 27
    const val DISABLE_SCRIPTS = 1L shl 28
    const val DISABLE_WEBRTC = 1L shl 29
    const val VIBRATE = 1L shl 30
    const val USER_AGENT_REDUCTION = 1L shl 32
}

/** Bit flags packed into [AppSettings.appFlags]. */
object AppFlags {
    const val FULLSCREEN = 1 shl 0
    const val COLOR_TOOLBARS = 1 shl 1
    const val SHOW_SNIFFER_BUTTON = 1 shl 2
    const val VOLUME_SCROLL = 1 shl 3
    const val BACK_FORWARD_GESTURE = 1 shl 5
    const val BUILTIN_FILTERS = 1 shl 6
    const val TAB_BAR_ENABLED = 1 shl 8
    const val SHOW_UNDO_CLOSE_TAB = 1 shl 9
    const val BUILTIN_EXPAND_SCRIPT = 1 shl 10
    const val INCOGNITO_EXIT_CONFIRMED = 1 shl 11
    const val READER_CONFIRMATION = 1 shl 13
    const val SAVE_AS_PDF = 1 shl 14
    const val DISABLE_SEARCH_TOOLBAR = 1 shl 15
    const val DISABLE_CUSTOM_TABS = 1 shl 18
    const val DISABLE_PREDICTIVE_BACK = 1 shl 19
}

/** Bit flags packed into [AppSettings.labFlags]. */
object LabFlags {
    const val EXPERIMENTAL_AVAILABLE = 1 shl 0
    const val BLUR_EFFECT = 1 shl 1
    const val SHOW_SETTINGS_BACKGROUND = 1 shl 2
    const val ALLOW_UNSIGNED_EXTENSIONS = 1 shl 3
}

/** Bit flags packed into per-site `SiteConfiguration.flags` and `SiteConfiguration.enabledFlags`. */
object SiteFlags {
    const val ENABLED = 1 shl 0
    const val JAVASCRIPT = 1 shl 1
    const val IMAGES = 1 shl 2
    const val DESKTOP_MODE = 1 shl 3
    const val AD_BLOCKING = 1 shl 4
    const val INCOGNITO = 1 shl 5
    const val CLIPBOARD_DECISION = 1 shl 6
    const val CLIPBOARD_ASK = 1 shl 7
    const val OPEN_APP_DECISION = 1 shl 8
    const val OPEN_APP_ASK = 1 shl 9
    const val ASK_PAGE_REDIRECTION = 1 shl 10
    const val MICROPHONE_DECISION = 1 shl 11
    const val MICROPHONE_ASK = 1 shl 12
    const val CAMERA_DECISION = 1 shl 13
    const val CAMERA_ASK = 1 shl 14
    const val LOCATION_ASK = 1 shl 15
    const val LOCATION_DECISION = 1 shl 16
    const val QUICK_BACK = 1 shl 17
}

/** Backup archive section bitmask used by `BrowserDataBackup.exportZip`. */
object BackupSections {
    const val SETTINGS = 1 shl 0
    const val BOOKMARKS = 1 shl 1
    const val FAVORITES = 1 shl 2
    const val HISTORY = 1 shl 3
    const val CLOSED_TABS = 1 shl 4
    const val ALL = SETTINGS or BOOKMARKS or FAVORITES or HISTORY or CLOSED_TABS
}

/** Per-site permission override mode (0 = inherit global default, 1 = allow, 2 = block, 3 = ask). */
enum class SitePermissionMode(val index: Int) {
    DEFAULT(0),
    ALLOW(1),
    BLOCK(2),
    ASK(3);

    companion object {
        fun fromIndex(index: Int): SitePermissionMode = entries.firstOrNull { it.index == index } ?: DEFAULT
    }
}

/** Bitmask passed between SiteSettingsScreen and BrowserController. */
object SiteChangeFlags {
    const val SETTINGS_CHANGED = 1 shl 0
    const val LIVE_TEXT_ZOOM = 1 shl 1
    const val AUTO_ENABLE = 1 shl 2
}

/** Typed route key for per-policy global site settings screens. */
@Serializable
enum class SitePolicyId {
    IMAGES,
    CLIPBOARD,
    LOCATION,
    CAMERA,
    MICROPHONE,
    JAVASCRIPT,
    COOKIES,
    POPUPS,
    OPEN_APP,
    ADBLOCK,
    REDIRECTION,
    VIBRATE,
    QUICK_BACK,
    DESKTOP,
}

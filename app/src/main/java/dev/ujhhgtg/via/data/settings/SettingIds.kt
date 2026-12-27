package dev.ujhhgtg.via.data.settings

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Strongly-typed shortcut slots for toolbar button long-presses and toolbar swipe gestures.
 */
@Serializable
enum class ShortcutSlot {
    BACK,
    FORWARD,
    HOME,
    TABS,
    MENU,
    TOOLBAR_SWIPE_LEFT,
    TOOLBAR_SWIPE_RIGHT;

    companion object {
        fun fromNavIndex(index: Int): ShortcutSlot? = when (index) {
            0 -> BACK
            1 -> FORWARD
            2 -> HOME
            3 -> TABS
            4 -> MENU
            else -> null
        }
    }
}

/**
 * Strongly-typed browser quick actions used by toolbar long-presses, toolbar swipes,
 * keyboard shortcuts, and floating-button gestures.
 *
 * Persisted as stable English [id] strings; unknown or retired IDs deserialize leniently to [NONE].
 */
@Serializable(with = BrowserActionSerializer::class)
enum class BrowserAction(val id: String) {
    NONE("none"),
    RELOAD("reload"),
    SCROLL_TOP("scroll_top"),
    SCROLL_BOTTOM("scroll_bottom"),
    ADDRESS_INPUT("address_input"),
    NEW_TAB("new_tab"),
    ADD_BOOKMARK("add_bookmark"),
    BOOKMARKS("bookmarks"),
    BOOKMARKS_DIALOG("bookmarks_dialog"),
    HISTORY("history"),
    CLOSE_TAB("close_tab"),
    PREVIOUS_TAB("previous_tab"),
    NEXT_TAB("next_tab"),
    GO_BACK("go_back"),
    GO_FORWARD("go_forward"),
    FIND("find"),
    TRANSLATE("translate"),
    CLOSE_ALL_TABS("close_all_tabs"),
    PAGE_UP("page_up"),
    PAGE_DOWN("page_down"),
    SAVE_PAGE("save_page"),
    VIEW_SOURCE("view_source"),
    FIND_NEXT("find_next"),
    FIND_PREVIOUS("find_previous"),
    TABS("tabs"),
    READ_ALOUD("read_aloud"),
    READER_MODE("reader_mode"),
    SETTINGS("settings"),
    DUPLICATE_TAB("duplicate_tab"),
    DOWNLOADS("downloads");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): BrowserAction? = byId[id]
    }
}

object BrowserActionSerializer : KSerializer<BrowserAction> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("BrowserAction", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: BrowserAction) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): BrowserAction =
        BrowserAction.fromId(decoder.decodeString()) ?: BrowserAction.NONE
}

/**
 * Strongly-typed main browser menu items.
 *
 * Persisted as stable English [id] strings in JSON arrays; unknown or retired IDs are silently dropped.
 */
@Serializable(with = BrowserMenuItemSerializer::class)
enum class BrowserMenuItem(val id: String) {
    NIGHT_MODE("night_mode"),
    BOOKMARKS("bookmarks"),
    HISTORY("history"),
    DOWNLOADS("downloads"),
    INCOGNITO("incognito"),
    SHARE("share"),
    ADD_BOOKMARK("add_bookmark"),
    DESKTOP_MODE("desktop_mode"),
    TOOLS("tools"),
    SETTINGS("settings"),
    FIND("find"),
    SAVE_PAGE("save_page"),
    SAVED_PAGES("saved_pages"),
    TRANSLATE("translate"),
    VIEW_SOURCE("view_source"),
    FULLSCREEN("fullscreen"),
    IMAGES("images"),
    RESOURCE_SNIFFER("resource_sniffer"),
    USER_AGENT("user_agent"),
    NETWORK_LOG("network_log"),
    MARK("mark"),
    RELOAD("reload"),
    SCAN_QR("scan_qr"),
    SITE_SETTINGS("site_settings"),
    SCRIPTS("scripts"),
    BLOCK_ADS("block_ads"),
    TEXT_SIZE("text_size"),
    ORIENTATION("orientation"),
    CLEAR_DATA("clear_data"),
    PRINT("print"),
    READ_ALOUD("read_aloud"),
    ADD_TO_HOME("add_to_home"),
    CUSTOMIZE_MENU("customize_menu"),
    READER_MODE("reader_mode"),
    OPEN_WITH("open_with"),
    GAME_MODE("game_mode"),
    ADD_FAVORITE("add_favorite"),
    EXTENSIONS("extensions"),
    FREE_COPY("free_copy");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): BrowserMenuItem? = byId[id]
    }
}

object BrowserMenuItemSerializer : KSerializer<BrowserMenuItem> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("BrowserMenuItem", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: BrowserMenuItem) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): BrowserMenuItem =
        requireNotNull(BrowserMenuItem.fromId(decoder.decodeString())) { "Unknown BrowserMenuItem" }
}

/**
 * Strongly-typed customizable webpage long-press context menu items.
 */
@Serializable(with = ContextMenuItemSerializer::class)
enum class ContextMenuItem(val id: String) {
    OPEN_IN_BACKGROUND("open_in_background"),
    OPEN_IN_NEW("open_in_new"),
    VIEW_IMAGE("view_image"),
    SAVE_IMAGE("save_image"),
    DOWNLOAD_IMAGE("download_image"),
    COPY_IMAGE("copy_image"),
    SHARE_IMAGE("share_image"),
    SEARCH_BY_IMAGE("search_by_image"),
    PICTURE_MODE("picture_mode"),
    PAGE_INFO("page_info"),
    MARK("mark"),
    COPY_LINK_TEXT("copy_link_text"),
    SCAN_QR("scan_qr"),
    COPY_LINK("copy_link"),
    SHARE_LINK("share_link");

    companion object {
        val DEFAULT_HIDDEN: Set<ContextMenuItem> = linkedSetOf(SAVE_IMAGE)
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): ContextMenuItem? = byId[id]
    }
}

object ContextMenuItemSerializer : KSerializer<ContextMenuItem> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ContextMenuItem", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: ContextMenuItem) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): ContextMenuItem =
        requireNotNull(ContextMenuItem.fromId(decoder.decodeString())) { "Unknown ContextMenuItem" }
}

/**
 * Strongly-typed search suggestion sources (replaces legacy bitmask).
 */
@Serializable(with = SearchSuggestionSourceSerializer::class)
enum class SearchSuggestionSource(val id: String) {
    FAVORITES("favorites"),
    BOOKMARKS("bookmarks"),
    OPEN_TABS("open_tabs"),
    HISTORY("history"),
    REMOTE("remote"),
    SEARCH_HISTORY("search_history");

    companion object {
        val DEFAULT: Set<SearchSuggestionSource> = linkedSetOf(FAVORITES, BOOKMARKS, OPEN_TABS, HISTORY, REMOTE)
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): SearchSuggestionSource? = byId[id]
    }
}

object SearchSuggestionSourceSerializer : KSerializer<SearchSuggestionSource> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("SearchSuggestionSource", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: SearchSuggestionSource) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): SearchSuggestionSource =
        requireNotNull(SearchSuggestionSource.fromId(decoder.decodeString())) { "Unknown SearchSuggestionSource" }
}

/**
 * Strongly-typed fullscreen video player gestures (replaces legacy bitmask).
 */
@Serializable(with = VideoGestureSerializer::class)
enum class VideoGesture(val id: String) {
    SEEK("seek"),
    HOLD("hold"),
    VOLUME("volume"),
    BRIGHTNESS("brightness");

    companion object {
        val ALL: Set<VideoGesture> = entries.toCollection(LinkedHashSet())
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): VideoGesture? = byId[id]
    }
}

object VideoGestureSerializer : KSerializer<VideoGesture> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("VideoGesture", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: VideoGesture) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): VideoGesture =
        requireNotNull(VideoGesture.fromId(decoder.decodeString())) { "Unknown VideoGesture" }
}

/**
 * Strongly-typed built-in search engines.
 */
@Serializable
enum class BuiltinSearchProvider(val id: String) {
    GOOGLE("google"),
    BAIDU("baidu"),
    BING("bing"),
    YANDEX("yandex"),
    YAHOO("yahoo"),
    STARTPAGE("startpage"),
    DUCKDUCKGO("duckduckgo");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): BuiltinSearchProvider? = byId[id]
    }
}

/**
 * Strongly-typed identifier for either a built-in search engine or a user-created database engine.
 *
 * Serialized as `"google"`, `"baidu"`, `"custom:<dbId>"`, or `"custom"` (inline legacy fallback).
 */
@Serializable(with = SearchProviderIdSerializer::class)
sealed interface SearchProviderId {
    val serialized: String

    data class Builtin(val provider: BuiltinSearchProvider) : SearchProviderId {
        override val serialized: String get() = provider.id
    }

    data class Custom(val dbId: Int) : SearchProviderId {
        override val serialized: String get() = "$CUSTOM_PREFIX$dbId"
    }

    data object InlineCustom : SearchProviderId {
        override val serialized: String get() = INLINE_ID
    }

    companion object {
        const val CUSTOM_PREFIX = "custom:"
        const val INLINE_ID = "custom"
        val DEFAULT: SearchProviderId = Builtin(BuiltinSearchProvider.BAIDU)

        fun fromSerialized(raw: String): SearchProviderId? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            BuiltinSearchProvider.fromId(trimmed)?.let { return Builtin(it) }
            if (trimmed == INLINE_ID) return InlineCustom
            if (trimmed.startsWith(CUSTOM_PREFIX)) {
                val id = trimmed.removePrefix(CUSTOM_PREFIX).toIntOrNull()
                if (id != null && id > 0) return Custom(id)
            }
            return null
        }
    }
}

object SearchProviderIdSerializer : KSerializer<SearchProviderId> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("SearchProviderId", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: SearchProviderId) = encoder.encodeString(value.serialized)
    override fun deserialize(decoder: Decoder): SearchProviderId =
        SearchProviderId.fromSerialized(decoder.decodeString()) ?: SearchProviderId.DEFAULT
}

/**
 * Strongly-typed built-in User-Agent presets.
 */
@Serializable
enum class BuiltinUserAgent(val id: String) {
    DEFAULT("default"),
    ANDROID_PHONE("android_phone"),
    ANDROID_TABLET("android_tablet"),
    WINDOWS_CHROME("windows_chrome"),
    WINDOWS_IE11("windows_ie11"),
    MACOS("macos"),
    IPHONE("iphone"),
    IPAD("ipad"),
    SYMBIAN("symbian");

    companion object {
        val DESKTOP_PRESETS: Set<BuiltinUserAgent> = linkedSetOf(DEFAULT, WINDOWS_CHROME, WINDOWS_IE11, MACOS)
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): BuiltinUserAgent? = byId[id]
    }
}

/**
 * Strongly-typed identifier for either a built-in User-Agent preset or a user-created database entry.
 *
 * Serialized as `"default"`, `"android_phone"`, `"custom:<dbId>"`, or `"custom"` (inline custom string).
 */
@Serializable(with = UserAgentIdSerializer::class)
sealed interface UserAgentId {
    val serialized: String

    data class Builtin(val preset: BuiltinUserAgent) : UserAgentId {
        override val serialized: String get() = preset.id
    }

    data class Custom(val dbId: Int) : UserAgentId {
        override val serialized: String get() = "$CUSTOM_PREFIX$dbId"
    }

    data object InlineCustom : UserAgentId {
        override val serialized: String get() = INLINE_ID
    }

    companion object {
        const val CUSTOM_PREFIX = "custom:"
        const val INLINE_ID = "custom"
        val DEFAULT: UserAgentId = Builtin(BuiltinUserAgent.DEFAULT)

        fun fromSerialized(raw: String): UserAgentId? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            BuiltinUserAgent.fromId(trimmed)?.let { return Builtin(it) }
            if (trimmed == INLINE_ID) return InlineCustom
            if (trimmed.startsWith(CUSTOM_PREFIX)) {
                val id = trimmed.removePrefix(CUSTOM_PREFIX).toIntOrNull()
                if (id != null && id > 0) return Custom(id)
            }
            return null
        }
    }
}

object UserAgentIdSerializer : KSerializer<UserAgentId> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("UserAgentId", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: UserAgentId) = encoder.encodeString(value.serialized)
    override fun deserialize(decoder: Decoder): UserAgentId =
        UserAgentId.fromSerialized(decoder.decodeString()) ?: UserAgentId.DEFAULT
}

// --- Strongly-typed persisted preference enums (schema v3) ---

abstract class LenientEnumSerializer<T>(
    serialName: String,
    private val idOf: (T) -> String,
    private val parse: (String) -> T?,
    private val fallback: T,
) : KSerializer<T> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: T) = encoder.encodeString(idOf(value))
    override fun deserialize(decoder: Decoder): T = parse(decoder.decodeString()) ?: fallback
}

@OptIn(ExperimentalSerializationApi::class)
abstract class LenientNullableEnumSerializer<T : Any>(
    serialName: String,
    private val idOf: (T) -> String,
    private val parse: (String) -> T?,
) : KSerializer<T?> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(serialName, PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: T?) {
        if (value == null) {
            if (encoder is JsonEncoder) encoder.encodeJsonElement(JsonNull) else encoder.encodeNull()
        } else {
            encoder.encodeString(idOf(value))
        }
    }

    override fun deserialize(decoder: Decoder): T? {
        if (decoder !is JsonDecoder) {
            return if (decoder.decodeNotNullMark()) parse(decoder.decodeString()) else decoder.decodeNull()
        }
        val el = decoder.decodeJsonElement()
        if (el is JsonNull) return null
        return (el as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let(parse)
    }
}

/**
 * Strongly-typed night mode state combining manual override vs. follow-system and current dark/light polarity.
 */
@Serializable(with = NightModeSerializer::class)
enum class NightMode(val id: String) {
    MANUAL_LIGHT("manual_light"),
    MANUAL_DARK("manual_dark"),
    SYSTEM_LIGHT("system_light"),
    SYSTEM_DARK("system_dark");

    val isDark: Boolean get() = this == MANUAL_DARK || this == SYSTEM_DARK
    val followsSystem: Boolean get() = this == SYSTEM_LIGHT || this == SYSTEM_DARK

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): NightMode? = byId[id]
    }
}

object NightModeSerializer : LenientEnumSerializer<NightMode>(
    "NightMode", NightMode::id, NightMode::fromId, NightMode.SYSTEM_LIGHT,
)

/**
 * Strongly-typed browser toolbar layout mode.
 * [CUSTOM_TAB] is runtime-only for Custom Tabs sessions; [USER_CHOICES] lists user-selectable modes.
 */
@Serializable(with = ToolbarLayoutModeSerializer::class)
enum class ToolbarLayoutMode(val id: String) {
    TRADITIONAL("traditional"),
    SIMPLE_TOP("simple_top"),
    SIMPLE_BOTTOM("simple_bottom"),
    TWO_ROW_BOTTOM("two_row_bottom"),
    CUSTOM_TAB("custom_tab");

    val supportsTabBar: Boolean get() = this == SIMPLE_TOP || this == SIMPLE_BOTTOM

    companion object {
        val USER_CHOICES: List<ToolbarLayoutMode> = listOf(TRADITIONAL, SIMPLE_TOP, SIMPLE_BOTTOM, TWO_ROW_BOTTOM)
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): ToolbarLayoutMode? = byId[id]
    }
}

object ToolbarLayoutModeSerializer : LenientEnumSerializer<ToolbarLayoutMode>(
    "ToolbarLayoutMode", ToolbarLayoutMode::id, ToolbarLayoutMode::fromId, ToolbarLayoutMode.TRADITIONAL,
)

object NullableToolbarLayoutModeSerializer : LenientNullableEnumSerializer<ToolbarLayoutMode>(
    "NullableToolbarLayoutMode", ToolbarLayoutMode::id, ToolbarLayoutMode::fromId,
)

/** Strongly-typed toolbar auto-hide / fullscreen scroll behavior. */
@Serializable(with = FullScreenModeSerializer::class)
enum class FullScreenMode(val id: String) {
    OFF("off"),
    HIDE_TOOLBAR("hide_toolbar"),
    HIDE_ALL("hide_all");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): FullScreenMode? = byId[id]
    }
}

object FullScreenModeSerializer : LenientEnumSerializer<FullScreenMode>(
    "FullScreenMode", FullScreenMode::id, FullScreenMode::fromId, FullScreenMode.OFF,
)

/** Strongly-typed address bar content format. */
@Serializable(with = UrlBoxModeSerializer::class)
enum class UrlBoxMode(val id: String) {
    TITLE("title"),
    URL("url"),
    DOMAIN("domain");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): UrlBoxMode? = byId[id]
    }
}

object UrlBoxModeSerializer : LenientEnumSerializer<UrlBoxMode>(
    "UrlBoxMode", UrlBoxMode::id, UrlBoxMode::fromId, UrlBoxMode.TITLE,
)

/** Strongly-typed preferred browser screen orientation. */
@Serializable(with = ScreenOrientationSerializer::class)
enum class ScreenOrientation(val id: String) {
    SYSTEM("system"),
    AUTO("auto"),
    PORTRAIT("portrait"),
    LANDSCAPE("landscape");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): ScreenOrientation? = byId[id]
    }
}

object ScreenOrientationSerializer : LenientEnumSerializer<ScreenOrientation>(
    "ScreenOrientation", ScreenOrientation::id, ScreenOrientation::fromId, ScreenOrientation.SYSTEM,
)

/** Strongly-typed fullscreen video player orientation preference. */
@Serializable(with = VideoOrientationSerializer::class)
enum class VideoOrientation(val id: String) {
    AUTO("auto"),
    LANDSCAPE("landscape"),
    PORTRAIT("portrait"),
    FOLLOW_SYSTEM("follow_system");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): VideoOrientation? = byId[id]
    }
}

object VideoOrientationSerializer : LenientEnumSerializer<VideoOrientation>(
    "VideoOrientation", VideoOrientation::id, VideoOrientation::fromId, VideoOrientation.AUTO,
)

/** Strongly-typed bookmark list density mode. */
@Serializable(with = BookmarkViewModeSerializer::class)
enum class BookmarkViewMode(val id: String) {
    COMPACT("compact"),
    DETAILED("detailed");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): BookmarkViewMode? = byId[id]
    }
}

object BookmarkViewModeSerializer : LenientEnumSerializer<BookmarkViewMode>(
    "BookmarkViewMode", BookmarkViewMode::id, BookmarkViewMode::fromId, BookmarkViewMode.COMPACT,
)

/** Strongly-typed bookmark sorting order. */
@Serializable(with = BookmarkOrderSerializer::class)
enum class BookmarkOrder(val id: String) {
    OLDEST_FIRST("oldest_first"),
    NEWEST_FIRST("newest_first"),
    ALPHABETICAL("alphabetical");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): BookmarkOrder? = byId[id]
    }
}

object BookmarkOrderSerializer : LenientEnumSerializer<BookmarkOrder>(
    "BookmarkOrder", BookmarkOrder::id, BookmarkOrder::fromId, BookmarkOrder.OLDEST_FIRST,
)

/** Strongly-typed startup tab restoration mode. */
@Serializable(with = RestoreTabsModeSerializer::class)
enum class RestoreTabsMode(val id: String) {
    NEVER("never"),
    ALWAYS("always"),
    ASK("ask");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): RestoreTabsMode? = byId[id]
    }
}

object RestoreTabsModeSerializer : LenientEnumSerializer<RestoreTabsMode>(
    "RestoreTabsMode", RestoreTabsMode::id, RestoreTabsMode::fromId, RestoreTabsMode.NEVER,
)

/** Strongly-typed homepage logo presentation style. */
@Serializable(with = HomeLogoStyleSerializer::class)
enum class HomeLogoStyle(val id: String) {
    DEFAULT("default"),
    PICTURE("picture"),
    TEXT("text"),
    HTML("html"),
    NONE("none");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): HomeLogoStyle? = byId[id]
    }
}

object HomeLogoStyleSerializer : LenientEnumSerializer<HomeLogoStyle>(
    "HomeLogoStyle", HomeLogoStyle::id, HomeLogoStyle::fromId, HomeLogoStyle.DEFAULT,
)

/** Strongly-typed browsing data categories for manual and exit cleanup (replaces legacy bitmask). */
@Serializable(with = ClearDataCategorySerializer::class)
enum class ClearDataCategory(val id: String) {
    CACHE("cache"),
    FORM_DATA("form_data"),
    HISTORY("history"),
    CLOSED_TABS("closed_tabs"),
    STORAGE("storage"),
    COOKIES("cookies"),
    APP_CACHE("app_cache");

    companion object {
        val DEFAULT: Set<ClearDataCategory> = linkedSetOf(CACHE, FORM_DATA, HISTORY)
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): ClearDataCategory? = byId[id]
    }
}

object ClearDataCategorySerializer : KSerializer<ClearDataCategory> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ClearDataCategory", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: ClearDataCategory) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): ClearDataCategory =
        requireNotNull(ClearDataCategory.fromId(decoder.decodeString())) { "Unknown ClearDataCategory" }
}

/** Strongly-typed synchronization backend selection. */
@Serializable(with = SyncProviderSerializer::class)
enum class SyncProvider(val id: String) {
    CLOUD("cloud"),
    WEBDAV("webdav");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): SyncProvider? = byId[id]
    }
}

object SyncProviderSerializer : LenientEnumSerializer<SyncProvider>(
    "SyncProvider", SyncProvider::id, SyncProvider::fromId, SyncProvider.CLOUD,
)

/** Strongly-typed Via cloud server region. */
@Serializable(with = CloudServerRegionSerializer::class)
enum class CloudServerRegion(val id: String) {
    GLOBAL("global"),
    CHINA("china");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): CloudServerRegion? = byId[id]
    }
}

object CloudServerRegionSerializer : LenientEnumSerializer<CloudServerRegion>(
    "CloudServerRegion", CloudServerRegion::id, CloudServerRegion::fromId, CloudServerRegion.GLOBAL,
)

object NullableCloudServerRegionSerializer : LenientNullableEnumSerializer<CloudServerRegion>(
    "NullableCloudServerRegion", CloudServerRegion::id, CloudServerRegion::fromId,
)

/** Strongly-typed SSL certificate warning categories that can be ignored (replaces legacy bitmask). */
@Serializable(with = SslWarningTypeSerializer::class)
enum class SslWarningType(val id: String) {
    UNTRUSTED("untrusted"),
    DATE_INVALID("date_invalid"),
    EXPIRED("expired"),
    DOMAIN_MISMATCH("domain_mismatch"),
    NOT_YET_VALID("not_yet_valid"),
    INVALID("invalid");

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): SslWarningType? = byId[id]
    }
}

object SslWarningTypeSerializer : KSerializer<SslWarningType> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("SslWarningType", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: SslWarningType) = encoder.encodeString(value.id)
    override fun deserialize(decoder: Decoder): SslWarningType =
        requireNotNull(SslWarningType.fromId(decoder.decodeString())) { "Unknown SslWarningType" }
}

// --- Lenient per-item collection serializers (unknown/removed IDs are skipped instead of corrupting settings) ---

abstract class LenientListSerializer<T>(
    private val elementSerializer: KSerializer<T>,
    private val parse: (String) -> T?,
) : KSerializer<List<T>> {
    private val delegate = ListSerializer(elementSerializer)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<T>) = delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): List<T> {
        if (decoder !is JsonDecoder) return delegate.deserialize(decoder)
        val arr = decoder.decodeJsonElement() as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            (el as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let(parse)
        }.distinct()
    }
}

@OptIn(ExperimentalSerializationApi::class)
abstract class LenientNullableListSerializer<T>(
    private val elementSerializer: KSerializer<T>,
    private val parse: (String) -> T?,
) : KSerializer<List<T>?> {
    private val delegate = ListSerializer(elementSerializer)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<T>?) {
        if (value == null) {
            if (encoder is JsonEncoder) encoder.encodeJsonElement(JsonNull) else encoder.encodeNull()
        } else {
            delegate.serialize(encoder, value)
        }
    }

    override fun deserialize(decoder: Decoder): List<T>? {
        if (decoder !is JsonDecoder) return if (decoder.decodeNotNullMark()) delegate.deserialize(decoder) else decoder.decodeNull()
        val element = decoder.decodeJsonElement()
        if (element is JsonNull) return null
        val arr = element as? JsonArray ?: return null
        return arr.mapNotNull { el ->
            (el as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let(parse)
        }.distinct()
    }
}

abstract class LenientSetSerializer<T>(
    private val elementSerializer: KSerializer<T>,
    private val parse: (String) -> T?,
) : KSerializer<Set<T>> {
    private val delegate = SetSerializer(elementSerializer)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Set<T>) = delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): Set<T> {
        if (decoder !is JsonDecoder) return delegate.deserialize(decoder)
        val arr = decoder.decodeJsonElement() as? JsonArray ?: return emptySet()
        return arr.mapNotNullTo(LinkedHashSet()) { el ->
            (el as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let(parse)
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
abstract class LenientNullableSetSerializer<T>(
    private val elementSerializer: KSerializer<T>,
    private val parse: (String) -> T?,
) : KSerializer<Set<T>?> {
    private val delegate = SetSerializer(elementSerializer)
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Set<T>?) {
        if (value == null) {
            if (encoder is JsonEncoder) encoder.encodeJsonElement(JsonNull) else encoder.encodeNull()
        } else {
            delegate.serialize(encoder, value)
        }
    }

    override fun deserialize(decoder: Decoder): Set<T>? {
        if (decoder !is JsonDecoder) return if (decoder.decodeNotNullMark()) delegate.deserialize(decoder) else decoder.decodeNull()
        val element = decoder.decodeJsonElement()
        if (element is JsonNull) return null
        val arr = element as? JsonArray ?: return null
        return arr.mapNotNullTo(LinkedHashSet()) { el ->
            (el as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.let(parse)
        }
    }
}

object NullableBrowserMenuListSerializer :
    LenientNullableListSerializer<BrowserMenuItem>(BrowserMenuItemSerializer, BrowserMenuItem::fromId)

object NullableContextMenuSetSerializer :
    LenientNullableSetSerializer<ContextMenuItem>(ContextMenuItemSerializer, ContextMenuItem::fromId)

object SearchSuggestionSourceSetSerializer :
    LenientSetSerializer<SearchSuggestionSource>(SearchSuggestionSourceSerializer, SearchSuggestionSource::fromId)

object VideoGestureSetSerializer :
    LenientSetSerializer<VideoGesture>(VideoGestureSerializer, VideoGesture::fromId)

object ClearDataCategorySetSerializer :
    LenientSetSerializer<ClearDataCategory>(ClearDataCategorySerializer, ClearDataCategory::fromId)

object SslWarningTypeSetSerializer :
    LenientSetSerializer<SslWarningType>(SslWarningTypeSerializer, SslWarningType::fromId)

object SearchProviderIdListSerializer :
    LenientListSerializer<SearchProviderId>(SearchProviderIdSerializer, SearchProviderId::fromSerialized)

object SearchProviderIdSetSerializer :
    LenientSetSerializer<SearchProviderId>(SearchProviderIdSerializer, SearchProviderId::fromSerialized)

object SearchShortcutsMapSerializer : KSerializer<Map<SearchProviderId, String>> {
    private val delegate = MapSerializer(SearchProviderIdSerializer, String.serializer())
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: Map<SearchProviderId, String>) =
        delegate.serialize(encoder, value)

    override fun deserialize(decoder: Decoder): Map<SearchProviderId, String> {
        if (decoder !is JsonDecoder) return delegate.deserialize(decoder)
        val obj = decoder.decodeJsonElement() as? JsonObject ?: return emptyMap()
        val out = LinkedHashMap<SearchProviderId, String>()
        for ((k, v) in obj) {
            val id = SearchProviderId.fromSerialized(k) ?: continue
            val shortcut = (v as? JsonPrimitive)?.contentOrNull ?: continue
            out[id] = shortcut
        }
        return out
    }
}

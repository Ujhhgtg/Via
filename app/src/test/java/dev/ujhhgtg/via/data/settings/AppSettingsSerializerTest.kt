package dev.ujhhgtg.via.data.settings

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsSerializerTest {
    @Test fun roundTripsTypedSettingsAsStableJson() = runBlocking {
        val original = AppSettings(
            home = "https://example.com",
            nightMode = NightMode.MANUAL_DARK,
            textSize = 115,
            adBlockedTimes = 42,
            savedDataKiB = 12345L,
            cssTheme = "body { color: red; }",
            backgroundHome = "/data/content/bg.jpg",
            homeTag = "<span>Via</span>",
            restorePromptPending = true,
            filterSubscriptionsInitialized = true,
            bookmarkViewMode = BookmarkViewMode.DETAILED,
            bookmarkOrder = BookmarkOrder.ALPHABETICAL,
            clearData = linkedSetOf(ClearDataCategory.CACHE, ClearDataCategory.COOKIES),
            clearDataOnExit = linkedSetOf(ClearDataCategory.HISTORY, ClearDataCategory.CLOSED_TABS),
            fullScreenMode = FullScreenMode.HIDE_ALL,
            screenOrientation = ScreenOrientation.PORTRAIT,
            videoOrientation = VideoOrientation.LANDSCAPE,
            restoreClosedTabs = RestoreTabsMode.ASK,
            urlBoxMode = UrlBoxMode.DOMAIN,
            cloudServer = CloudServerRegion.CHINA,
            syncingChoice = SyncProvider.WEBDAV,
            appUi = ToolbarLayoutMode.SIMPLE_BOTTOM,
            ignoredSslWarning = linkedSetOf(SslWarningType.EXPIRED, SslWarningType.DOMAIN_MISMATCH),
            logoChoice = HomeLogoStyle.HTML,
            backShortcut = BrowserAction.SCROLL_TOP,
            tabShortcut = BrowserAction.NEW_TAB,
            gestureToolbarLeft = BrowserAction.PREVIOUS_TAB,
            displayedMenus = listOf(BrowserMenuItem.NIGHT_MODE, BrowserMenuItem.BOOKMARKS, BrowserMenuItem.SETTINGS),
            hiddenMenus = listOf(BrowserMenuItem.GAME_MODE),
            hiddenContextMenus = linkedSetOf(ContextMenuItem.SAVE_IMAGE, ContextMenuItem.DOWNLOAD_IMAGE),
            searchSuggestions = linkedSetOf(SearchSuggestionSource.FAVORITES, SearchSuggestionSource.HISTORY),
            videoGestures = linkedSetOf(VideoGesture.SEEK, VideoGesture.VOLUME),
            searchProvider = SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE),
            searchToolBarDisabled = linkedSetOf(SearchProviderId.Builtin(BuiltinSearchProvider.YAHOO), SearchProviderId.Custom(7)),
            searchToolBarOrder = listOf(SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE), SearchProviderId.Custom(7)),
            searchShortcuts = linkedMapOf(
                SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE) to "g",
                SearchProviderId.Custom(7) to "gh",
            ),
            userAgentChoice = UserAgentId.Builtin(BuiltinUserAgent.ANDROID_PHONE),
            desktopUserAgentChoice = UserAgentId.Custom(3),
        )
        val out = ByteArrayOutputStream()
        AppSettingsSerializer.writeTo(original, out)
        val rawJson = out.toString(Charsets.UTF_8.name())
        assertTrue(rawJson.contains("\"backShortcut\":\"scroll_top\""))
        assertTrue(rawJson.contains("\"displayedMenus\":[\"night_mode\",\"bookmarks\",\"settings\"]"))
        assertTrue(rawJson.contains("\"hiddenContextMenus\":[\"save_image\",\"download_image\"]"))
        assertTrue(rawJson.contains("\"searchSuggestions\":[\"favorites\",\"history\"]"))
        assertTrue(rawJson.contains("\"videoGestures\":[\"seek\",\"volume\"]"))
        assertTrue(rawJson.contains("\"searchProvider\":\"google\""))
        assertTrue(rawJson.contains("\"userAgentChoice\":\"android_phone\""))
        assertTrue(rawJson.contains("\"desktopUserAgentChoice\":\"custom:3\""))
        assertTrue(rawJson.contains("\"nightMode\":\"manual_dark\""))
        assertTrue(rawJson.contains("\"appUi\":\"simple_bottom\""))
        assertTrue(rawJson.contains("\"fullScreenMode\":\"hide_all\""))
        assertTrue(rawJson.contains("\"urlBoxMode\":\"domain\""))
        assertTrue(rawJson.contains("\"screenOrientation\":\"portrait\""))
        assertTrue(rawJson.contains("\"videoOrientation\":\"landscape\""))
        assertTrue(rawJson.contains("\"bookmarkViewMode\":\"detailed\""))
        assertTrue(rawJson.contains("\"bookmarkOrder\":\"alphabetical\""))
        assertTrue(rawJson.contains("\"restoreClosedTabs\":\"ask\""))
        assertTrue(rawJson.contains("\"logoChoice\":\"html\""))
        assertTrue(rawJson.contains("\"syncingChoice\":\"webdav\""))
        assertTrue(rawJson.contains("\"cloudServer\":\"china\""))
        assertTrue(rawJson.contains("\"clearData\":[\"cache\",\"cookies\"]"))
        assertTrue(rawJson.contains("\"clearDataOnExit\":[\"history\",\"closed_tabs\"]"))
        assertTrue(rawJson.contains("\"ignoredSslWarning\":[\"expired\",\"domain_mismatch\"]"))

        var migrated = false
        val decoded = AppSettingsSerializer(onMigrated = { migrated = true })
            .readFrom(ByteArrayInputStream(out.toByteArray()))
        assertFalse(migrated)
        assertEquals(original, decoded)
    }

    @Test fun ignoresUnknownKeysAndHandlesBlankInput() = runBlocking {
        val blank = AppSettingsSerializer.readFrom(ByteArrayInputStream(ByteArray(0)))
        assertEquals(AppSettings(), blank)

        val partial = """{"schemaVersion":3,"agreementLevel":1,"unknownFutureKey":"hello","textSize":130}"""
            .toByteArray(Charsets.UTF_8)
        val decoded = AppSettingsSerializer.readFrom(ByteArrayInputStream(partial))
        assertEquals(AppSettings(textSize = 130), decoded)
    }

    @Test fun migratesLegacyNumericAndCsvSettingsOnce() = runBlocking {
        val legacyJson = """
            {
              "tabShortcut": 29,
              "homeShortcut": 4,
              "backShortcut": 2,
              "forwardShortcut": 3,
              "menuShortcut": 30,
              "gestureToolbarLeft": 10,
              "gestureToolbarRight": 11,
              "displayedMenus": "1, 39, 41, 2, 10, 42, 43",
              "hiddenMenus": "38, 41",
              "hiddenContextMenus": "6, 38, 3",
              "searchSuggestion": 41,
              "appFlags": 1250,
              "videoGestureMask": 5,
              "searchMode": -1,
              "searchToolBarDisabled": "-8, -4, 12",
              "searchToolBarOrder": "-1,-2,12,-5",
              "searchShortcuts": "{\" -1\":\"g\",\"-2\":\"b\",\"12\":\"gh\"}",
              "userAgentChoice": -3,
              "duaChoice": 9
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        var migrated = false
        val decoded = AppSettingsSerializer(onMigrated = { migrated = true })
            .readFrom(ByteArrayInputStream(legacyJson))

        assertTrue(migrated)
        assertEquals(AppSettings.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(BrowserAction.NONE, decoded.tabShortcut)
        assertEquals(BrowserAction.ADDRESS_INPUT, decoded.homeShortcut)
        assertEquals(BrowserAction.SCROLL_TOP, decoded.backShortcut)
        assertEquals(BrowserAction.SCROLL_BOTTOM, decoded.forwardShortcut)
        assertEquals(BrowserAction.BOOKMARKS_DIALOG, decoded.menuShortcut)
        assertEquals(BrowserAction.PREVIOUS_TAB, decoded.gestureToolbarLeft)
        assertEquals(BrowserAction.NEXT_TAB, decoded.gestureToolbarRight)
        assertEquals(
            listOf(
                BrowserMenuItem.NIGHT_MODE,
                BrowserMenuItem.BOOKMARKS,
                BrowserMenuItem.SETTINGS,
                BrowserMenuItem.EXTENSIONS,
                BrowserMenuItem.FREE_COPY,
            ),
            decoded.displayedMenus,
        )
        assertEquals(listOf(BrowserMenuItem.GAME_MODE), decoded.hiddenMenus)
        assertEquals(
            setOf(ContextMenuItem.SAVE_IMAGE, ContextMenuItem.DOWNLOAD_IMAGE, ContextMenuItem.COPY_LINK),
            decoded.hiddenContextMenus,
        )
        // 41 = 1 (favorites) + 8 (history) + 32 (search_history)
        assertEquals(
            setOf(SearchSuggestionSource.FAVORITES, SearchSuggestionSource.HISTORY, SearchSuggestionSource.SEARCH_HISTORY),
            decoded.searchSuggestions,
        )
        // 5 = 1 (seek) + 4 (volume)
        assertEquals(setOf(VideoGesture.SEEK, VideoGesture.VOLUME), decoded.videoGestures)
        assertEquals(SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE), decoded.searchProvider)
        assertEquals(
            setOf(SearchProviderId.Builtin(BuiltinSearchProvider.YAHOO), SearchProviderId.Custom(12)),
            decoded.searchToolBarDisabled,
        )
        assertEquals(
            listOf(
                SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE),
                SearchProviderId.Builtin(BuiltinSearchProvider.BAIDU),
                SearchProviderId.Custom(12),
            ),
            decoded.searchToolBarOrder,
        )
        assertEquals(
            mapOf(
                SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE) to "g",
                SearchProviderId.Builtin(BuiltinSearchProvider.BAIDU) to "b",
                SearchProviderId.Custom(12) to "gh",
            ),
            decoded.searchShortcuts,
        )
        assertEquals(UserAgentId.Builtin(BuiltinUserAgent.WINDOWS_CHROME), decoded.userAgentChoice)
        assertEquals(UserAgentId.Custom(9), decoded.desktopUserAgentChoice)
    }

    @Test fun migratesSchemaV2IntegerEnumsAndBitmasksToV3() = runBlocking {
        val v2Json = """
            {
              "schemaVersion": 2,
              "nightMode": 3,
              "appUi": 2,
              "fullScreenMode": 2,
              "urlBoxMode": 1,
              "screenOrientation": 4,
              "videoOrientation": 3,
              "bookmarkViewMode": 1,
              "bookmarkOrder": 2,
              "restoreClosedTabs": 1,
              "logoChoice": 3,
              "syncingChoice": 1,
              "cloudServer": 1,
              "clearData": 7,
              "clearDataOnExit": 65,
              "ignoredSslWarning": 10,
              "webFlags": 96495261,
              "webFlags2": 1
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        var migrated = false
        val decoded = AppSettingsSerializer(onMigrated = { migrated = true })
            .readFrom(ByteArrayInputStream(v2Json))

        assertTrue(migrated)
        assertEquals(AppSettings.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(NightMode.SYSTEM_DARK, decoded.nightMode)
        assertEquals(ToolbarLayoutMode.SIMPLE_BOTTOM, decoded.appUi)
        assertEquals(FullScreenMode.HIDE_ALL, decoded.fullScreenMode)
        assertEquals(UrlBoxMode.URL, decoded.urlBoxMode)
        assertEquals(ScreenOrientation.LANDSCAPE, decoded.screenOrientation)
        assertEquals(VideoOrientation.FOLLOW_SYSTEM, decoded.videoOrientation)
        assertEquals(BookmarkViewMode.DETAILED, decoded.bookmarkViewMode)
        assertEquals(BookmarkOrder.ALPHABETICAL, decoded.bookmarkOrder)
        assertEquals(RestoreTabsMode.ALWAYS, decoded.restoreClosedTabs)
        assertEquals(HomeLogoStyle.HTML, decoded.logoChoice)
        assertEquals(SyncProvider.WEBDAV, decoded.syncingChoice)
        assertEquals(CloudServerRegion.CHINA, decoded.cloudServer)
        assertEquals(ClearDataCategory.DEFAULT, decoded.clearData)
        // 65 = 1 (cache) + 64 (closed_tabs)
        assertEquals(setOf(ClearDataCategory.CACHE, ClearDataCategory.CLOSED_TABS), decoded.clearDataOnExit)
        // 10 = (1 shl 1) DATE_INVALID + (1 shl 3) DOMAIN_MISMATCH
        assertEquals(setOf(SslWarningType.DATE_INVALID, SslWarningType.DOMAIN_MISMATCH), decoded.ignoredSslWarning)
        assertTrue(decoded.webFlags and WebFlags.USER_AGENT_REDUCTION != 0L)
        assertEquals(96495261L or WebFlags.USER_AGENT_REDUCTION, decoded.webFlags)

        // Legacy appUi = -1 and cloudServer = null stay null; legacy textSize tier & non-negative urlBarColor normalize once
        val sentinelJson = """
            {
              "schemaVersion": 2,
              "appUi": -1,
              "cloudServer": null,
              "textSize": 2,
              "urlBarColor": 0,
              "userAgentChoice": -1000,
              "searchProvider": -99,
              "nightMode": null,
              "clearData": "not_a_number"
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)
        val decodedSentinel = AppSettingsSerializer.readFrom(ByteArrayInputStream(sentinelJson))
        assertNull(decodedSentinel.appUi)
        assertNull(decodedSentinel.cloudServer)
        assertEquals(115, decodedSentinel.textSize)
        assertEquals(-1, decodedSentinel.urlBarColor)
        assertEquals(UserAgentId.DEFAULT, decodedSentinel.userAgentChoice)
        assertEquals(SearchProviderId.DEFAULT, decodedSentinel.searchProvider)
        assertEquals(NightMode.SYSTEM_LIGHT, decodedSentinel.nightMode)
        assertEquals(ClearDataCategory.DEFAULT, decodedSentinel.clearData)
    }

    @Test fun preservesEmptyVsNullHiddenContextMenusAndLegacyAppFlagVideoGestures() = runBlocking {
        val emptyCtx = """{"hiddenContextMenus": "", "appFlags": 0, "videoGestureMask": -1}"""
            .toByteArray(Charsets.UTF_8)
        val decodedEmpty = AppSettingsSerializer.readFrom(ByteArrayInputStream(emptyCtx))
        assertEquals(emptySet<ContextMenuItem>(), decodedEmpty.hiddenContextMenus)
        assertEquals(emptySet<VideoGesture>(), decodedEmpty.videoGestures)

        val nullCtx = """{"hiddenContextMenus": null, "appFlags": 128, "videoGestureMask": -1}"""
            .toByteArray(Charsets.UTF_8)
        val decodedNull = AppSettingsSerializer.readFrom(ByteArrayInputStream(nullCtx))
        assertNull(decodedNull.hiddenContextMenus)
        assertEquals(VideoGesture.ALL, decodedNull.videoGestures)
    }

    @Test fun toleratesUnknownIdsPerItemWithoutResettingSettings() = runBlocking {
        val futureJson = """
            {
              "schemaVersion": 3,
              "textSize": 125,
              "nightMode": "future_oled_mode",
              "appUi": "hologram_bar",
              "fullScreenMode": "super_full",
              "urlBoxMode": "emoji_only",
              "screenOrientation": "upside_down",
              "videoOrientation": "vr",
              "bookmarkViewMode": "grid_3d",
              "bookmarkOrder": "random",
              "restoreClosedTabs": "sometimes",
              "logoChoice": "svg_anim",
              "syncingChoice": "ipfs",
              "cloudServer": "mars",
              "clearData": ["cache", "future_bucket"],
              "ignoredSslWarning": ["expired", "future_ssl_flag"],
              "backShortcut": "removed_action_from_future",
              "displayedMenus": ["night_mode", "retired_menu_item", "settings"],
              "hiddenContextMenus": ["save_image", "nonexistent_ctx"],
              "searchSuggestions": ["favorites", "removed_source"],
              "videoGestures": ["seek", "future_gesture"],
              "searchProvider": "deleted_engine",
              "searchToolBarOrder": ["google", "deleted_engine", "custom:4"],
              "searchShortcuts": {"google": "g", "deleted_engine": "x", "custom:4": "c4"},
              "userAgentChoice": "retired_phone"
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val decoded = AppSettingsSerializer.readFrom(ByteArrayInputStream(futureJson))
        assertEquals(125, decoded.textSize)
        assertEquals(NightMode.SYSTEM_LIGHT, decoded.nightMode)
        assertNull(decoded.appUi)
        assertEquals(FullScreenMode.OFF, decoded.fullScreenMode)
        assertEquals(UrlBoxMode.TITLE, decoded.urlBoxMode)
        assertEquals(ScreenOrientation.SYSTEM, decoded.screenOrientation)
        assertEquals(VideoOrientation.AUTO, decoded.videoOrientation)
        assertEquals(BookmarkViewMode.COMPACT, decoded.bookmarkViewMode)
        assertEquals(BookmarkOrder.OLDEST_FIRST, decoded.bookmarkOrder)
        assertEquals(RestoreTabsMode.NEVER, decoded.restoreClosedTabs)
        assertEquals(HomeLogoStyle.DEFAULT, decoded.logoChoice)
        assertEquals(SyncProvider.CLOUD, decoded.syncingChoice)
        assertNull(decoded.cloudServer)
        assertEquals(setOf(ClearDataCategory.CACHE), decoded.clearData)
        assertEquals(setOf(SslWarningType.EXPIRED), decoded.ignoredSslWarning)
        assertEquals(BrowserAction.NONE, decoded.backShortcut)
        assertEquals(listOf(BrowserMenuItem.NIGHT_MODE, BrowserMenuItem.SETTINGS), decoded.displayedMenus)
        assertEquals(setOf(ContextMenuItem.SAVE_IMAGE), decoded.hiddenContextMenus)
        assertEquals(setOf(SearchSuggestionSource.FAVORITES), decoded.searchSuggestions)
        assertEquals(setOf(VideoGesture.SEEK), decoded.videoGestures)
        assertEquals(SearchProviderId.DEFAULT, decoded.searchProvider)
        assertEquals(
            listOf(SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE), SearchProviderId.Custom(4)),
            decoded.searchToolBarOrder,
        )
        assertEquals(
            mapOf(
                SearchProviderId.Builtin(BuiltinSearchProvider.GOOGLE) to "g",
                SearchProviderId.Custom(4) to "c4",
            ),
            decoded.searchShortcuts,
        )
        assertEquals(UserAgentId.DEFAULT, decoded.userAgentChoice)
    }

    @Test fun normalizesLegacyPreferencesAndSiteUserAgent() {
        assertEquals(130, SettingsMigration.normalizeTextSize(1))
        assertEquals(100, SettingsMigration.normalizeTextSize(3))
        assertEquals(110, SettingsMigration.normalizeTextSize(110))
        assertEquals(-1, SettingsMigration.normalizeUrlBarColor(0))
        assertEquals(-1, SettingsMigration.normalizeUrlBarColor(0x123456))
        assertEquals(-0x10000, SettingsMigration.normalizeUrlBarColor(-0x10000))
        assertEquals(BrowserAction.NONE, SettingsMigration.actionFromLegacyInt(29))
        assertEquals(BrowserAction.NEW_TAB, SettingsMigration.actionFromLegacyInt(5))
        assertEquals(
            listOf(BrowserMenuItem.NIGHT_MODE, BrowserMenuItem.BOOKMARKS, BrowserMenuItem.DOWNLOADS),
            SettingsMigration.menuListFromAny("1, 39, 41, 2,4"),
        )
        assertNull(SettingsMigration.menuListFromAny(null))

        assertEquals(UserAgentId.Builtin(BuiltinUserAgent.WINDOWS_CHROME), SettingsMigration.userAgentFromAny(-3))
        assertEquals(UserAgentId.Builtin(BuiltinUserAgent.MACOS), SettingsMigration.userAgentFromAny("macos"))
        assertEquals(UserAgentId.Custom(12), SettingsMigration.userAgentFromAny(12))
        assertEquals(UserAgentId.Custom(12), SettingsMigration.userAgentFromAny("custom:12"))
        assertEquals(UserAgentId.InlineCustom, SettingsMigration.userAgentFromAny(-999))
        assertEquals(UserAgentId.InlineCustom, SettingsMigration.userAgentFromAny("custom"))
        assertNull(SettingsMigration.userAgentFromAny(-1000))

        assertEquals(ToolbarLayoutMode.SIMPLE_TOP, SettingsMigration.toolbarLayoutModeFromAny(1))
        assertEquals(ToolbarLayoutMode.TWO_ROW_BOTTOM, SettingsMigration.toolbarLayoutModeFromAny("two_row_bottom"))
        assertNull(SettingsMigration.toolbarLayoutModeFromAny(-1))
        assertEquals(ScreenOrientation.PORTRAIT, SettingsMigration.screenOrientationFromAny(3))
        assertEquals(ScreenOrientation.LANDSCAPE, SettingsMigration.screenOrientationFromAny("landscape"))
        assertEquals(
            setOf(ClearDataCategory.CACHE, ClearDataCategory.STORAGE, ClearDataCategory.CLOSED_TABS),
            SettingsMigration.clearDataFromBitmask(1 or 8 or 64),
        )
        assertEquals(
            setOf(SslWarningType.UNTRUSTED, SslWarningType.INVALID),
            SettingsMigration.sslWarningsFromBitmask((1 shl 0) or (1 shl 5)),
        )
    }
}

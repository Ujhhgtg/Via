package dev.ujhhgtg.via.ui

import android.content.Context
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.settings.BrowserMenuItem
import dev.ujhhgtg.via.skins.SkinResources

/** Browser menu items and their application resources. */
object BrowserMenu {
    data class Entry(
        val item: BrowserMenuItem,
        val titleRes: Int,
        val icon: Int,
    ) {
        fun title(context: Context): String = context.getString(titleRes)
        /** i8.l.b resolves the menu's ic_menu_* key before applying its active-state tint. */
        fun drawable(context: Context) = SkinResources.drawable(context, icon)
    }

    val entries: Map<BrowserMenuItem, Entry> = listOf(
        Entry(BrowserMenuItem.NIGHT_MODE, R.string.action_night, R.drawable.moon),
        Entry(BrowserMenuItem.BOOKMARKS, R.string.action_bookmarks, R.drawable.star_wide),
        Entry(BrowserMenuItem.DOWNLOADS, R.string.action_downloads, R.drawable.arrow_down),
        Entry(BrowserMenuItem.INCOGNITO, R.string.action_incognito, R.drawable.ghost),
        Entry(BrowserMenuItem.SHARE, R.string.action_share, R.drawable.share),
        Entry(BrowserMenuItem.ADD_BOOKMARK, R.string.action_add_bookmark, R.drawable.star_plus),
        Entry(BrowserMenuItem.DESKTOP_MODE, R.string.action_pcview, R.drawable.monitor),
        Entry(BrowserMenuItem.TOOLS, R.string.action_tools, R.drawable.briefcase),
        Entry(BrowserMenuItem.SETTINGS, R.string.settings, R.drawable.nut),
        Entry(BrowserMenuItem.FIND, R.string.action_find, R.drawable.find),
        Entry(BrowserMenuItem.SAVE_PAGE, R.string.action_save, R.drawable.floppy),
        Entry(BrowserMenuItem.SAVED_PAGES, R.string.action_saved_pages, R.drawable.layers),
        Entry(BrowserMenuItem.TRANSLATE, R.string.action_translate, R.drawable.letter_a_boxed),
        Entry(BrowserMenuItem.VIEW_SOURCE, R.string.action_source, R.drawable.code),
        Entry(BrowserMenuItem.FULLSCREEN, R.string.action_fullscreen, R.drawable.expand),
        Entry(BrowserMenuItem.IMAGES, R.string.image_on, R.drawable.curved_arrow_boxed),
        Entry(BrowserMenuItem.RESOURCE_SNIFFER, R.string.resource_sniffer, R.drawable.music_note_boxed),
        Entry(BrowserMenuItem.USER_AGENT, R.string.agent, R.drawable.phone_boxed),
        Entry(BrowserMenuItem.NETWORK_LOG, R.string.network_log, R.drawable.pulse_boxed),
        Entry(BrowserMenuItem.MARK, R.string.action_mark, R.drawable.pencil),
        Entry(BrowserMenuItem.RELOAD, R.string.operation_reload, R.drawable.refresh),
        Entry(BrowserMenuItem.SCAN_QR, R.string.scan_qr_code, R.drawable.tab_square_dash),
        Entry(BrowserMenuItem.SITE_SETTINGS, R.string.site_conf, R.drawable.globe_wireframe),
        Entry(BrowserMenuItem.SCRIPTS, R.string.settings_script, R.drawable.code_window),
        Entry(BrowserMenuItem.BLOCK_ADS, R.string.block_ads, R.drawable.minus_circle),
        Entry(BrowserMenuItem.TEXT_SIZE, R.string.size, R.drawable.letter_t_boxed),
        Entry(BrowserMenuItem.ORIENTATION, R.string.orientation, R.drawable.copy),
        Entry(BrowserMenuItem.CLEAR_DATA, R.string.clear_data, R.drawable.trash),
        Entry(BrowserMenuItem.PRINT, R.string.print_or_pdf, R.drawable.printer),
        Entry(BrowserMenuItem.READ_ALOUD, R.string.read_aloud, R.drawable.bars_circle),
        Entry(BrowserMenuItem.ADD_TO_HOME, R.string.add_to_home_screen, R.drawable.square_plus),
        Entry(BrowserMenuItem.CUSTOMIZE_MENU, R.string.customize_menu, R.drawable.grid),
        Entry(BrowserMenuItem.READER_MODE, R.string.reader_mode, R.drawable.panel_list),
        Entry(BrowserMenuItem.OPEN_WITH, R.string.open_with, R.drawable.android_head),
        Entry(BrowserMenuItem.GAME_MODE, R.string.game_mode, R.drawable.gamepad),
        Entry(BrowserMenuItem.ADD_FAVORITE, R.string.action_add_favorite, R.drawable.heart_plus),
        Entry(BrowserMenuItem.HISTORY, R.string.action_history, R.drawable.clock_outline),
        Entry(BrowserMenuItem.EXTENSIONS, R.string.settings_extensions, R.drawable.puzzle),
        Entry(BrowserMenuItem.FREE_COPY, R.string.select_text, R.drawable.select_text),
    ).associateBy { it.item }

    val defaults: List<BrowserMenuItem> = listOf(
        BrowserMenuItem.NIGHT_MODE,
        BrowserMenuItem.BOOKMARKS,
        BrowserMenuItem.HISTORY,
        BrowserMenuItem.DOWNLOADS,
        BrowserMenuItem.INCOGNITO,
        BrowserMenuItem.SHARE,
        BrowserMenuItem.ADD_BOOKMARK,
        BrowserMenuItem.DESKTOP_MODE,
        BrowserMenuItem.TOOLS,
        BrowserMenuItem.SETTINGS,
        BrowserMenuItem.FIND,
        BrowserMenuItem.FREE_COPY,
        BrowserMenuItem.SAVE_PAGE,
        BrowserMenuItem.SAVED_PAGES,
        BrowserMenuItem.TRANSLATE,
        BrowserMenuItem.VIEW_SOURCE,
        BrowserMenuItem.FULLSCREEN,
        BrowserMenuItem.IMAGES,
        BrowserMenuItem.RESOURCE_SNIFFER,
        BrowserMenuItem.USER_AGENT,
        BrowserMenuItem.NETWORK_LOG,
        BrowserMenuItem.SCAN_QR,
        BrowserMenuItem.ADD_TO_HOME,
        BrowserMenuItem.READ_ALOUD,
        BrowserMenuItem.ORIENTATION,
        BrowserMenuItem.BLOCK_ADS,
        BrowserMenuItem.MARK,
        BrowserMenuItem.TEXT_SIZE,
        BrowserMenuItem.CLEAR_DATA,
        BrowserMenuItem.CUSTOMIZE_MENU,
        BrowserMenuItem.EXTENSIONS,
    )
}

package dev.ujhhgtg.via.ui.behavior

import android.content.Context
import android.view.KeyEvent
import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.settings.BrowserAction

/** Browser quick action labels, picker order, and hardware keyboard bindings. */
object BrowserActions {
    data class Entry(val action: BrowserAction, val labelRes: Int) {
        fun title(context: Context): String = context.getString(labelRes)
    }

    val entries: Map<BrowserAction, Entry> = listOf(
        Entry(BrowserAction.NONE, R.string.operation_none),
        Entry(BrowserAction.RELOAD, R.string.operation_reload),
        Entry(BrowserAction.SCROLL_TOP, R.string.operation_top),
        Entry(BrowserAction.SCROLL_BOTTOM, R.string.operation_bottom),
        Entry(BrowserAction.ADDRESS_INPUT, R.string.operation_input),
        Entry(BrowserAction.NEW_TAB, R.string.action_new_tab),
        Entry(BrowserAction.ADD_BOOKMARK, R.string.action_add_bookmark),
        Entry(BrowserAction.BOOKMARKS, R.string.operation_openbookmark),
        Entry(BrowserAction.BOOKMARKS_DIALOG, R.string.operation_open_bookmarks_dialog),
        Entry(BrowserAction.HISTORY, R.string.operation_openhistory),
        Entry(BrowserAction.CLOSE_TAB, R.string.operation_closetab),
        Entry(BrowserAction.PREVIOUS_TAB, R.string.operation_lasttab),
        Entry(BrowserAction.NEXT_TAB, R.string.operation_nexttab),
        Entry(BrowserAction.GO_BACK, R.string.operation_goback),
        Entry(BrowserAction.GO_FORWARD, R.string.operation_goforward),
        Entry(BrowserAction.FIND, R.string.action_find),
        Entry(BrowserAction.TRANSLATE, R.string.action_translate),
        Entry(BrowserAction.CLOSE_ALL_TABS, R.string.action_close_all_tabs),
        Entry(BrowserAction.PAGE_UP, R.string.page_up),
        Entry(BrowserAction.PAGE_DOWN, R.string.page_down),
        Entry(BrowserAction.SAVE_PAGE, R.string.action_save),
        Entry(BrowserAction.VIEW_SOURCE, R.string.action_source),
        Entry(BrowserAction.READ_ALOUD, R.string.read_aloud),
        Entry(BrowserAction.READER_MODE, R.string.reader_mode),
        Entry(BrowserAction.SETTINGS, R.string.operation_opensettings),
        Entry(BrowserAction.DUPLICATE_TAB, R.string.duplicate_tab),
        Entry(BrowserAction.DOWNLOADS, R.string.operation_opendownloads),
    ).associateBy { it.action }

    val pickerOrder: List<BrowserAction> = listOf(
        BrowserAction.NONE,
        BrowserAction.NEW_TAB,
        BrowserAction.PREVIOUS_TAB,
        BrowserAction.NEXT_TAB,
        BrowserAction.GO_BACK,
        BrowserAction.GO_FORWARD,
        BrowserAction.CLOSE_TAB,
        BrowserAction.CLOSE_ALL_TABS,
        BrowserAction.DUPLICATE_TAB,
        BrowserAction.BOOKMARKS,
        BrowserAction.BOOKMARKS_DIALOG,
        BrowserAction.HISTORY,
        BrowserAction.DOWNLOADS,
        BrowserAction.SETTINGS,
        BrowserAction.FIND,
        BrowserAction.TRANSLATE,
        BrowserAction.READ_ALOUD,
        BrowserAction.READER_MODE,
        BrowserAction.ADDRESS_INPUT,
        BrowserAction.SAVE_PAGE,
        BrowserAction.RELOAD,
        BrowserAction.VIEW_SOURCE,
        BrowserAction.ADD_BOOKMARK,
        BrowserAction.PAGE_DOWN,
        BrowserAction.PAGE_UP,
        BrowserAction.SCROLL_TOP,
        BrowserAction.SCROLL_BOTTOM,
    )

    fun title(context: Context, action: BrowserAction): String =
        entries[action]?.title(context).orEmpty()

    sealed class KeyCommand {
        data class Action(val action: BrowserAction) : KeyCommand()
        data class SelectTab(val index: Int) : KeyCommand() // -1 means the last tab.
        data object Menu : KeyCommand()
        data object Home : KeyCommand()
        data object Dismiss : KeyCommand()
    }

    /** c8.s6.z9; volume eligibility and key-up handling belong to the active browser surface. */
    fun keyCommand(event: KeyEvent, volumeScrollEnabled: Boolean, volumeAllowed: Boolean): KeyCommand? {
        if (event.action != KeyEvent.ACTION_DOWN) return null
        val key = event.keyCode
        val ctrl = event.isCtrlPressed
        val alt = event.isAltPressed
        val shift = event.isShiftPressed
        fun action(a: BrowserAction) = KeyCommand.Action(a)
        return when {
            key == KeyEvent.KEYCODE_HOME && alt -> KeyCommand.Home
            key == KeyEvent.KEYCODE_B && ctrl && shift -> action(BrowserAction.BOOKMARKS)
            key == KeyEvent.KEYCODE_L && ctrl -> action(BrowserAction.ADDRESS_INPUT)
            key == KeyEvent.KEYCODE_R && ctrl -> action(BrowserAction.RELOAD)
            key == KeyEvent.KEYCODE_W && ctrl -> action(BrowserAction.CLOSE_TAB)
            key == KeyEvent.KEYCODE_TAB && ctrl -> action(if (shift) BrowserAction.PREVIOUS_TAB else BrowserAction.NEXT_TAB)
            key == KeyEvent.KEYCODE_MENU && alt -> KeyCommand.Menu
            key == KeyEvent.KEYCODE_SEARCH -> action(BrowserAction.ADDRESS_INPUT)
            key == KeyEvent.KEYCODE_ESCAPE -> KeyCommand.Dismiss
            key == KeyEvent.KEYCODE_F5 -> action(BrowserAction.RELOAD)
            (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) && alt ->
                action(if (key == KeyEvent.KEYCODE_DPAD_LEFT) BrowserAction.GO_BACK else BrowserAction.GO_FORWARD)
            (key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_VOLUME_DOWN) && volumeAllowed && volumeScrollEnabled ->
                action(if (key == KeyEvent.KEYCODE_VOLUME_UP) BrowserAction.PAGE_UP else BrowserAction.PAGE_DOWN)
            key == KeyEvent.KEYCODE_T && ctrl -> action(BrowserAction.NEW_TAB)
            key == KeyEvent.KEYCODE_U && ctrl -> action(BrowserAction.VIEW_SOURCE)
            key == KeyEvent.KEYCODE_PAGE_UP || key == KeyEvent.KEYCODE_PAGE_DOWN ->
                action(if (key == KeyEvent.KEYCODE_PAGE_UP) BrowserAction.PAGE_UP else BrowserAction.PAGE_DOWN)
            key in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 && ctrl ->
                KeyCommand.SelectTab(if (key == KeyEvent.KEYCODE_9) -1 else key - KeyEvent.KEYCODE_1)
            key == KeyEvent.KEYCODE_D && ctrl -> action(BrowserAction.ADD_BOOKMARK)
            key == KeyEvent.KEYCODE_F && ctrl -> action(BrowserAction.FIND)
            key == KeyEvent.KEYCODE_F && alt -> KeyCommand.Menu
            key == KeyEvent.KEYCODE_G && ctrl -> action(if (shift) BrowserAction.FIND_PREVIOUS else BrowserAction.FIND_NEXT)
            key == KeyEvent.KEYCODE_H && ctrl -> action(BrowserAction.HISTORY)
            else -> null
        }
    }
}

package dev.ujhhgtg.via.ui.behavior

import dev.ujhhgtg.via.R
import dev.ujhhgtg.via.data.BrowserPreferences
import dev.ujhhgtg.via.data.settings.AppFlags
import dev.ujhhgtg.via.data.settings.BrowserAction
import dev.ujhhgtg.via.data.settings.BrowserMenuItem
import dev.ujhhgtg.via.data.settings.ContextMenuItem
import dev.ujhhgtg.via.data.settings.FullScreenMode
import dev.ujhhgtg.via.data.settings.ShortcutSlot
import dev.ujhhgtg.via.data.settings.ToolbarLayoutMode
import dev.ujhhgtg.via.data.settings.UrlBoxMode
import dev.ujhhgtg.via.data.settings.VideoGesture

val VideoGesture.labelRes: Int
    get() = when (this) {
        VideoGesture.SEEK -> R.string.video_gesture_seek
        VideoGesture.HOLD -> R.string.video_gesture_hold
        VideoGesture.VOLUME -> R.string.video_gesture_volume
        VideoGesture.BRIGHTNESS -> R.string.video_gesture_brightness
    }

/** Behavior & customization preferences backed by strongly-typed [BrowserPreferences]. */
class BehaviorPreferences(private val preferences: BrowserPreferences) {
    var backForwardGesture: Boolean get() = hasFlag(AppFlags.BACK_FORWARD_GESTURE); set(value) = flag(AppFlags.BACK_FORWARD_GESTURE, value)
    var volumeScroll: Boolean get() = hasFlag(AppFlags.VOLUME_SCROLL); set(value) = flag(AppFlags.VOLUME_SCROLL, value)
    var videoGestures: Set<VideoGesture>
        get() = preferences.videoGestures
        set(value) { preferences.videoGestures = value }
    var colorToolbars: Boolean get() = hasFlag(AppFlags.COLOR_TOOLBARS); set(value) = flag(AppFlags.COLOR_TOOLBARS, value)
    var tabBarEnabled: Boolean get() = hasFlag(AppFlags.TAB_BAR_ENABLED); set(value) = flag(AppFlags.TAB_BAR_ENABLED, value)
    var toolbarMode: ToolbarLayoutMode
        get() = preferences.appUi ?: ToolbarLayoutMode.TRADITIONAL
        set(value) { preferences.appUi = value; if (!value.supportsTabBar) tabBarEnabled = false }
    var autoHideMode: FullScreenMode get() = preferences.fullScreenMode; set(value) { preferences.fullScreenMode = value }
    var urlContent: UrlBoxMode get() = preferences.urlBoxMode; set(value) { preferences.urlBoxMode = value }

    fun longPressAction(slot: ShortcutSlot): BrowserAction = when (slot) {
        ShortcutSlot.BACK -> preferences.backShortcut
        ShortcutSlot.FORWARD -> preferences.forwardShortcut
        ShortcutSlot.HOME -> preferences.homeShortcut
        ShortcutSlot.TABS -> preferences.tabShortcut
        ShortcutSlot.MENU -> preferences.menuShortcut
        ShortcutSlot.TOOLBAR_SWIPE_LEFT -> preferences.gestureToolbarLeft
        ShortcutSlot.TOOLBAR_SWIPE_RIGHT -> preferences.gestureToolbarRight
    }

    fun setLongPressAction(slot: ShortcutSlot, action: BrowserAction) {
        when (slot) {
            ShortcutSlot.BACK -> preferences.backShortcut = action
            ShortcutSlot.FORWARD -> preferences.forwardShortcut = action
            ShortcutSlot.HOME -> preferences.homeShortcut = action
            ShortcutSlot.TABS -> preferences.tabShortcut = action
            ShortcutSlot.MENU -> preferences.menuShortcut = action
            ShortcutSlot.TOOLBAR_SWIPE_LEFT -> preferences.gestureToolbarLeft = action
            ShortcutSlot.TOOLBAR_SWIPE_RIGHT -> preferences.gestureToolbarRight = action
        }
    }

    fun toolbarSwipeAction(fraction: Float, released: Boolean): BrowserAction? =
        if (!released || kotlin.math.abs(fraction).toDouble() <= .8) null
        else longPressAction(if (fraction > 0f) ShortcutSlot.TOOLBAR_SWIPE_LEFT else ShortcutSlot.TOOLBAR_SWIPE_RIGHT)

    /** Persist the two ordered menu groups after a grid drag. */
    fun reorderMenus(displayed: List<BrowserMenuItem>, hidden: List<BrowserMenuItem>) {
        val shown = displayed.distinct().toMutableList()
        if (BrowserMenuItem.SETTINGS !in shown) shown.add(BrowserMenuItem.SETTINGS)
        val concealed = hidden.filter { it !in shown }.distinct()
        preferences.displayedMenus = shown
        preferences.hiddenMenus = concealed
    }

    fun resetMenus() {
        preferences.displayedMenus = null
        preferences.hiddenMenus = null
    }

    fun hiddenContextMenus(): Set<ContextMenuItem> =
        preferences.hiddenContextMenus ?: ContextMenuItem.DEFAULT_HIDDEN

    fun contextMenuVisible(item: ContextMenuItem): Boolean = item !in hiddenContextMenus()

    fun setContextMenuVisible(item: ContextMenuItem, visible: Boolean) {
        val hidden = hiddenContextMenus().toMutableSet()
        if (visible) hidden.remove(item) else hidden.add(item)
        preferences.hiddenContextMenus = hidden
    }

    fun resetContextMenus() {
        preferences.hiddenContextMenus = null
    }

    private fun hasFlag(mask: Int) = preferences.appFlags and mask != 0
    private fun flag(mask: Int, value: Boolean) {
        preferences.appFlags = if (value) preferences.appFlags or mask else preferences.appFlags and mask.inv()
    }
}
